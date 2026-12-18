use super::*;
use std::time::UNIX_EPOCH;

const TEAM: &str = "ABCDE12345";
const WITH_TEAM: &str = "ru.natro.installtest.ABCDE12345";

fn session() -> Session {
    Session {
        version: 1,
        service: ANI.to_owned(),
        team: TEAM.to_owned(),
        bundle: WITH_TEAM.to_owned(),
        token: "test-opaque".to_owned(),
        adsid: "12345678".to_owned(),
        duration: 60,
        expiry: 1000,
        identity: AnisetteState {
            keychain_identifier: [1; 16],
            adi_pb: Some(vec![8, 7, 6]),
        },
    }
}

#[test]
fn only_authenticated_developer_401_invalidates_a_remote_session() {
    use isideload::transport::check_developer_status;
    for status in [200, 201, 204, 299] {
        assert!(check_developer_status(status).is_ok());
    }
    for status in [100, 301, 400, 401, 403, 408, 429, 500, 503] {
        let failure = developer_failure(check_developer_status(status).unwrap_err());
        let expected = if status == 401 {
            Error::Auth
        } else {
            Error::Issuance
        };
        assert_eq!(Error::from(failure), expected, "HTTP {status}");
    }
    // An untrusted dynamic URL can contain a literal "401". Its error is
    // unrelated to the authenticated request, regardless of the text.
    let other = isideload::transport::check_apple("https://401.invalid/401").unwrap_err();
    assert_eq!(Error::from(developer_failure(other)), Error::Issuance);
}

#[test]
fn transient_failures_are_not_reported_as_bad_credentials_or_missing_app_ids() {
    assert_eq!(Error::from(DeveloperFailure::Network), Error::Network);
    assert_eq!(Error::from(DeveloperFailure::Timeout), Error::Timeout);
    assert_eq!(Error::from(DeveloperFailure::Response), Error::Issuance);
}

#[test]
fn exact_target_only() {
    assert_eq!(Target::parse(TEAM, WITH_TEAM).unwrap().scope, Scope::Single);
    assert_eq!(Target::parse(TEAM, APP).unwrap().scope, Scope::Single);
    for team in ["", "abcde12345", "ABCDE1234", "12345678901", "АBCDE1234"] {
        assert!(Target::parse(team, APP).is_none());
        assert!(Target::parse(team, "@all/org.example").is_none());
    }
    for bundle in [
        "",
        "ru.natro.kx11ancshelper",
        "ru.natro.installtest.OTHER12345",
        "ru.natro.installtest.ABCDE12345.liveactivity",
        "ru.natro.installtest.",
        "ru.natro.installtest*",
        "ru.natro.installtest\0",
    ] {
        assert!(Target::parse(TEAM, bundle).is_none());
    }
}

#[test]
fn batch_ids_are_exact_and_lose_only_the_local_marker() {
    let max = vec!["Z".repeat(63); 4].join(".");
    for id in [
        "a.b",
        "com.applepie.Sample",
        "org.My-App.Entry1",
        "ru.natro.Helper.LiveActivity",
        &max,
    ] {
        let raw = format!("@all/{id}");
        assert_eq!(
            Target::parse(TEAM, &raw),
            Some(Target {
                scope: Scope::Team,
                bundle: id
            })
        );
    }
    for invalid in [
        "",
        "a",
        "ab",
        "onesegment",
        ".org.example",
        "org..example",
        "org.example.",
        "org.ex_amplE",
        "net.*",
        "com.apple",
        "COM.ApPlE.foo",
        "com.apple.foo.bar",
        "com.аpple.fake",
        "org.Exämple",
        "org.example\0",
        "org.App\n",
        " org.App",
        "org.app ",
        "org.app%20",
        "org.App/foo",
        "@all/org.foo",
        &format!("{}.b", "a".repeat(64)),
        &format!("{max}.b"),
    ] {
        assert!(
            Target::parse(TEAM, &format!("@all/{invalid}")).is_none(),
            "{invalid}"
        );
    }
}

fn team_session() -> Session {
    let mut s = session();
    s.version = 2;
    s.bundle = format!("@all/{WITH_TEAM}");
    s
}

#[test]
fn batch_resume_allows_another_exact_id_only_within_the_granted_team() {
    let raw = team_session().seal_input().unwrap();
    for next in [
        "@all/org.side.Example",
        "@all/ru.natro.ancs-helper.live",
        "@all/ru.natro.installtest",
    ] {
        let decoded = Session::decode(&raw, TEAM, next).unwrap();
        assert_eq!(decoded.version, 2);
        assert_eq!(decoded.team, TEAM);
        assert_eq!(decoded.bundle, format!("@all/{WITH_TEAM}"));
        assert!(Session::decode(&raw, "ABCDE54321", next).is_err());
    }
    for blocked in [
        APP,
        WITH_TEAM,
        "org.side.Example",
        "@all/com.apple.Script",
        "@all/net.*",
    ] {
        assert!(Session::decode(&raw, TEAM, blocked).is_err());
    }
    let old = session().seal_input().unwrap();
    assert!(Session::decode(&old, TEAM, &format!("@all/{WITH_TEAM}")).is_err());
}

