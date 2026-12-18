// In-memory RSD service. There is no Apple account, credential or device in this test.
use super::*;
use idevice::{IdeviceError, ReadWrite, rsd::RsdService as AdvertisedService};
use std::{cell::RefCell, collections::VecDeque, io::Cursor};
use tokio::io::{DuplexStream, duplex};

const PROFILE: &[u8] = &[0x30, 0x03, 0x02, 0x01, 0x00];
const SINGLE: &str = "OK\nru.natro.installtest.ABCDE12345\tXYZ9876543.ru.natro.installtest.ABCDE12345\tABCDE12345\t1.1\t2";

#[test]
fn only_one_identified_test_build_can_request_approval() {
    let mut rsd = services();
    assert_eq!(
        approved(SINGLE, &rsd, |udid| {
            assert_eq!(udid, "");
            Ok(None)
        }),
        Ok(None)
    );
    assert_eq!(
        approved(SINGLE, &rsd, |_| Ok(Some(PROFILE.to_vec()))),
        Ok(Some(PROFILE.to_vec()))
    );
    rsd.properties
        .insert("UDID".into(), Value::from("malformed"));
    assert_eq!(
        approved(SINGLE, &rsd, |_| Ok(Some(PROFILE.to_vec()))),
        Err(50)
    );
    assert!(eligible(SINGLE));
    assert!(eligible(&SINGLE.replace(".ABCDE12345", "")));
    for s in [
        "OK".to_owned(),
        "DENIED".to_owned(),
        format!("{SINGLE}\n{SINGLE}"),
        format!("{SINGLE}\n"),
        format!("{SINGLE}\t"),
        SINGLE.replace("installtest", "kx11ancshelper"),
        SINGLE.replace("installtest", "installtest.extra"),
        SINGLE.replace("1.1", "1.2"),
        SINGLE.replace("\t2", "\t3"),
        SINGLE.replace("XYZ9876543", ""),
        SINGLE.replace("\tABCDE12345\t", "\t\t"),
        SINGLE.replace("\tABCDE12345\t", "\tBCDEF12345\t"),
        SINGLE.replace("XYZ9876543.ru.natro.", "XYZ9876543.ru.other."),
    ] {
        assert_eq!(
            approved(&s, &rsd, |_| panic!(
                "ineligible attempt requested approval"
            )),
            Ok(None)
        );
    }
}

#[test]
fn rsd_id_is_scoped_and_conflicts_cannot_be_treated_as_absent() {
    let mut rsd = services();
    const ID: &str = "11112222-AABBCCDDEEFF1122";
    assert_eq!(device_id(&rsd), "");
    rsd.properties
        .insert("UniqueDeviceID".into(), Value::from(ID));
    assert_eq!(device_id(&rsd), ID);
    rsd.properties
        .insert("UDID".into(), Value::from(ID.to_lowercase()));
    assert!(device_id(&rsd).eq_ignore_ascii_case(ID));
    for bad in [
        Value::from(""),
        Value::from("22221111-AABBCCDDEEFF1122"),
        Value::from(true),
    ] {
        rsd.properties.insert("UDID".into(), bad);
        assert_eq!(device_id(&rsd), INVALID);
    }
    rsd.properties.remove("UniqueDeviceID");
    for bad in [
        "0000-00000000000000000000",
        "11112222-ZZBBCCDDEEFF1122",
        "",
        "1234",
    ] {
        rsd.properties.insert("UDID".into(), Value::from(bad));
        assert_eq!(device_id(&rsd), INVALID);
    }
    let legacy = "abcdef1234".repeat(4);
    rsd.properties
        .insert("UDID".into(), Value::from(legacy.clone()));
    assert_eq!(device_id(&rsd), legacy);
}

#[test]
fn bounded_profile_and_bad_status_never_become_success() {
    assert!(encode(vec![]).is_err());
    assert!(encode(vec![0; 32]).is_err());
    assert!(encode(vec![0x30; MAX_PROFILE + 1]).is_err());
    let dup=b"<plist><dict><key>Status</key><integer>2</integer><key>Status</key><integer>0</integer></dict></plist>";
    assert_eq!(check_status(dup), Err(52));
    for value in [
        plist!({}),
        plist!({"Status":false}),
        plist!({"Status":"0"}),
        plist!({"Status":0,"Error":"Denied"}),
        plist!({"Status":0,"ErrorCode":1}),
        plist!({"Error":"Denied"}),
        plist!([]),
    ] {
        assert_eq!(check_status(&serialize(value, false)), Err(52));
    }
    for value in [
        plist!({"Status":-1}),
        plist!({"Status":1}),
        plist!({"Status":1,"Error":"DeviceLocked"}),
    ] {
        assert_eq!(check_status(&serialize(value, true)), Err(51));
    }
}

