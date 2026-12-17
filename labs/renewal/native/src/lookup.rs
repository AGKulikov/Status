//! Only the installation proxy Lookup request, over the tunnel that delivered
//! CopyAll. Never list unrelated apps, and never return raw device fields to JNI.
use idevice::{
    Idevice, IdeviceError, ReadWrite, RsdService, provider::RsdProvider, rsd::RsdHandshake,
};
use plist::{
    Dictionary, Value, plist,
    stream::{Event, Reader},
};
use std::{borrow::Cow, io::Cursor, time::Duration};
use tokio::{
    io::{AsyncReadExt, AsyncWriteExt},
    time::timeout,
};

const APP: &str = "ru.natro.installtest";
const MAX_FRAME: usize = 256 * 1024;
const UNAVAILABLE: &str = "UNAVAILABLE";
const DENIED: &str = "DENIED";
pub(super) const BAD: &str = "BAD";
pub(super) const TIMEOUT: &str = "TIMEOUT";
type Reply<T> = Result<T, &'static str>;

pub(super) fn valid_code(text: &str) -> bool {
    text.len() == 10
        && text
            .bytes()
            .all(|b| b.is_ascii_uppercase() || b.is_ascii_digit())
}

// Private, nonempty list. An absent/empty BundleIDs filter must never hit the service.
pub(super) struct Targets(Vec<String>);

impl Targets {
    pub(super) fn parse(text: &str) -> Option<Self> {
        let mut values = Vec::new();
        for id in text.split('\n') {
            if values.len() == 16 || values.iter().any(|v| v == id) {
                return None;
            }
            if id != APP
                && !id
                    .strip_prefix(APP)?
                    .strip_prefix('.')
                    .is_some_and(valid_code)
            {
                return None;
            }
            values.push(id.to_owned());
        }
        Some(Self(values))
    }

    fn request(&self) -> Value {
        let bundle_ids = Value::Array(self.0.iter().map(|s| Value::String(s.clone())).collect());
        plist!({
            "Command": "Lookup",
            "ClientOptions": {
                "ApplicationType": "User",
                "BundleIDs": bundle_ids,
                "ReturnAttributes": [
                    "CFBundleIdentifier", "CFBundleShortVersionString", "CFBundleVersion",
                    "Entitlements", "ApplicationType", "IsPlaceholder", "IsInstalled"
                ]
            }
        })
    }

    // All-or-nothing validation: a malformed second record invalidates the entire reply.
    fn report(&self, value: &Value) -> Reply<String> {
        let root = value.as_dictionary().ok_or(BAD)?;
        if let Some(error) = root.get("Error") {
            return Err(match error.as_string() {
                Some(
                    "DeviceLocked" | "PasswordProtected" | "GetProhibited" | "AccessDenied"
                    | "PermissionDenied",
                ) => DENIED,
                Some("ServiceNotFound" | "InvalidService") => UNAVAILABLE,
                _ => BAD,
            });
        }
        if root.get("Status").and_then(Value::as_string) != Some("Complete") || has_error(root) {
            return Err(BAD);
        }
        let found = root
            .get("LookupResult")
            .and_then(Value::as_dictionary)
            .ok_or(BAD)?;
        if found.keys().any(|id| !self.0.contains(id)) {
            return Err(BAD);
        }
        let mut output = "OK".to_owned();
        for id in &self.0 {
            let Some(info) = found.get(id) else { continue };
            let app = info.as_dictionary().ok_or(BAD)?;
            if has_error(app)
                || app.get("CFBundleIdentifier").and_then(Value::as_string) != Some(id)
                || app
                    .get("ApplicationType")
                    .is_some_and(|v| v.as_string() != Some("User"))
                || app
                    .get("IsPlaceholder")
                    .is_some_and(|v| v.as_boolean() != Some(false))
                || app
                    .get("IsInstalled")
                    .is_some_and(|v| v.as_boolean() != Some(true))
            {
                return Err(BAD);
            }
            let (identity, team) = match app.get("Entitlements") {
                None => ("", ""),
                Some(value) => {
                    let ent = value.as_dictionary().ok_or(BAD)?;
                    let identity = field(ent, "application-identifier")?;
                    let team = field(ent, "com.apple.developer.team-identifier")?;
                    // A legacy App ID prefix can differ from the signing team.
                    if !identity.is_empty()
                        && !identity
                            .split_once('.')
                            .is_some_and(|(prefix, bundle)| valid_code(prefix) && bundle == id)
                    {
                        return Err(BAD);
                    }
                    if !team.is_empty() && (!valid_code(team) || (id != APP && !id.ends_with(team)))
                    {
                        return Err(BAD);
                    }
                    (identity, team)
                }
            };
            let short_version = version(app, "CFBundleShortVersionString")?;
            let build = version(app, "CFBundleVersion")?;
            output.push_str(&format!(
                "\n{id}\t{identity}\t{team}\t{short_version}\t{build}"
            ));
        }
        Ok(output)
    }
}

