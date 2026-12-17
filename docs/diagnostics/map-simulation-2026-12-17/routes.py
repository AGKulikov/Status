# SPDX-License-Identifier: GPL-3.0-or-later
"""Export the paired route-level comparison as a Russian-locale CSV file."""

import sys
from pathlib import Path

import pandas as pd


def export(source, destination):
    table = pd.read_csv(source / "all.csv")
    table["shown"] = table.visible.gt(0).astype(int)
    table["missedEnd"] = table["tail"].ge(5).astype(int)
    keys = ["route", "family", "screen"]
    grouped = table.groupby(keys + ["policy"])
    assert grouped.target.sum().gt(0).all()
    values = grouped.sum(numeric_only=True)
    common = values.xs("old", level="policy")
    r = common[["ticks", "target"]].rename(
        columns={"ticks": "Тактов всего", "target": "Тактов при 20–800 м"}
    )
    r["Манёвров"] = grouped.turn.nunique().xs("old", level="policy")
    for branch, name in [
        ("old", "3.9.6"),
        ("initial", "Первый"),
        ("trial", "Удержание"),
    ]:
        mode = values.xs(branch, level="policy")
        prefix = name + " · "
        r[prefix + "Манёвров с показом"] = mode.shown
        r[prefix + "Время со знаком, %"] = (100 * mode.visible / mode.target).round(2)
        for field, title in [
            ("flips", "Смены стороны"),
            ("rapid", "Быстрые возвраты"),
            ("gaps", "Внутренние паузы"),
            ("missedEnd", "Потери под конец от 1 с"),
            ("blocked", "Такты с конфликтом знака"),
            ("lit", "Показы светофоров по тактам"),
            ("lightConflict", "Показы светофоров с пересечением или обрезкой"),
        ]:
            r[prefix + title] = mode[field]
    r = r.reset_index()
    r.screen = r.screen.map({"hud": "HUD", "cluster": "Приборка"})
    r = r.rename(columns={"route": "Маршрут", "family": "Сценарий", "screen": "Экран"})
    assert len(r) == 2000 and not r.isna().any().any()
    r.to_csv(destination, index=False, sep=";", decimal=",", encoding="utf-8-sig")


if __name__ == "__main__":
    export(*map(Path, sys.argv[1:]))
