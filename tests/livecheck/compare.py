"""Read paired dedicated server logs from the projectile test."""
import csv
from pathlib import Path
import sys


def parse(filename):
    data = {}
    raw = Path(filename).read_text(errors="replace").splitlines()
    assert "TNKPROBE TNKPROBE_DONE rows=24 errors=0" in raw
    for line in raw:
        if not line.startswith("TNKPROBE live "):
            continue
        _, _, dimension, *fields = line.split()
        row = dict(f.split("=", 1) for f in fields)
        assert row["player"] == row["direct"] == "true"
        assert row["type"] == "irons_spellbooks:ender_magic"
        key = (dimension,) + tuple(row[k] for k in ("target", "hp", "armor", "level", "power", "missile", "type"))
        assert key not in data
        data[key] = row
    assert len(data) == 24
    return data


a, b = map(parse, sys.argv[1:3])
assert a.keys() == b.keys()
values = ("ticks", "in", "armorLoss", "post", "delta")
with open(sys.argv[3], "w", newline="", encoding="utf-8") as file:
    report = csv.writer(file)
    report.writerow(["dimension", "target", "hp", "armor", "spell_level", "power", "missile", "type"] +
                    [name + "_" + v for name in ("before", "after") for v in values])
    for key in a:
        assert 0 < float(a[key]["delta"]) < float(b[key]["delta"])
        report.writerow(list(key) + [pair[key][v] for pair in (a, b) for v in values])
print("24 paired Magic Missile projectile tests passed")
