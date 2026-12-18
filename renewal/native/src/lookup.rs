//! Only the installation proxy Lookup request, over the tunnel that delivered
//! CopyAll. Never list unrelated apps, and never return raw device fields to JNI.
use idevice::{
    Idevice, IdeviceError, ReadWrite, RsdService, provider::RsdProvider, rsd::RsdHandshake,
};
use plist::{
    Dictionary, Value, plist,
    stream::{Event, Reader},
};
use std::{
    borrow::Cow,
    collections::{BTreeMap, BTreeSet},
    io::Cursor,
    time::Duration,
};
use tokio::{
    io::{AsyncReadExt, AsyncWriteExt},
    time::timeout,
};

const APP: &str = "ru.natro.installtest";
const MAX_FRAME: usize = 256 * 1024;
const MAX_ALL_FRAME: usize = 2 * 1024 * 1024;
pub(super) const MAX_REPORT: usize = 128 * 1024;
const MAX_TARGETS: usize = 128;
// This cannot be a Bundle ID. Report an incomplete family without disclosing
// identifiers outside the original CopyAll-derived allowlist.
const UNRESOLVED: &str = "!plugins";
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
pub(super) struct Targets {
    ids: Vec<String>,
    all: bool,
}

fn valid_bundle(id: &str) -> bool {
    (3..=255).contains(&id.len())
        && id.contains('.')
        && !id.eq_ignore_ascii_case("com.apple")
        && !id
            .get(..10)
            .is_some_and(|s| s.eq_ignore_ascii_case("com.apple."))
        && id.split('.').all(|part| {
            (1..=63).contains(&part.len())
                && part.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-')
        })
}

impl Targets {
    pub(super) fn parse(text: &str) -> Option<Self> {
        // @all is a framing marker, never a wildcard or a BundleID.
        if text.len() > 4 + MAX_TARGETS * 256 {
            return None;
        }
        let scoped = text.strip_prefix("@all\n");
        let all = scoped.is_some();
        let limit = if all { MAX_TARGETS } else { 16 };
        let mut values = Vec::new();
        for id in scoped.unwrap_or(text).split('\n') {
            if values.len() == limit || values.iter().any(|v| v == id) {
                return None;
            }
            if all {
                if !valid_bundle(id) {
                    return None;
                }
            } else if id != APP
                && !id
                    .strip_prefix(APP)?
                    .strip_prefix('.')
                    .is_some_and(valid_code)
            {
                return None;
            }
            values.push(id.to_owned());
        }
        Some(Self { ids: values, all })
    }

    fn request(&self) -> Value {
        let bundle_ids = Value::Array(self.ids.iter().map(|s| Value::String(s.clone())).collect());
        let mut attributes = vec![
            "CFBundleIdentifier",
            "CFBundleShortVersionString",
            "CFBundleVersion",
            "Entitlements",
            "ApplicationType",
            "IsPlaceholder",
            "IsInstalled",
        ];
        if self.all {
            attributes.extend(["PlugIns", "CFBundlePackageType"]);
        }
        let attributes = Value::Array(attributes.into_iter().map(Value::from).collect());
        plist!({
            "Command": "Lookup",
            "ClientOptions": {
                "ApplicationType": "User",
                "BundleIDs": bundle_ids,
                "ReturnAttributes": attributes
            }
        })
    }

