#!/usr/bin/env python3
"""Verify Natro 4.1.2 publisher artifacts offline. No downloads and no signing.

--root should contain verified-release.zip, public-channel.zip, metadata.json
({run: <publisher run>, artifacts: {total_count: 2, artifacts: [...]}}),
latest.json (GET releases/latest), refs.txt (git ls-remote output for the
release branch and tag). --signed is the local directory from sign_release.
--notes contains release-notes.md and navigator-release-notes.md.
A fresh --out directory is created only after all checks pass.
"""
import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile

VERSION = "4.1.2"
TAG = "natro-v" + VERSION
BRANCH = "release/natro-" + VERSION
PUBLISH = "ci/natro-" + VERSION
REPO = "AGKulikov/Status"
REPO_ID = 1303460130
URL = "https://github.com/" + REPO + "/releases/"
SRC = "Natro-" + VERSION + "-source.tar.gz"
CERT = "6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75"
TARGETS = {
    "natro": ("Natro-4.1.2-signed.apk", "ru.natro.statuswidget", 208021445, "4.1.2",
              "4554c2154c81063effb4b62ff57092396ee7f7e04aec8e20a76ccec67290b891"),
    "navigator": ("Navigator-30.3.0-Natro-4.1.2-signed.apk", "ru.yandex.yandexnavi",
                  739564689, "30.3.0 Natro 4.1.2",
                  "7b4df32fe533c63a7fb4e814be2616c73246561c8a4cb1ad82a5a80239476b57"),
}
ARTIFACTS = {
    "Natro-4.1.2-verified-stable-release": "verified-release.zip",
    "Natro-4.1.2-public-channel-verification": "public-channel.zip",
}
# These three source-controlled, version-parameterized checkers are unchanged since 4.0.6.
HELPERS = {
    "verify_ci_archives.py": "71754cb4518b40dfd487672f542b58ab8e820d5c0febb43762abd9d62e9dacc9",
    "verify_publisher_archives.py": "d5a4a914051676a0495f7c197a9a423300d2789c65fbc5b1560956ac31b892d6",
    "check_public_source.py": "9cbde16fc687a7881ce7e3bc42cb6724c12e88e9282e5641d3d91ed625a690de",
}
# In particular no auth, proxy or repository configuration is passed to children.
ENV = dict(PATH=os.environ["PATH"], LANG="C.UTF-8", GIT_NO_LAZY_FETCH="1",
           GIT_NO_REPLACE_OBJECTS="1", GIT_ALLOW_PROTOCOL="", GIT_TERMINAL_PROMPT="0",
           GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull)
ARCHIVES = "publisher-archive-verification.json"
PUBLIC = "publication-verification.json"
ANON = "publisher-anonymous-channel-verification.json"
INVENTORY = "source-publication-verification.json"
DIRECT = "independent-apk-verification.json"


def require(value, reason):
    if not value:
        raise ValueError(reason)


def unique_fields(items):
    result = dict(items)
    require(len(result) == len(items), "Duplicate JSON key")
    return result


def read(path):
    return json.loads(path.read_bytes(), object_pairs_hook=unique_fields)


