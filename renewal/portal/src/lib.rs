//! Natro's Android client for one exact pre-existing Personal Team App ID per call.
//! All native operations are synchronous on the caller's worker thread. Do not
//! install a logger or print upstream reports: these may contain personal data.
mod bridge;

use isideload::{
    anisette::{
        AnisetteDataGenerator,
        remote_v3::{RemoteV3AnisetteProvider, state::AnisetteState},
    },
    auth::apple_account::{
        AppToken, AppleAccount, TwoFactorCallbackParams, TwoFactorCallbackResponse,
    },
    dev::{
        app_ids::{AppId, AppIdsApi, Profile},
        developer_session::DeveloperSession,
        teams::{DeveloperTeam, TeamsApi},
    },
    transport::{DeveloperFailure, developer_failure},
};
use serde::{Deserialize, Serialize};
use std::{
    sync::{
        Arc,
        atomic::{AtomicBool, Ordering},
    },
    time::{Duration, SystemTime},
};
use tokio::sync::RwLock;
use zeroize::{Zeroize, Zeroizing};

const APP: &str = "ru.natro.installtest";
const ALL_PREFIX: &str = "@all/";
const ANI: &str = "https://new.ani.sidestore.io";
const MAX_SESSION: usize = 65536;
const MAX_PROFILE: usize = 1 << 20;
type Secret = Zeroizing<Vec<u8>>;
type Result<T> = std::result::Result<T, Error>;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[repr(i32)]
enum Error {
    Input = 1,
    Network = 2,
    Auth = 3,
    TwoFactor = 4,
    Target = 5,
    Issuance = 6,
    Cancelled = 7,
    Timeout = 8,
    Internal = 9,
}

impl From<DeveloperFailure> for Error {
    fn from(failure: DeveloperFailure) -> Self {
        match failure {
            DeveloperFailure::Rejected => Error::Auth,
            DeveloperFailure::Network => Error::Network,
            DeveloperFailure::Timeout => Error::Timeout,
            DeveloperFailure::Response => Error::Issuance,
        }
    }
}

trait Callbacks: Send + Sync {
    fn code(&self) -> Option<Secret>;
    fn session(&self, data: &[u8]) -> bool;
    fn profile(&self, data: &[u8]) -> bool;
}

enum Action {
    Login(Secret, Secret),
    Resume(Secret),
}

struct Request {
    team: String,
    bundle: String,
    action: Action,
}

// Version 1 is the original single-target session. Version 2 requires a
// separate interactive login and an explicit team-wide marker on every call.
// Only the exact unprefixed ID ever reaches the developer API.
#[derive(Clone, Copy, Debug, Eq, PartialEq)]
#[repr(u8)]
enum Scope {
    Single = 1,
    Team = 2,
}

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
struct Target<'a> {
    scope: Scope,
    bundle: &'a str,
}

impl<'a> Target<'a> {
    fn parse(team: &str, raw: &'a str) -> Option<Self> {
        if team.len() != 10
            || !team
                .bytes()
                .all(|b| b.is_ascii_uppercase() || b.is_ascii_digit())
        {
            return None;
        }
        if let Some(bundle) = raw.strip_prefix(ALL_PREFIX) {
            if !(3..=255).contains(&bundle.len())
                || !bundle.contains('.')
                || !bundle.split('.').all(|segment| {
                    (1..=63).contains(&segment.len())
                        && segment
                            .bytes()
                            .all(|b| b.is_ascii_alphanumeric() || b == b'-')
                })
            {
                return None;
            }
            let lower = bundle.to_ascii_lowercase();
            if lower == "com.apple" || lower.starts_with("com.apple.") {
                return None;
            }
            Some(Self {
                scope: Scope::Team,
                bundle,
            })
        } else if raw == APP || raw == format!("{APP}.{team}") {
            Some(Self {
                scope: Scope::Single,
                bundle: raw,
            })
        } else {
            None
        }
    }
}

fn required_text(bytes: &[u8], max: usize) -> Result<&str> {
    if bytes.is_empty() || bytes.len() > max || bytes.contains(&0) {
        return Err(Error::Input);
    }
    std::str::from_utf8(bytes).map_err(|_| Error::Input)
}

// A token and its Anisette identity are kept together. The Java endpoint seals
// this short-lived state with its Android Keystore key bound to this pairing.
// Omit email, password, user identity details, SMS and GrandSlam master secrets.
#[derive(Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
struct Session {
    version: u8,
    service: String,
    team: String,
    bundle: String,
    token: String,
    adsid: String,
    duration: u64,
    expiry: u64,
    identity: AnisetteState,
}
impl Drop for Session {
    fn drop(&mut self) {
        self.token.zeroize();
        self.adsid.zeroize();
        self.identity.keychain_identifier.zeroize();
        if let Some(ref mut value) = self.identity.adi_pb {
            value.zeroize();
        }
    }
}

