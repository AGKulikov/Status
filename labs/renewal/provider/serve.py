"""Single-user Natro Test bridge. Bind only to loopback behind a private TLS proxy."""
import argparse
import math
import os
import plistlib
import re
import secrets
import selectors
import signal
import socketserver
import stat
import subprocess
import sys
import time

APP = "ru.natro.installtest"
ROUTE = b"/v1/natro-test"
MAX_PROFILE = 1024 * 1024
MAX_HEAD = 8192
HEADER_TIMEOUT = 4
EXPORT_TIMEOUT = 45
WRITE_TIMEOUT = 5
COOLDOWN = 10
KEY = re.compile(rb"[0-9a-f]{32}")
TEAM = re.compile(r"[A-Z0-9]{10}")


def require(ok):
    if not ok:
        raise ValueError("rejected")


def init_key(path):
    # Never replace a configured key, follow a symlink, or echo the secret.
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, "wb") as dest:
        os.fchmod(fd, 0o600)
        dest.write(secrets.token_hex(16).encode("ascii") + b"\n")


def read_key(path):
    fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    with os.fdopen(fd, "rb") as src:
        attrs = os.fstat(fd)
        require(stat.S_ISREG(attrs.st_mode) and attrs.st_uid == os.geteuid()
                and stat.S_IMODE(attrs.st_mode) == 0o600 and attrs.st_nlink == 1)
        value = src.read(34).removesuffix(b"\n")
        require(KEY.fullmatch(value))
        return value


def remaining(end):
    seconds = end - time.monotonic()
    if seconds <= 0:
        raise TimeoutError()
    return seconds


def export(command):
    """Drain stdout incrementally. The same deadline covers EOF and process exit."""
    end = time.monotonic() + EXPORT_TIMEOUT
    with subprocess.Popen(command, shell=False, start_new_session=True,
                          stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                          stderr=subprocess.DEVNULL) as proc:
        try:
            data = bytearray()
            with selectors.DefaultSelector() as selector:
                selector.register(proc.stdout, selectors.EVENT_READ)
                while True:
                    if not selector.select(remaining(end)):
                        raise TimeoutError()
                    part = os.read(proc.stdout.fileno(), min(65536, MAX_PROFILE + 1 - len(data)))
                    if not part:
                        break
                    data.extend(part)
                    require(len(data) <= MAX_PROFILE)
            require(proc.wait(timeout=remaining(end)) == 0 and len(data) >= 2)
            return bytes(data)
        finally:
            # On timeout or overflow do not leave the exporter or a child
            # still holding the output pipe. The exporter must not daemonize.
            if proc.returncode is None:
                try:
                    os.killpg(proc.pid, signal.SIGKILL)
                except ProcessLookupError:
                    pass


def cms_payload(raw):
    """Read the XML from CMS SignedData eContent, never arbitrary strings in a cert.
    The client, not this routing check, authenticates both profile signatures.
    """
    require(2 <= len(raw) <= MAX_PROFILE)
    nodes = 0

    def item(pos, end, depth):
        nonlocal nodes
        nodes += 1
        require(nodes <= 4096 and depth <= 32 and pos + 2 <= end)
        tag, size = raw[pos:pos + 2]
        pos += 2
        require(tag != 0 and tag & 31 != 31)
        indefinite = size == 128
        if size > 128:
            width = size - 128
            require(width <= 4 and pos + width <= end)
            size = int.from_bytes(raw[pos:pos + width], "big")
            pos += width
        stop = end if indefinite else pos + size
        require(stop <= end)
        if not tag & 32:
            require(not indefinite)
            return (tag, raw[pos:stop]), stop
        children = []
        while pos < stop:
            if indefinite and raw[pos:pos + 2] == b"\0\0":
                require(pos + 2 <= stop)
                return (tag, children), pos + 2
            child, pos = item(pos, stop, depth + 1)
            children.append(child)
        require(not indefinite)
        return (tag, children), pos

    def octets(node):
        tag, data = node
        if tag == 4:
            yield data
        else:
            require(tag == 0x24)
            for child in data:
                yield from octets(child)

    (tag, outer), end = item(0, len(raw), 0)
    require(end == len(raw) and tag == 0x30 and len(outer) == 2)
    require(outer[0] == (6, bytes.fromhex("2a864886f70d010702")))
    wrapper, content = outer[1]
    require(wrapper == 0xA0 and len(content) == 1)
    sequence, signed = content[0]
    require(sequence == 0x30 and len(signed) >= 4)
    require([t for t, _ in signed[:3]] == [2, 0x31, 0x30] and signed[1][1])
    require([t for t, _ in signed[3:-1]] in ([], [0xA0], [0xA1], [0xA0, 0xA1]))
    require(signed[-1][0] == 0x31 and signed[-1][1])
    info = signed[2][1]
    require(len(info) == 2 and info[0] == (6, bytes.fromhex("2a864886f70d010701")))
    require(info[1][0] == 0xA0 and len(info[1][1]) == 1)
    return b"".join(octets(info[1][1][0]))


class UniqueDict(dict):
    def __setitem__(self, key, value):
        require(key not in self)
        super().__setitem__(key, value)


