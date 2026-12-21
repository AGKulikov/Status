# SPDX-License-Identifier: GPL-3.0-or-later
"""Check the specific 21 December archive locally. Only print aggregate counts."""
import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path

if not __debug__ or len(sys.argv) != 2:
    raise SystemExit("Run python3 verify.py path-to-original.zip without -O")
archive = Path(sys.argv[1])
assert hashlib.sha256(archive.read_bytes()).hexdigest() == (
    "c3d182309e64bbbf565e6695e9b10ff95ff88b3950c4f6a0442c284506890b2b"
), "Unexpected archive"
with zipfile.ZipFile(archive) as z:
    assert z.testzip() is None
    manifest = json.loads(z.read("manifest.json"))
    assert manifest["version"] == "4.0.3" and int(manifest["version_code"]) == 208021436
    for item in manifest["channels"]:
        if item["state"] == "present":
            assert hashlib.sha256(z.read(item["name"])).hexdigest() == item["sha256"]
    phone, ops, panel, journal = [
        z.read(name).decode().splitlines()
        for name in ("phone.txt", "operations.log", "panel.log", "journal.log")
    ]
print("PASS ZIP / manifest / 4.0.3")
for first, last, count in [(134, 384, 6), (440, 690, 8), (795,1600,23)]:
    data=phone[first-1:last]
    counts=[n for n,line in enumerate(data,first) if 'helper_service_count=0' in line]
    inventory=[n for n,line in enumerate(data,first) if 'service_inventory status=0, helperComplete=false, ancsComplete=true, capabilities=helper:false/proof_read:false/telemetry_notify:false/control_write:false/control_indicate:false/ancs:true/notification_notify:true/control_point_write:true/data_notify:true, serviceChanged=true, publication_wait=true, cache_failure_inferred=false' in line]
    cccd=[n for n,line in enumerate(data,first) if 'cccd_result operation=SUBSCRIBE_SERVICE_CHANGED, androidStatus=0, result=SUCCESS' in line]
    waits=[(n,int(re.search(r'retry_ms=(\d+)',line)[1])) for n,line in enumerate(data,first) if 'phase=SUBSCRIBING_SERVICE_CHANGED→WAIT_HELPER_PUBLICATION' in line and 'change_recheck=false' in line]
    expired=[n for n,line in enumerate(data,first) if 'phase=WAIT_HELPER_PUBLICATION→DISCOVERING' in line and 'Helper publication check on retained owner' in line]
    assert len(counts)==len(inventory)==len(cccd)==len(waits)==count
    assert len(expired)==count-1
    for i in range(count):
        assert counts[i]<inventory[i]<cccd[i] and counts[i]<inventory[i]<waits[i][0]
        if i<count-1: assert max(cccd[i],waits[i][0])<expired[i]<counts[i+1]
    assert [x[1] for x in waits]==([2000,4000,6000,9000,15000,20000]+[30000]*count)[:count]
    assert all('phase=VERIFYING_PEER' not in line and '→VERIFYING_PEER' not in line and '→READY' not in line and 'change_recheck=true' not in line for line in data)
    print(f'PASS phone.txt {first}-{last}: {count} ANCS-only inventories, CCCD OK and waits, {len(expired)} expired timers; no C4 initiation or READY.')
r=[line for line in ops if 'event=discovery_returned,' in line]
c=[line for line in ops if 'event=discovery_callback,' in line]
assert len(r)==len(c)==37 and all('accepted=true' in line for line in r) and all('status=0, exact_wrapper=true' in line for line in c)
print("PASS operations.log 37 accepted discovery calls, 37 successful discovery callbacks.")

for n, state in [(2270, "VACANT"), (2339, "OCCUPIED")]:
    assert f"cold_window evidence={state} display=2" in panel[n - 1]
assert "cold_window result=READY" in panel[2294]
assert "cold_window result=BLOCKED" in panel[2339]
assert all("cold_window" not in line for line in panel[2340:])
blocked_at = int(panel[2339].split("\t")[0])
polls = [
    int(line.split("\t")[1]) for line in journal
    if "component=dim-health, stage=sdk_value" in line and
    int(line.split("\t")[0]) > blocked_at and line.endswith("mode=1")
]
source = Path(__file__).with_name("Cluster21.java").read_text()
fixture = re.search(r"POLLS=\{([0-9, ]+)\}", source)[1]
assert len(polls) == 35 and polls == list(map(int, fixture.split(",")))
print("PASS 35 subsequent mode 1 samples match the JVM fixture")
assert "module=4.0.3" in ops[189] and "module=4.0.3" in ops[456]
assert any("target=CLUSTER" in line for line in ops[:375])
assert all("target=CLUSTER" not in line for line in ops[421:])
layouts = [line for line in ops if "stage=CARD_LAYOUT" in line]
assert len(layouts) == 26 and all("auto_height=true" in line and " signs=0 " in line for line in layouts)
absent = [line for line in journal[3106:3177] if "turn-target profile=hudMap" in line]
assert all("source_current; presentation=absent" in line for line in absent)
assert "meters=120;" in absent[0] and "meters=26;" in absent[-1]
assert "placement=late_entry" in journal[3179] and "meters=19;" in journal[3179]
print(f"PASS 26 HUD layouts, 0 compound examples, {len(absent)} missing map hints from 120 to 26 m")