#[derive(Debug)]
struct Peer(VecDeque<DuplexStream>);
impl RsdProvider for Peer {
    async fn connect_to_service_port(
        &mut self,
        port: u16,
    ) -> std::result::Result<Box<dyn ReadWrite>, IdeviceError> {
        assert_eq!(port, 42000);
        Ok(Box::new(
            self.0.pop_front().expect("unexpected extra connection"),
        ))
    }
}
fn services() -> RsdHandshake {
    RsdHandshake {
        services: [(
            "com.apple.misagent.shim.remote".into(),
            AdvertisedService {
                entitlement: String::new(),
                port: 42000,
                uses_remote_xpc: false,
                features: None,
                service_version: None,
            },
        )]
        .into(),
        properties: Default::default(),
        protocol_version: 1,
        uuid: String::new(),
    }
}
fn serialize(value: Value, binary: bool) -> Vec<u8> {
    let mut buf = vec![];
    if binary {
        value.to_writer_binary(&mut buf).unwrap();
    } else {
        value.to_writer_xml(&mut buf).unwrap();
    }
    buf
}
async fn send(peer: &mut DuplexStream, value: Value, binary: bool) {
    let buf = serialize(value, binary);
    peer.write_u32(buf.len() as u32).await.unwrap();
    peer.write_all(&buf).await.unwrap();
}
async fn read(peer: &mut DuplexStream) -> Value {
    let len = peer.read_u32().await.unwrap();
    assert!(len < 8192);
    let mut buf = vec![0; len as usize];
    peer.read_exact(&mut buf).await.unwrap();
    Value::from_reader(Cursor::new(buf)).unwrap()
}
async fn handshake(peer: &mut DuplexStream) {
    assert_eq!(
        read(peer).await.as_dictionary().unwrap()["Request"],
        Value::from("RSDCheckin")
    );
    send(peer, plist!({"Request":"RSDCheckin"}), false).await;
    send(peer, plist!({"Request":"StartService"}), false).await;
}
async fn assert_install(peer: &mut DuplexStream) {
    handshake(peer).await;
    assert_eq!(
        read(peer).await,
        plist!({"MessageType":"Install","ProfileType":"Provisioning",
        "Profile":Value::Data(PROFILE.to_vec())})
    );
}

#[tokio::test]
async fn one_data_install_and_one_separate_copy_all_for_xml_and_binary() {
    for binary in [true, false] {
        let (first, mut phone) = duplex(8192);
        let (second, mut readback) = duplex(8192);
        let mut peer = Peer([first, second].into());
        let stage = Cell::new(Stage::Read);
        let notices = RefCell::new(vec![]);
        let mut rsd = services();
        let client = run(
            PROFILE.to_vec(),
            &mut peer,
            &mut rsd,
            &stage,
            || false,
            |kind| {
                notices.borrow_mut().push(kind);
                Ok(())
            },
        );
        let server = async move {
            assert_install(&mut phone).await;
            send(&mut phone, plist!({"Status":0}), binary).await;
            assert_eq!(phone.read(&mut [0; 1]).await.unwrap(), 0);
            handshake(&mut readback).await;
            assert_eq!(
                read(&mut readback).await,
                plist!({"MessageType":"CopyAll","ProfileType":"Provisioning"})
            );
            send(&mut readback,plist!({"Status":0,"Payload":[Value::Data(PROFILE.to_vec()),Value::Data(vec![3,4])]}),binary).await;
        };
        let (answer, ()) = tokio::join!(client, server);
        assert_eq!(answer, Ok(vec![PROFILE.to_vec(), vec![3, 4]]));
        assert_eq!(*notices.borrow(), [11, 12]);
        assert!(peer.0.is_empty());
        assert_eq!(stage.get().interrupted(97), 53);
    }
}

#[tokio::test]
async fn refusal_eof_truncation_and_oversize_never_retry() {
    for (mode, expected) in [(0, 51), (1, 52), (2, 52), (3, 52), (4, 52)] {
        let (link, mut phone) = duplex(8192);
        let mut peer = Peer([link].into());
        let stage = Cell::new(Stage::Read);
        let mut rsd = services();
        let client = run(
            PROFILE.to_vec(),
            &mut peer,
            &mut rsd,
            &stage,
            || false,
            |kind| {
                assert_eq!(kind, 11);
                Ok(())
            },
        );
        let server = async move {
            assert_install(&mut phone).await;
            match mode {
                0 => {
                    send(
                        &mut phone,
                        plist!({"Status":1,"Error":"DeviceLocked"}),
                        true,
                    )
                    .await
                }
                1 => {}
                2 => phone.write_u32(65537).await.unwrap(),
                3 => phone.write_u32(400).await.unwrap(),
                _ => send(&mut phone, plist!({"Payload":[]}), false).await,
            }
            phone.shutdown().await.unwrap();
            assert_eq!(phone.read(&mut [0; 1]).await.unwrap(), 0);
        };
        assert_eq!(tokio::join!(client, server).0, Err(expected));
        assert_eq!(stage.get().interrupted(97), 52);
    }
}

