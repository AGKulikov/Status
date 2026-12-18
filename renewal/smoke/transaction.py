"""Exercise single and batch profile transactions with ephemeral CMS. No account or device."""
from datetime import datetime, timedelta, timezone
from hashlib import sha256
from pathlib import Path
import plistlib
from subprocess import DEVNULL, run
from tempfile import TemporaryDirectory
from uuid import UUID

ROOT = Path(__file__).resolve().parents[1]
TEAM = "ABCD123456"
DEVICE = "12345678-ABCDEF1234567890"
OTHER = "12345678-ABCDEF1234567891"


def tlv(tag, payload):
    n = len(payload)
    length = n.to_bytes(max(1, (n.bit_length() + 7) // 8), "big")
    if n >= 128:
        length = bytes([128 + len(length)]) + length
    return bytes([tag]) + length + payload


def value(v):
    if isinstance(v, bool):
        return tlv(1, b"\xff" if v else b"\x00")
    if isinstance(v, int) and 0 <= v < 128:
        return tlv(2, bytes([v]))
    if isinstance(v, bytes):
        return tlv(4, v)
    if isinstance(v, datetime):
        return tlv(0x17, v.strftime("%y%m%d%H%M%SZ").encode("ascii"))
    if isinstance(v, str):
        return tlv(0x0c, v.encode("utf-8"))
    if isinstance(v, list):
        return tlv(0x30, b"".join(value(item) for item in v))
    if isinstance(v, dict):  # versioned entitlements, ordered by key
        return tlv(0x70, value(1) + tlv(0xb0, b"".join(value([k, v[k]]) for k in sorted(v))))
    raise ValueError("unexpected synthetic field")


def profile_der(fields):
    # Independently encode the complete signed SET. Certificate data become SHA-256 digests.
    fields = {"ProfileDistributionType": "LIMITED", **fields}
    fields["DeveloperCertificates"] = [sha256(c).digest() for c in fields["DeveloperCertificates"]]
    return tlv(0x31, b"".join(sorted(value([k, v]) for k, v in fields.items())))


def fixtures(tmp, *, repeat=False):
    def openssl(*args, data=None):
        run(["openssl", *args], cwd=tmp, input=data, stdout=DEVNULL, stderr=DEVNULL, check=True)

    # The CMS signer and the developer certificate embedded in the XML are independent.
    for serial, name in enumerate(("signer", "other", "developer", "inner", "inner-other"), start=1):
        key = ("ec", "-pkeyopt", "ec_paramgen_curve:P-256") if name.startswith("inner") else ("rsa:2048",)
        openssl("req", "-x509", "-nodes", "-newkey", *key, "-days", "14",
                "-set_serial", str(serial), "-subj", "/CN=Synthetic test " + name,
                "-addext", "basicConstraints=critical,CA:FALSE", "-addext", "keyUsage=digitalSignature",
                "-keyout", name + ".key", "-out", name + ".pem")
        openssl("x509", "-in", name + ".pem", "-outform", "DER", "-out", name + ".der")

    # Capture one instant for all dates and JVM decisions, after issuing the certs.
    now = datetime.now(timezone.utc).replace(microsecond=0)
    base = now.replace(tzinfo=None)
    day = timedelta(days=1)

    def cms(name, body, leaf, digest):
        openssl("cms", "-sign", "-binary", "-nodetach", "-nosmimecap", "-md", digest,
                "-outform", "DER", "-out", name, "-signer", leaf + ".pem", "-inkey", leaf + ".key",
                data=body)

    def profile(number, *, team=TEAM, bundle="ru.natro.installtest", developer="developer",
                devices=(DEVICE,), rights=None, created=-1, expires=6):
        ent = {"application-identifier": f"{team}.{bundle}.{team}",
               "com.apple.developer.team-identifier": team, "get-task-allow": True}
        ent.update(rights or {})
        return {
            "TeamIdentifier": [team], "ApplicationIdentifierPrefix": [team], "Platform": ["iOS"],
            "ProvisionedDevices": list(devices), "Entitlements": ent, "UUID": str(UUID(int=number)),
            "CreationDate": base + created * day, "ExpirationDate": base + expires * day,
            "DeveloperCertificates": [(tmp / (developer + ".der")).read_bytes()],
        }

    def sign(name, number, *, leaf="signer", **kwargs):
        cms(name, plistlib.dumps(profile(number, **kwargs)), leaf, "sha256")

    sign("oldest", 1, created=-6, expires=1)
    sign("older", 2, created=-5, expires=2)
    sign("reference", 3, created=-4, expires=3)
    sign("fresh", 4)
    sign("same-date", 5)
    sign("helper", 6, bundle="ru.natro.kx11ancshelper")
    sign("team", 7, team="DEAD123456")
    sign("wrong-device", 8, devices=(OTHER,))
    sign("rights", 9, rights={"keychain-access-groups": ["synthetic"]})
    sign("wrong-developer", 10, developer="other")
    sign("wrong-signer", 11, leaf="other")
    sign("reused-uuid", 3)
    sign("future", 12, created=1, expires=8)
    sign("older-creation", 13, created=-5)
    sign("more-devices", 14, devices=(DEVICE, OTHER))
    sign("newest", 15, created=0, expires=7)

    # Both envelopes are signed, even for mismatched payloads. Every negative
    # case keeps the outer application, team and expiry eligible for preview.
    old = dict(profile(16), LocalProvision=True, Version=1, TimeToLive=7, IsXcodeManaged=False,
               Name="Synthetic test", AppIDName="Natro Test", TeamName="Тест",
               Platform=["iOS", "xrOS", "visionOS"])
    old["Entitlements"].update({"keychain-access-groups": [TEAM + ".*"],
                                "com.apple.security.application-groups": []})
    gap = timedelta(minutes=94)
    current = dict(old, UUID=str(UUID(int=17)), CreationDate=old["CreationDate"] + gap,
                   ExpirationDate=old["ExpirationDate"] + gap)

    def dual(name, outer=current, *, patch=None, leaf="signer", inner="inner", digest="sha256",
             corrupt=False, suffix=b"", wrapper="sha1"):
        body = outer.copy()
        if inner:
            cms("nested", profile_der({**outer, **(patch or {})}) + suffix, inner, digest)
            nested = (tmp / "nested").read_bytes()
            if corrupt:
                nested = nested[:-1] + bytes([nested[-1] ^ 1])
            body["DER-Encoded-Profile"] = nested
        cms(name, plistlib.dumps(body), leaf, wrapper)

    dual("dual-reference", old)
    dual("dual-fresh")
    if repeat:
        dual("equal-time", dict(current, UUID=str(UUID(int=18))))
        dual("later", dict(current, UUID=str(UUID(int=19)),
                           CreationDate=current["CreationDate"] + 3 * day,
                           ExpirationDate=current["ExpirationDate"] + 3 * day))
        # Independent apps, a nested extension, and one unrelated signing team.
        # These IDs have no installer-specific suffix. The entire first simulated
        # CopyAll contains neither an install test nor a store app.
        def batch_profile(number, bundle, team=TEAM, **kwargs):
            body = profile(number, team=team, **kwargs)
            body["Entitlements"]["application-identifier"] = team + "." + bundle
            body.update(LocalProvision=True, Version=1, TimeToLive=7, IsXcodeManaged=False,
                        AppIDName=bundle, Name="Synthetic development", TeamName="Fixture")
            return body

        notes = "org.example.Notes"
        for i, (label, bundle, team) in enumerate((
                ("notes", notes, TEAM), ("today", notes + ".Today", TEAM),
                ("tasks", "org.other.Task-List", TEAM), ("foreign", "org.foreign.Other", "DEAD123456"))):
            for j, (stage, age, expiry) in enumerate((("old", -5, 2), ("new", -2, 5), ("next", -1, 6))):
                body = batch_profile(100 + 3*i + j, bundle, team, created=age, expires=expiry)
                name = f"batch-{label}-{stage}"
                if label == "tasks":
                    cms(name, plistlib.dumps(body), "signer", "sha256")
                else:
                    dual(name, body)
        dual("batch-broken", batch_profile(120, notes), corrupt=True)
        dual("batch-wrong-team", batch_profile(121, notes, team="DEAD123456"))
        dual("batch-rights", batch_profile(122, notes, rights={"keychain-access-groups": ["changed"]}))
        dual("batch-wrong-device", batch_profile(123, notes, devices=(OTHER,)))
        dual("batch-wrong-cert", batch_profile(124, notes, developer="other"))
        dual("batch-broken-child", batch_profile(125, notes + ".Today"), corrupt=True)
    dual("dual-wrong-outer", leaf="other")
    dual("dual-wrong-inner", inner="inner-other")
    dual("dual-broken-inner", corrupt=True)
    dual("dual-broken-reference", old, corrupt=True)
    dual("dual-weak-inner", digest="sha1")
    dual("dual-trailing", suffix=b"\0")
    dual("dual-missing", inner=None)
    dual("dual-missing-reference", old, inner=None)
    dual("dual-strong-reference", old, wrapper="sha256")
    dual("dual-stripped", wrapper="sha256", inner=None)
    rights = current["Entitlements"]
    for tag, patch in {
        "date": {"ExpirationDate": old["ExpirationDate"]},
        "created": {"CreationDate": old["CreationDate"]},
        "app": {"Entitlements": {**rights, "application-identifier": TEAM + ".ru.other"}},
        "rights": {"Entitlements": {**rights, "get-task-allow": False}},
        "cert": {"DeveloperCertificates": [(tmp / "other.der").read_bytes()]},
        "device": {"ProvisionedDevices": [OTHER]},
        "uuid": {"UUID": old["UUID"]},
        "distribution": {"ProfileDistributionType": "OTHER"},
        "extra": {"Unexpected": True},
    }.items():
        dual("dual-different-" + tag, patch=patch)
    for name in ("fresh", "reference", "dual-fresh"):
        cms = (tmp / name).read_bytes()
        (tmp / ("broken-" + name)).write_bytes(cms[:-1] + bytes([cms[-1] ^ 1]))
    return str(int(now.timestamp()) * 1000)


def main():
    with TemporaryDirectory(prefix="renewal-trial-") as directory:
        tmp = Path(directory)
        now = fixtures(tmp, repeat=True)
        sources = ["Session", "Profiles", "Inventory", "ProfileSignature", "ProfilePolicy", "ProfileDer",
                   "Trial", "Cycle", "ProfileSource", "BatchState", "BatchInventory", "ApplePortal", "Batch"]
        suites = ("BatchTest", "TransactionTest", "RepeatTest", "CycleTest")
        run(["javac", "-encoding", "UTF-8", "-source", "8", "-target", "8", "-Xlint:-options",
             "-proc:none", "-d", directory, *["../app/src/main/java/ru/natro/renewallab/" + s + ".java" for s in sources],
             *["smoke/" + s + ".java" for s in suites]], cwd=ROOT, check=True)
        for suite in suites:
            run(["java", "-cp", directory, "ru.natro.renewallab." + suite, now, TEAM, DEVICE, OTHER],
                cwd=tmp, check=True, timeout=60)


if __name__ == "__main__":
    main()