def write(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def stage(src, dst):
    require(src.is_file() and not src.is_symlink() and not dst.exists(), f"Missing or ambiguous input: {src}")
    try:
        os.link(src, dst)
    except OSError:
        shutil.copyfile(src, dst)


def git(a, *args):
    return subprocess.check_output(["git", "-C", a.checkout, *args], env=ENV)


def validate_git(a):
    for value in (a.source, a.tree, a.publisher):
        require(re.fullmatch("[0-9a-f]{40}", value), "Full lowercase Git SHAs required")
    require(git(a, "cat-file", "-t", a.source).strip() == b"commit", "Source must be a commit")
    require(git(a, "rev-parse", a.source + "^{tree}").decode().strip() == a.tree, "Wrong Git tree")
    refs = {}
    for line in a.refs.read_text(encoding="utf-8").splitlines():
        if not line.strip():
            continue
        sha, ref = line.split()
        require(re.fullmatch("[0-9a-f]{40}", sha) and ref not in refs, "Invalid ls-remote output")
        refs[ref] = sha
    tagref = "refs/tags/" + TAG
    require(refs.get(tagref) == a.source and tagref + "^{}" not in refs, "Tag is not the exact source commit")
    require(refs.get("refs/heads/" + BRANCH) == a.source, "Wrong release branch")
    if "refs/heads/" + PUBLISH in refs:
        require(refs["refs/heads/" + PUBLISH] == a.publisher, "Wrong publisher branch")
    return {"ref": tagref, "object": {"type": "commit", "sha": refs[tagref]}}


def prepare_artifacts(a, work):
    meta = read(a.metadata)
    run = meta["run"]
    require(run["head_sha"] == a.publisher and run["id"] == a.run, "Unexpected publisher run")
    for field in ("repository", "head_repository"):
        require(run[field]["full_name"] == REPO and run[field]["id"] == REPO_ID, "Wrong publisher repository")
    items = meta["artifacts"]["artifacts"]
    require(len(items) == meta["artifacts"]["total_count"] == 2
            and {item["name"] for item in items} == set(ARTIFACTS), "Unexpected publisher artifact set")
    for item in items:
        wf = item["workflow_run"]
        require(wf["head_branch"] == PUBLISH and wf["id"] == a.run and wf["head_sha"] == a.publisher
                and wf["repository_id"] == wf["head_repository_id"] == REPO_ID, "Artifact provenance")
        require(item["expired"] is False and item["id"] > 0, "Invalid publisher artifact")
        short = ARTIFACTS[item["name"]]
        paths = [p for p in (a.root / short, a.root / (item["name"] + ".zip")) if p.exists()]
        require(len(paths) == 1, "Expected a single archive for " + short)
        stage(paths[0], work / "received" / short)
    stage(a.metadata, work / "received/metadata.json")


def public_inputs(a, tag, work):
    raw = read(a.latest)
    latest = raw.get("latest", raw)
    release = read(a.release) if a.release else raw.get("release", latest)
    require(release["html_url"] == URL + "tag/" + TAG, "Wrong release URL")
    for data in (latest, release):
        require(data["draft"] is False and data["prerelease"] is False and data["id"] > 0
                and data["tag_name"] == TAG and data["target_commitish"] == a.source, "Not the requested stable release")
        require(data["published_at"] and len(data["assets"]) == 14, "Missing release date or asset")
    for key in ("id", "published_at", "html_url"):
        require(release[key] == latest[key], "Inconsistent latest " + key)
    def inventory(data):
        fields = ("name", "id", "state", "size", "digest", "browser_download_url")
        return sorted(tuple(asset[k] for k in fields) for asset in data["assets"])
    require(inventory(latest) == inventory(release), "Inconsistent latest asset inventory")
    if "tag" in raw and isinstance(raw["tag"], dict):
        require(raw["tag"]["ref"] == tag["ref"] and raw["tag"]["object"]["type"] == "commit"
                and raw["tag"]["object"]["sha"] == a.source, "Tag API and ls-remote disagree")
    write(work / "received/public.json", dict(release=release, latest=latest, tag=tag))
    return release


def bind_apks(a, assets, receipt):
    summary = read(assets / "verification-summary.json")
    review = read(a.review)
    run = summary["buildRunId"]
    require(type(run) is int and run > 0 and str(run) == str(review["ciRunId"]), "Build run mismatch")
    if a.build_run is not None:
        require(run == a.build_run, "Wrong build run")
    require(summary["navigatorPairRequired"] is True and summary["stableSigner"] == CERT
            and summary["installOverNatroVersion"] == "4.1.1"
            and summary["installOverNavigatorVersion"] == "30.3.0 Natro 4.1.1"
            and summary["musicChanged"] is False and summary["helperChanged"] is False, "Release composition")
    for key, minimum in (("pythonTests", 828), ("androidTests", 3507)):
        result = summary[key]
        require(result["tests"] >= minimum and all(result[k] == 0 for k in ("errors", "skipped", "failures")), key)
    pair = read(assets / "map-protected-pair-verification.json")
    require(summary["protectedAreasIpc"]["signedEvidenceSha256"] == digest(assets / "map-protected-pair-verification.json")
            and summary["protectedAreasIpc"]["actualDexPairVerified"] is True, "Wrong signed DEX evidence")
    direct = {x["package"]: x for x in review["apks"]}
    require(len(direct) == len(review["apks"]) == 2, "Wrong number of directly reviewed APKs")
    for app, (filename, package, code, version, old) in TARGETS.items():
        apk, item = assets / filename, direct[package]
        sha, size = digest(apk), apk.stat().st_size
        expected = dict(schema=1, channel="stable", package=package, versionName=version, versionCode=code,
                        certificateSha256=CERT, size=size, sha256=sha, url=URL+"download/"+TAG+"/"+filename)
        require(read(assets / (app+"-update.json")) == expected, "Wrong manifest: " + app)
        require(sha == pair[app+"Sha256"] == summary[app+"SignedSha256"], "Pair mismatch: " + app)
        require(receipt["targets"][app]["zipalign16KiB"] is True, "Missing public zipalign check")
        require(item["file"] == filename and item["previousSha256"] == old and item["signerCount"] == 1
                and all(item[k] == expected[k] for k in ("versionName", "versionCode", "certificateSha256", "size", "sha256"))
                and all(item[k] is True for k in ("signatureV2", "signatureV3", "exactApi28SignatureVerified", "zipalign16KiB")),
                "Wrong independent APK evidence: " + app)
        report = read(assets / ("release-report.json" if app=="natro" else "navigator-release-report.json"))
        require(str(report["ciRunId"]) == str(run) and report.get("signedSha256", report.get("sha256")) == sha,
                "Wrong signed report: " + app)
    return run


def helper(work, name, *args):
    subprocess.run([sys.executable, "-E", "-s", "-B", name, *map(str, args)], cwd=work,
                   env=ENV, check=True, stdout=subprocess.DEVNULL)


def audit(a, work):
    tag = validate_git(a)
    for file, pin in HELPERS.items():
        path = work / file
        path.write_bytes(git(a, "show", a.source + ":tools/release400/verification/" + file))
        require(digest(path) == pin, "Unexpected verifier code: " + file)
    received, signed, out = work / "received", work / "signed", work / "result"
    for directory in (received, signed, out):
        directory.mkdir()
    prepare_artifacts(a, work)
    release = public_inputs(a, tag, work)
    # Compare only the specific reviewed release files. Never stage any signing material.
    for name in (TARGETS["natro"][0], TARGETS["navigator"][0], "verification-summary.json",
                 "map-protected-pair-verification.json", "natro-update.json", "navigator-update.json",
                 "release-report.json", "navigator-release-report.json", "signature-verification.txt",
                 "navigator-signature-verification.txt"):
        stage(a.signed / name, signed / name)
    stage(a.review, signed / DIRECT)
    # The pinned checker verifies both artifact digests and ZIPs before exposing the
    # uploaded files. It checks 14 assets, all 13 checksum entries and the public receipt.
    helper(work, "verify_publisher_archives.py",
           "--root", "received", "--metadata", "received/metadata.json",
           "--public-metadata", "received/public.json", "--signed", "signed", "--notes", a.notes,
           "--output", ARCHIVES, "--publication-output", PUBLIC, "--version", VERSION,
           "--source", a.source, "--tree", a.tree, "--publisher", a.publisher, "--run", a.run,
           "--attempt", a.attempt, "--verified-artifact-name", list(ARTIFACTS)[0],
           "--channel-artifact-name", list(ARTIFACTS)[1])
    assets = received / "verified-release"
    receipt_path = received / "public-channel/public-channel-verification.json"
    receipt = read(receipt_path)
    build = bind_apks(a, assets, receipt)
    asset = next(it for it in release["assets"] if it["name"] == SRC)
    source_meta = dict(releaseId=release["id"], tag=TAG, target=release["target_commitish"],
                       draft=release["draft"], prerelease=release["prerelease"], publishedAt=release["published_at"],
                       tagObject=tag["object"], branch=BRANCH, branchObject=dict(type="commit", sha=a.source),
                       asset=dict(id=asset["id"], name=SRC, size=asset["size"], digest=asset["digest"],
                                  url=asset["browser_download_url"]), anonymousDownload=receipt["anonymousSourceDownload"])
    write(assets / "public-source-metadata.json", source_meta)
    helper(work, "check_public_source.py", "--checkout", a.checkout,
           "--output-directory", "received/verified-release", "--version", VERSION,
           "--source", a.source, "--tree", a.tree, "--expected-release-id", release["id"],
           "--expected-asset-id", asset["id"], "--expected-sha256", asset["digest"].removeprefix("sha256:"))
    report = read(work / PUBLIC)
    report["limits"] = [
        "The saved GitHub API responses and git ls-remote output were supplied to the offline verifier.",
        "The publisher made the anonymous downloads. This verifier checked the receipt against both archives and the local reviewed bytes.",
        "Physical verification on KX11 is pending.",
    ]
    report.update(offlineVerifierSha256=digest(Path(__file__)), latestApiSha256=digest(a.latest),
                  refsSha256=digest(a.refs), buildRunId=build,
                  sourceVerificationSha256=digest(assets / INVENTORY),
                  anonymousReceiptSha256=digest(receipt_path))
    if a.release:
        report["releaseApiSha256"] = digest(a.release)
    write(out / PUBLIC, report)
    for path, name in ((assets / INVENTORY, INVENTORY), (receipt_path, ANON),
                       (work / ARCHIVES, ARCHIVES), (assets / "SHA256SUMS.txt", "channel-SHA256SUMS.txt")):
        shutil.copyfile(path, out / name)
    totals = read(out / INVENTORY)
    require(not a.out.exists(), "Refusing to overwrite reports")
    out.rename(a.out)
    print(json.dumps(dict(status="PASS", releaseId=release["id"], tag=TAG, source=a.source, publisherRun=a.run,
                          buildRun=build, assets=14, checksums=13, gitFiles=totals["files"], output=str(a.out))))


def cli():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    for key in ("checkout", "root", "signed", "notes", "out"):
        p.add_argument("--"+key, type=Path, required=True)
    for key in ("metadata", "latest", "release", "refs", "review"):
        p.add_argument("--"+key, type=Path)
    for key in ("source", "tree", "publisher"):
        p.add_argument("--"+key, required=True)
    p.add_argument("--run", type=int, required=True, help="Publisher Actions run ID")
    p.add_argument("--attempt", type=int, default=1)
    p.add_argument("--build-run", type=int, help="Optional additional expected build run ID")
    a = p.parse_args()
    for key, path in (("metadata", a.root/"metadata.json"), ("latest", a.root/"latest.json"),
                      ("refs", a.root/"refs.txt"), ("review", a.signed/DIRECT)):
        if getattr(a, key) is None:
            setattr(a, key, path)
    for key, path in vars(a).items():
        if isinstance(path, Path):
            setattr(a, key, path.absolute())
    require(not os.path.lexists(a.out) and a.out.parent.is_dir(), "Choose a new --out below an existing directory")
    require(not a.out.resolve().is_relative_to(a.checkout.resolve()), "Output must stay outside the checkout")
    with tempfile.TemporaryDirectory(prefix=".audit412-", dir=a.out.parent) as tmp:
        audit(a, Path(tmp))


if __name__ == "__main__":
    cli()
