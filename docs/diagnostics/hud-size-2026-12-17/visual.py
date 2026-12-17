# SPDX-License-Identifier: GPL-3.0-or-later
"""Render a self-contained replay and independent scale matrix."""

from pathlib import Path
import sys
import json
import pandas as pd

sys.dont_write_bytecode = True
from measure import SHOW, SIZES  # noqa: E402

CASES = [
    (
        101,
        5,
        244,
        "Знак с полосами",
        "Один манёвр, светофор и три полосы. Сравните размер стрелок и расстояния.",
    ),
    (
        1,
        5,
        254,
        "Обычный поворот",
        "Все три знака помещаются. Уменьшение здесь не даёт выигрыша по времени.",
    ),
    (
        4,
        7,
        335,
        "Полосы отдельно",
        "При уменьшении обоих знаков меняется место крепления подсказки.",
    ),
    (
        136,
        2,
        80,
        "Два светофора",
        "В исходном размере знаку не хватает места. При 90 и 85 % он появляется.",
    ),
    (
        117,
        2,
        80,
        "Пять полос",
        "Сложный случай. В этом кадре только вариант 85 % показывает дополнительный знак.",
    ),
    (
        146,
        1,
        24,
        "Потеря при 90 %",
        "При 90 % знак не появился за весь целевой интервал. При 100 и 85 % он виден.",
    ),
    (
        184,
        1,
        31,
        "Пауза в показе",
        "При 90 % знак показывается дольше в сумме, но пропадает и возвращается.",
    ),
    (
        301,
        1,
        20,
        "Короткая связка",
        "Уменьшенные знаки появляются в разное время. Основная карточка остаётся на месте.",
    ),
]


def make(root):
    metrics = pd.read_csv(root / "profiles.csv", index_col="key")
    items = []
    names = ["100 % · Исходный", "90 % · Баланс", "85 % · Компактный"]
    for key, name in zip(SHOW, names):
        d = metrics.loc[key]
        raw = pd.read_csv(root / "run" / (key + ".csv"))
        demo = pd.read_csv(root / "demo" / (key + ".csv"))
        cols = list(demo.columns)
        pd.testing.assert_frame_equal(
            raw[raw.route.isin(demo.route)][cols]
            .sort_values(["route", "turn"])
            .reset_index(drop=True),
            demo.sort_values(["route", "turn"]).reset_index(drop=True),
        )

        def span(combined):
            x = raw[raw.combo == combined].height
            return f"{x.min()}–{x.max()}"

        items.append(
            dict(
                title=name,
                sub=f"Высота {span(0)} px, с полосами {span(1)} px",
                clear=float(d.clearPct),
                flips=int(d.flips),
                seen=int(d.seen),
                gaps=int(d.gaps),
            )
        )
    examples = []
    for route, turn, focus, title, note in CASES:
        allsets = []
        for key in SHOW:
            rows = [
                json.loads(s)
                for s in (root / "demo" / f"{key}-{route}.jsonl")
                .read_text()
                .splitlines()
            ]
            data = [x for x in rows if x["turn"] == turn]
            assert data and any(x["tick"] == focus for x in data)
            q = pd.read_csv(root / "demo" / (key + ".csv"))
            match = q[(q.turn == turn) & (q.route == route)].iloc[0]
            assert len(data) == match.ticks
            count = 0
            for f in data:
                for pin in f["old"]["pins"]:
                    if pin[0] != "turn":
                        continue
                    assert (
                        abs(pin[7] - pin[5] - match.width) < 0.01
                        and abs(pin[8] - pin[6] - match.height) < 0.01
                    )
                    if (
                        20 <= f["meters"] <= 800
                        and 0 <= f["tip"][0] < 728
                        and 0 <= f["tip"][1] < 190
                    ):
                        count += 1
            assert count == match.visible
            allsets.append(data)
        frames = []
        for f, g, h in zip(*allsets, strict=True):

            def fixed(x):
                return {
                    k: v for k, v in x.items() if k not in ("old", "trial", "initial")
                }

            assert fixed(f) == fixed(g) == fixed(h)
            f["trial"] = g["old"]
            f["initial"] = h["old"]
            frames.append(f)
        examples.append(
            dict(
                title=f"№ {route} · {title}",
                note=note,
                start=focus - frames[0]["tick"],
                frames=frames,
            )
        )
    grid = []
    for sign in SIZES:
        for lamp in SIZES:
            value = metrics.loc[f"old_{sign}_{lamp}"]
            grid.append(
                dict(
                    sign=sign,
                    lamp=lamp,
                    **{
                        k: float(value[k])
                        for k in "clearPct visiblePct seen gaps rapid flips secondsPerTurn nearPct withLightPct stablePct stableTurns longestMean allPct".split()
                    },
                )
            )
    payload = json.dumps(
        dict(profiles=items, cases=examples, grid=grid),
        ensure_ascii=False,
        separators=(",", ":"),
        allow_nan=False,
    )
    page = Path(__file__).with_name("view.html").read_text()
    assert page.count("__DATA__") == 1
    (root / "Natro-HUD-sizes.html").write_text(page.replace("__DATA__", payload))
    print(len(examples), "scenes", sum(len(x["frames"]) for x in examples), "frames")


if __name__ == "__main__":
    make(Path(sys.argv[1]))
