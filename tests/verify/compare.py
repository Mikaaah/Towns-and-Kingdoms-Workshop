"""Compare the two isolated test-server console logs. Run with Python 3.10+."""
import collections
import csv
import pathlib
import sys


def parse(filename):
    section = "overworld"
    hits = []
    done = False
    for line in pathlib.Path(filename).read_text(errors="replace").splitlines():
        if not line.startswith("TNKPROBE "):
            continue
        _, action, *rest = line.split()
        if action in ("COVERAGE", "PVP", "RANGE", "SCALED_1000", "DIMENSION_PROBE"):
            section = action.lower()
        elif action in ("hit", "spent"):
            target, mode, *data = rest
            row = dict(item.split("=", 1) for item in data)
            row.update(section=section, action=action, target=target, mode=mode)
            if section == "range":
                row["section"] = "range_15" if sum(h["section"].startswith("range_") for h in hits) < 2 else "range_22"
            hits.append(row)
        elif action == "TNKPROBE_DONE":
            assert rest == ["rows=723", "errors=0"], rest
            done = True
        elif action in ("FAIL", "spellconfig"):
            raise AssertionError(line)
    assert done and sum(h["action"] == "hit" for h in hits) == 723
    return hits


def main(baseline, patched, output):
    before, after = parse(baseline), parse(patched)
    identity = ["section", "action", "target", "mode", "type", "armor", "raw"]
    values = ["hp", "in", "armorLoss", "post", "delta", "ok"]
    counts = collections.Counter()
    sources = {}
    controls = {"melee", "arrow", "mob_irons_spellbooks", "indirect", "thorns"}
    rows = []
    for a, b in zip(before, after, strict=True):
        assert all(a[k] == b[k] for k in identity), (a, b)
        assert a["ok"] == b["ok"], (a, b)
        if a["action"] == "hit":
            assert a["hp"] == b["hp"], (a, b)
        diff = float(b["delta"]) - float(a["delta"])
        assert diff >= -0.001, (a, b)
        counts["higher" if diff > 0.001 else "same"] += 1
        if a["mode"] in controls or a["target"] in ("pvp", "minecraft:cow") or a["armor"] == "0":
            assert abs(diff) <= 0.001, (a, b)
            counts["unchanged_controls"] += 1
        if a["mode"] in ("resistance", "absorbed", "invulnerable") or a["section"] == "range_22":
            assert float(a["delta"]) == float(b["delta"]) == 0, (a, b)
        if a["section"] == "coverage":
            assert (a["delta"], b["delta"]) == ("6.667", "13.333"), (a, b)
            sources[a["mode"]] = b["type"]
        if a["action"] == "spent" and a["section"] in ("overworld", "scaled_1000"):
            assert a["in"] == b["in"] == "0.100"
        if a["section"] == "dimension_probe" and a["target"] == "minecraft:zombie" and a["mode"] == "irons_spellbooks":
            assert (a["delta"], b["delta"]) == ("4.000", "16.000")
        rows.append([a[k] for k in identity] + [v[k] for v in (a, b) for k in values])
    assert len(sources) == 380
    with open(output, "w", newline="", encoding="utf-8") as file:
        writer = csv.writer(file)
        writer.writerow(identity + [s + "_" + key for s in ("before", "after") for key in values])
        writer.writerows(rows)
    print(f"{len(rows)} matched observations, including {len(sources)} registry entries")
    print(dict(counts))


if __name__ == "__main__":
    main(*sys.argv[1:])