fn check_identity(identity: &AnisetteState) -> Result<()> {
    if !identity
        .adi_pb
        .as_ref()
        .is_some_and(|v| !v.is_empty() && v.len() <= 32768)
    {
        return Err(Error::Auth);
    }
    Ok(())
}

impl Session {
    fn validate(&self, team: &str, bundle: &str) -> Result<()> {
        // Both fields come from the sealed session. A caller-supplied prefix
        // alone can never broaden the original grant or switch teams.
        let granted = Target::parse(&self.team, &self.bundle).ok_or(Error::Auth)?;
        let requested = Target::parse(team, bundle).ok_or(Error::Auth)?;
        if self.version != granted.scope as u8
            || self.service != ANI
            || self.team != team
            || granted.scope != requested.scope
            || (granted.scope == Scope::Single && granted.bundle != requested.bundle)
            || self.token.is_empty()
            || self.token.len() > 16384
            || self.adsid.is_empty()
            || self.adsid.len() > 128
            || !self.token.bytes().all(|b| b.is_ascii_graphic())
            || !self.adsid.bytes().all(|b| b.is_ascii_digit())
        {
            return Err(Error::Auth);
        }
        check_identity(&self.identity)
    }

    fn seal_input(&self) -> Result<Secret> {
        self.validate(&self.team, &self.bundle)?;
        let mut out = Zeroizing::new(Vec::new());
        plist::to_writer_binary(&mut *out, self).map_err(|_| Error::Internal)?;
        if out.len() > MAX_SESSION {
            return Err(Error::Internal);
        }
        Ok(out)
    }

    fn decode(raw: &[u8], team: &str, bundle: &str) -> Result<Self> {
        if raw.len() > MAX_SESSION || !raw.starts_with(b"bplist00") {
            return Err(Error::Auth);
        }
        let out: Self = plist::from_bytes(raw).map_err(|_| Error::Auth)?;
        out.validate(team, bundle)?;
        Ok(out)
    }
}

fn exactly_one<T>(mut items: impl Iterator<Item = T>) -> Result<T> {
    let item = items.next().ok_or(Error::Target)?;
    if items.next().is_some() {
        return Err(Error::Target);
    }
    Ok(item)
}

async fn selected_team(dev: &mut DeveloperSession, team: &str) -> Result<DeveloperTeam> {
    let teams = dev.list_teams().await.map_err(developer_failure)?;
    exactly_one(teams.into_iter().filter(|t| t.team_id == team))
}

async fn lookup(
    dev: &mut DeveloperSession,
    team: &str,
    bundle: &str,
) -> Result<(DeveloperTeam, AppId)> {
    let found = selected_team(dev, team).await?;
    let ids = dev
        .list_app_ids(&found, None)
        .await
        .map_err(developer_failure)?;
    let id = exactly_one(ids.app_ids.into_iter().filter(|a| a.identifier == bundle))?;
    if id.app_id_id.trim().is_empty() {
        return Err(Error::Target);
    }
    Ok((found, id))
}

fn profile(profile: Profile, id: &str, now: SystemTime, scope: Scope) -> Result<Secret> {
    if profile.app_id_id != id
        || profile.is_template_profile
        || (scope == Scope::Single && profile.is_free_provisioning_profile == Some(false))
        || profile.is_team_profile == Some(false)
        || SystemTime::from(profile.date_expire) <= now
    {
        return Err(Error::Issuance);
    }
    let bytes: Secret = Zeroizing::new(profile.encoded_profile.into());
    if bytes.len() > MAX_PROFILE || bytes.first() != Some(&0x30) {
        return Err(Error::Issuance);
    }
    // Java must still check the CMS and its exact entitlements against the
    // authenticated device, and require a strictly newer expiration.
    Ok(bytes)
}

fn two_factor(code: Option<Secret>) -> TwoFactorCallbackResponse {
    if let Some(bytes) = code {
        if bytes.len() == 6 && bytes.iter().all(|b| b.is_ascii_digit()) {
            return TwoFactorCallbackResponse::SubmitCode(
                String::from_utf8_lossy(&bytes).into_owned(),
            );
        }
    }
    TwoFactorCallbackResponse::Abort
}