def check_target(raw, team, bundle):
    """Reject a misconfigured exporter before returning its output to the client."""
    require(TEAM.fullmatch(team) and bundle in (APP, APP + "." + team))
    xml = cms_payload(raw)
    require(b"<!ENTITY" not in xml and b"\0" not in xml)
    profile = plistlib.loads(xml, fmt=plistlib.FMT_XML, dict_type=UniqueDict)
    require(profile["TeamIdentifier"] == [team])
    prefixes = profile["ApplicationIdentifierPrefix"]
    require(isinstance(prefixes, list) and len(prefixes) == 1 and TEAM.fullmatch(prefixes[0]))
    require(isinstance(profile["Platform"], list) and "iOS" in profile["Platform"])
    require(profile.get("ProvisionsAllDevices", False) is False)
    ent = profile["Entitlements"]
    require(ent["application-identifier"] == prefixes[0] + "." + bundle)
    require(ent["com.apple.developer.team-identifier"] == team)
    require(ent["get-task-allow"] is True and ent.get("beta-reports-active", False) is False)


def authorize(sock, key):
    """Small fixed HTTP/1.x request behind the TLS proxy. No reading a body or pipelining."""
    deadline = time.monotonic() + HEADER_TIMEOUT
    data = bytearray()
    while b"\r\n\r\n" not in data:
        sock.settimeout(remaining(deadline))
        require(len(data) < MAX_HEAD)
        part = sock.recv(MAX_HEAD - len(data))
        require(part)
        data.extend(part)
    require(data.index(b"\r\n\r\n") == len(data) - 4)
    request, *lines = bytes(data[:-4]).split(b"\r\n")
    require(request in (b"POST " + ROUTE + b" HTTP/1.0", b"POST " + ROUTE + b" HTTP/1.1"))
    require(len(lines) <= 48)
    headers = {}
    for line in lines:
        name, sep, value = line.partition(b":")
        name = name.lower()
        require(sep and re.fullmatch(rb"[a-z0-9-]+", name) and name not in headers)
        require(re.fullmatch(rb"[\t -~]*", value))
        headers[name] = value.strip(b" \t")
    require(not headers.keys() & {b"transfer-encoding", b"expect", b"upgrade", b"content-encoding"})
    require(headers.get(b"host") and headers.get(b"content-length") == b"0")
    require(secrets.compare_digest(headers.get(b"authorization", b""), b"Bearer " + key))


class Handler(socketserver.BaseRequestHandler):
    def handle(self):
        service = self.server
        try:
            authorize(self.request, service.key)
        except (ValueError, OSError):
            self.reply("401 Unauthorized", extra='WWW-Authenticate: Bearer\r\n')
            return
        wait = service.next_allowed - time.monotonic()
        if wait > 0:
            self.reply("429 Too Many Requests", extra=f"Retry-After: {math.ceil(wait)}\r\n")
            return
        try:
            profile = export(service.command)
            check_target(profile, service.team, service.bundle)
        except Exception:
            # Do not disclose provider errors, command arguments or parser details.
            self.reply("503 Service Unavailable")
            return
        finally:
            service.next_allowed = time.monotonic() + COOLDOWN
        self.reply("200 OK", profile)

    def reply(self, status, data=b"", extra=""):
        if data:
            extra += "Content-Type: application/octet-stream\r\n"
        head = (f"HTTP/1.1 {status}\r\nConnection: close\r\n"
                f"Cache-Control: no-store, private\r\nContent-Length: {len(data)}\r\n"
                f"{extra}\r\n")
        self.request.settimeout(WRITE_TIMEOUT)
        self.request.sendall(head.encode("ascii") + data)


class Provider(socketserver.TCPServer):
    # One process per installation and at most one exporter at any instant.
    request_queue_size = 1
    allow_reuse_address = True

    def __init__(self, port, key, team, bundle, command):
        require(KEY.fullmatch(key) and TEAM.fullmatch(team))
        require(bundle in (APP, APP + "." + team))
        require(command and os.path.isabs(command[0]))
        self.key, self.team, self.bundle = key, team, bundle
        self.command = tuple(command)
        self.next_allowed = 0
        super().__init__(("127.0.0.1", port), Handler)

    def handle_error(self, request, client_address):
        # Suppress socketserver tracebacks even on a disconnect.
        pass


class Arguments(argparse.ArgumentParser):
    def error(self, message):
        super().error("invalid provider configuration")


def main():
    parser = Arguments()
    actions = parser.add_subparsers(dest="action", required=True)
    init = actions.add_parser("init")
    serve = actions.add_parser("serve")
    for sub in (init, serve):
        sub.add_argument("--key-file", required=True)
    serve.add_argument("--team", required=True)
    serve.add_argument("--bundle", required=True)
    serve.add_argument("--port", type=int, default=8765)
    serve.add_argument("command", nargs=argparse.REMAINDER)
    args = parser.parse_args()
    try:
        require(os.name == "posix")
        os.umask(0o077)
        if args.action == "init":
            init_key(args.key_file)
            return
        require(1 <= args.port <= 65535 and args.command[:1] == ["--"])
        signal.signal(signal.SIGTERM, lambda *_: sys.exit(0))
        with Provider(args.port, read_key(args.key_file), args.team, args.bundle,
                      args.command[1:]) as server:
            server.serve_forever()
    except KeyboardInterrupt:
        return
    except Exception:
        parser.error("invalid provider configuration")


if __name__ == "__main__":
    main()