pub(super) fn has_error(dict: &Dictionary) -> bool {
    [
        "Error",
        "ErrorDescription",
        "ErrorDetail",
        "ErrorCode",
        "ErrorString",
        "DetailedError",
    ]
    .iter()
    .any(|key| dict.contains_key(key))
}

fn field<'a>(dict: &'a Dictionary, key: &str) -> Reply<&'a str> {
    match dict.get(key) {
        Some(v) => v.as_string().filter(|s| !s.is_empty()).ok_or(BAD),
        None => Ok(""),
    }
}

fn version<'a>(app: &'a Dictionary, key: &str) -> Reply<&'a str> {
    let value = field(app, key)?;
    if value.len() > 32
        || !value
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b".-+_".contains(&b))
    {
        return Err(BAD);
    }
    Ok(value)
}

// Reject duplicate keys (otherwise last-value-wins), deep nesting and oversize
// decoded binary plists before trusting any dictionary.
pub(super) fn decode(bytes: &[u8]) -> Reply<Value> {
    if !bytes.starts_with(b"bplist00") {
        let xml = bytes.trim_ascii();
        if !xml.starts_with(b"<") || !xml.ends_with(b"</plist>") {
            return Err(BAD);
        }
    }
    let mut events = Vec::new();
    let mut depth = 0usize;
    let mut size = 0usize;
    for event in Reader::new(Cursor::new(bytes)) {
        let event = event.map_err(|_| BAD)?;
        match &event {
            Event::StartDictionary(count) | Event::StartArray(count) => {
                if count.is_some_and(|n| n > 8192) {
                    return Err(BAD);
                }
                depth += 1;
            }
            Event::EndCollection => depth = depth.checked_sub(1).ok_or(BAD)?,
            Event::Data(d) => size += d.len(),
            Event::String(s) => size += s.len(),
            _ => {}
        }
        if depth > 16 || events.len() >= 8192 || size > 4 * MAX_FRAME {
            return Err(BAD);
        }
        events.push(Ok(event));
    }
    let count = events.len();
    let value = Value::from_events(events).map_err(|_| BAD)?;
    if depth != 0 || value.events().count() != count {
        return Err(BAD);
    }
    Ok(value)
}

struct Proxy(Box<dyn ReadWrite>);

impl RsdService for Proxy {
    fn rsd_service_name() -> Cow<'static, str> {
        Cow::Borrowed("com.apple.mobile.installation_proxy.shim.remote")
    }

    async fn from_stream(stream: Box<dyn ReadWrite>) -> Result<Self, IdeviceError> {
        let mut service = Idevice::new(stream, "");
        service.rsd_checkin().await?;
        service
            .get_socket()
            .map(Self)
            .ok_or(IdeviceError::NoEstablishedConnection)
    }
}

fn classify(err: IdeviceError) -> &'static str {
    match err {
        IdeviceError::GetProhibited
        | IdeviceError::DeviceLocked
        | IdeviceError::DeveloperModeNotEnabled => DENIED,
        IdeviceError::UnknownErrorType(s)
            if matches!(
                s.as_str(),
                "AccessDenied" | "PermissionDenied" | "PasswordProtected"
            ) =>
        {
            DENIED
        }
        IdeviceError::Timeout => TIMEOUT,
        IdeviceError::Plist(_) | IdeviceError::UnexpectedResponse(_) => BAD,
        _ => UNAVAILABLE,
    }
}

impl Proxy {
    async fn query(mut self, targets: Targets) -> Reply<String> {
        let mut request = Vec::new();
        targets
            .request()
            .to_writer_xml(&mut request)
            .map_err(|_| BAD)?;
        self.0
            .write_u32(request.len() as u32)
            .await
            .map_err(|_| UNAVAILABLE)?;
        self.0.write_all(&request).await.map_err(|_| UNAVAILABLE)?;
        self.0.flush().await.map_err(|_| UNAVAILABLE)?;
        let len = self.0.read_u32().await.map_err(|_| UNAVAILABLE)? as usize;
        if !(8..=MAX_FRAME).contains(&len) {
            return Err(BAD);
        }
        let mut bytes = vec![0; len];
        self.0.read_exact(&mut bytes).await.map_err(|_| BAD)?;
        let parsed = decode(&bytes);
        bytes.fill(0);
        targets.report(&parsed?)
    }
}

// Use a separate, short budget including RSD check-in. CopyAll stays useful
// if this optional service is absent, locked, malformed or slow.
pub(super) async fn run(
    targets: Targets,
    provider: &mut impl RsdProvider,
    services: &mut RsdHandshake,
) -> String {
    let query = async {
        let proxy = Proxy::connect_rsd(provider, services)
            .await
            .map_err(classify)?;
        proxy.query(targets).await
    };
    timeout(Duration::from_secs(6), Box::pin(query))
        .await
        .unwrap_or(Err(TIMEOUT))
        .unwrap_or_else(str::to_owned)
}

#[cfg(test)]
mod tests;
