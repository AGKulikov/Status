#!/usr/bin/env python3
"""Prepare the read-only portal subset from a verified, immutable MIT archive."""
from hashlib import sha256
from pathlib import Path
from urllib.request import urlopen
import argparse
import io
import shutil
import tarfile
import tempfile

HERE = Path(__file__).resolve().parent
REV = "81af08874588323580d9ecb85b5c5c11e635c0cc"
URL = f"https://codeload.github.com/AvianJay/idroidloader/tar.gz/{REV}"
DIGEST = "0bcf6d14b9585df3b99c1ebd5b24e11defcd28b01506ec2499bd489b8969c2f3"
DEST = HERE / "build" / "upstream"


def between(s, a, b):
    return s[:s.index(a)] + s[s.index(b, s.index(a)):]


def edit(path, transforms):
    text = path.read_text(encoding="utf8")
    for old, new in transforms:
        if text.count(old) != 1:
            raise ValueError(f"Unexpected source at {path}")
        text = text.replace(old, new)
    path.write_text(text, encoding="utf8")


def prepare(raw, root):
    if sha256(raw).hexdigest() != DIGEST:
        raise ValueError("iDroidLoader checksum mismatch")
    src = root / "src"
    with tarfile.open(fileobj=io.BytesIO(raw), mode="r:gz") as archive:
        for part in (
            "LICENSE", "PATCHES.md", "src/lib.rs", "src/assets/apple_root.cer",
            "src/anisette/mod.rs", "src/anisette/remote_v3/mod.rs",
            "src/anisette/remote_v3/state.rs", "src/anisette/remote_v3/websocket.rs",
            "src/auth/mod.rs", "src/auth/apple_account.rs", "src/auth/builder.rs",
            "src/auth/grandslam.rs", "src/auth/middleware.rs", "src/dev/teams.rs",
            "src/dev/device_type.rs", "src/dev/developer_session.rs", "src/dev/app_ids.rs",
            "src/util/plist.rs", "src/util/callbacks.rs", "src/util/storage.rs",
        ):
            name = f"idroidloader-{REV}/src-tauri/vendor/isideload/{part}"
            member = archive.getmember(name)
            if not member.isfile():
                raise ValueError(name)
            dest = root / part
            dest.parent.mkdir(exist_ok=True, parents=True)
            dest.write_bytes(archive.extractfile(member).read())
    shutil.copyfile(HERE / "subset.toml", root / "Cargo.toml")
    shutil.copyfile(HERE / "transport.rs", src / "transport.rs")
    # Exclude IPA signing, certificates, apps/groups management, phone drivers,
    # logging hooks, keyring and persistent storage.
    lib = src / "lib.rs"
    s = lib.read_text()
    errors = s[s.index("#[derive(Debug, thiserror::Error)]"):s.index('    #[error("Invalid bundle')]
    lib.write_text("pub mod transport;\npub mod anisette;\npub mod auth;\npub mod dev;\npub mod util;\n" + errors + "}\n")
    (src / "dev/mod.rs").write_text(
        "pub mod developer_session; pub mod teams; pub mod app_ids; pub mod device_type;\n")
    (src / "util/mod.rs").write_text("pub mod callbacks; pub mod storage; pub mod plist;\n")
    cb = src / "util/callbacks.rs"
    s = between(cb.read_text(), "    dev::certificates", "};\nuse rootcause")
    cb.write_text(s[s.index("use crate"):s.index("pub trait MaxCertsCallback")])
    ids = src / "dev/app_ids.rs"
    s = between(ids.read_text(), "    async fn add_app_id(", "    async fn list_app_ids(")
    s = between(s, "    async fn update_app_id(", "    async fn download_team_provisioning_profile(")
    s = between(s, "    async fn add_increased_memory_limit(", "impl AppIdsApi for DeveloperSession")
    ids.write_text(s[:s.index("impl AppId {")].replace("impl AppIdsApi for", "}\nimpl AppIdsApi for")
                   .replace("        normalize_app_names,\n", "").replace("use reqwest::header::HeaderValue;", "")
                   .replace("PlistDataExtract, ", ""))
    session = src / "dev/developer_session.rs"
    s = session.read_text()
    for module in ("app_groups", "devices", "certificates"):
        s = s.replace(f"pub use super::{module}::*;", "")
    # Missing or nonzero developer response codes must not be masked by a payload.
    session.write_text(between(s, "        // All this error handling", "        Ok((dict, server_error))"))
    edit(session, [("        let text = self\n            .client", "        let reply = self\n            .client"),
                   ('            .await?\n            .error_for_status()\n            .context("Developer request failed")?\n            .text()',
                    '            .await?;\n        crate::transport::check_developer_status(reply.status().as_u16())?;\n'
                    '        let text = reply.text()'),
                   ("        Ok((dict, server_error))",
                    '        if dict.get("resultCode").and_then(|v| v.as_signed_integer()) != Some(0) {\n'
                    '            bail!("Developer request rejected");\n'
                    '        }\n        Ok((dict, None))'), ("use tracing::{error, warn};", "")])
    gs = src / "auth/grandslam.rs"
    s = between(gs.read_text(), "        let builder = ClientBuilder::new();",
                "            .http1_title_case_headers()")
    gs.write_text(between(s, "        let builder = if let Some(proxy_url)", "        Ok(builder.build())"))
    edit(gs, [
        ("use crate::sideload::cert_identity::APPLE_ROOT;",
         'const APPLE_ROOT: &[u8] = include_bytes!("../assets/apple_root.cer");'),
        ("            .http1_title_case_headers()", "        let client = crate::transport::tls(Some(cert))?\n            .http1_title_case_headers()"),
        ("            .danger_accept_invalid_certs(debug)\n            .connection_verbose(debug)", ""),
        ("        Ok(url)", "        crate::transport::check_apple(&url)?;\n        Ok(url)"),
        ("    ClientBuilder,\n", ""),
        ("    /// - `debug`: DANGER, If true, accept invalid certificates and enable verbose connection logging", "    /// The Android adapter enforces TLS and disables debug mode unconditionally."),
        ('#[cfg(not(feature = "wasm"))] debug: bool,', '#[cfg(not(feature = "wasm"))] _debug: bool,'),
        ("use super::middleware::WasmProxyMiddleware;", ""),
        ("        Ok(builder.build())",
         '        if proxy_url.is_some() { bail!("No proxy allowed"); }\n        Ok(builder.build())'),
    ])
    v3 = src / "anisette/remote_v3/mod.rs"
    s = between(v3.read_text(), "        let builder = ClientBuilder::new();",
                "        let client = builder.build()?;")
    s = between(s, "        if let Some(websocket_proxy) = websocket_proxy", "    pub fn default()")
    v3.write_text(s.replace("mod state;", "pub mod state;").replace("    ClientBuilder,\n", "").replace(
        "let client = builder.build()?;",
        'if websocket_proxy.is_some() { bail!("No proxy allowed"); }\n'
        '        let client = crate::transport::tls(None)?.build()?;\n'
        '        Ok(MwClientBuilder::new(client).build())\n    }\n'))
    # Fail closed if a cached identity is rejected. Only a fresh interactive
    # sign-in starts provisioning. Eliminate the generic provider's alternate URL.
    edit(v3, [
        ('"https://ani.iloader.app"', '"https://new.ani.sidestore.io"'),
        ('            warn!("Resetting anisette state");\n            self.state = Some(AnisetteState::new());',
         '            bail!("Anisette identity no longer valid");'),
        ('\n            .replace("http://", "ws://");', ';'),
    ])
    edit(src / "anisette/remote_v3/state.rs", [
        ("Ok(s.try_into().unwrap())",
         's.try_into().map_err(|_| serde::de::Error::custom("Invalid device identity"))')
    ])
    ws = src / "anisette/remote_v3/websocket.rs"
    ws.write_text(between(ws.read_text(), "        let target_url = if proxy_url.is_some()", '        #[cfg(not(feature = "wasm"))]'))
    edit(ws, [
        ("        {\n            use tokio::time::{Duration, timeout};",
         '        {\n            use tokio::time::{Duration, timeout};\n'
         '            if proxy_url.is_some() || url != "wss://new.ani.sidestore.io/v3/provisioning_session" {\n'
         '                bail!("Unexpected Anisette endpoint");\n            }\n'
         '            let target_url = url.to_string();'),
        ("tokio_tungstenite::connect_async(&target_url)",
         "tokio_tungstenite::connect_async_with_config(&target_url, Some(tokio_tungstenite::tungstenite::protocol::WebSocketConfig::default().max_message_size(Some(256 * 1024)).max_frame_size(Some(256 * 1024))), false)")
    ])
    for path in [gs, v3, session, src / "auth/apple_account.rs"]:
        s = path.read_text().replace(".text()", ".bounded_text()").replace(".json::<", ".bounded_json::<")
        path.write_text("use crate::transport::Bounded;\n" + s)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--archive", type=Path)
    args = parser.parse_args()
    DEST.parent.mkdir(parents=True, exist_ok=True)
    archive = args.archive or DEST.parent / f"idroidloader-{REV}.tar.gz"
    if args.archive or archive.exists():
        raw = archive.read_bytes()
    else:
        with urlopen(URL, timeout=60) as response:
            raw = response.read(4 * 1024 * 1024)
    with tempfile.TemporaryDirectory(dir=DEST.parent) as temp:
        stage = Path(temp) / "upstream"
        prepare(raw, stage)
        if not archive.exists():
            archive.write_bytes(raw)
        if DEST.exists():
            shutil.rmtree(DEST)
        stage.rename(DEST)


if __name__ == "__main__":
    main()