#[tokio::test]
async fn stop_after_checkin_does_not_send_an_install() {
    let (link, mut phone) = duplex(8192);
    let mut peer = Peer([link].into());
    let mut rsd = services();
    let stage = Cell::new(Stage::Read);
    let stopped = Cell::new(false);
    let client = run(
        PROFILE.to_vec(),
        &mut peer,
        &mut rsd,
        &stage,
        || stopped.get(),
        |_| panic!(),
    );
    let server = async {
        handshake(&mut phone).await;
        stopped.set(true);
        assert_eq!(phone.read(&mut [0; 1]).await.unwrap(), 0);
    };
    assert_eq!(tokio::join!(client, server).0, Err(98));
}

#[tokio::test]
async fn service_unavailable_and_failed_readback_are_distinct() {
    let mut peer = Peer([].into());
    let mut rsd = services();
    rsd.services.clear();
    let stage = Cell::new(Stage::Read);
    assert_eq!(
        run(
            PROFILE.to_vec(),
            &mut peer,
            &mut rsd,
            &stage,
            || false,
            |_| panic!()
        )
        .await,
        Err(50)
    );
    assert_eq!(stage.get().interrupted(97), 50);
    let (first, mut phone) = duplex(8192);
    let (second, mut again) = duplex(8192);
    let mut peer = Peer([first, second].into());
    let mut rsd = services();
    let client = run(
        PROFILE.to_vec(),
        &mut peer,
        &mut rsd,
        &stage,
        || false,
        |_| Ok(()),
    );
    let server = async move {
        assert_install(&mut phone).await;
        send(&mut phone, plist!({"Status":0}), false).await;
        handshake(&mut again).await;
        read(&mut again).await;
        send(&mut again, plist!({"Status":-1,"Payload":[]}), false).await;
    };
    assert_eq!(tokio::join!(client, server).0, Err(53));
}

#[test]
fn all_requires_an_identified_main_app_and_separate_java_approval() {
    const VALID: &str = "ALL\norg.test.One\tXYZ9876543.org.test.One\tABCDE12345\t\t\t";
    const CHILD: &str =
        "org.test.One.widget\tXYZ9876543.org.test.One.widget\tABCDE12345\t\t\torg.test.One";
    let rsd = services();
    for report in [
        VALID.to_owned(),
        format!("{VALID}\n{CHILD}"),
        format!("{VALID}\norg.other.Two\t\t\t1.3\t90\t"),
        VALID.replace("\t\t\t", "\t17.6.2\t19343\t"),
    ] {
        assert!(eligible(&report));
        assert_eq!(approved(&report, &rsd, |_| Ok(None)), Ok(None));
        assert_eq!(
            approved(&report, &rsd, |_| Ok(Some(PROFILE.to_vec()))),
            Ok(Some(PROFILE.to_vec()))
        );
    }
    for invalid in [
        "ALL".to_owned(),
        "ALL\n".to_owned(),
        format!("ALL\n{CHILD}"),
        format!("{VALID}\n{CHILD}").replace("widget\tABCDE12345", "widget\tA1B2C3D4E5"),
        format!("{VALID}\n{}", "x".repeat(lookup::MAX_REPORT)),
        VALID.replace("org.test.One", "com.Apple.Trial"),
        VALID.replace("org.test.One", "org.test.*"),
        VALID.replace("XYZ9876543.org.test.One", "XYZ9876543.org.test.Other"),
        VALID.replace("XYZ9876543.org.test.One", ""),
        VALID.replace("ABCDE12345", ""),
        VALID.replace("ALL", "OK"),
        format!("{VALID}\n{}", VALID.strip_prefix("ALL\n").unwrap()),
    ] {
        assert_eq!(
            approved(&invalid, &rsd, |_| panic!("unconfirmed ALL result")),
            Ok(None)
        );
    }
}

#[tokio::test]
async fn reservation_refusal_or_late_cancellation_writes_nothing() {
    for refuse in [true, false] {
        let (link, mut phone) = duplex(8192);
        let mut peer = Peer([link].into());
        let mut rsd = services();
        let stage = Cell::new(Stage::Read);
        let stopped = Cell::new(false);
        let client = run(
            PROFILE.to_vec(),
            &mut peer,
            &mut rsd,
            &stage,
            || stopped.get(),
            |kind| {
                assert_eq!(kind, 11);
                if refuse {
                    return Err(99);
                }
                stopped.set(true);
                Ok(())
            },
        );
        let server = async {
            handshake(&mut phone).await;
            assert_eq!(phone.read(&mut [0; 1]).await.unwrap(), 0);
        };
        assert_eq!(tokio::join!(client, server).0, Err(50));
        assert_eq!(stage.get().interrupted(97), 50);
    }
}
