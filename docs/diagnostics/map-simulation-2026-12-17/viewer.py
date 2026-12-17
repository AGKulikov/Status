# SPDX-License-Identifier: GPL-3.0-or-later
"""Create the offline viewer from the summary and deterministic replay of selected examples."""

import json
from pathlib import Path
import sys
import pandas as pd

# ID, maneuver, absolute tick and label. Purposive examples, not the basis of the totals.
EXAMPLES = [
    (101, 6, 315, "Город · знак рядом со светофором"),
    (811, 1, 31, "Дрожание карты · смена стороны"),
    (413, 7, 345, "Развязка · пропуск на HUD"),
    (302, 7, 294, "Связка · смена привязки"),
    (601, 3, 145, "Тесный участок с двумя светофорами"),
    (506, 1, 41, "Кольцо · выезд"),
    (910, 3, 151, "Плотный интерфейс · знак потерян"),
    (3, 3, 128, "Свободная дорога · одинаковый показ"),
    (716, 4, 250, "Масштаб · повторные перестановки"),
    (215, 3, 135, "Трасса · разное время появления"),
]


def build(results, raw, dest):
    data = json.loads((results / "stats.json").read_text())
    examples = []
    truth = pd.read_csv(results / "all.csv")
    subset = pd.read_csv(raw / "turns-1.csv")
    matching = truth[truth.route.isin(subset.route.unique())]
    keys = ["route", "screen", "turn", "policy"]
    pd.testing.assert_frame_equal(
        matching.sort_values(keys).reset_index(drop=True),
        subset.sort_values(keys).reset_index(drop=True),
    )
    for idx, turn, tick, title in EXAMPLES:
        subset = truth[(truth.route == idx) & (truth.turn == turn)]
        entry = dict(id=idx, family=subset.iloc[0].family, title=title)
        for screen in ["hud", "cluster"]:
            frames = [
                f
                for f in map(
                    json.loads, (raw / f"{idx}-{screen}.jsonl").read_text().splitlines()
                )
                if f["turn"] == turn
            ]
            assert len(frames) == subset.iloc[0].ticks
            entry[screen] = frames
            entry["focus"] = tick - frames[0]["tick"]
            assert frames[entry["focus"]]["tick"] == tick
            for policy in ["old", "initial", "trial"]:
                expected = subset[
                    (subset.screen == screen) & (subset.policy == policy)
                ].iloc[0]
                shown = sum(
                    any(p[0] == "turn" for p in f[policy]["pins"])
                    for f in frames
                    if expected.begin <= f["tick"] <= expected.end
                )
                assert shown == expected.visible
        assert [f["tick"] for f in entry["hud"]] == [
            f["tick"] for f in entry["cluster"]
        ]
        examples.append(entry)
    data["examples"] = examples
    template = Path(__file__).with_name("view.html").read_text()
    assert template.count("__PAYLOAD__") == 1
    payload = json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace(
        "<", r"\u003c"
    )
    dest.write_text(template.replace("__PAYLOAD__", payload), encoding="utf-8")


if __name__ == "__main__":
    build(*map(Path, sys.argv[1:]))
