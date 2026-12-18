"""Build a standalone Linux profile exporter without modifying an AltKeeper checkout."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
import urllib.request

HERE = Path(__file__).resolve().parent
REV = "ee61a7a708562878657cff9648383f9cdb909de7"
LOADER_REV = "96ed02b2aee91d7854dcb4b75a17e4288f40ab94"
ARCHIVES = (
    ("altkeeper", REV, "b4c936c33d49727fd4de2c4e4b93381be02ac40648e862be64a4ac3bd5bec16d"),
    ("android-loader", LOADER_REV, "cecc0ff774309deb6785728eec97b81e4deaed24ac5b8b6f5e63830c5406fed7"),
)
FILES = {
    "Cargo.toml": "fc2e0ed9ac798c0afe701583364d4f31e127a1e5213c69852772e3277d512105",
    "Cargo.lock": "7e90505ed7d5f43fcd880bae792b4ac872d49db59d084a57a6ff481fc26483a4",
    "src/apple.rs": "3e698b1831caf2c1aaac4c0b41310e31d31d664664e5374025c6a2072eaf64ad",
}


def verify(path, expected):
    if hashlib.sha256(path.read_bytes()).hexdigest() != expected:
        raise ValueError("SHA-256 mismatch: " + path.name)


def unpack(work, cache, repo, rev, digest):
    name = f"{repo}-{rev}"
    if cache:
        path = cache / (name + ".tar.gz")
    else:
        path = work / (name + ".tar.gz")
        url = f"https://codeload.github.com/BartolomeoRusso9/{repo}/tar.gz/{rev}"
        with urllib.request.urlopen(url, timeout=60) as response, path.open("xb") as dest:
            shutil.copyfileobj(response, dest)
    verify(path, digest)
    with tarfile.open(path) as archive:
        # The helper uses an already configured remote Anisette service.
        # Exclude upstream's optional proprietary server libraries entirely.
        members = [m for m in archive if "anisette-libraries" not in Path(m.name).parts]
        archive.extractall(work, members=members, filter="data")
    return work / name


def replace(path, old, new, count=1):
    original = path.read_text()
    if original.count(old) != count:
        raise ValueError("unexpected upstream source: " + path.name)
    path.write_text(original.replace(old, new))


def prepare(work, cache=None):
    src, loader = [unpack(work, cache, *spec) for spec in ARCHIVES]
    for name, digest in FILES.items():
        verify(src / name, digest)
    # Resolve the two patched git dependencies from the exact pinned archives.
    # No Cargo registry package, checksum or dependency version changes.
    loader.rename(src / "vendor" / "android-loader")
    manifest = src / "Cargo.toml"
    replace(manifest,
            'git = "https://github.com/SideStore/apple-private-apis.git", '
            'rev = "03beb1aa42991ccdad6214dee77e72282bef461f", ',
            'path = "vendor/omnisette", ')
    replace(src / "vendor/omnisette/Cargo.toml",
            'git = "https://github.com/Dadoum/android-loader", branch = "bigger_pages"',
            'path = "../android-loader"')
    replace(src / "Cargo.lock",
            f'source = "git+https://github.com/BartolomeoRusso9/android-loader?rev={LOADER_REV}#{LOADER_REV}"\n',
            "", 2)
    text, marker, _ = manifest.read_text().partition('[patch."https://github.com/SideStore/apple-private-apis.git"]')
    if not marker:
        raise ValueError("unexpected upstream dependency patches")
    manifest.write_text(text + '[[bin]]\nname = "natro-profile"\npath = "src/natro_profile.rs"\n')
    shutil.copyfile(HERE / "natro_profile.rs", src / "src/natro_profile.rs")
    return src


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--archives", type=Path, help="local directory with both pinned tarballs")
    parser.add_argument("--debug", action="store_true", help="use Cargo dev profile for local tests")
    args = parser.parse_args()
    if args.out.exists() or args.out.is_symlink():
        parser.error("refusing to overwrite output")
    with tempfile.TemporaryDirectory() as scratch:
        root = Path(scratch)
        src = prepare(root, args.archives)
        target = root / "target"
        flags = ["--locked", "--bin", "natro-profile", "--target-dir", str(target)]
        if not args.debug:
            flags.append("--release")
        env = {k: v for k, v in os.environ.items()
               if not k.startswith(("ALTKEEPER_", "ALTREFRESH_"))}
        subprocess.run(["cargo", "test", *flags, "--", "natro_tests::"],
                       cwd=src, env=env, check=True)
        subprocess.run(["cargo", "build", *flags], cwd=src, env=env, check=True)
        binary = target / ("debug" if args.debug else "release") / "natro-profile"
        with binary.open("rb") as built, args.out.open("xb") as output:
            shutil.copyfileobj(built, output)
        args.out.chmod(0o700)


if __name__ == "__main__":
    main()
