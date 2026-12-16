// Synthetic paired-service conversation. No phone, device credentials or app data.
use super::*;
use idevice::rsd::RsdService as AdvertisedService;
use tokio::io::DuplexStream;

const SUFFIXED: &str = "ru.natro.installtest.ABCDE12345";
const TEAM: &str = "ABCDE12345";
const APP_ID: &str = "XYZ9876543.ru.natro.installtest.ABCDE12345";

fn targets() -> Targets {
    Targets::parse(&format!("{APP}\n{SUFFIXED}")).unwrap()
}

#[test]
fn filter_is_required_exact_and_bounded() {
    for id in [
        "",
        "\n",
        " ",
        "*",
        "ru.natro.installtest.",
        "ru.natro.installtest.*",
        "ru.natro.installtest.abcde12345",
        "ru.natro.installtest.ABCDE1234",
        "ru.natro.installtest.ABCDE123456",
        "ru.natro.installtest.ABCDE12345.fake",
        "ru.natro.kx11ancshelper",
        "ru.natro.installtest.AБCDE12345",
        "ru.natro.installtest\n",
        "ru.natro.installtest\r\nru.natro.installtest.ABCDE12345",
        "ru.natro.installtest\0",
        "ru.natro.installtest\nru.natro.installtest",
        "ru.natro.installtest\n\nru.natro.installtest.ABCDE12345",
    ] {
        assert!(Targets::parse(id).is_none(), "{id:?}");
    }
    let names = (0..17)
        .map(|n| format!("{APP}.{n:010}"))
        .collect::<Vec<_>>();
    assert!(Targets::parse(&names[..16].join("\n")).is_some());
    assert!(Targets::parse(&names.join("\n")).is_none());
    assert!(Targets::parse(APP).is_some());
}

fn successful(app: Value) -> Value {
    plist!({"Status":"Complete","LookupResult":{SUFFIXED:app}})
}

#[test]
fn only_validated_fields_reach_java() {
    let empty = plist!({"Status":"Complete","LookupResult":{}});
    assert_eq!(targets().report(&empty).unwrap(), "OK");
    let both = plist!({"Status":"Complete","LookupResult":{
        SUFFIXED:{"CFBundleIdentifier":SUFFIXED,"Entitlements":{"application-identifier":APP_ID}},
        APP:{"CFBundleIdentifier":APP,"Entitlements":{"com.apple.developer.team-identifier":TEAM}}
    }});
    assert_eq!(
        targets().report(&both).unwrap(),
        format!("OK\n{APP}\t\t{TEAM}\t\t\n{SUFFIXED}\t{APP_ID}\t\t\t")
    );
    let bare = successful(plist!({"CFBundleIdentifier":SUFFIXED}));
    assert_eq!(
        targets().report(&bare).unwrap(),
        format!("OK\n{SUFFIXED}\t\t\t\t")
    );
    assert_eq!(Targets::parse(APP).unwrap().report(&bare), Err(BAD));
}

#[test]
fn malformed_or_partial_reply_never_becomes_an_empty_or_partial_success() {
    for invalid in [
        plist!({"LookupResult":{}}),
        plist!({"Status":0,"LookupResult":{}}),
        plist!({"Status":"BrowsingApplications","LookupResult":{}}),
        plist!({"Status":"Complete"}),
        plist!({"Status":"Complete","LookupResult":[]}),
        plist!({"Status":"Complete","LookupResult":{},"ErrorDescription":"secret"}),
        plist!({"Status":"Complete","LookupResult":{},"Error":"LookupFailed"}),
        plist!({"Status":"Complete","LookupResult":{"unrequested":{"CFBundleIdentifier":"unrequested"}}}),
        plist!({"Status":"Complete","LookupResult":{APP:{"CFBundleIdentifier":APP},SUFFIXED:false}}),
    ] {
        assert_eq!(targets().report(&invalid), Err(BAD));
    }
    let denied = plist!({"Status":"Complete","LookupResult":{},"Error":"DeviceLocked","ErrorDescription":"secret"});
    assert_eq!(targets().report(&denied), Err(DENIED));
}

