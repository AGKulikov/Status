#!/usr/bin/env python3
"""Build offline UTF-8 notices after cargo build --locked for the Android lab."""
import argparse
from collections import defaultdict
from hashlib import sha256
import html
import json
from pathlib import Path
import re
import subprocess

NATIVE = Path(__file__).resolve().parent / "native"
TARGET = "aarch64-linux-android"
NOTICE = re.compile(r"^(LICEN[CS]E|COPYRIGHT|NOTICE|AUTHORS|COPYING|UNLICENSE)(?:[._-].*)?$", re.I)
COPYRIGHT = re.compile(r"^\s*(?:/\*|//|\*|#)\s*(Copyright (?:\(c\)|©|\d).*)", re.I | re.M)


def run(*args):
    return subprocess.check_output(args, cwd=NATIVE, encoding="utf-8")


def third_party():
    # Include normal dependencies and proc macros, omit build-only and dev edges.
    flags = ("--locked", "--offline")
    tree = run("cargo", "tree", *flags, "--target", TARGET, "-e", "normal", "--prefix", "none")
    keys = {tuple(line.split()[:2]) for line in tree.splitlines()}
    meta = json.loads(run("cargo", "metadata", *flags, "--format-version=1",
                          "--filter-platform", TARGET))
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
    # Four crates lack standalone license texts in their .crate archives.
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
    if key == ("plist-macro", "v0.1.6"):
        yield "MIT (Cargo.toml, README.md)", "Author: Jackson Coxson\n\n" + mit
    if key == ("cesu8", "v1.1.0"):
        yield "MIT (src/lib.rs)", "Copyright 2012-2014 The Rust Project Developers and Eric Kidd.\n\n" + mit


def collect():
    packages = third_party()
    rust = Path(run("rustc", "--print", "sysroot").strip()) / "share/doc/rust"
    mit = (rust / "licenses/MIT.txt").read_text(encoding="utf-8").split("\n\n", 2)[2]
    index, docs = [], defaultdict(list)
    for key, p in packages.items():
        local = key == ("idevice", "v0.1.68") and Path(p["manifest_path"]).parent == NATIVE.parent/"build/idevice-0.1.68"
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
    chunks = ["Natro Renewal Lab • Open source notices • " + TARGET,
              "\n".join(index), run("rustc", "--version").strip(), std]
    for text, paths in docs.items():
        chunks.append("\n".join(paths) + "\n\n" + text)
    return len(index), "\n\n".join(chunks) + "\n"


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("output", type=Path)
    out = cli.parse_args().output
    count, data = collect()
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_bytes(data.encode())
    print(f"Credits: {count} crates + Rust standard library, {out.stat().st_size} bytes")
