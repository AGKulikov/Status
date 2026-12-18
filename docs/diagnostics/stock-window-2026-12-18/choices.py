# SPDX-License-Identifier: GPL-3.0-or-later
"""Offline exercise of the existing, hash-checked UI selector with variable rectangles."""

from pathlib import Path
import os, sys, struct, zipfile, io, contextlib, collections, multiprocessing, time, hashlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "map-layers-2026-12-17"))
import verify_stock_placement as base


def build():
    # Extend only the checked project fixture. Historical reproduction stays unchanged.
    path = Path(base.__file__)
    if (
        hashlib.sha256(path.read_bytes()).hexdigest()
        != "dff78de935b3bb4ec1bbdcfa9f125c15ce71fbf03736abf49db4f807234124f5"
    ):
        raise ValueError("Fixture changed, verify rectangle input before use")
    src = path.read_text()
    assert src.count("global arena") == 1
    src = src.replace("global arena", "nonlocal arena")
    src = src.replace(
        "x + 10, y + 10, score, pen, pen2",
        "x + 10 if not wh else wh[idx][j][0], y + 10 if not wh else wh[idx][j][1], score, pen, pen2",
    )
    src = src.replace("gate=1, enabled=True):", "gate=1, enabled=True, wh=None):")
    src = src.replace(
        '    print("profile, penalties and missing history OK")', "    return solve"
    )
    src = src.replace(
        "        u.emu_start(a, z, count=100000)",
        "        try:u.emu_start(a,z,count=100000)\n        except Exception as e:raise RuntimeError((hex(r(PC)),hex(r(arm.UC_ARM64_REG_LR)))) from e",
    )
    ctx = {"__name__": "bench"}
    exec(compile(src, "stock_fixture", "exec"), ctx)
    with zipfile.ZipFile(os.environ["NAVIGATOR_APK"]) as z, contextlib.redirect_stdout(
        io.StringIO()
    ):
        selector = ctx["check_layout"](z.read("lib/arm64-v8a/libmaps-mobile.so"))

        # Probe the vertical comparison with horizontally separated 10x10 rectangles.
        def anchor(k):
            return 0 if k <= 3 else (5 if k <= 5 else 10)

        for k in range(1, 9):
            for m in range(1, 9):
                for delta in (0, 1):
                    y = 80 + anchor(k) - anchor(m) + delta
                    out = selector(
                        [[(k, 10, 80, 100, 0, 0)], [(m, 60, y, 100, 0, 0)]],
                        enabled=False,
                        gate=1,
                    )
                    assert len(out) == 2 - delta, (k, m, y, out)
        return selector


def run(pair):
    off, stop = pair
    global solve
    if "solve" not in globals():
        solve = build()
    stats = [collections.Counter() for _ in range(4)]
    unpack = struct.Struct(">BBffff").unpack_from
    with open(sys.argv[1], "rb") as fp:
        fp.seek(off)
        buf = fp.read(stop - off)
    i = 0
    while i < len(buf):
        profile = buf[i]
        i += 6
        rows = []
        wh = []
        for k in (0, 1):
            count = buf[i]
            i += 1
            row = []
            size = []
            for j in range(count):
                leg, score, l, t, r, b = unpack(buf, i)
                i += 18
                code = (6, 8, 7, 4, 5, 1, 3, 2)[leg]
                # Include the leader in the pair selector so the anchor stays at the event.
                gap = 22 if leg in (2, 3, 4, 7) else 16
                if leg in (0, 3, 5):
                    l -= gap
                if leg in (1, 4, 6):
                    r += gap
                if leg in (5, 6, 7):
                    t -= gap
                if leg in (0, 1, 2):
                    b += gap
                row.append((code, l, t, score, 0, 0))
                size.append((r, b))
            rows.append(row)
            wh.append(size)
        try:
            got = solve(rows, enabled=False, gate=1, wh=wh)
        except Exception as e:
            raise RuntimeError(str((str(e), rows, wh))) from e
        rec = stats[profile]
        rec["steps"] += 1
        assert len(got) in (1, 2) and got[0] in range(len(rows[0])), (got, rows)
        if len(got) == 2:
            assert got[1] in range(len(rows[1]))
            rec["both"] += 1
        else:
            rec["lostSecond"] += 1
            try:
                free = solve(rows, enabled=False, gate=0, wh=wh)
            except Exception as e:
                raise RuntimeError(str((str(e), rows, wh))) from e
            if len(free) == 2:
                rec["gateSensitive"] += 1
            else:
                rec["stillSingle"] += 1
    return stats


def main():
    begin = time.time()
    p = Path(sys.argv[1])
    parts = int(sys.argv[2])
    limit = int(sys.argv[3]) if len(sys.argv) > 3 else 0
    count = i = prev = 0
    jobs = []
    buf = p.read_bytes()
    if (
        hashlib.sha256(buf).hexdigest()
        != "e6d9e2df4bf3e7e0fb0c43c8520a95ddea05300788987c87088680cfcbe51e43"
    ):
        raise ValueError("Unexpected geometry input")
    while i < len(buf):
        i += 6
        i += 1 + buf[i] * 18
        i += 1 + buf[i] * 18
        count += 1
        if count % 10000 == 0 or i == len(buf) or count == limit:
            jobs.append((prev, i))
            prev = i
        if count == limit:
            break
    del buf
    acc = [collections.Counter() for _ in range(4)]
    with multiprocessing.Pool(parts) as pool:
        for j, rows in enumerate(pool.imap_unordered(run, jobs)):
            for s, r in zip(acc, rows):
                s.update(r)
            if j % 10 == 0:
                print(
                    "progress",
                    j + 1,
                    len(jobs),
                    round(time.time() - begin, 1),
                    file=sys.stderr,
                    flush=True,
                )
    for profile, rec in enumerate(acc):
        assert rec["both"] + rec["lostSecond"] == rec["steps"]
        assert rec["gateSensitive"] + rec["stillSingle"] == rec["lostSecond"]
        if not limit:
            assert rec["steps"] == [176494, 176352, 150548, 164285][profile]
        print(profile, dict(sorted(rec.items())))


if __name__ == "__main__":
    main()