#[test]
fn conflicting_identifiers_and_unsafe_versions_are_rejected() {
    for invalid in [
        plist!({}),
        plist!({"CFBundleIdentifier":APP}),
        plist!({"CFBundleIdentifier":SUFFIXED,"Error":"bad"}),
        plist!({"CFBundleIdentifier":SUFFIXED,"ApplicationType":"System"}),
        plist!({"CFBundleIdentifier":SUFFIXED,"IsInstalled":false}),
        plist!({"CFBundleIdentifier":SUFFIXED,"IsPlaceholder":true}),
        plist!({"CFBundleIdentifier":SUFFIXED,"CFBundleVersion":3}),
        plist!({"CFBundleIdentifier":SUFFIXED,"CFBundleShortVersionString":"2\nOK"}),
        plist!({"CFBundleIdentifier":SUFFIXED,"CFBundleVersion":"2\t1"}),
        plist!({"CFBundleIdentifier":SUFFIXED,"CFBundleVersion":"α"}),
        plist!({"CFBundleIdentifier":SUFFIXED,"CFBundleVersion":"1".repeat(33)}),
    ] {
        assert_eq!(targets().report(&successful(invalid)), Err(BAD));
    }
    for ent in [
        plist!([]),
        plist!({"application-identifier":false}),
        plist!({"application-identifier":""}),
        plist!({"application-identifier":"ABCDE12345.ru.natro.installtest"}),
        plist!({"application-identifier":"ABCDE12345.*"}),
        plist!({"application-identifier":format!("123.{SUFFIXED}")}),
        plist!({"com.apple.developer.team-identifier":"ABCDE12346"}),
        plist!({"com.apple.developer.team-identifier":"BAD"}),
    ] {
        let reply = successful(plist!({"CFBundleIdentifier":SUFFIXED, "Entitlements":ent}));
        assert_eq!(targets().report(&reply), Err(BAD));
    }
}

#[test]
fn bounded_plist_rejects_duplicates_truncation_and_excessive_depth() {
    let xml=b"<plist version=\"1.0\"><dict><key>Status</key><string>Bad</string><key>Status</key><string>Complete</string><key>LookupResult</key><dict/></dict></plist>";
    assert_eq!(decode(xml), Err(BAD));
    assert_eq!(decode(&xml[..79]), Err(BAD));
    let deep = format!(
        "<plist>{}<false/>{}</plist>",
        "<array>".repeat(20),
        "</array>".repeat(20)
    );
    assert_eq!(decode(deep.as_bytes()), Err(BAD));
}

#[derive(Debug)]
struct MemoryPeer(Option<DuplexStream>);

impl RsdProvider for MemoryPeer {
    async fn connect_to_service_port(
        &mut self,
        port: u16,
    ) -> Result<Box<dyn ReadWrite>, IdeviceError> {
        assert_eq!(port, 43210);
        Ok(Box::new(
            self.0.take().expect("unexpected second connection"),
        ))
    }
}

fn services() -> RsdHandshake {
    RsdHandshake {
        services: [(
            "com.apple.mobile.installation_proxy.shim.remote".to_owned(),
            AdvertisedService {
                entitlement: String::new(),
                port: 43210,
                uses_remote_xpc: false,
                features: None,
                service_version: None,
            },
        )]
        .into(),
        protocol_version: 1,
        properties: Default::default(),
        uuid: String::new(),
    }
}

async fn receive(stream: &mut DuplexStream) -> Value {
    let len = stream.read_u32().await.unwrap();
    assert!(len < 8192);
    let mut buf = vec![0; len as usize];
    stream.read_exact(&mut buf).await.unwrap();
    Value::from_reader(Cursor::new(buf)).unwrap()
}

async fn send(stream: &mut DuplexStream, value: Value, binary: bool) {
    let mut buf = Vec::new();
    if binary {
        value.to_writer_binary(&mut buf).unwrap();
    } else {
        value.to_writer_xml(&mut buf).unwrap();
    }
    stream.write_u32(buf.len() as u32).await.unwrap();
    stream.write_all(&buf).await.unwrap();
}