#[test]
fn inconsistent_or_unknown_stored_scope_never_authorizes_a_request() {
    let mut s = team_session();
    for version in [0, 1, 3, 255] {
        s.version = version;
        assert!(s.seal_input().is_err());
        let mut raw = Vec::new();
        plist::to_writer_binary(&mut raw, &s).unwrap();
        assert!(Session::decode(&raw, TEAM, "@all/net.new").is_err());
    }
    s.version = 2;
    for bad in [APP, WITH_TEAM, "@all/*", "@all/com.apple.test", "@all/"] {
        s.bundle = bad.to_owned();
        assert!(s.seal_input().is_err());
        assert!(s.validate(TEAM, "@all/net.new").is_err());
    }
}

#[test]
fn no_first_result_fallback() {
    assert_eq!(exactly_one([1].into_iter()), Ok(1));
    assert_eq!(exactly_one([1, 2].into_iter()), Err(Error::Target));
    assert_eq!(exactly_one([1, 1].into_iter()), Err(Error::Target));
    assert_eq!(exactly_one(std::iter::empty::<i32>()), Err(Error::Target));
}

#[test]
fn resume_token_round_trip_without_account_password() {
    let raw = session().seal_input().unwrap();
    let decoded = Session::decode(&raw, TEAM, WITH_TEAM).unwrap();
    assert_eq!(decoded.identity.keychain_identifier, [1; 16]);
    assert_eq!(decoded.identity.adi_pb.as_deref(), Some(&[8, 7, 6][..]));
    assert_eq!(decoded.token, "test-opaque");
    let parsed: plist::Dictionary = plist::from_bytes(&raw).unwrap();
    assert_eq!(parsed.len(), 9);
    for field in ["password", "email", "spd", "code", "user", "credentials"] {
        assert!(!parsed.contains_key(field))
    }
}

#[test]
fn no_cross_target_or_anisette_substitution() {
    let raw = session().seal_input().unwrap();
    assert!(Session::decode(&raw, "ABCDE54321", WITH_TEAM).is_err());
    assert!(Session::decode(&raw, TEAM, APP).is_err());
    let mut s = session();
    s.service = "https://not-allowed.invalid".to_owned();
    assert!(s.seal_input().is_err());
    s.service = ANI.to_owned();
    s.token = "x\r\nX-Auth: not-allowed".to_string();
    assert!(s.seal_input().is_err());
    s.token = "valid".to_string();
    s.adsid = "\0".to_owned();
    assert!(s.seal_input().is_err());
}

#[test]
fn no_invalid_serialization_or_corrupt_identity() {
    let raw = session().seal_input().unwrap();
    for i in 0..raw.len() {
        assert!(Session::decode(&raw[..i], TEAM, WITH_TEAM).is_err());
    }
    let mut s = session();
    s.identity.adi_pb = None;
    assert!(s.seal_input().is_err());
    s.identity.adi_pb = Some(vec![0; 32769]);
    assert!(s.seal_input().is_err());
    let mut dict: plist::Dictionary = plist::from_bytes(&raw).unwrap();
    dict.get_mut("identity")
        .unwrap()
        .as_dictionary_mut()
        .unwrap()
        .insert(
            "keychain_identifier".to_owned(),
            plist::Value::Data(vec![1; 15]),
        );
    let mut malformed = Vec::new();
    plist::to_writer_binary(&mut malformed, &dict).unwrap();
    assert!(Session::decode(&malformed, TEAM, WITH_TEAM).is_err());
}

#[test]
fn two_factor_admits_only_one_six_digit_response() {
    for bytes in [
        None,
        Some(b"12345".as_slice()),
        Some(b"1234567"),
        Some(b"abc123"),
        Some(b" 12345"),
    ] {
        assert!(matches!(
            two_factor(bytes.map(|x| Zeroizing::new(x.to_vec()))),
            TwoFactorCallbackResponse::Abort
        ));
    }
    assert!(
        matches!(two_factor(Some(Zeroizing::new(b"012345".to_vec()))),TwoFactorCallbackResponse::SubmitCode(value) if value=="012345")
    );
}

