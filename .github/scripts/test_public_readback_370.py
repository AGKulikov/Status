"""Exercise real three-app updater selection/readback, with deterministic fake HTTP/SDK boundaries."""
import contextlib
import hashlib
import importlib.util
import json
from pathlib import Path
import tempfile
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("readback370", Path(__file__).with_name("read_back_public_351.py"))
rb = importlib.util.module_from_spec(spec)
spec.loader.exec_module(rb)
SOURCE = "a" * 40


def exercise(mutation=None):
    targets = rb.targets_for("3.7.0")
    data = {}
    releases = []
    for i, tag in enumerate(("natro-v3.7.0", "natro-music-v8"), 1):
        releases.append(dict(id=i, tag_name=tag, target_commitish=SOURCE, draft=False,
                             prerelease=False, published_at="2026-12-05T00:00:00Z",
                             html_url=rb.WEB + "/tag/" + tag, assets=[]))
        data[rb.REPO_API + "/git/ref/tags/" + tag] = json.dumps(dict(
            ref="refs/tags/" + tag, object=dict(type="commit", sha=SOURCE))).encode()
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        for app, (package, code, version, apk, report, _) in targets.items():
            tag = rb.target_tag(app, "3.7.0")
            release = next(r for r in releases if r["tag_name"] == tag)
            body = (app + " synthetic APK boundary").encode()
            digest = hashlib.sha256(body).hexdigest()
            manifest = dict(schema=1, channel="stable", package=package, versionCode=code,
                            versionName=version, certificateSha256=rb.CERT, sha256=digest,
                            size=len(body), url=f"{rb.WEB}/download/{tag}/{apk}")
            report_body = dict(sourceCommit=SOURCE, certificateSha256=rb.CERT, sha256=digest)
            for name, raw in ((app + "-update.json", json.dumps(manifest).encode()),
                              (report, json.dumps(report_body).encode()), (apk, body)):
                url = f"{rb.WEB}/download/{tag}/{name}"
                data[url] = raw
                release["assets"].append(dict(id=100 + sum(len(r["assets"]) for r in releases),
                    name=name, state="uploaded", size=len(raw), digest="sha256:" + hashlib.sha256(raw).hexdigest(),
                    browser_download_url=url))
                (root / name).write_bytes(raw)
                if app != "music":
                    data[f"{rb.WEB}/latest/download/{name}"] = raw
        if mutation:
            mutation(releases, data)
        data[rb.API + "/latest"] = json.dumps(releases[0]).encode()
        data[rb.API + "?per_page=100"] = json.dumps(releases).encode()
        class Page:
            status = 200
            def geturl(self):
                return releases[0]["html_url"]
        def small(url, limit=65536):
            return data[url]
        def download(url, path, size, digest):
            body = data[url]
            assert len(body) == size and hashlib.sha256(body).hexdigest() == digest
            path.write_bytes(body)
            return size, digest
        def sdk(cmd, text):
            if Path(cmd[0]).name == "apksigner":
                return (f"Signer #1 certificate SHA-256 digest: {rb.CERT}\n"
                        "Verified using v3 scheme (APK Signature Scheme v3): true\n"
                        "Verified using v2 scheme (APK Signature Scheme v2): true\n")
            app = next(v for v in targets.values() if v[3] == Path(cmd[-1]).name)
            return f"package: name='{app[0]}' versionCode='{app[1]}' versionName='{app[2]}'\nsdkVersion:'28'\n"
        with patch.object(rb, "small", small), patch.object(rb, "retry", lambda action, **kw: action()), \
             patch.object(rb, "open_url", lambda url: contextlib.nullcontext(Page())), \
             patch.object(rb, "get_apk", download), patch.object(rb.subprocess, "check_output", sdk):
            return rb.verify(root, root, SOURCE, "3.7.0")


result = exercise()
assert set(result["targets"]) == {"natro", "navigator", "music"}
assert result["targets"]["music"]["apkUrl"].endswith("/natro-music-v8/Yandex-Music-2026.10.2-Natro-8-signed.apk")
cases = [
    ("missing Music manifest", lambda releases, data: releases[1]["assets"].__setitem__(slice(None),
         [a for a in releases[1]["assets"] if a["name"] != "music-update.json"])),
    ("wrong Music source", lambda releases, data: releases[1].update(target_commitish="b" * 40)),
    ("wrong Music tag", lambda releases, data: releases[1].update(tag_name="natro-music-v4")),
    ("wrong Music asset digest", lambda releases, data: next(a for a in releases[1]["assets"]
         if a["name"].endswith(".apk")).update(digest="sha256:" + "0" * 64)),
]
for name, mutation in cases:
    try:
        exercise(mutation)
    except (ValueError, KeyError):
        pass
    else:
        raise AssertionError("Unsafe Music readback accepted: " + name)
print("Public three-app readback: 1 complete result, 4 rejected Music mutations PASS")
