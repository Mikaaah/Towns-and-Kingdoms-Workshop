"""Build the strider fix against the verified Workshop 1.1.5 release."""

import argparse
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile
import tomllib
import zipfile


ROOT = Path(__file__).resolve().parents[1]
BASELINE_SHA256 = "f1c6eddcf3850274d605bf457680803560426aaa7a0eccf204265e63749c41ea"
MIXIN = "nl/townsandkingdoms/core/spawn/mixin/StriderMixin"
CONFIG = "tnkcore.strider-spawn.mixins.json"
MODS = "META-INF/neoforge.mods.toml"


def build(args):
    with args.baseline.open("rb") as release:
        baseline_sha256 = hashlib.file_digest(release, "sha256").hexdigest()
    if baseline_sha256 != BASELINE_SHA256:
        raise ValueError("Expected the published Workshop 1.1.5 JAR")

    args.output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=args.output.parent) as temp:
        temp = Path(temp)
        classes = temp / "classes"
        classes.mkdir()
        subprocess.run(
            [str(args.javac), "--release", "21", "-proc:none",
             "-classpath", os.pathsep.join(map(str, (args.minecraft, args.mixin, args.mixin_extras))),
             "-d", str(classes), str(ROOT / "src/main/java" / f"{MIXIN}.java")],
            check=True,
        )

        built = temp / "workshop.jar"
        with zipfile.ZipFile(args.baseline) as baseline, zipfile.ZipFile(built, "w") as patch:
            for entry in baseline.infolist():
                data = baseline.read(entry)
                if entry.filename == MODS:
                    metadata = data.decode("utf-8").replace('version="1.1.5"', 'version="1.1.6"', 1)
                    metadata = metadata.rstrip() + f'\n\n[[mixins]]\nconfig="{CONFIG}"\n'
                    if tomllib.loads(metadata)["mods"][0]["version"] != "1.1.6":
                        raise ValueError("Could not set the patched Workshop version")
                    data = metadata.encode("utf-8")
                patch.writestr(entry, data)

            patch.write(classes / f"{MIXIN}.class", f"{MIXIN}.class", zipfile.ZIP_DEFLATED)
            patch.write(ROOT / "src/main/resources" / CONFIG, CONFIG, zipfile.ZIP_DEFLATED)

        with zipfile.ZipFile(built) as patch:
            if patch.testzip() is not None:
                raise ValueError("Patched Workshop JAR failed its ZIP integrity check")
        built.replace(args.output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", required=True, type=Path)
    parser.add_argument("--minecraft", required=True, type=Path)
    parser.add_argument("--mixin", required=True, type=Path)
    parser.add_argument("--mixin-extras", required=True, type=Path)
    parser.add_argument("--javac", default="javac", type=Path)
    parser.add_argument("--output", required=True, type=Path)
    build(parser.parse_args())