fn candidate() -> Profile {
    Profile {
        encoded_profile: vec![0x30, 0x01, 0].into(),
        filename: String::new(),
        provisioning_profile_id: String::new(),
        name: String::new(),
        status: String::new(),
        r#type: String::new(),
        distribution_method: String::new(),
        pro_pro_platorm: None,
        uuid: String::new(),
        date_expire: (UNIX_EPOCH + Duration::from_secs(50)).into(),
        managing_app: None,
        app_id_id: "fixture".to_owned(),
        is_template_profile: false,
        is_team_profile: Some(true),
        is_free_provisioning_profile: Some(true),
    }
}

#[test]
fn require_matching_identifier_not_expired_and_not_template() {
    assert!(profile(candidate(), "fixture", UNIX_EPOCH, Scope::Single).is_ok());
    assert!(profile(candidate(), "other", UNIX_EPOCH, Scope::Single).is_err());
    assert!(
        profile(
            candidate(),
            "fixture",
            UNIX_EPOCH + Duration::from_secs(50),
            Scope::Single
        )
        .is_err()
    );
    let mut p = candidate();
    p.is_template_profile = true;
    assert!(profile(p, "fixture", UNIX_EPOCH, Scope::Single).is_err());
    let mut p = candidate();
    p.is_team_profile = Some(false);
    assert!(profile(p, "fixture", UNIX_EPOCH, Scope::Single).is_err());
    let mut p = candidate();
    p.is_free_provisioning_profile = Some(false);
    assert!(profile(p, "fixture", UNIX_EPOCH, Scope::Single).is_err());
}

#[test]
fn batch_development_is_not_tied_to_a_free_team_or_installer() {
    let mut p = candidate();
    p.is_free_provisioning_profile = Some(false);
    assert!(profile(p, "fixture", UNIX_EPOCH, Scope::Team).is_ok());
    let mut p = candidate();
    p.is_team_profile = Some(false);
    assert!(profile(p, "fixture", UNIX_EPOCH, Scope::Team).is_err());
}

#[test]
fn profile_maximum_and_der_prefix() {
    for bytes in [vec![], vec![0x31], vec![0x30; MAX_PROFILE + 1]] {
        let mut p = candidate();
        p.encoded_profile = bytes.into();
        assert!(profile(p, "fixture", UNIX_EPOCH, Scope::Single).is_err());
    }
}

struct NoCalls;
impl Callbacks for NoCalls {
    fn code(&self) -> Option<Secret> {
        panic!("unexpected 2FA")
    }
    fn profile(&self, _: &[u8]) -> bool {
        panic!("unexpected profile")
    }
    fn session(&self, _: &[u8]) -> bool {
        panic!("unexpected session")
    }
}

#[test]
fn invalid_requests_fail_before_any_exchange() {
    let check = |action| {
        run(
            Request {
                team: TEAM.into(),
                bundle: APP.into(),
                action,
            },
            &NoCalls,
        )
    };
    assert_eq!(
        check(Action::Resume(Zeroizing::new(vec![0xFF; 11]))),
        Err(Error::Auth)
    );
    assert_eq!(
        check(Action::Login(
            Zeroizing::new(b"user".to_vec()),
            Zeroizing::new(Vec::new())
        )),
        Err(Error::Input)
    );
    assert_eq!(
        check(Action::Login(
            Zeroizing::new(b"user\n".to_vec()),
            Zeroizing::new(vec![1])
        )),
        Err(Error::Input)
    );
    assert_eq!(
        check(Action::Login(
            Zeroizing::new(vec![0xff]),
            Zeroizing::new(vec![1])
        )),
        Err(Error::Input)
    );
}

#[test]
fn apple_tls_client_can_build_without_android_platform_or_network() {
    use isideload::auth::grandslam::GrandSlam;
    let _ = rustls::crypto::ring::default_provider().install_default();
    let rt = tokio::runtime::Builder::new_current_thread()
        .enable_all()
        .build()
        .unwrap();
    rt.block_on(async {
        assert!(GrandSlam::build_reqwest_client(false, None).is_ok());
        assert!(RemoteV3AnisetteProvider::default().is_ok());
    })
}

#[test]
fn restrict_apple_urls_after_lookup() {
    use isideload::transport::check_apple;
    assert!(check_apple("https://gsa.apple.com/grandslam/GsService2").is_ok());
    assert!(check_apple("https://developerservices2.apple.com:443/services/").is_ok());
    for raw in [
        "http://gsa.apple.com/",
        "https://example.invalid",
        "https://gsa.apple.com.evil.invalid",
        "https://apple.com@evil.invalid",
        "https://someone@gsa.apple.com/",
        "https://gsa.apple.com:8443",
        "https://evilapple.com/",
        "https://gsa.apple.com/#test",
        "file:///etc/passwd",
        "data:,test",
        ANI,
    ] {
        assert!(check_apple(raw).is_err(), "{raw}");
    }
}
