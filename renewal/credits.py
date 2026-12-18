#!/usr/bin/env python3
"""Build offline UTF-8 notices after cargo build --locked for Natro's Android renewal libraries."""
import argparse
from collections import defaultdict
from hashlib import sha256
import html
import json
from pathlib import Path
import re
import subprocess

NATIVE = Path(__file__).resolve().parent / "native"
PORTAL = NATIVE.parent / "portal"
TARGET = "aarch64-linux-android"
NOTICE = re.compile(r"^(LICEN[CS]E|COPYRIGHT|NOTICE|AUTHORS|COPYING|UNLICENSE)(?:[._-].*)?$", re.I)
COPYRIGHT = re.compile(r"^\s*(?:/\*|//|\*|#)\s*(Copyright (?:\(c\)|©|\d).*)", re.I | re.M)


def run(*args, cwd=NATIVE):
    return subprocess.check_output(args, cwd=cwd, encoding="utf-8")


def third_party(project):
    # Include normal dependencies and proc macros, omit build-only and dev edges.
    flags = ("--locked", "--offline")
    tree = run("cargo", "tree", *flags, "--target", TARGET, "-e", "normal", "--prefix", "none", cwd=project)
    keys = {tuple(line.split()[:2]) for line in tree.splitlines()}
    meta = json.loads(run("cargo", "metadata", *flags, "--format-version=1",
                          "--filter-platform", TARGET, cwd=project))
    packages = {}
    for p in meta["packages"]:
        key = p["name"], "v" + p["version"]
        if key in keys:
            if key in packages:
                raise ValueError(f"Ambiguous package {key}")
            packages[key] = p
    if keys != packages.keys():
        raise ValueError(f"Missing packages: {keys - packages.keys()}")
    return {key: p for key, p in sorted(packages.items()) if p["id"] != meta["resolve"]["root"]}


def checked(text, expected):
    if sha256(text.encode()).hexdigest() != expected:
        raise ValueError("Notice differs from the pinned upstream text")
    return text


def extra(key, packages, mit):
    # Some crates lack standalone license texts in their .crate archives.
    # Use the toolchain's MIT body and the attribution in the source or metadata.
    if key == ("idevice", "v0.1.68"):
        url = "https://raw.githubusercontent.com/jkcoxson/idevice/d32c8189c51c2789496b0768039419c3705498c3/LICENSE.txt"
        body = mit.replace('"Software"', '“Software”').replace('"AS IS"', '“AS IS”')
        text = "Copyright 2026 Jackson Coxson\n\n" + body
        yield url, checked(text, "131488ce7e302b9f62e3236793e57c86a208d3dfaf03e6d7d03ddc0fc82392ed")
    if key == ("jni-sys-macros", "v0.4.1"):
        url = "https://raw.githubusercontent.com/jni-rs/jni-sys/64d77b7a5f119d7b55b4e2c169a4668067ff59e6/LICENSE-MIT"
        path = Path(packages["jni-sys", "v0.4.1"]["manifest_path"]).with_name("LICENSE-MIT")
        yield url, checked(path.read_text(encoding="utf-8"),
                           "1d85bd754b04ceec93e98e890edd1fa3c6a22e81bcb32135806beeccefa51cd1")
    # Both 0.22.4 releases have the same MIT text as the local jni 0.21.1
    # archive. The paths below use the .cargo_vcs_info.json revision of each.
    if key in (("jni", "v0.22.4"), ("jni-macros", "v0.22.4")):
        rev = ("5ae9458a4ec44c5318f37ddc7569c1d4ae8a69e7" if key[0] == "jni" else
               "33045a124105c939d1e2cbdcb5a39e5d868ffa03")
        url = f"https://raw.githubusercontent.com/jni-rs/jni-rs/{rev}/LICENSE-MIT"
        path = Path(packages["jni", "v0.21.1"]["manifest_path"]).with_name("LICENSE-MIT")
        yield url, checked(path.read_text(encoding="utf-8"),
                           "fea1d5bf3dd71605ce5d7d2ff695c1837e914c77195e523a86b5391716477960")
    if key == ("rustls-platform-verifier-android", "v0.2.0"):
        # The companion Maven AAR and Rust client are from the same repository.
        path = Path(packages["rustls-platform-verifier", "v0.7.1"]["manifest_path"]).with_name("LICENSE-MIT")
        yield "rustls-platform-verifier 252e25161a91af476cbea620e29d277592d27ec7 / LICENSE-MIT", checked(
            path.read_text(encoding="utf-8"),
            "1c7cf76689c837a68ed8d704994e52a0f2940c087958f860d17f3186afbdcc0c")
    if key == ("plist-macro", "v0.1.6"):
        yield "MIT (Cargo.toml, README.md)", "Author: Jackson Coxson\n\n" + mit
    if key == ("cesu8", "v1.1.0"):
        yield "MIT (src/lib.rs)", "Copyright 2012-2014 The Rust Project Developers and Eric Kidd.\n\n" + mit


