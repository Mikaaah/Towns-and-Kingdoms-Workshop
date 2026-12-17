"""Build Workshop 1.1.5 from the published 1.1.4 binary and the client mixin source."""

import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "release/1.1.4/towns-and-kingdoms-workshop-1.1.4-neoforge-1.21.1.jar"
BASE_SHA256 = "12e41bd121c3b0783c621306d29091966ed8c6441491ff464b30dad16e46bf45"
CLASS = "nl/townsandkingdoms/core/compat/epicfight/mixin/OpenMatrix4fMixin"
CONFIG = "tnkcore.epicfight.mixins.json"
METADATA = "META-INF/neoforge.mods.toml"


def build(epic_fight: Path, mixin: Path, output: Path) -> None:
    if hashlib.sha256(BASE.read_bytes()).hexdigest() != BASE_SHA256:
        raise SystemExit("Workshop 1.1.4 binary does not match the published build.")
    if output.resolve() == BASE.resolve():
        raise SystemExit("Choose a different output path for the Workshop 1.1.5 JAR.")

    compiler = ["javac"] if shutil.which("javac") else ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main"]
    output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=output.parent) as directory:
        temp = Path(directory)
        classes = temp / "classes"
        classes.mkdir()
        subprocess.run(
            [
                *compiler, "-proc:none", "-source", "21", "-target", "21",
                "-classpath", os.pathsep.join((str(epic_fight), str(mixin))),
                "-d", str(classes),
                str(ROOT / f"src/main/java/{CLASS}.java"),
            ],
            check=True,
        )
        archive = temp / "workshop.jar"
        with ZipFile(BASE) as original, ZipFile(archive, "w") as patched:
            for entry in original.infolist():
                content = original.read(entry)
                if entry.filename == METADATA:
                    metadata = content.decode("utf-8").replace('version="1.1.4"', 'version="1.1.5"', 1)
                    metadata += f'\n[[mixins]]\nconfig="{CONFIG}"\nrequiredMods=["epicfight"]\n'
                    content = metadata.encode("utf-8")
                patched.writestr(entry, content)
            additions = {
                f"{CLASS}.class": classes / f"{CLASS}.class",
                CONFIG: ROOT / f"src/main/resources/{CONFIG}",
            }
            timestamp = original.getinfo(METADATA).date_time
            for name, path in additions.items():
                patched.writestr(ZipInfo(name, timestamp), path.read_bytes(), ZIP_DEFLATED)
        archive.replace(output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("epic_fight", type=Path, help="Epic Fight 21.17.3.1 JAR")
    parser.add_argument("mixin", type=Path, help="NeoForge's SpongePowered Mixin JAR")
    parser.add_argument("output", type=Path, help="Path for the Workshop 1.1.5 JAR")
    arguments = parser.parse_args()
    build(arguments.epic_fight, arguments.mixin, arguments.output)
