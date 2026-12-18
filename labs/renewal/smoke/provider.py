"""Loopback-only Provider / ProfileSource integration. POSIX, Python 3.9+, JDK 17/21, OpenSSL."""
from contextlib import contextmanager, redirect_stderr, redirect_stdout
from hashlib import sha256
from io import StringIO
from pathlib import Path
import secrets
import socket
import socketserver
import ssl
from subprocess import DEVNULL, run
import sys
from tempfile import TemporaryDirectory
from threading import Thread

from transaction import fixtures, ROOT, TEAM, DEVICE

sys.path.insert(0, str(ROOT / "provider"))
import serve


# The exporter knows only hashes of the random keys. Check its actual arguments,
# environment and standard input without writing any of those values to disk.
EXPORT = r"""
import os, re, sys
from hashlib import sha256
from pathlib import Path
tmp = Path(sys.argv[1])
hashes = (tmp / 'hashes').read_text().splitlines()
values = [os.fsencode(a) for a in sys.argv] + list(os.environb) + list(os.environb.values())
values.append(sys.stdin.buffer.read())
leak = any(sha256(key).hexdigest() in hashes for value in values
           for key in re.findall(rb'(?=([a-f0-9]{32}))', value))
with (tmp / 'calls').open('ab') as dest:
    dest.write(b'!' if leak else b'+')
if leak:
    sys.exit(1)
sys.stdout.buffer.write((tmp / 'dual-fresh').read_bytes())
"""


def check(ok):
    if not ok:
        raise AssertionError("loopback provider integration check failed")


def headers(sock):
    data = bytearray()
    while b"\r\n\r\n" not in data:
        check(len(data) < serve.MAX_HEAD)
        part = sock.recv(serve.MAX_HEAD - len(data))
        check(part)
        data.extend(part)
    check(data.endswith(b"\r\n\r\n"))
    return bytes(data)


class Tunnel(socketserver.BaseRequestHandler):
    """Terminate TLS locally, then pass the exact HTTP bytes to serve.Provider."""
    def handle(self):
        lab = self.server
        self.request.settimeout(5)
        connect = headers(self.request)
        check(all(k not in connect for k in lab.keys) and b"authorization:" not in connect.lower())
        method, target, version = connect.split(b"\r\n", 1)[0].split()
        check(method == b"CONNECT" and version.startswith(b"HTTP/1."))
        check(target in (b"renewal.test:443", b"mismatch.test:443"))
        lab.targets.append(target)
        self.request.sendall(b"HTTP/1.1 200 Connection Established\r\n\r\n")
        try:
            client = lab.tls.wrap_socket(self.request, server_side=True)
        except ssl.SSLError:
            check(target == b"mismatch.test:443")
            return
        with client:
            if target == b"mismatch.test:443":
                # Some JVMs check the name immediately after TLS negotiation.
                try:
                    check(client.recv(1) == b"")
                except (ssl.SSLError, ConnectionResetError):
                    pass
                return
            request = headers(client)
            check(request.startswith(b"POST /v1/natro-test HTTP/1.1\r\n"))
            expected = lab.keys[1] if not lab.statuses else lab.keys[0]
            check(b"\r\nauthorization: bearer " + expected + b"\r\n" in request.lower())
            check(sum(request.count(k) for k in lab.keys) == 1)
            with socket.create_connection(lab.backend, timeout=5) as http:
                http.sendall(request)
                with http.makefile("rb") as stream:
                    response = stream.read(serve.MAX_HEAD + serve.MAX_PROFILE + 1)
            check(all(k not in response for k in lab.keys))
            lab.statuses.append(response.split(b" ", 2)[1])
            client.sendall(response)


@contextmanager
def running(server):
    check(server.server_address[0] == "127.0.0.1")
    thread = Thread(target=server.serve_forever, args=(0.02,), daemon=True)
    thread.start()
    try:
        yield
    finally:
        server.shutdown()
        thread.join(3)
        check(not thread.is_alive())


def prepare(tmp):
    run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "1",
         "-subj", "/CN=renewal.test", "-addext", "subjectAltName=DNS:renewal.test",
         "-keyout", "tls.key", "-out", "tls.crt"], cwd=tmp, check=True, stderr=DEVNULL)
    run(["keytool", "-importcert", "-noprompt", "-file", "tls.crt", "-storetype", "PKCS12",
         "-keystore", "temporary.p12", "-storepass", "fixture"], cwd=tmp, check=True, stderr=DEVNULL)
    (tmp / "hosts").write_text("127.0.0.1 localhost renewal.test mismatch.test\n")
    tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    tls.load_cert_chain(tmp / "tls.crt", tmp / "tls.key")
    sources = ["Profiles", "Inventory", "ProfileSignature", "ProfilePolicy", "ProfileDer",
               "Trial", "ProfileSource"]
    run(["javac", "-encoding", "UTF-8", "-source", "8", "-target", "8", "-Xlint:-options",
         "-proc:none", "-d", str(tmp), *["src/" + s + ".java" for s in sources],
         "smoke/ProviderTest.java"], cwd=ROOT, check=True)
    return tls


def test(tmp):
    now = fixtures(tmp)
    tls = prepare(tmp)
    serve.init_key(tmp / "source.key")
    keys = (serve.read_key(tmp / "source.key"), secrets.token_hex(16).encode("ascii"))
    (tmp / "hashes").write_text("\n".join(sha256(k).hexdigest() for k in keys))
    command = [sys.executable, "-I", "-B", "-c", EXPORT, str(tmp)]
    logs = StringIO()
    with serve.Provider(0, keys[0], TEAM, serve.APP + "." + TEAM, command) as service, \
            socketserver.TCPServer(("127.0.0.1", 0), Tunnel) as proxy:
        proxy.backend, proxy.tls, proxy.keys = service.server_address, tls, keys
        proxy.targets, proxy.statuses = [], []
        # CONNECT preserves the production URL and hostname verification on an
        # unprivileged, ephemeral port. The JVM has a private loopback hosts file.
        with redirect_stdout(logs), redirect_stderr(logs), running(service), running(proxy):
            client = run(["java", "-cp", str(tmp), "-Djdk.net.hosts.file=" + str(tmp / "hosts"),
                          "-Dhttps.proxyHost=127.0.0.1", "-Dhttps.proxyPort=" + str(proxy.server_address[1]),
                          "-Dhttp.nonProxyHosts=", "-Djavax.net.ssl.trustStore=temporary.p12",
                          "-Djavax.net.ssl.trustStorePassword=fixture", "ru.natro.renewallab.ProviderTest",
                          now, TEAM, DEVICE], input=b"\n".join(keys) + b"\n", cwd=tmp,
                         capture_output=True, timeout=35)
    output = logs.getvalue().encode() + client.stdout + client.stderr
    check(all(k not in output for k in keys))
    check(not logs.getvalue() and client.returncode == 0)
    check(proxy.targets == [b"mismatch.test:443"] + [b"renewal.test:443"] * 3)
    check(proxy.statuses == [b"401", b"200", b"429"])
    check((tmp / "calls").read_bytes() == b"+")


if __name__ == "__main__":
    with TemporaryDirectory(prefix="renewal-provider-") as directory:
        test(Path(directory))
    print("ProviderTest: loopback TLS, hostname rejection, 401/200/429, one export, "
          "no token forwarded, dual CMS verified, tampering rejected")