async fn perform(req: Request, cb: &impl Callbacks) -> Result<()> {
    let target = Target::parse(&req.team, &req.bundle).ok_or(Error::Input)?;
    let (login, state) = match &req.action {
        Action::Login(user, password) => {
            let email = required_text(user, 512)?;
            required_text(password, 1024)?;
            if email.trim() != email || email.chars().any(char::is_control) {
                return Err(Error::Input);
            }
            (email, None)
        }
        Action::Resume(raw) => ("", Some(Session::decode(raw, &req.team, &req.bundle)?)),
    };
    let mut provider = RemoteV3AnisetteProvider::default()
        .map_err(|_| Error::Network)?
        .set_url(ANI);
    if let Some(state) = &state {
        provider.state = Some(state.identity.clone());
    }
    let provider = Arc::new(RwLock::new(provider));
    let generator = AnisetteDataGenerator::new(provider.clone());
    let mut account = AppleAccount::new(login, generator, false, None, None)
        .await
        .map_err(|_| Error::Network)?;
    let (token, adsid) = if let Some(state) = &state {
        (
            AppToken {
                token: state.token.clone(),
                duration: state.duration,
                expiry: state.expiry,
            },
            state.adsid.clone(),
        )
    } else if let Action::Login(_, password) = &req.action {
        let asked = AtomicBool::new(false);
        let ask = |params: TwoFactorCallbackParams| {
            let value = if asked.swap(true, Ordering::SeqCst)
                || params.unknown
                || params.last_error.is_some()
            {
                TwoFactorCallbackResponse::Abort
            } else {
                two_factor(cb.code())
            };
            async move { Ok(value) }
        };
        if account
            .login(required_text(password, 1024)?, ask)
            .await
            .is_err()
        {
            return Err(if asked.load(Ordering::SeqCst) {
                Error::TwoFactor
            } else {
                Error::Auth
            });
        }
        let token = account
            .get_app_token("xcode.auth")
            .await
            .map_err(|_| Error::Auth)?;
        let adsid = account
            .spd
            .as_ref()
            .and_then(|s| s.get("adsid"))
            .and_then(plist::Value::as_string)
            .ok_or(Error::Auth)?
            .to_owned();
        (token, adsid)
    } else {
        return Err(Error::Input);
    };
    drop(req.action);
    let mut dev = DeveloperSession::new(
        token.clone(),
        adsid.clone(),
        account.grandslam_client,
        account.anisette_generator,
    );
    drop(account.spd);
    if let Some(old) = state {
        let (team, id) = lookup(&mut dev, &req.team, target.bundle).await?;
        let response = dev
            .download_team_provisioning_profile(&team, &id, None)
            .await
            .map_err(developer_failure)?;
        let guard = provider.read().await;
        let current = guard.state.as_ref().ok_or(Error::Auth)?;
        if current.keychain_identifier != old.identity.keychain_identifier
            || current.adi_pb != old.identity.adi_pb
        {
            return Err(Error::Auth);
        }
        let bytes = profile(response, &id.app_id_id, SystemTime::now(), target.scope)?;
        if !cb.profile(&bytes) {
            return Err(Error::Cancelled);
        }
    } else {
        // One removed App ID cannot block a team login. Every profile request
        // checks its own exact App ID again, including the first one.
        if target.scope == Scope::Team {
            selected_team(&mut dev, &req.team).await?;
        } else {
            lookup(&mut dev, &req.team, target.bundle).await?;
        }
        let identity = provider.read().await.state.clone().ok_or(Error::Auth)?;
        let state = Session {
            version: target.scope as u8,
            service: ANI.to_string(),
            team: req.team,
            bundle: req.bundle,
            identity,
            token: token.token,
            adsid,
            duration: token.duration,
            expiry: token.expiry,
        };
        let encoded = state.seal_input()?;
        if !cb.session(&encoded) {
            return Err(Error::Cancelled);
        }
    }
    Ok(())
}

fn run(req: Request, cb: &impl Callbacks) -> Result<()> {
    let _ = rustls::crypto::ring::default_provider().install_default();
    let limit = Duration::from_secs(match &req.action {
        Action::Login(..) => 180,
        Action::Resume(..) => 45,
    });
    let runtime = tokio::runtime::Builder::new_current_thread()
        .enable_all()
        .build()
        .map_err(|_| Error::Internal)?;
    let result = runtime.block_on(async {
        tokio::time::timeout(limit, Box::pin(perform(req, cb)))
            .await
            .map_err(|_| Error::Timeout)?
    });
    runtime.shutdown_timeout(Duration::from_millis(200));
    result
}

#[cfg(test)]
mod tests;
