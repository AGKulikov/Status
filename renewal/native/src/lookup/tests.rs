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

#[test]
fn all_requires_nonempty_explicit_user_ids_with_exact_bounds() {
    for id in [
        "",
        "\n",
        "org.a\n",
        "org.a\norg.a",
        "@all",
        "*",
        "org.*",
        "org.a\0",
        ".a",
        "x",
        "co..example",
        "a.b.",
        "a.a_1",
        "a.ф",
        "a.\tb",
        "com.Apple",
        "COM.Apple.settings",
        "org.app\n@all",
    ] {
        assert!(Targets::parse(&format!("@all\n{id}")).is_none(), "{id:?}");
    }
    let longest = [
        "a".repeat(63),
        "B".repeat(63),
        "1".repeat(63),
        "-".repeat(63),
    ]
    .join(".");
    assert_eq!(longest.len(), 255);
    assert!(Targets::parse(&format!("@all\n{longest}\na.b\ncom.applepie.Valid-id")).is_some());
    assert!(Targets::parse(&format!("@all\n{longest}.a")).is_none());
    assert!(Targets::parse(&format!("@all\nz.{}", "a".repeat(64))).is_none());
    let ids = (0..=128)
        .map(|i| format!("org.example.a{i}"))
        .collect::<Vec<_>>();
    let scoped = Targets::parse(&format!("@all\n{}", ids[..128].join("\n"))).unwrap();
    assert!(Targets::parse(&format!("@all\n{}", ids.join("\n"))).is_none());
    let request = scoped.request();
    let options = request.as_dictionary().unwrap()["ClientOptions"]
        .as_dictionary()
        .unwrap();
    assert_eq!(options["BundleIDs"].as_array().unwrap().len(), 128);
    assert!(
        options["ReturnAttributes"]
            .as_array()
            .unwrap()
            .contains(&Value::from("PlugIns"))
    );
}

const MAIN: &str = "org.examples.Third-Party.ABCDE12345";
const CHILD: &str = "org.examples.Third-Party.Widget.ABCDE12345.ABCDE12345";

fn signed(bundle: &str, team: &str) -> Value {
    plist!({"CFBundleIdentifier":bundle,"CFBundleShortVersionString":"1.2","CFBundleVersion":"7","Entitlements":{
        "application-identifier":format!("XYZ9876543.{bundle}"),
        "com.apple.developer.team-identifier":team,
        "private":"not returned"
    }})
}

#[test]
fn all_uses_only_explicit_plugin_relationships_and_exact_original_ids() {
    let requested = Targets::parse(&format!("@all\n{CHILD}\n{MAIN}")).unwrap();
    let parent = signed(MAIN, TEAM);
    let extension = signed(CHILD, TEAM);
    let unlinked = plist!({"Status":"Complete","LookupResult":{MAIN:parent.clone()}});
    let root = format!("ALL\n{MAIN}\tXYZ9876543.{MAIN}\t{TEAM}\t1.2\t7\t");
    assert_eq!(requested.report(&unlinked).unwrap(), root);
    for plugins in [
        plist!({CHILD:extension.clone()}),
        plist!([extension.clone()]),
    ] {
        let mut app = parent.clone();
        app.as_dictionary_mut()
            .unwrap()
            .insert("PlugIns".into(), plugins);
        let response = plist!({"Status":"Complete","LookupResult":{MAIN:app}});
        let report = requested.report(&response).unwrap();
        assert_eq!(
            report,
            format!("{root}\n{CHILD}\tXYZ9876543.{CHILD}\t{TEAM}\t1.2\t7\t{MAIN}")
        );
        assert!(confirmed_app(&report));
        let scoped = Targets::parse(&format!("@all\n{MAIN}")).unwrap();
        let missing = scoped.report(&response).unwrap();
        assert_eq!(missing, format!("{root}!plugins"));
        assert!(!confirmed_app(&missing));
    }
    for plugins in [
        plist!({CHILD:signed(CHILD,"A1B2C3D4E5")}),
        plist!({CHILD:signed("org.different.Child",TEAM)}),
        plist!([extension.clone(), extension.clone()]),
        plist!({CHILD:{"CFBundleIdentifier":CHILD}}),
        plist!({"org.unrelated.App":signed("org.unrelated.App",TEAM)}),
    ] {
        let mut app = parent.clone();
        app.as_dictionary_mut()
            .unwrap()
            .insert("PlugIns".into(), plugins);
        let response = plist!({"Status":"Complete","LookupResult":{MAIN:app}});
        let scoped = Targets::parse(&format!("@all\n{CHILD}\n{MAIN}\norg.unrelated.App")).unwrap();
        let invalid = scoped.report(&response).unwrap();
        assert_eq!(invalid, format!("{root}!plugins"));
        assert!(!confirmed_app(&invalid));
    }
}