async fn handshake(stream: &mut DuplexStream) {
    let request = receive(stream).await;
    assert_eq!(
        request.as_dictionary().unwrap()["Request"],
        Value::from("RSDCheckin")
    );
    send(stream, plist!({"Request":"RSDCheckin"}), false).await;
    send(stream, plist!({"Request":"StartService"}), false).await;
    let lookup = receive(stream).await;
    assert_eq!(
        lookup,
        plist!({
            "Command":"Lookup",
            "ClientOptions":{
                "ApplicationType":"User","BundleIDs":[APP,SUFFIXED],
                "ReturnAttributes":["CFBundleIdentifier","CFBundleShortVersionString","CFBundleVersion",
                  "Entitlements","ApplicationType","IsPlaceholder","IsInstalled"]
            }
        })
    );
}

#[tokio::test]
async fn paired_memory_service_receives_only_targeted_lookup_xml_and_binary() {
    for binary in [false, true] {
        let (stream, mut phone) = tokio::io::duplex(8192);
        let mut peer = MemoryPeer(Some(stream));
        let mut services = services();
        let server = async move {
            handshake(&mut phone).await;
            send(
                &mut phone,
                successful(plist!({
                    "CFBundleIdentifier": SUFFIXED,
                    "CFBundleShortVersionString": "0.2.0",
                    "CFBundleVersion":"2",
                    "ApplicationType":"User","IsInstalled":true,"IsPlaceholder":false,
                    "Entitlements":{"application-identifier":APP_ID,
                          "com.apple.developer.team-identifier":TEAM,"other":"secret"},
                    "Path":"private path","SignerIdentity":"private identity"
                })),
                binary,
            )
            .await;
            assert_eq!(phone.read(&mut [0; 1]).await.unwrap(), 0);
        };
        let (report, ()) = tokio::join!(run(targets(), &mut peer, &mut services), server);
        assert_eq!(
            report,
            format!("OK\n{SUFFIXED}\t{APP_ID}\t{TEAM}\t0.2.0\t2")
        );
    }
}

#[tokio::test]
async fn no_service_or_locked_peer_does_not_claim_absence() {
    let mut missing = services();
    missing.services.clear();
    assert_eq!(
        run(targets(), &mut MemoryPeer(None), &mut missing).await,
        UNAVAILABLE
    );
    let (stream, mut phone) = tokio::io::duplex(8192);
    let mut peer = MemoryPeer(Some(stream));
    let mut services = services();
    let server = async move {
        receive(&mut phone).await;
        send(&mut phone, plist!({"Error":"DeviceLocked"}), false).await;
    };
    assert_eq!(
        tokio::join!(run(targets(), &mut peer, &mut services), server).0,
        DENIED
    );
}

#[tokio::test]
async fn frame_size_and_truncation_are_checked() {
    for len in [0, 9, MAX_FRAME + 1] {
        let (stream, mut phone) = tokio::io::duplex(8192);
        let mut peer = MemoryPeer(Some(stream));
        let mut services = services();
        let server = async move {
            handshake(&mut phone).await;
            phone.write_u32(len as u32).await.unwrap();
            if len == 9 {
                phone.write_all(b"<").await.unwrap();
            }
            phone.shutdown().await.unwrap();
        };
        assert_eq!(
            tokio::join!(run(targets(), &mut peer, &mut services), server).0,
            BAD
        );
    }
}

#[tokio::test]
async fn stalled_checkin_returns_only_timeout() {
    let (stream, _silent_phone) = tokio::io::duplex(8192);
    let mut peer = MemoryPeer(Some(stream));
    // The real budget includes check-in. A deadlock must also fail this test.
    let result = timeout(
        Duration::from_secs(10),
        run(targets(), &mut peer, &mut services()),
    )
    .await;
    assert_eq!(result.unwrap(), TIMEOUT);
}