def collect(portal=False):
    packages = third_party(NATIVE)
    local_paths = {("idevice", "v0.1.68"): NATIVE.parent / "build/idevice-0.1.68"}
    if portal:
        second = third_party(PORTAL)
        for key in packages.keys() & second.keys():
            if packages[key]["id"] != second[key]["id"]:
                raise ValueError(f"Different sources for {key}")
        packages.update(second)
        root = PORTAL / "build/upstream"
        local_paths[("isideload", "v0.5.2")] = root
        checked((root / "LICENSE").read_text(encoding="utf-8"),
                "c6e929e3490b6475e382b4f74aaddd068deb3bf27cca2109821591e692dfcb3b")
    for key, path in local_paths.items():
        if key not in packages or Path(packages[key]["manifest_path"]).parent != path:
            raise ValueError(f"Missing pinned local dependency {key}")
    rust = Path(run("rustc", "--print", "sysroot").strip()) / "share/doc/rust"
    mit = (rust / "licenses/MIT.txt").read_text(encoding="utf-8").split("\n\n", 2)[2]
    index, docs = [], defaultdict(list)
    for key, p in sorted(packages.items()):
        local = key in local_paths
        if not p["license"] or not (local or (p["source"] or "").startswith("registry+")):
            raise ValueError(f"Review new dependency {key}")
        name = " ".join(key)
        index.append(f"{name}   {p['license']}   {p['repository'] or ''}")
        root = Path(p["manifest_path"]).parent
        sources = set()
        entries = list(extra(key, packages, mit))
        has_license = bool(entries)
        for f in sorted(root.rglob("*")):
            if not f.is_file():
                continue
            if NOTICE.match(f.name):
                has_license |= f.name.upper().startswith(("LICEN", "COPYING"))
                entries.append((f.relative_to(root), f.read_text(encoding="utf-8")))
            elif f.suffix.lower() in (".rs", ".c", ".h", ".inl", ".s", ".pl"):
                for line in COPYRIGHT.findall(f.read_text(encoding="utf-8")):
                    sources.add(line.removesuffix("*/").strip())
        if not has_license:
            raise ValueError(f"Missing license text for {name}")
        if sources:
            entries.append(("Source notices", "\n".join(sorted(sources))))
        for path, text in entries:
            if not text.strip():
                raise ValueError(f"Empty notice: {name} {path}")
            docs[text.strip()].append(f"{name} / {path}")

    std = (rust / "COPYRIGHT-library.html").read_text(encoding="utf-8")
    std = html.unescape(re.sub(r"<[^>]+>", "", std))
    std = re.sub(r"\n(?:[ \t]*\n)+", "\n\n", std).strip()
    chunks = ["Natro • iPhone • Open source notices • " + TARGET,
              "\n".join(index), run("rustc", "--version").strip(), std]
    for text, paths in docs.items():
        chunks.append("\n".join(paths) + "\n\n" + text)
    return len(index), "\n\n".join(chunks) + "\n"


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("output", type=Path)
    cli.add_argument("--portal", action="store_true", help="Include dependencies of the built-in provider")
    args = cli.parse_args()
    out = args.output
    count, data = collect(args.portal)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_bytes(data.encode())
    print(f"Credits: {count} crates + Rust standard library, {out.stat().st_size} bytes")
