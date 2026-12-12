"""Validate all pairs, then summarize only the first opening of each trial."""
import csv
import hashlib
import itertools
from collections import Counter, defaultdict
from pathlib import Path
import statistics
import sys

source = Path(sys.argv[1])
modes = "current probe skip wait500 delay500 reference wait100 delay100 wait1000 delay1000".split()
inputs = list(itertools.product(
    "held released closing connecting absent".split(),
    "current positive negative unknown".split(),
    "ok slow timeout failure incomplete".split(),
    (25,100,250,499,500,501,750,1000,1500,3000)))
assert len(inputs) == 1000
pairs = defaultdict(dict)
with source.open() as file:
    for row in csv.DictReader(file):
        for key in "case edge_ms probe wait_ms requests lower immediate status reply_ms ready_ms".split():
            row[key] = int(row[key])
        i,mode = row["case"],row["mode"]
        assert 1 <= i <= len(inputs) and mode in modes and mode not in pairs[i]
        state,view,env,edge = inputs[i-1]
        assert (row["state"],row["view"],row["env"],row["edge_ms"]) == inputs[i-1]
        observed = {"current": int(state in ("held","released")), "positive": 1,
                    "negative": 0, "unknown": -1}[view]
        query = mode in ("probe","skip") or mode.startswith("wait")
        assert row["probe"] == (observed if query else -2)
        assert (row["ready_ms"] >= 0) == (row["result"]=="ready")
        assert (row["requests"]==0) == (mode=="skip" and observed==1)
        if not row["requests"]:
            assert row["status"] == row["reply_ms"] == -1 and row["result"]=="skipped"
            assert row["immediate"] == row["lower"] == 0
        else:
            assert row["requests"] == 1 and row["status"] in (0,133)
            assert (row["status"]==133) == row["result"].endswith("133")
            assert (row["reply_ms"]>=30000) == (row["result"]=="timeout133")
            assert row["ready_ms"]==-1 or row["ready_ms"] >= 11000+row["wait_ms"]+row["reply_ms"]
            if row["ready_ms"]>=0:
                assert row["status"]==0 and env!="incomplete"
        pairs[i][mode]=row
assert len(pairs)==1000
def responses(row):
    return tuple(row[k] for k in ("requests","lower","immediate","status","reply_ms","ready_ms","result"))
for block in pairs.values():
    assert set(block)==set(modes)
    assert responses(block["current"])==responses(block["probe"])
    for ms in ("100","500","1000"):
        key = "delay"+ms if block["probe"]["probe"]==1 else "current"
        assert responses(block["wait"+ms])==responses(block[key])
    if block["probe"]["probe"]!=1:
        assert responses(block["skip"])==responses(block["current"])

def summarize(rows,mode):
    compared=[(block["current"],block[mode]) for block in rows]
    outcomes=Counter(r["result"] for _,r in compared)
    attempts=sum(r["requests"] for _,r in compared)
    errors=sum(r["status"]==133 for _,r in compared)
    assert attempts==errors+outcomes["ready"]+outcomes["helper_missing"]+outcomes["data_denied"]
    assert attempts+outcomes["skipped"]==len(compared)
    positives=[r["ready_ms"] for _,r in compared if r["ready_ms"]>=0]
    change=[r["ready_ms"]-b["ready_ms"] for b,r in compared if min(r["ready_ms"],b["ready_ms"])>=0]
    return (mode,len(compared),attempts,outcomes["skipped"],errors,outcomes["closing133"],
            outcomes["link133"],outcomes["timeout133"],len(positives),
            outcomes["helper_missing"],outcomes["data_denied"],
            sum(b["ready_ms"]<0<=r["ready_ms"] for b,r in compared),
            sum(r["ready_ms"]<0<=b["ready_ms"] for b,r in compared),
            len(change),sum(t>0 for t in change),round(statistics.mean(change),2) if change else "NA",
            statistics.median(positives) if positives else "NA",
            sum(r["lower"] for _,r in compared))

cols = ("mode cases calls skipped all133 closing133 link133 timeout133 delivery_ready "
        "helper_missing data_denied gained lost ready_both slower mean_paired_delta_ms "
        "median_ready_ms l2cap_requests").split()
with source.with_name("summary.tsv").open("w") as file:
    t=csv.writer(file,delimiter="\t",lineterminator="\n")
    t.writerow(cols)
    for mode in modes:
        t.writerow(summarize(pairs.values(),mode))
with source.with_name("by-state.tsv").open("w") as file:
    t=csv.writer(file,delimiter="\t",lineterminator="\n")
    t.writerow(["state"]+cols)
    for state in dict.fromkeys(p[0] for p in inputs):
        subset=[b for b in pairs.values() if b["current"]["state"]==state]
        for mode in modes:
            t.writerow([state,*summarize(subset,mode)])
print("verified scenarios",len(inputs),"policies",len(modes),"pairs.csv SHA256",hashlib.sha256(source.read_bytes()).hexdigest())