#[test]
fn undeclared_or_malformed_extension_only_blocks_its_host() {
    const OTHER: &str = "io.example.Tasks";
    const HIDDEN: &str = "org.examples.Third-Party.Hidden";
    let scope = Targets::parse(&format!("@all\n{MAIN}\n{CHILD}\n{OTHER}")).unwrap();
    let mut incomplete = signed(CHILD, TEAM);
    incomplete
        .as_dictionary_mut()
        .unwrap()
        .remove("CFBundleVersion");
    for plugins in [
        plist!({CHILD:signed(CHILD,TEAM),HIDDEN:signed(HIDDEN,TEAM)}),
        plist!([signed(CHILD, TEAM), signed(HIDDEN, TEAM)]),
        plist!({OTHER:signed(OTHER,TEAM)}),
        plist!([signed(CHILD, TEAM), false]),
        plist!({CHILD:incomplete}),
        plist!([{}]),
        plist!("malformed"),
    ] {
        let mut app = signed(MAIN, TEAM);
        app.as_dictionary_mut()
            .unwrap()
            .insert("PlugIns".into(), plugins);
        let response =
            plist!({"Status":"Complete","LookupResult":{MAIN:app,OTHER:signed(OTHER,TEAM)}});
        let report = scope.report(&response).unwrap();
        assert_eq!(report.lines().count(), 3);
        assert!(report.contains(&format!(
            "\n{MAIN}\tXYZ9876543.{MAIN}\t{TEAM}\t1.2\t7\t!plugins"
        )));
        assert!(report.contains(&format!("\n{OTHER}\tXYZ9876543.{OTHER}\t{TEAM}\t1.2\t7\t")));
        assert!(!report.contains(HIDDEN) && !report.contains(CHILD));
        assert!(confirmed_app(&report));
    }
}

#[test]
fn extension_with_conflicting_top_level_build_never_becomes_a_standalone_app() {
    let scope = Targets::parse(&format!("@all\n{MAIN}\n{CHILD}")).unwrap();
    let mut app = signed(MAIN, TEAM);
    app.as_dictionary_mut()
        .unwrap()
        .insert("PlugIns".into(), plist!([signed(CHILD, TEAM)]));
    for version in ["7", "8"] {
        let mut top = signed(CHILD, TEAM);
        top.as_dictionary_mut()
            .unwrap()
            .insert("CFBundleVersion".into(), Value::from(version));
        let response = plist!({"Status":"Complete","LookupResult":{MAIN:app.clone(), CHILD:top}});
        let report = scope.report(&response).unwrap();
        assert_eq!(report.contains(CHILD), version == "7");
        assert_eq!(report.ends_with("!plugins"), version == "8");
        assert_eq!(confirmed_app(&report), version == "7");
    }
}

#[test]
fn all_handles_partial_metadata_without_approving_incomplete_apps() {
    let requested =
        Targets::parse("@all\norg.example.A\norg.example.B\norg.example.C\norg.example.D").unwrap();
    let mut good = signed("org.example.A", TEAM);
    good.as_dictionary_mut()
        .unwrap()
        .insert("CFBundleVersion".into(), Value::from("h\t\ninjection"));
    let mut wrong = signed("org.example.C", TEAM);
    wrong
        .as_dictionary_mut()
        .unwrap()
        .insert("IsPlaceholder".into(), Value::from(true));
    let response = plist!({"Status":"Complete","LookupResult":{
        "org.example.A":good,
        "org.example.B":{"CFBundleIdentifier":"org.example.B","CFBundleVersion":"987"},
        "org.example.C":wrong,
        "org.example.D":signed("org.otherappid",TEAM)
    }});
    let report = requested.report(&response).unwrap();
    assert_eq!(
        report,
        format!(
            "ALL\norg.example.A\tXYZ9876543.org.example.A\t{TEAM}\t1.2\t\t\norg.example.B\t\t\t\t987\t"
        )
    );
    assert!(confirmed_app(&report));
    assert_eq!(
        requested.report(&plist!({"Status":"Complete","LookupResult":{"other.bundle":false}})),
        Err(BAD)
    );
    assert_eq!(
        requested
            .report(&plist!({"Status":"Complete","LookupResult":{}}))
            .unwrap(),
        "ALL"
    );
}

#[tokio::test]
async fn all_memory_peer_sees_explicit_ids_and_no_unfiltered_request() {
    for binary in [false, true] {
        let (stream, mut phone) = tokio::io::duplex(8192);
        let mut peer = MemoryPeer(Some(stream));
        let mut services = services();
        let scope = Targets::parse("@all\norg.example.App\norg.example.App.Widget").unwrap();
        let server = async move {
            receive(&mut phone).await;
            send(&mut phone, plist!({"Request":"RSDCheckin"}), false).await;
            send(&mut phone, plist!({"Request":"StartService"}), false).await;
            let request = receive(&mut phone).await;
            let fields = request.as_dictionary().unwrap();
            assert_eq!(fields["Command"], Value::from("Lookup"));
            let opts = fields["ClientOptions"].as_dictionary().unwrap();
            assert_eq!(
                opts["BundleIDs"],
                plist!(["org.example.App", "org.example.App.Widget"])
            );
            assert_eq!(opts["ApplicationType"], Value::from("User"));
            assert!(
                opts["ReturnAttributes"]
                    .as_array()
                    .unwrap()
                    .contains(&Value::from("PlugIns"))
            );
            let mut app = signed("org.example.App", TEAM);
            app.as_dictionary_mut().unwrap().insert(
                "PlugIns".into(),
                plist!({
                    "org.example.App.Widget":signed("org.example.App.Widget",TEAM)
                }),
            );
            send(
                &mut phone,
                plist!({"Status":"Complete","LookupResult":{"org.example.App":app}}),
                binary,
            )
            .await;
            assert_eq!(phone.read(&mut [0; 1]).await.unwrap(), 0);
        };
        let (report, ()) = tokio::join!(run(scope, &mut peer, &mut services), server);
        assert_eq!(report.lines().count(), 3);
        assert!(confirmed_app(&report));
        assert!(report.ends_with("\torg.example.App"));
    }
}
