//! A single profile, one Install, then an independent CopyAll on the same
//! authenticated tunnel. Neither a disconnect nor an ambiguous reply retries.
use super::{Result, lookup};
use idevice::{RsdService, misagent::MisagentClient, provider::RsdProvider, rsd::RsdHandshake};
use plist::{Value, plist};
use std::cell::Cell;
use tokio::io::{AsyncReadExt, AsyncWriteExt};

pub(super) const MAX_PROFILE: usize = 1024 * 1024;
const INVALID: &str = "INVALID";

#[derive(Clone, Copy)]
pub(super) enum Stage {
    Read,
    Connecting,
    Sending,
    Readback,
}

impl Stage {
    pub(super) fn interrupted(self, original: i32) -> i32 {
        match self {
            Self::Read => original,
            Self::Connecting => 50,
            Self::Sending => 52,
            Self::Readback => 53,
        }
    }
}

// ALL allows the Java selector only with a confirmed main app. The old
// single-app trial still requires its exact version, team and identifier.
fn eligible(report: &str) -> bool {
    if report.starts_with("ALL\n") {
        return lookup::confirmed_app(report);
    }
    let Some(row) = report.strip_prefix("OK\n") else {
        return false;
    };
    if row.contains('\n') {
        return false;
    }
    let mut fields = row.split('\t');
    let (Some(bundle), Some(identity), Some(team), Some("1.1"), Some("2"), None) = (
        fields.next(),
        fields.next(),
        fields.next(),
        fields.next(),
        fields.next(),
        fields.next(),
    ) else {
        return false;
    };
    lookup::Targets::parse(bundle).is_some()
        && lookup::valid_code(team)
        && (bundle == "ru.natro.installtest" || bundle.ends_with(team))
        && identity
            .split_once('.')
            .is_some_and(|(prefix, name)| lookup::valid_code(prefix) && name == bundle)
}

// Some RSD peers omit both fields. Pass absence through to Java's stricter
// single-device check, but never treat a malformed or conflicting value as absent.
fn device_id(services: &RsdHandshake) -> &str {
    let mut found: &str = "";
    for key in ["UDID", "UniqueDeviceID"] {
        let Some(value) = services.properties.get(key) else {
            continue;
        };
        let Some(id) = value.as_string() else {
            return INVALID;
        };
        let valid = match id.len() {
            25 => {
                id.as_bytes()[8] == b'-'
                    && id
                        .bytes()
                        .enumerate()
                        .all(|(i, c)| i == 8 || c.is_ascii_hexdigit())
            }
            40 => id.bytes().all(|c| c.is_ascii_hexdigit()),
            _ => false,
        };
        if !valid || (!found.is_empty() && !id.eq_ignore_ascii_case(found)) {
            return INVALID;
        }
        found = id;
    }
    found
}

// The UI owns the one-time consent, certificate checks and exact profile match.
// Ordinary reads return None, including when Lookup found the target application.
pub(super) fn approved(
    report: &str,
    services: &RsdHandshake,
    decide: impl FnOnce(&str) -> Result<Option<Vec<u8>>>,
) -> Result<Option<Vec<u8>>> {
    if !eligible(report) {
        return Ok(None);
    }
    let udid = device_id(services);
    let Some(mut profile) = decide(udid)? else {
        return Ok(None);
    };
    if udid == INVALID {
        profile.fill(0);
        return Err(50);
    }
    Ok(Some(profile))
}

struct Buffer(Vec<u8>);
impl Drop for Buffer {
    fn drop(&mut self) {
        self.0.fill(0);
    }
}
fn encode(mut profile: Vec<u8>) -> Result<Buffer> {
    if !(1..=MAX_PROFILE).contains(&profile.len()) || profile[0] != 0x30 {
        profile.fill(0);
        return Err(50);
    }
    let mut command = plist!({
        "MessageType":"Install", "ProfileType":"Provisioning", "Profile":Value::Data(profile)
    });
    let mut packet = Buffer(Vec::new());
    let result = command.to_writer_xml(&mut packet.0);
    if let Some(Value::Data(bytes)) = command
        .as_dictionary_mut()
        .and_then(|d| d.get_mut("Profile"))
    {
        bytes.fill(0);
    }
    result.map_err(|_| 50)?;
    Ok(packet)
}

fn check_status(bytes: &[u8]) -> Result<()> {
    let value = lookup::decode(bytes).map_err(|_| 52)?;
    let response = value.as_dictionary().ok_or(52)?;
    match response.get("Status") {
        // Only an explicit nonzero status permits releasing a reservation.
        // Conflicting success/error fields are an uncertain result.
        Some(Value::Integer(status)) if status.as_unsigned() == Some(0) => {
            if lookup::has_error(response) {
                Err(52)
            } else {
                Ok(())
            }
        }
        Some(Value::Integer(_)) => Err(51),
        _ => Err(52),
    }
}

pub(super) async fn run(
    profile: Vec<u8>,
    provider: &mut impl RsdProvider,
    services: &mut RsdHandshake,
    stage: &Cell<Stage>,
    stopped: impl Fn() -> bool,
    event: impl Fn(i32) -> Result<()>,
) -> Result<Vec<Vec<u8>>> {
    stage.set(Stage::Connecting);
    let packet = encode(profile)?;
    if stopped() {
        return Err(98);
    }
    let client = MisagentClient::connect_rsd(provider, services)
        .await
        .map_err(|_| 50)?;
    let mut stream = client.idevice.get_socket().ok_or(50)?;
    if stopped() {
        return Err(98);
    }
    // The batch reservation is written synchronously by event 11. No await
    // separates this final check from the first potentially partial write.
    event(11).map_err(|_| 50)?;
    if stopped() {
        return Err(50);
    }
    stage.set(Stage::Sending);
    stream
        .write_u32(packet.0.len() as u32)
        .await
        .map_err(|_| 52)?;
    stream.write_all(&packet.0).await.map_err(|_| 52)?;
    stream.flush().await.map_err(|_| 52)?;
    drop(packet);
    let len = stream.read_u32().await.map_err(|_| 52)? as usize;
    if !(8..=65536).contains(&len) {
        return Err(52);
    }
    let mut response = Buffer(vec![0; len]);
    stream.read_exact(&mut response.0).await.map_err(|_| 52)?;
    check_status(&response.0)?;
    drop(stream);
    stage.set(Stage::Readback);
    event(12).map_err(|_| 53)?;
    if stopped() {
        return Err(53);
    }
    let mut reader = MisagentClient::connect_rsd(provider, services)
        .await
        .map_err(|_| 53)?;
    reader.copy_all().await.map_err(|_| 53)
}

#[cfg(test)]
mod tests;
