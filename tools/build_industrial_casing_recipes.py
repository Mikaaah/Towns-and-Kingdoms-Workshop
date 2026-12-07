"""Build Workshop 1.1.8's material recipes from the published 1.1.7 JAR."""

import argparse
import hashlib
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import tomllib
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo


BASELINE_SHA256 = "1e4af912d3830447b2348c2ca90847e39242d4cee7ca664d59ec00a40e5e92d6"
MOD_METADATA = "META-INF/neoforge.mods.toml"
RECIPE_DIRECTORY = "data/tnkcore/recipe/stonecutting/industrial_casings/"

MATERIAL_FAMILIES = {
    "minecraft:andesite": (
        "highly_advanced_machine_hull_andesite",
        "turbo_machine_hull_andesite",
    ),
    "minecraft:copper_ingot": (
        "highly_advanced_machine_hull_copper",
        "turbo_machine_hull_copper",
    ),
    "minecraft:iron_ingot": (
        "advanced_machine_hull",
        "highly_advanced_machine_hull",
        "highly_advanced_machine_hull_industrial_iron",
        "iridium_machine_casing_pipe",
        "nuclear_alloy_machine_casing_pipe",
        "nuclear_alloy_machine_casing_pipe_hull_gray",
        "nuclear_casing",
        "plasma_handling_iridium_machine_casing",
        "plasma_handling_iridium_machine_casing_hull_gray",
        "solid_titanium_machine_casing",
        "solid_titanium_machine_casing_hull_gray",
        "titanium_machine_casing_pipe",
        "turbo_machine_hull",
        "turbo_machine_hull_industrial_iron",
    ),
    "#c:ingots/brass": (
        "highly_advanced_machine_hull_brass",
        "turbo_machine_hull_brass",
    ),
    "#c:ingots/bronze": (
        "bronze_machine_casing",
        "bronze_machine_casing_pipe",
        "bronze_plated_bricks",
    ),
    "#c:ingots/steel": (
        "clean_stainless_steel_machine_casing",
        "clean_stainless_steel_machine_casing_hull_gray",
        "stainless_steel_machine_casing_pipe",
        "steel_machine_casing",
        "steel_machine_casing_pipe",
        "steel_plated_bricks",
    ),
    "minecraft:ice": (
        "frostproof_machine_casing",
        "frostproof_machine_casing_hull_gray",
    ),
    "minecraft:cobbled_deepslate": ("blastproof_casing",),
}

MISSING_INGOT_FALLBACKS = {
    "c:ingots/brass": "minecraft:gold_ingot",
    "c:ingots/bronze": "minecraft:copper_ingot",
    "c:ingots/steel": "minecraft:iron_ingot",
}


def casing_recipes(baseline: ZipFile) -> tuple[dict, dict]:
    originals = {}
    for path in baseline.namelist():
        if path.startswith(RECIPE_DIRECTORY) and path.endswith(".json"):
            recipe = json.loads(baseline.read(path))
            if recipe["type"] == "minecraft:stonecutting":
                originals[path] = recipe

    recipes = {}
    fallbacks = {}
    for material, casings in MATERIAL_FAMILIES.items():
        for casing in casings:
            path = f"{RECIPE_DIRECTORY}{casing}.json"
            original = originals[path]
            if path in recipes or original["result"]["id"] != f"tnkcore:{casing}":
                raise ValueError(f"Unexpected recipe mapping for {casing}")
            recipe = {**original, "result": {**original["result"], "count": 2}}
            if material.startswith("#"):
                tag = material[1:]
                unavailable = {"type": "neoforge:tag_empty", "tag": tag}
                recipe["ingredient"] = {"tag": tag}
                recipe["neoforge:conditions"] = [{"type": "neoforge:not", "value": unavailable}]
                fallback_path = f"{RECIPE_DIRECTORY}{casing}_material_fallback.json"
                fallbacks[fallback_path] = {
                    **recipe,
                    "ingredient": {"item": MISSING_INGOT_FALLBACKS[tag]},
                    "neoforge:conditions": [unavailable],
                }
            else:
                recipe["ingredient"] = {"item": material}
            recipes[path] = recipe

    if recipes.keys() != originals.keys() or fallbacks.keys() & set(baseline.namelist()):
        raise ValueError("The material recipes do not match the published casing list")
    return recipes, fallbacks


def build(baseline_path: Path, output: Path) -> None:
    with baseline_path.open("rb") as source:
        if hashlib.file_digest(source, "sha256").hexdigest() != BASELINE_SHA256:
            raise ValueError("Expected the published Workshop 1.1.7 JAR")
    if baseline_path.resolve() == output.resolve():
        raise ValueError("Choose a separate output path for the Workshop 1.1.8 JAR")

    output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=output.parent) as directory:
        archive = Path(directory) / "workshop.jar"
        with ZipFile(baseline_path) as baseline, ZipFile(archive, "w") as updated:
            recipes, fallbacks = casing_recipes(baseline)
            metadata = baseline.read(MOD_METADATA).decode("utf-8").replace('version="1.1.7"', 'version="1.1.8"', 1)
            mod = tomllib.loads(metadata)["mods"][0]
            if (mod["modId"], mod["version"]) != ("tnkcore", "1.1.8"):
                raise ValueError("Could not set the Workshop version")

            for entry in baseline.infolist():
                if entry.filename == MOD_METADATA:
                    content = metadata.encode("utf-8")
                elif entry.filename in recipes:
                    content = (json.dumps(recipes[entry.filename], indent=2) + "\n").encode("utf-8")
                else:
                    content = baseline.read(entry)
                updated.writestr(entry, content)

            timestamp = baseline.getinfo(MOD_METADATA).date_time
            for path, recipe in fallbacks.items():
                content = (json.dumps(recipe, indent=2) + "\n").encode("utf-8")
                updated.writestr(ZipInfo(path, timestamp), content, ZIP_DEFLATED)

        with ZipFile(archive) as updated:
            if updated.testzip() is not None:
                raise ValueError("The Workshop JAR failed its ZIP integrity check")
        archive.replace(output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    build(args.baseline, args.output)
