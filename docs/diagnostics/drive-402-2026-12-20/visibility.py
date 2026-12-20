"""Check the recorded 4.0.2 trip without copying content or personal data into the report."""
from datetime import datetime, timedelta, timezone
from hashlib import sha256
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile

MSK = timezone(timedelta(hours=3))
TRACE = "b3fde190e966e95d25c330e9b68e7ee183d53208de749c60caa3442abdc15928"


def rows(data, session):
    for number, line in enumerate(data.decode("utf-8").splitlines(), 1):
        wall, elapsed, level, component, details = line.split("\t", 4)
        if not details.startswith(f"session={session}, "):
            continue
        stamp = datetime.fromtimestamp(int(wall) / 1000, MSK).strftime("%H:%M:%S.%f")[:-3]
        yield number, stamp, int(elapsed), component, details


def intervals(ops):
    last, start = None, None
    for number, stamp, elapsed, component, details in ops:
        if component != "maneuver-consumer" or "target=HUD stage=VISIBILITY " not in details:
            continue
        assert "suppressed_transitions=0 " in details
        shown = " visible=true " in details
        if last == shown:
            continue
        if last is True and not shown:
            start = number, stamp, elapsed
        elif shown and start:
            yield start, (number, stamp, elapsed)
            start = None
        last = shown
    assert last and not start


def check(path):
    if sha256(path.read_bytes()).hexdigest() != TRACE:
        raise ValueError("This replay expects the specific 20 December trip archive.")
    with ZipFile(path) as bundle:
        assert bundle.testzip() is None
        manifest = json.loads(bundle.read("manifest.json"))
        included = [item for item in manifest["channels"] if item["state"] == "present"]
        assert len(included) == 12
        for item in included:
            data = bundle.read(item["name"])
            assert len(data) == item["bytes"] and sha256(data).hexdigest() == item["sha256"]
        gaps = list(intervals(rows(bundle.read("operations.log"), manifest["session"])))
        journal = list(rows(bundle.read("journal.log"), manifest["session"]))
    losses = [(n, t) for n, _, t, c, msg in journal if c == "navigation-runtime"
              and "event=onRouteLost" in msg]
    total, matched = 0, 0
    print("| operations.log | Начало | Возврат | Длительность, мс | onRouteLost в journal.log |")
    print("|---|---|---|---:|---|")
    for (first, begin, a), (last, end, b) in gaps:
        # HUD consumes the source event asynchronously. Include up to 150 ms of lead time.
        hits = [n for n, t in losses if a - 150 <= t <= b]
        total += b - a
        matched += bool(hits)
        refs = ", ".join(map(str, hits)) or "—"
        print(f"| {first}–{last} | {begin} | {end} | {b-a} | {refs} |")
    assert (len(gaps), total, matched) == (14, 65086, 12)
    health = [m for _, _, _, c, m in journal if c == "causal"
              and "component=dim-health, stage=sdk_value," in m]
    assert len(health) == 45 and all(re.search(r"\bmode=1\b", m) for m in health)


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Use Python without -O")
    check(Path(sys.argv[1]))