    // Both modes fail closed for a malformed envelope or an unrequested top-level result.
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
        if found.keys().any(|id| !self.ids.contains(id)) {
            return Err(BAD);
        }
        if self.all {
            return self.all_report(found);
        }
        // Original trial mode remains all-or-nothing, with its strict suffix checks.
        let mut output = "OK".to_owned();
        for id in &self.ids {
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

    // A corrupt individual application cannot suppress another, valid application.
    // A plug-in claimed twice or with conflicting metadata never becomes a standalone app.
    fn all_report<'a>(&'a self, found: &'a Dictionary) -> Reply<String> {
        let mut apps = BTreeMap::new();
        let mut plugins: BTreeMap<&str, Option<Installed<'a>>> = BTreeMap::new();
        let mut blocked = BTreeSet::new();
        for target in &self.ids {
            let id = target.as_str();
            let Some(info) = found.get(id).and_then(Value::as_dictionary) else {
                continue;
            };
            let app = Installed::parse(id, info, "");
            if let Some(row) = app {
                apps.insert(id, row);
            }
            let mut plugin = |key: Option<&'a str>, item: &'a Value| {
                let details = item.as_dictionary();
                let named = details
                    .and_then(|d| d.get("CFBundleIdentifier"))
                    .and_then(Value::as_string);
                let Some(child) = key.or(named) else {
                    blocked.insert(id);
                    return;
                };
                if !self.ids.iter().any(|request| request == child)
                    || child == id
                    || app.is_some_and(|host| host.confirmed() && !related(id, child, host.team))
                {
                    blocked.insert(id);
                    return;
                }
                let row = (|| {
                    let parent = app?;
                    let extension = Installed::parse(child, details?, id)?;
                    if !parent.confirmed()
                        || !extension.confirmed()
                        || extension.version.is_empty()
                        || extension.build.is_empty()
                        || extension.team != parent.team
                        || !related(id, child, parent.team)
                        || !without_plugins(details?)
                    {
                        return None;
                    }
                    // A second entry for the same extension must agree with its
                    // parent-supplied metadata, including version and build.
                    if let Some(top) = found.get(child) {
                        let info = top.as_dictionary()?;
                        let duplicate = Installed::parse(child, info, id)?;
                        if !without_plugins(info)
                            || duplicate.identity != extension.identity
                            || duplicate.team != extension.team
                            || duplicate.version != extension.version
                            || duplicate.build != extension.build
                        {
                            return None;
                        }
                    }
                    Some(extension)
                })();
                if row.is_none() {
                    blocked.insert(id);
                }
                plugins
                    .entry(child)
                    .and_modify(|previous| {
                        if let Some(other) = previous.take() {
                            blocked.insert(other.parent);
                        }
                        blocked.insert(id);
                    })
                    .or_insert(row);
            };
            match info.get("PlugIns") {
                Some(Value::Dictionary(dict)) => {
                    for (key, item) in dict {
                        plugin(Some(key), item);
                    }
                }
                Some(Value::Array(items)) => {
                    for item in items {
                        plugin(None, item);
                    }
                }
                Some(_) => {
                    blocked.insert(id);
                }
                None => {} // Never derive extension membership from names alone.
            }
        }
        let mut output = "ALL".to_owned();
        for (bundle, app) in &apps {
            if !plugins.contains_key(*bundle) {
                if blocked.contains(*bundle) {
                    Installed {
                        parent: UNRESOLVED,
                        ..*app
                    }
                    .append(&mut output)?;
                } else {
                    app.append(&mut output)?;
                }
            }
        }
        for child in plugins.values().flatten() {
            if plugins.contains_key(child.parent) || blocked.contains(child.parent) {
                continue;
            }
            child.append(&mut output)?;
        }
        Ok(output)
    }
}

fn without_plugins(app: &Dictionary) -> bool {
    match app.get("PlugIns") {
        None => true,
        Some(Value::Dictionary(items)) => items.is_empty(),
        Some(Value::Array(items)) => items.is_empty(),
        Some(_) => false,
    }
}

// Some installers move a terminal .TEAM or append it twice to the child.
// Compare normalized names only for a relationship already declared in PlugIns.
// Always return the original, exact identifiers, including all suffixes.
fn related(parent: &str, child: &str, team: &str) -> bool {
    fn base<'a>(mut bundle: &'a str, team: &str) -> &'a str {
        while let Some((name, suffix)) = bundle.rsplit_once('.') {
            if suffix != team {
                break;
            }
            bundle = name;
        }
        bundle
    }
    let parent = base(parent, team);
    valid_bundle(parent)
        && base(child, team)
            .strip_prefix(parent)
            .is_some_and(|s| s.starts_with('.'))
}

#[derive(Clone, Copy)]
struct Installed<'a> {
    id: &'a str,
    identity: &'a str,
    team: &'a str,
    version: &'a str,
    build: &'a str,
    parent: &'a str,
}

