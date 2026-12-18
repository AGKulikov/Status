// This file is compiled in a disposable pinned upstream tree. No phone module.
#![allow(dead_code)]
mod apple;
mod env;
mod fsperm;
mod i18n;
mod log;
mod terminal;

mod phone {
    // apple.rs uses just this error mapper, no device access.
    pub fn dbg<E: std::fmt::Debug>(_: E) -> String {
        "upstream error".to_owned()
    }
}

use isideload::dev::teams::TeamsApi;
use std::{fs, io::Write, os::unix::fs::MetadataExt, path::Path, process::ExitCode};

const APP: &str = "ru.natro.installtest";
const MAX_PROFILE: usize = 1024 * 1024;

fn valid_target(team: &str, bundle: &str) -> bool {
    team.len() == 10
        && team
            .bytes()
            .all(|b| b.is_ascii_uppercase() || b.is_ascii_digit())
        && (bundle == APP || bundle == format!("{APP}.{team}"))
}

fn exactly_one<T>(mut items: impl Iterator<Item = T>) -> Result<T, ()> {
    let item = items.next().ok_or(())?;
    if items.next().is_none() {
        Ok(item)
    } else {
        Err(())
    }
}

fn ready(dir: &Path, team: &str) -> Result<apple::Account, ()> {
    let account = apple::load_account(dir).map_err(|_| ())?;
    if account.team_id.as_deref() != Some(team) || account.apple_id.trim().is_empty() {
        return Err(());
    }
    // Never silently switch from the operator's previously used Anisette service.
    let selected = apple::anisette_choice(dir).map_err(|_| ())?;
    let previous = fs::read_to_string(dir.join("state/anisette-effective-url")).map_err(|_| ())?;
    if selected.url != previous.trim()
        || !(selected.url.starts_with("https://") || selected.url == apple::LOCAL_ANISETTE_URL)
    {
        return Err(());
    }
    Ok(account)
}

async fn fetch(dir: &Path, team: &str, bundle: &str) -> Result<Vec<u8>, ()> {
    let account = ready(dir, team)?;
    rustls::crypto::ring::default_provider()
        .install_default()
        .map_err(|_| ())?;
    isideload::init().map_err(|_| ())?;
    apple::set_interactive(false);
    let mut session = apple::open_session(dir, &account.apple_id, &account.password)
        .await
        .map_err(|_| ())?;
    drop(account);
    let teams = session.list_teams().await.map_err(|_| ())?;
    let team = exactly_one(teams.into_iter().filter(|t| t.team_id == team))?;
    let ids = apple::app_ids(&mut session, &team).await.map_err(|_| ())?;
    let id = exactly_one(ids.into_iter().filter(|a| a.identifier == bundle))?;
    if id.app_id_id.trim().is_empty() {
        return Err(());
    }
    let profile = apple::download_profile(&mut session, &team, &id)
        .await
        .map_err(|_| ())?;
    if profile.app_id_id != id.app_id_id
        || profile.is_free_provisioning_profile == Some(false)
        || profile.is_team_profile == Some(false)
        || std::time::SystemTime::from(profile.date_expire) <= std::time::SystemTime::now()
    {
        return Err(());
    }
    let bytes: Vec<u8> = profile.encoded_profile.into();
    if bytes.len() > MAX_PROFILE || bytes.first() != Some(&0x30) {
        return Err(());
    }
    // The wrapper checks the precise CMS eContent target, Lab verifies Apple signatures.
    Ok(bytes)
}

async fn run() -> Result<(), ()> {
    let args: Vec<_> = std::env::args().skip(1).collect();
    let [dir, team, bundle, fd] = args.as_slice() else {
        return Err(());
    };
    if !Path::new(dir).is_absolute() || !valid_target(team, bundle) {
        return Err(());
    }
    let fd: u32 = fd.parse().map_err(|_| ())?;
    if fd < 3 {
        return Err(());
    }
    // Only accept an inherited anonymous file. Ordinary output and diagnostics
    // from upstream never share a descriptor with the result.
    let mut sink = fs::OpenOptions::new()
        .write(true)
        .open(format!("/proc/self/fd/{fd}"))
        .map_err(|_| ())?;
    let meta = sink.metadata().map_err(|_| ())?;
    if !meta.is_file() || meta.nlink() != 0 || meta.len() != 0 {
        return Err(());
    }
    let bytes = fetch(Path::new(dir), team, bundle).await?;
    sink.write_all(&bytes).map_err(|_| ())
}

#[tokio::main(flavor = "current_thread")]
async fn main() -> ExitCode {
    if run().await.is_ok() {
        ExitCode::SUCCESS
    } else {
        ExitCode::FAILURE
    }
}

#[cfg(test)]
mod natro_tests {
    use super::*;
    const TEAM: &str = "ABCDE12345";

    #[test]
    fn targets_are_exact() {
        assert!(valid_target(TEAM, APP));
        assert!(valid_target(TEAM, "ru.natro.installtest.ABCDE12345"));
        for bundle in [
            "ru.natro.installtest.XYZAB12345",
            "ru.natro.installtest.extra",
            "ru.natro.installtest.ABCDE12345.liveactivity",
            "ru.natro.kx11ancshelper",
            "*",
        ] {
            assert!(!valid_target(TEAM, bundle));
        }
        assert!(!valid_target("abcde12345", APP));
        assert!(!valid_target("ABCDE1234", APP));
    }

    #[test]
    fn unique_team_or_app_only() {
        assert_eq!(
            exactly_one([1, 2, 3].into_iter().filter(|i| *i == 2)),
            Ok(2)
        );
        assert!(exactly_one([2, 2].into_iter()).is_err());
        assert!(exactly_one(std::iter::empty::<u8>()).is_err());
    }

    #[test]
    fn no_default_team_or_anisette_fallback() {
        let tmp = tempfile::tempdir().unwrap();
        let dir = tmp.path();
        assert!(ready(dir, TEAM).is_err());
        let dummy = serde_json::json!({"apple_id":"nobody@example.invalid",
            "team_id": TEAM, "password": "fixture-only"});
        fs::write(dir.join("account.json"), dummy.to_string()).unwrap();
        fs::create_dir(dir.join("state")).unwrap();
        assert!(ready(dir, TEAM).is_err());
        let selected = dir.join("state/anisette-url");
        let previous = dir.join("state/anisette-effective-url");
        fs::write(&selected, "https://example.invalid").unwrap();
        fs::write(&previous, "https://other.invalid").unwrap();
        assert!(ready(dir, TEAM).is_err());
        fs::write(&previous, "https://example.invalid").unwrap();
        assert!(ready(dir, TEAM).is_ok());
        assert!(ready(dir, "ZZZZZ99999").is_err());
        fs::write(&selected, "http://example.invalid").unwrap();
        fs::write(&previous, "http://example.invalid").unwrap();
        assert!(ready(dir, TEAM).is_err());
    }
}
