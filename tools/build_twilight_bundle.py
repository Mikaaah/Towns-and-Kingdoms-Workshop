"""Package the verified Integrated Twilight Forest release in Workshop for TNK3."""

import argparse
from copy import copy
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import tomllib
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile, ZipInfo


METADATA = "META-INF/neoforge.mods.toml"
JARJAR = "META-INF/jarjar/metadata.json"
MODULE = "META-INF/jarjar/integrated-twilight-forest-neoforge-1.21.1-0.2.8.jar"
WORKSHOP_VERSION = "1.1.11"
TWILIGHT_VERSION = "0.2.8"
CASTLE_MIXIN = ('[[mixins]]\nconfig="tnkcore.mixins.json"\n'
                'requiredMods=["twilightforest","deeperdarker","kubejs"]\n\n')


def require_mod(data, mod_id, version):
    mods = tomllib.loads(data)["mods"]
    if not any(mod["modId"] == mod_id and mod["version"] == version for mod in mods):
        raise ValueError(f"Expected {mod_id} {version}")


def build(baseline, twilight, output):
    if output.resolve() in {baseline.resolve(), twilight.resolve()}:
        raise ValueError("Choose a separate output path for the Workshop bundle")
    with ZipFile(twilight) as module, ZipFile(baseline) as workshop:
        if module.testzip() is not None or workshop.testzip() is not None:
            raise ValueError("An input JAR failed its ZIP integrity check")
        require_mod(module.read(METADATA).decode("utf-8"), "integrated_twilight_forest", TWILIGHT_VERSION)
        meta = workshop.read(METADATA).decode("utf-8")
        require_mod(meta, "tnkcore", "1.1.10")
        if meta.count(CASTLE_MIXIN) != 1:
            raise ValueError("Could not identify Workshop's legacy castle palette registration")

        # Integrated Twilight Forest supplies the castle palette in this bundle.
        meta = meta.replace(CASTLE_MIXIN, "", 1)
        meta = meta.replace('version="1.1.10"', f'version="{WORKSHOP_VERSION}"', 1)
        meta = meta.replace('versionRange="[21.1.262,)"', 'versionRange="[21.1.267,21.2)"', 1)
        meta += ('\n[[dependencies.tnkcore]]\nmodId="integrated_twilight_forest"\n'
                 f'type="required"\nversionRange="[{TWILIGHT_VERSION}]"\nordering="AFTER"\nside="BOTH"\n')
        require_mod(meta, "tnkcore", WORKSHOP_VERSION)

        jars = json.loads(workshop.read(JARJAR)) if JARJAR in workshop.namelist() else {"jars": []}
        identifier = {"group": "io.github.mikaaah", "artifact": "integrated-twilight-forest-neoforge-1.21.1"}
        if any(item["identifier"] == identifier for item in jars["jars"]):
            raise ValueError("Workshop already contains an Integrated Twilight Forest dependency")
        jars["jars"].append({
            "identifier": identifier,
            "version": {"range": f"[{TWILIGHT_VERSION}]", "artifactVersion": TWILIGHT_VERSION},
            "path": MODULE,
            "isObfuscated": False,
        })

        output.parent.mkdir(parents=True, exist_ok=True)
        with TemporaryDirectory(dir=output.parent) as temp:
            candidate = Path(temp) / output.name
            module_bytes = twilight.read_bytes()
            stamp = workshop.getinfo(METADATA).date_time
            with ZipFile(candidate, "w") as archive:
                for entry in workshop.infolist():
                    if entry.filename == JARJAR:
                        continue
                    data = meta.encode("utf-8") if entry.filename == METADATA else workshop.read(entry)
                    archive.writestr(copy(entry), data)
                archive.writestr(ZipInfo(JARJAR, stamp), json.dumps(jars, indent=2) + "\n", ZIP_DEFLATED)
                archive.writestr(ZipInfo(MODULE, stamp), module_bytes, ZIP_STORED)

            with ZipFile(candidate) as archive:
                if archive.testzip() is not None or archive.read(MODULE) != module_bytes:
                    raise ValueError("The Workshop bundle failed its integrity check")
                for name in set(workshop.namelist()) - {METADATA, JARJAR}:
                    if archive.read(name) != workshop.read(name):
                        raise ValueError(f"Unexpected change to Workshop entry {name}")
            candidate.replace(output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", required=True, type=Path, help="Workshop 1.1.10 release JAR")
    parser.add_argument("--twilight", required=True, type=Path, help="Integrated Twilight Forest 0.2.8 release JAR")
    parser.add_argument("--output", required=True, type=Path, help="Workshop 1.1.11 bundle JAR")
    args = parser.parse_args()
    build(args.baseline, args.twilight, args.output)
