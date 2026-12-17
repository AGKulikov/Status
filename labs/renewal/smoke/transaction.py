"""Exercise the production Trial path with ephemeral CMS envelopes. No Apple account or device."""
from datetime import datetime, timedelta, timezone
from pathlib import Path
import plistlib
from subprocess import DEVNULL, run
from tempfile import TemporaryDirectory
from uuid import UUID

ROOT = Path(__file__).resolve().parents[1]
TEAM = "ABCD123456"
DEVICE = "12345678-ABCDEF1234567890"
OTHER = "12345678-ABCDEF1234567891"


def fixtures(tmp):
    def openssl(*args, data=None):
        run(["openssl", *args], cwd=tmp, input=data, stdout=DEVNULL, stderr=DEVNULL, check=True)

    # The CMS signer and the developer certificate embedded in the XML are independent.
    for serial, name in enumerate(("signer", "other", "developer"), start=1):
        openssl("req", "-x509", "-nodes", "-newkey", "rsa:2048", "-days", "14",
                "-set_serial", str(serial), "-subj", "/CN=Synthetic test " + name,
                "-addext", "basicConstraints=critical,CA:FALSE", "-addext", "keyUsage=digitalSignature",
                "-keyout", name + ".key", "-out", name + ".pem")
        openssl("x509", "-in", name + ".pem", "-outform", "DER", "-out", name + ".der")

    # Capture one instant for all dates and JVM decisions, after issuing the certs.
    now = datetime.now(timezone.utc).replace(microsecond=0)
    base = now.replace(tzinfo=None)
    day = timedelta(days=1)

    def sign(name, number, *, team=TEAM, bundle="ru.natro.installtest", leaf="signer",
             developer="developer", devices=(DEVICE,), rights=None, created=-1, expires=6):
        ent = {"application-identifier": f"{team}.{bundle}.{team}",
               "com.apple.developer.team-identifier": team, "get-task-allow": True}
        ent.update(rights or {})
        body = plistlib.dumps({
            "TeamIdentifier": [team], "ApplicationIdentifierPrefix": [team], "Platform": ["iOS"],
            "ProvisionedDevices": list(devices), "Entitlements": ent, "UUID": str(UUID(int=number)),
            "CreationDate": base + created * day, "ExpirationDate": base + expires * day,
            "DeveloperCertificates": [(tmp / (developer + ".der")).read_bytes()],
        })
        openssl("cms", "-sign", "-binary", "-nodetach", "-nosmimecap", "-md", "sha256",
                "-outform", "DER", "-out", name, "-signer", leaf + ".pem", "-inkey", leaf + ".key",
                data=body)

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
    for name in ("fresh", "reference"):
        cms = (tmp / name).read_bytes()
        (tmp / ("broken-" + name)).write_bytes(cms[:-1] + bytes([cms[-1] ^ 1]))
    return str(int(now.timestamp()) * 1000)


def main():
    with TemporaryDirectory(prefix="renewal-trial-") as directory:
        tmp = Path(directory)
        now = fixtures(tmp)
        sources = ["Profiles", "Inventory", "ProfileSignature", "ProfilePolicy", "Trial"]
        run(["javac", "-encoding", "UTF-8", "-source", "8", "-target", "8", "-Xlint:-options",
             "-proc:none", "-d", directory, *["src/" + s + ".java" for s in sources],
             "smoke/TransactionTest.java"], cwd=ROOT, check=True)
        run(["java", "-cp", directory, "ru.natro.renewallab.TransactionTest", now, TEAM, DEVICE, OTHER],
            cwd=tmp, check=True, timeout=60)


if __name__ == "__main__":
    main()
