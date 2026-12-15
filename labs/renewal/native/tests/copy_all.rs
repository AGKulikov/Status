// Synthetic plist frames over a memory pipe. No phone, network or real profile bytes.
use idevice::{IdeviceError, RsdService, misagent::MisagentClient};
use tokio::io::{AsyncReadExt, AsyncWriteExt, DuplexStream};

const OK: &str = "<key>Status</key><integer>0</integer>";
const EMPTY: &str = "<array/>";
const ONE: &str = "<array><data>YQ==</data></array>";

async fn send(peer: &mut DuplexStream, dict: &str) {
    let xml = format!(
        r#"<?xml version="1.0" encoding="UTF-8"?><plist version="1.0"><dict>{dict}</dict></plist>"#
    );
    peer.write_u32(xml.len() as u32).await.unwrap();
    peer.write_all(xml.as_bytes()).await.unwrap();
}

async fn receive(peer: &mut DuplexStream, needle: &str) {
    let len = peer.read_u32().await.unwrap();
    assert!(len < 8192);
    let mut buf = vec![0u8; len as usize];
    peer.read_exact(&mut buf).await.unwrap();
    assert!(String::from_utf8_lossy(&buf).contains(needle));
}

async fn checkin(peer: &mut DuplexStream) {
    receive(peer, "RSDCheckin").await;
    send(peer, "<key>Request</key><string>RSDCheckin</string>").await;
    send(peer, "<key>Request</key><string>StartService</string>").await;
    receive(peer, "CopyAll").await;
}

async fn query(link: DuplexStream) -> Result<Vec<Vec<u8>>, IdeviceError> {
    let mut service = <MisagentClient as RsdService>::from_stream(Box::new(link)).await?;
    service.copy_all().await
}

async fn answer(status: &str, payload: &str) -> Result<Vec<Vec<u8>>, IdeviceError> {
    let (link, mut peer) = tokio::io::duplex(8192);
    let server = async move {
        checkin(&mut peer).await;
        send(&mut peer, &format!("{status}<key>Payload</key>{payload}")).await;
    };
    tokio::join!(query(link), server).0
}

#[tokio::test]
async fn empty_or_nonempty_success() {
    assert!(answer(OK, EMPTY).await.unwrap().is_empty());
    assert_eq!(answer(OK, ONE).await.unwrap(), vec![vec![b'a']]);
}

#[tokio::test]
async fn payload_cannot_mask_bad_status() {
    for status in [
        "<key>Status</key><integer>1</integer>",
        "<key>Status</key><integer>-1</integer>",
        "",
        "<key>Status</key><string>0</string>",
        "<key>Status</key><false/>",
    ] {
        for payload in [EMPTY, ONE] {
            assert!(matches!(
                answer(status, payload).await,
                Err(IdeviceError::MisagentFailure)
            ));
        }
    }
}

#[tokio::test]
async fn error_and_malformed_payload_are_not_success() {
    assert!(
        answer("<key>Error</key><string>failure</string>", EMPTY)
            .await
            .is_err()
    );
    assert!(answer(OK, "<string>bad</string>").await.is_err());
    assert!(
        answer(OK, "<array><string>bad</string></array>")
            .await
            .is_err()
    );
}

#[tokio::test]
async fn large_plist_rejected_from_length_header_only() {
    for during_checkin in [false, true] {
        let (link, mut peer) = tokio::io::duplex(8192);
        let server = async move {
            if during_checkin {
                receive(&mut peer, "RSDCheckin").await;
            } else {
                checkin(&mut peer).await;
            }
            peer.write_u32(12 * 1024 * 1024 + 1).await.unwrap();
            // No body. An unchecked read would produce EOF instead of the expected error.
        };
        let (result, _) = tokio::join!(query(link), server);
        assert!(
            matches!(result, Err(IdeviceError::UnexpectedResponse(msg)) if msg == "Lab plist frame too large")
        );
    }
}
