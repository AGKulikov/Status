"""No Apple, real devices, signing material or external network required."""
import contextlib
from concurrent.futures import ThreadPoolExecutor
import http.client
from pathlib import Path
import plistlib
import secrets
import socket
import stat
import subprocess
import sys
import tempfile
import threading
import time
import unittest
from unittest.mock import patch

if __package__:
    from . import serve
else:
    import serve

TEAM = "ABCDE12345"
BUNDLE = serve.APP + "." + TEAM


def tlv(tag, *parts):
    contents = b"".join(parts)
    size = len(contents)
    length = bytes([size]) if size < 128 else b"\x84" + size.to_bytes(4, "big")
    return bytes([tag]) + length + contents


def fields(bundle=BUNDLE):
    return {
        "TeamIdentifier": [TEAM], "ApplicationIdentifierPrefix": [TEAM],
        "Platform": ["iOS"],
        "Entitlements": {
            "application-identifier": TEAM + "." + bundle,
            "com.apple.developer.team-identifier": TEAM,
            "get-task-allow": True,
        },
    }


def envelope(xml, split=False, decoy=b""):
    # Synthetic CMS structure for the routing check only. No valid signature.
    payload = tlv(4, xml)
    if split:
        payload = tlv(0x24, tlv(4, xml[:100]), tlv(4, xml[100:]))
    inner = tlv(0x30, tlv(6, bytes.fromhex("2a864886f70d010701")), tlv(0xa0, payload))
    cert = tlv(0xa0, tlv(4, decoy)) if decoy else b""
    placeholder = tlv(0x31, tlv(0x30))
    signed = tlv(0x30, tlv(2, b"\1"), placeholder, inner, cert, placeholder)
    body = tlv(6, bytes.fromhex("2a864886f70d010702")) + tlv(0xa0, signed)
    return b"\x30\x80" + body + b"\0\0" if split else tlv(0x30, body)


XML = plistlib.dumps(fields())
GOOD = envelope(XML)
FAKE = """
import os, sys, time
from pathlib import Path
mode, path = sys.argv[1:]
print('sensitive diagnostics', file=sys.stderr)
if mode in ('slow', 'closed'):
    if mode == 'closed':
        os.close(1)
    time.sleep(12)
elif mode == 'huge':
    sys.stdout.buffer.write(b'x' * 1048577)
elif mode == 'short':
    sys.stdout.buffer.write(b'x')
else:
    sys.stdout.buffer.write(Path(path).read_bytes())
if mode == 'refuse':
    sys.exit(3)
"""


class ProviderTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.key = secrets.token_hex(16).encode("ascii")
        self.fake = self.root / "fake.py"
        self.fake.write_text(FAKE)
        self.source = self.root / "profile"
        self.source.write_bytes(GOOD)

    def command(self, mode):
        return [sys.executable, "-B", str(self.fake), mode, str(self.source)]

    @contextlib.contextmanager
    def server(self, mode="ok"):
        with serve.Provider(0, self.key, TEAM, BUNDLE, self.command(mode)) as server:
            thread = threading.Thread(target=server.serve_forever, args=(0.01,), daemon=True)
            thread.start()
            try:
                self.assertEqual(server.server_address[0], "127.0.0.1")
                yield server
            finally:
                server.shutdown()
                thread.join(2)
                self.assertFalse(thread.is_alive())

    def post(self, server, token=None):
        con = http.client.HTTPConnection(*server.server_address, timeout=3)
        try:
            key = self.key if token is None else token
            con.request("POST", "/v1/natro-test", b"", {"Authorization": b"Bearer " + key})
            response = con.getresponse()
            body = response.read()
            self.assertEqual(response.getheader("Content-Length"), str(len(body)))
            self.assertIn("no-store", response.getheader("Cache-Control"))
            self.assertIsNone(response.getheader("Location"))
            return response.status, dict(response.getheaders()), body
        finally:
            con.close()

    def test_key_init(self):
        path = self.root / "key"
        args = [sys.executable, "-B", serve.__file__, "init", "--key-file", str(path)]
        result = subprocess.run(args, capture_output=True, check=True)
        self.assertFalse(result.stdout or result.stderr)
        self.assertEqual(stat.S_IMODE(path.stat().st_mode), 0o600)
        key = serve.read_key(path)
        self.assertTrue(serve.KEY.fullmatch(key))
        with self.assertRaises(FileExistsError):
            serve.init_key(path)
        self.assertTrue(secrets.compare_digest(key, serve.read_key(path)))
        link = self.root / "alias"
        link.symlink_to(path)
        with self.assertRaises(OSError):
            serve.read_key(link)
        path.chmod(0o644)
        with self.assertRaises(ValueError):
            serve.read_key(path)
        path.chmod(0o600)
        for value in [b"A" * 32, b"a" * 33, b"a" * 31, b"a" * 32 + b"\n\n"]:
            path.write_bytes(value)
            with self.assertRaises(ValueError):
                serve.read_key(path)

    def test_reject_bad_configuration(self):
        for team, bundle, cmd in [
            (TEAM, "ru.natro.kx11ancshelper", self.command("ok")),
            (TEAM, serve.APP + ".BBBBB00000", self.command("ok")),
            ("short", serve.APP, self.command("ok")),
            (TEAM, BUNDLE, ["python3"]),
            (TEAM, BUNDLE, []),
        ]:
            with self.assertRaises(ValueError):
                serve.Provider(0, self.key, team, bundle, cmd)

    def test_success_then_cooldown(self):
        with self.server() as srv:
            code, headers, data = self.post(srv)
            self.assertEqual(code, 200)
            self.assertEqual(headers["Content-Type"], "application/octet-stream")
            self.assertEqual(data, GOOD)
            code, headers, data = self.post(srv)
            self.assertEqual((code, data), (429, b""))
            self.assertGreaterEqual(int(headers["Retry-After"]), 9)
            self.assertEqual(self.post(srv, b"invalid")[0], 401)

    def test_parallel_requests_one_export(self):
        entered, finish = threading.Event(), threading.Event()

        def wait_once(_):
            entered.set()
            if not finish.wait(2):
                raise TimeoutError()
            return GOOD

        with patch.object(serve, "export", side_effect=wait_once) as export, self.server() as srv:
            with ThreadPoolExecutor(max_workers=1) as pool:
                first = pool.submit(self.post, srv)
                self.assertTrue(entered.wait(1))
                with contextlib.closing(http.client.HTTPConnection(*srv.server_address, timeout=3)) as second:
                    second.request("POST", "/v1/natro-test", b"",
                                   {"Authorization": b"Bearer " + self.key})
                    finish.set()
                    self.assertEqual(first.result(timeout=2)[0], 200)
                    self.assertEqual(second.getresponse().status, 429)
                export.assert_called_once()

    def test_bad_requests_do_not_invoke_exporter(self):
        request = (b"POST /v1/natro-test HTTP/1.1\r\nHost: private\r\n"
                   b"Authorization: Bearer " + self.key + b"\r\nContent-Length: 0\r\n")
        with patch.object(serve, "export") as export, self.server() as srv:
            for bad in [
                request.replace(b"POST", b"GET"),
                request.replace(b"test ", b"test?x=1 "),
                request.replace(b"Bearer ", b"Basic "),
                request.replace(self.key, secrets.token_hex(16).encode()),
                request.replace(b"Content-Length: 0\r\n", b""),
                request.replace(b"Length: 0", b"Length: 1"),
                request + b"content-length: 0\r\n",
                request + b"AUTHORIZATION: Bearer " + self.key + b"\r\n",
                request + b"Transfer-Encoding: chunked\r\n",
                request + b"X-Pad: " + b"0" * 8192 + b"\r\n",
            ]:
                with socket.create_connection(srv.server_address, timeout=2) as sock:
                    sock.sendall(bad + b"\r\n")
                    self.assertTrue(sock.recv(256).startswith(b"HTTP/1.1 401 "))
            export.assert_not_called()

    def test_header_deadline(self):
        with patch.object(serve, "HEADER_TIMEOUT", 0.1), self.server() as srv:
            with socket.create_connection(srv.server_address, timeout=2) as sock:
                sock.sendall(b"POST ")
                self.assertTrue(sock.recv(256).startswith(b"HTTP/1.1 401 "))

    def test_failed_export(self):
        for mode in ("refuse", "huge", "short"):
            with self.subTest(mode=mode), self.server(mode) as srv:
                code, _, data = self.post(srv)
                self.assertEqual((code, data), (503, b""))
                self.assertEqual(self.post(srv)[0], 429)
        with self.assertRaises(ValueError):
            serve.export(self.command("huge"))

    def test_timeouts_include_exit_after_eof(self):
        with patch.object(serve, "EXPORT_TIMEOUT", 0.2):
            for mode in ("slow", "closed"):
                with self.subTest(mode=mode), self.server(mode) as srv:
                    start = time.monotonic()
                    code, _, data = self.post(srv)
                    self.assertEqual((code, data), (503, b""))
                    self.assertLess(time.monotonic() - start, 2.5)

    def test_unrelated_profile_not_returned(self):
        self.source.write_bytes(envelope(plistlib.dumps(fields("ru.natro.kx11ancshelper")),
                                         decoy=XML))
        with self.server() as srv:
            code, _, data = self.post(srv)
            self.assertEqual((code, data), (503, b""))

    def test_metadata(self):
        serve.check_target(envelope(XML, split=True), TEAM, BUNDLE)
        serve.check_target(envelope(plistlib.dumps(fields(serve.APP))), TEAM, serve.APP)
        for field, value in [
            ("TeamIdentifier", ["Z" * 10]), ("ApplicationIdentifierPrefix", ["X" * 10]),
            ("Platform", ["macOS"]), ("ProvisionsAllDevices", True),
            ("com.apple.developer.team-identifier", "X" * 10), ("get-task-allow", False),
            ("beta-reports-active", True), ("application-identifier", TEAM + ".*"),
            ("application-identifier", TEAM + "." + serve.APP),
        ]:
            profile = fields()
            target = profile if field in profile or field == "ProvisionsAllDevices" else profile["Entitlements"]
            target[field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                serve.check_target(envelope(plistlib.dumps(profile)), TEAM, BUNDLE)

    def test_reject_corrupt_envelope(self):
        dup = XML.replace(b"<dict>", b"<dict><key>Platform</key><true/>", 1)
        for bad in [GOOD[:-1], GOOD + b"junk", XML, envelope(dup), b"\x30\x80" * 33 + GOOD]:
            with self.assertRaises(ValueError):
                serve.check_target(bad, TEAM, BUNDLE)


if __name__ == "__main__":
    unittest.main()
