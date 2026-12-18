"""Standalone Natro renewal checks on Robolectric API 28. Run with JDK 21."""
from concurrent.futures import ThreadPoolExecutor
from transaction import fixtures, TEAM, DEVICE, OTHER
from hashlib import sha256
import os
from pathlib import Path
from subprocess import run
from tempfile import NamedTemporaryFile, TemporaryDirectory
from zipfile import ZipFile
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
REPOSITORY = HERE.parents[1]
SOURCES = REPOSITORY / "app/src/main/java/ru/natro/renewallab"
CACHE = Path(os.environ.get("LAB_SMOKE_CACHE", Path.home() / ".cache/natro-renewal-smoke")).resolve()


def digest(path):
    result = sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            result.update(chunk)
    return result.hexdigest()


def fetch(row):
    expected, url = row.split()
    if not url.startswith(("https://repo.maven.apache.org/maven2/", "https://dl.google.com/dl/android/maven2/")):
        raise ValueError("Unexpected dependency source")
    path = CACHE / url.rsplit("/", 1)[1]
    if path.is_file() and digest(path) == expected:
        return path
    with NamedTemporaryFile(dir=CACHE, delete=False) as stream:
        temp = Path(stream.name)
    try:
        run(["curl", "--proto", "=https", "-fsSL", "--retry", "2", "--max-time", "240",
             "-o", str(temp), url], check=True)
        if digest(temp) != expected:
            raise ValueError("Digest mismatch: " + path.name)
        temp.replace(path)
    finally:
        temp.unlink(missing_ok=True)
    return path


def main():
    if REPOSITORY in (CACHE, *CACHE.parents):
        raise ValueError("Use an external cache")
    for name in ("Lab.java", "Vault.java", "AutoService.java"):
        if not (SOURCES / name).is_file():
            raise FileNotFoundError(SOURCES / name)
    CACHE.mkdir(parents=True, exist_ok=True)
    with ThreadPoolExecutor(max_workers=8) as pool:
        deps = list(pool.map(fetch, (HERE / "deps.sha256").read_text().splitlines()))
    with TemporaryDirectory(dir=CACHE) as tmp:
        root = Path(tmp)
        classes = root / "classes"
        classes.mkdir()
        now = fixtures(root)
        jars = []
        for dep in deps:
            if dep.suffix == ".aar":
                with ZipFile(dep) as archive:
                    dep = root / (dep.stem + ".jar")
                    dep.write_bytes(archive.read("classes.jar"))
            if dep.name.startswith("android-all-9-"):
                continue  # only the sandbox loads SDK 28, Robolectric is compiled against a newer API
            jars.append(str(dep))
        cp = os.pathsep.join(jars)
        # Exercise the actual Natro night colours without adding AppCompat to the isolated JVM.
        colors = ET.parse(REPOSITORY / "app/src/main/res/values-night/colors.xml")
        palette = ["-Dlab." + item.attrib["name"] + "=" + item.text.strip()
                   for item in colors.findall("color") if item.attrib["name"].startswith("settings_")]
        run(["javac", "-encoding", "UTF-8", "-source", "8", "-target", "8", "-Xlint:-options",
             "-proc:none", "-cp", cp, "-d", str(classes), *sorted(SOURCES.glob("*.java")),
             HERE / "RenewalSettingsScreen.java", HERE / "LabSmokeTest.java", HERE / "TransactionTest.java", HERE / "AndroidProfilesTest.java", HERE / "VaultCycleTest.java"], cwd=tmp, check=True)
        run(["java", *palette, "-Drobolectric.offline=true", "-Drobolectric.usePreinstrumentedJars=false",
             "-Drobolectric.dependency.dir=" + str(CACHE), "-Djava.io.tmpdir=" + tmp,
             "-Dlab.now="+now, "-Dlab.team="+TEAM, "-Dlab.device="+DEVICE, "-Dlab.other="+OTHER,
             "-cp", str(classes) + os.pathsep + cp, "org.junit.runner.JUnitCore",
             "ru.natro.renewallab.LabSmokeTest", "ru.natro.renewallab.AndroidProfilesTest", "ru.natro.renewallab.VaultCycleTest"], cwd=tmp, check=True, timeout=240)


if __name__ == "__main__":
    main()
