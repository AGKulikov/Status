# SPDX-License-Identifier: GPL-3.0-or-later
"""Isolated screen layout checks. Run with Python 3, unicorn==2.1.4 and a local Navigator APK.
The input stays local. No device access or Android runtime. No files written.
Only the pinned AArch64 library is supported. All windows and scores are synthetic.
"""

import hashlib
import struct
import sys
import zipfile

import unicorn as uc
import unicorn.arm64_const as arm

SHA = "93e2334589328cbe9d1082925caeb9c2631cde43983aaab112c197fdf4885069"


def check_layout(b):
    if hashlib.sha256(b).hexdigest() != SHA:
        raise ValueError("Unexpected Maps library version")
    if not __debug__:
        raise ValueError("Please run with Python assertions enabled")
    # Addresses are UI test sites in this particular local binary, never device addresses.
    u = uc.Uc(uc.UC_ARCH_ARM64, uc.UC_MODE_ARM)
    r = u.reg_read
    w = u.reg_write
    write = u.mem_write
    X = arm.UC_ARM64_REG_X0
    PC = arm.UC_ARM64_REG_PC

    def setmem(p, fmt, *args):
        write(p, struct.pack("<" + fmt, *args))

    def get(p):
        return struct.unpack("<Q", u.mem_read(p, 8))[0]

    for start, length in (
        (0x38D9000, 0x2000),
        (0x38A3000, 4096),
        (0xE7F000, 4096),
        (0x57A000, 4096),
        (0x38D4000, 4096),
        (0x5B0000, 0x3000),
    ):
        u.mem_map(start, length)
        write(start, b[start : start + length])
    u.mem_map(0x10000, 0x50000)

    def alloc(n):
        nonlocal arena
        a = arena
        arena += (n + 15) & -16
        write(a, bytes(n))
        return a

    def vec(a, s, n):
        setmem(a, "QQQ", s, s + n, s + n)

    # Model the clock, a comparison to the enabled profile string, and vector storage.
    # The layout, rectangle checks, pair scoring and time rules run inside the emulator.
    def stub(u, at, size, unused):
        a = r(X)
        n = r(X + 1)
        if at == 0x197C710:
            w(X, 1)
        elif at == 0x1ECBB24:
            vec(a, alloc(n * 8), n * 8)
        elif at == 0x3943748:
            w(X, alloc(a))
        elif at == 0x206A910:
            s = alloc(n * 16)
            setmem(a, "QQQ", s, s, s + 16 * n)
        elif at == 0x1D0FDBC:
            write(get(a), bytes(u.mem_read(n, r(X + 2) - n)))
        elif at == 0x2C04934:
            w(X, 100000 * 1000000)
        elif at not in (0x195D9D4, 0x173CC94, 0x2BFED44):
            raise RuntimeError(at)
        w(PC, r(arm.UC_ARM64_REG_LR))

    for at in (
        0x197C710,
        0x1ECBB24,
        0x3943748,
        0x206A910,
        0x1D0FDBC,
        0x2C04934,
        0x195D9D4,
        0x173CC94,
        0x2BFED44,
    ):
        u.mem_map(at & -4096, 4096)
        u.hook_add(uc.UC_HOOK_CODE, stub, begin=at, end=at)

    def go(a, z):
        u.emu_start(a, z, count=100000)
        assert r(PC) == z, hex(r(PC))

    w(X + 19, 0x10000)
    w(X + 8, 1)
    go(0x38D45DC, 0x38D4638)
    defaults = bytes(u.mem_read(0x10370, 108))

    assert struct.unpack_from("<10if7i", defaults, 36) == (
        2,
        2,
        50000,
        10000,
        500,
        100,
        200,
        100,
        100,
        20,
        struct.unpack("<f", struct.pack("<f", 0.6))[0],
        2,
        5,
        100,
        75,
        75,
        75,
        25,
    )
    print("defaults OK")
    arena = 0x16000

    def solve(rows, prev=None, t=0, gate=1, enabled=True):
        """Feed filtered candidates to the joint selector. Result indices start at zero.
        prev holds attachment positions, t is their age in ms. No animation or bitmap is fed.
        """
        global arena
        arena = 0x16000
        w(arm.UC_ARM64_REG_SP, 0x5FF00)
        w(arm.UC_ARM64_REG_LR, 0x12300)
        cfg = alloc(128)
        write(cfg, defaults)
        setmem(cfg + 24, "B", int(enabled))
        inputs = [alloc(24) for _ in range(3)]
        a, bh, c = [alloc(n * len(rows)) for n in (24, 24, 60)]
        for ptr, s, k in zip(inputs, [a, bh, c], [24, 24, 60]):
            vec(ptr, s, len(rows) * k)
        for idx, row in enumerate(rows):
            s = alloc(len(row) * 56)
            vec(a + 24 * idx, s, len(row) * 56)
            if prev is not None:
                setmem(bh + 24 * idx, "I4xQB", prev[idx], 100000 - t, 1)
            for j, (leg, x, y, score, pen, pen2) in enumerate(row):
                setmem(
                    s + j * 56, "I4fiii", leg, x, y, x + 10, y + 10, score, pen, pen2
                )
        out = alloc(24)
        for i, q in enumerate([cfg] + inputs + [gate]):
            w(X + i, q)
        w(X + 8, out)
        go(0x38D9F4C, 0x12300)
        return [get(p) for p in range(get(out), get(out + 8), 32)]

    def p(leg, x, y, score, conditional=0, always=0):
        return leg, x, y, score, conditional, always

    # Exercise the two-item route-position sort with synthetic annotation objects.
    for start in (
        0x38D7000,
        0xE7E000,
        0x38DC000,
        0x38DF000,
        0x2ADD000,
        0x20B5000,
        0x42D000,
        0x1A99000,
    ):
        u.mem_map(start, 0x1000)
        write(start, b[start : start + 0x1000])
    for first, second in [
        ((13, 0.4), (15, 0.1)),
        ((15, 0.1), (13, 0.4)),
        ((12, 0.7), (12, 0.3)),
        ((12, 0.3), (12, 0.30000001)),
    ]:
        w(arm.UC_ARM64_REG_SP, 0x5FF00)
        setmem(0x11000, "QQ", 0x13000, 0x14000)
        setmem(0x12060, "Q", 0x38DC144)
        for ptr, (num, frac) in zip((0x13000, 0x14000), (first, second)):
            setmem(ptr, "Q", 0x12000)
            setmem(ptr + 0x158, "I4xd", num, frac)
        w(X, 0x11000)
        w(X + 1, 0x11010)
        w(X + 2, 2)
        w(X + 3, 1)
        go(0x38D7628, 0x38D7D74)
        expected = 0x14000 if sum(second) < sum(first) - 1e-7 else 0x13000
        assert get(0x11000) == expected and get(0x11008) != expected
    print("route order OK")

    # Stop at the decision point in the default constructor, before any override.
    for width, height in [
        (728, 190),
        (1100, 374),
        (1100, 375),
        (374, 700),
        (375, 700),
        (1920, 720),
    ]:
        w(X, height)
        w(X + 20, width)
        w(X + 19, 0x11000)
        u.emu_start(0x38D4594, 0x38D45B4, count=5)
        enabled = r(PC) == 0x38D45B4
        assert enabled == (min(width, height) > 374)

    print("window size OK")
    a = [p(4, 0, 30, 120), p(5, 30, 30, 110)]
    d = [p(4, 0, 25, 130), p(5, 50, 25, 50)]
    # Local winners overlap. A displacement of the first item gives the best total.
    assert solve([a, d]) == [1, 0]
    assert solve([a, d[1:]]) == [0, 0]
    assert solve([a, [p(4, 0, 20, 130)]]) == [0, 0]
    assert solve([a, [p(4, 0, 21, 130)]]) == [1, 0]
    # Vertical order is wrong in this pair. The last priority check is conditional.
    assert solve([a, [p(4, 0, 46, 130)]]) == [0]
    assert solve([a, [p(4, 0, 46, 130)]], gate=0) == [0, 0]
    # Both retained positions occupy the same area.
    assert solve([a, d], [4, 4], 500) == [0]
    print("pair selection OK")
    for s, t in [(20, 30), (21, 30), (60, 100), (61, 100), (99, 100), (100, 100)]:
        for age in [0, 1999, 2000, 4999, 5000, 5001, 10000]:
            actual = solve([[p(4, 10, 10, s), p(5, 40, 10, t)]], [4], age)
            keep = s == t or age < 2000 or (age <= 5000 and s > 20 and s > 0.60 * t)
            assert actual == [0 if keep else 1], (s, t, age, actual)
    print("42 time/score checks OK")
    options = [[p(4, 10, 10, 70), p(5, 40, 10, 100)]]
    assert solve(options) == [1]
    assert solve(options, [3], 1) == [1]
    assert solve(options, [4], 1, enabled=False) == [1]
    for x, y, on, off in [(0, 0, [0], [0]), (60, 0, [1], [0]), (0, 60, [1], [1])]:
        opts = [[p(4, 10, 10, 150, x, y), p(5, 40, 10, 100)]]
        assert solve(opts) == on and solve(opts, enabled=False) == off
    print("profile, penalties and missing history OK")


if __name__ == "__main__":
    with zipfile.ZipFile(sys.argv[1]) as archive:
        check_layout(archive.read("lib/arm64-v8a/libmaps-mobile.so"))