impl<'a> Installed<'a> {
    fn parse(id: &'a str, app: &'a Dictionary, parent: &'a str) -> Option<Self> {
        if has_error(app)
            || app.get("CFBundleIdentifier").and_then(Value::as_string) != Some(id)
            || app
                .get("IsInstalled")
                .is_some_and(|v| v.as_boolean() != Some(true))
            || app
                .get("IsPlaceholder")
                .is_some_and(|v| v.as_boolean() != Some(false))
            || app
                .get("ApplicationType")
                .is_some_and(|v| match v.as_string() {
                    Some("User") => false,
                    Some("PluginKitPlugin" | "PlugIn") => parent.is_empty(),
                    _ => true,
                })
            || app.get("CFBundlePackageType").is_some_and(|v| {
                v.as_string() != Some(if parent.is_empty() { "APPL" } else { "XPC!" })
            })
        {
            return None;
        }
        let (identity, team) = if let Some(entitlements) = app.get("Entitlements") {
            let ent = entitlements.as_dictionary()?;
            (
                field(ent, "application-identifier").ok()?,
                field(ent, "com.apple.developer.team-identifier").ok()?,
            )
        } else {
            ("", "")
        };
        if (!identity.is_empty() && !valid_identity(id, identity))
            || (!team.is_empty() && !valid_code(team))
        {
            return None;
        }
        Some(Self {
            id,
            identity,
            team,
            version: version(app, "CFBundleShortVersionString").unwrap_or_default(),
            build: version(app, "CFBundleVersion").unwrap_or_default(),
            parent,
        })
    }

    fn confirmed(&self) -> bool {
        !self.identity.is_empty() && !self.team.is_empty()
    }

    fn append(&self, output: &mut String) -> Reply<()> {
        output.push_str(&format!(
            "\n{}\t{}\t{}\t{}\t{}\t{}",
            self.id, self.identity, self.team, self.version, self.build, self.parent
        ));
        if output.len() > MAX_REPORT {
            return Err(BAD);
        }
        Ok(())
    }
}

fn valid_identity(id: &str, identity: &str) -> bool {
    identity
        .split_once('.')
        .is_some_and(|(prefix, bundle)| valid_code(prefix) && bundle == id)
}

// This gate only permits the Java callback. The Java side must still verify
// the exact selected target, consent, signed profile, device and previous state.
pub(super) fn confirmed_app(report: &str) -> bool {
    let Some(rows) = report.strip_prefix("ALL\n") else {
        return false;
    };
    if report.len() > MAX_REPORT {
        return false;
    }
    let mut apps = BTreeMap::new();
    let mut count = 0;
    for row in rows.split('\n') {
        count += 1;
        let mut fields = row.split('\t');
        let (Some(bundle), Some(identity), Some(team), Some(ver), Some(build), Some(parent), None) = (
            fields.next(),
            fields.next(),
            fields.next(),
            fields.next(),
            fields.next(),
            fields.next(),
            fields.next(),
        ) else {
            return false;
        };
        if count > MAX_TARGETS
            || !valid_bundle(bundle)
            || !safe_version(ver)
            || !safe_version(build)
            || (!identity.is_empty() && !valid_identity(bundle, identity))
            || (!team.is_empty() && !valid_code(team))
        {
            return false;
        }
        if parent == UNRESOLVED {
            // A skipped group can never enable the approval callback by itself.
            continue;
        }
        if parent.is_empty() {
            if !identity.is_empty() && !team.is_empty() && apps.insert(bundle, team).is_some() {
                return false;
            }
        } else if apps.get(parent) != Some(&team)
            || identity.is_empty()
            || !related(parent, bundle, team)
        {
            return false;
        }
    }
    !apps.is_empty()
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

fn safe_version(value: &str) -> bool {
    value.len() <= 32
        && value
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b".-+_".contains(&b))
}
fn version<'a>(app: &'a Dictionary, key: &str) -> Reply<&'a str> {
    let value = field(app, key)?;
    safe_version(value).then_some(value).ok_or(BAD)
}

// Reject duplicate keys (otherwise last-value-wins), deep nesting and oversize
// decoded binary plists before trusting any dictionary.
pub(super) fn decode(bytes: &[u8]) -> Reply<Value> {
    decode_frame(bytes, false)
}

fn decode_frame(bytes: &[u8], all: bool) -> Reply<Value> {
    let max_events = if all { 65536 } else { 8192 };
    let max_size = if all {
        4 * MAX_ALL_FRAME
    } else {
        4 * MAX_FRAME
    };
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
        if depth > 16 || events.len() >= max_events || size > max_size {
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
        let frame_limit = if targets.all {
            MAX_ALL_FRAME
        } else {
            MAX_FRAME
        };
        if !(8..=frame_limit).contains(&len) {
            return Err(BAD);
        }
        let mut bytes = vec![0; len];
        self.0.read_exact(&mut bytes).await.map_err(|_| BAD)?;
        let parsed = decode_frame(&bytes, targets.all);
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
