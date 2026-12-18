// The client mimics a phone in memory. Never put its model change in the APK.
use idevice::remote_pairing::{
    PairableHost, PairableHostInfo, RemotePairingClient, RpPairingFile, RpPairingSocket,
    RpPairingSocketProvider,
};
use std::{cell::RefCell, time::Duration};
use tokio::io::AsyncWriteExt;

async fn exchange(wrong: bool) {
    let (mut controller, endpoint) = tokio::io::duplex(65536);
    let pin = RefCell::new(String::new());
    let info = PairableHostInfo::generate("Natro Auto", "Mac17,7");
    let expected_irk = info.alt_irk;
    let host = async {
        let mut pair = RpPairingFile::generate("synthetic-host");
        let mut server = PairableHost::new(RpPairingSocket::new_device(endpoint), info);
        let result = server
            .accept(&mut pair, |number| {
                pin.replace(number);
                std::future::ready(())
            })
            .await;
        if wrong {
            assert!(result.is_err());
            assert!(pair.alt_irk().is_none());
        } else {
            let peer = result.unwrap();
            assert!(peer.model.starts_with("iPhone"));
            let saved = RpPairingFile::from_bytes(&pair.to_bytes()).unwrap();
            assert!(saved.alt_irk() == Some(&peer.alt_irk[..]));
            assert!(saved.e_private_key.verifying_key() == saved.e_public_key);
        }
    };
    let phone = async {
        let hello=br#"{"message":{"plain":{"_0":{"request":{"_0":{"handshake":{"_0":{"hostOptions":{"attemptPairVerify":false},"wireProtocolVersion":26}}}}}}},"originatedBy":"host","sequenceNumber":0}"#;
        controller.write_all(b"RPPairing").await.unwrap();
        controller.write_u16(hello.len() as u16).await.unwrap();
        controller.write_all(hello).await.unwrap();
        let mut socket = RpPairingSocket::new(controller);
        socket.recv_plain().await.unwrap();
        let mut client = RemotePairingClient::new(socket, "fixture");
        let mut peer = RpPairingFile::generate("synthetic-phone");
        let result = client
            .pair(&mut peer, || {
                let mut shown = pin.borrow().to_string();
                assert!(shown.len() == 6 && shown.bytes().all(|x| x.is_ascii_digit()));
                if wrong {
                    let x = shown.pop().unwrap();
                    shown.push(if x == '0' { '1' } else { '0' });
                }
                std::future::ready(shown)
            })
            .await;
        if wrong {
            assert!(result.is_err());
        } else {
            result.unwrap();
            assert!(peer.alt_irk() == Some(&expected_irk[..]));
        }
    };
    tokio::time::timeout(Duration::from_secs(10), async { tokio::join!(host, phone) })
        .await
        .unwrap();
}

#[tokio::test]
async fn simulated_phone_correct_code() {
    exchange(false).await;
}

#[tokio::test]
async fn simulated_phone_wrong_code() {
    exchange(true).await;
}
