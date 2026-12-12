"""Reproduce the de-identified update-session control (not 1,000 field trials).

python3 -B field.py /local/archive/directory > control.tsv
diff -u field.tsv control.tsv

Offsets use PACKAGE_REPLACED_RECEIVED, except *_delay_ms (callback's elapsedMs)
and retry_gap_ms (next observed request start minus the first logged 133 reply).
NA means missing in the available records or not applicable. A first observed
request need not have been the first actual request. No system status is imputed.
"""
import contextlib
import csv
from pathlib import Path
import sys
import re

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "address"))
from dec_rpa import CALLBACK, is_update, load, val, version


def summarize(rows):
    def marker(name):
        return next((t for _, t, _, kind, message in rows
                     if kind == "ancs-startup" and message.startswith("event=" + name + ",")), None)

    origin = marker("PACKAGE_REPLACED_RECEIVED")
    first = next(m for _, _, _, k, m in rows if k == "connection" and "acl=" in m)
    if (val(first, "hfp"), val(first, "gatt")) != ("true", "false"):
        raise ValueError("unexpected initial app-local profile snapshot")

    def token(message):
        return re.search(r"\bepoch=([^, ]+)", message)[1], val(message, "listener_session")

    pending = None
    attempts = []
    replies = []
    for _, t, _, kind, msg in rows:
        if kind != "v2-platform" or t < origin:
            continue
        if "detail=connect_gatt returned=wrapper, autoConnect=false" in msg:
            if pending is not None:
                raise ValueError("two overlapping requests")
            start = int(val(msg, "attempt_started_elapsed_ms"))
            attempts.append(start)
            pending = (start, token(msg))
        match = CALLBACK.search(msg)
        if not match:
            continue
        delay, status, state = map(int, match.groups())
        if pending is None and state == 0 and status != 133:
            continue  # Later disconnection after a successful opening.
        if pending is None or (status, state) not in ((0, 2), (133, 0)):
            raise ValueError("unexpected connection outcome")
        start, ref = pending
        if ref != token(msg) or not 0 <= t - start - delay <= 50:
            raise ValueError("request and callback disagree")
        replies.append((len(attempts), t, delay, status))
        pending = None

    _, event, delay, status = replies[0]
    connected = next(((number, t - origin) for number, t, _, code in replies
                      if code == 0), (None, None))
    retry = attempts[1] - event if status == 133 and len(attempts) > 1 else None
    ready = marker("DELIVERY_READY")
    return (version(rows), attempts[0] - origin, status, delay, retry, *connected,
            ready - origin if ready is not None else None)


if __name__ == "__main__":
    with contextlib.redirect_stdout(sys.stderr):
        sessions = load(sys.argv[1])
    updates = sorted(summarize(z) for z in sessions if is_update(z))
    writer = csv.writer(sys.stdout, delimiter="\t", lineterminator="\n")
    writer.writerow(("version", "first_start_ms", "first_status", "first_delay_ms",
                     "retry_gap_ms", "first_connected_attempt", "first_connected_ms",
                     "first_delivery_ready_ms"))
    for row in updates:
        writer.writerow("NA" if value is None else value for value in row)
