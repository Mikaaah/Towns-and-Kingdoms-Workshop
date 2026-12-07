"""Build Workshop 1.1.9 with the Spiral Abyss reconnect fix."""

import argparse
import hashlib
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory
import tomllib
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo


ROOT = Path(__file__).resolve().parents[1]
BASELINE_SHA256 = "0fe9cb650889d289fcd7030886f040ff0cfafee18ac06e0c1aba4bcc9021abcf"
METADATA = "META-INF/neoforge.mods.toml"
CONFIG = "tnkcore.abyss-reconnect.mixins.json"
SOURCES = ROOT / "src/main/java/nl/townsandkingdoms/core/compat/abyssreconnect"


def build(baseline_path: Path, classpath: str, output: Path) -> None:
    with baseline_path.open("rb") as source:
        if hashlib.file_digest(source, "sha256").hexdigest() != BASELINE_SHA256:
            raise ValueError("Expected the published Workshop 1.1.8 JAR")
    if baseline_path.resolve() == output.resolve():
        raise ValueError("Choose a separate output path for the Workshop 1.1.9 JAR")

    compiler = ["javac"] if shutil.which("javac") else ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main"]
    output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=output.parent) as directory:
        directory = Path(directory)
        classes = directory / "classes"
        classes.mkdir()
        subprocess.run(
            [
                *compiler, "-source", "21", "-target", "21", "-proc:none", "-classpath", classpath,
                "-d", str(classes),
                str(SOURCES / "AbyssReconnectMixinPlugin.java"),
                str(SOURCES / "mixin/ArenaSessionMixin.java"),
            ],
            check=True,
        )

        archive = directory / "workshop.jar"
        with ZipFile(baseline_path) as baseline, ZipFile(archive, "w") as updated:
            metadata = baseline.read(METADATA).decode("utf-8").replace('version="1.1.8"', 'version="1.1.9"', 1)
            metadata = metadata.rstrip() + f'\n\n[[mixins]]\nconfig="{CONFIG}"\nrequiredMods=["spiral_abyss"]\n'
            mod = tomllib.loads(metadata)["mods"][0]
            if (mod["modId"], mod["version"]) != ("tnkcore", "1.1.9"):
                raise ValueError("Could not set the Workshop version")
            for entry in baseline.infolist():
                content = metadata.encode("utf-8") if entry.filename == METADATA else baseline.read(entry)
                updated.writestr(entry, content)

            timestamp = baseline.getinfo(METADATA).date_time
            for path in sorted(classes.rglob("*.class")):
                updated.writestr(ZipInfo(path.relative_to(classes).as_posix(), timestamp), path.read_bytes(), ZIP_DEFLATED)
            config = ROOT / "src/main/resources" / CONFIG
            updated.writestr(ZipInfo(CONFIG, timestamp), config.read_bytes(), ZIP_DEFLATED)

        with ZipFile(archive) as updated:
            if updated.testzip() is not None:
                raise ValueError("The Workshop JAR failed its ZIP integrity check")
        archive.replace(output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", required=True, type=Path)
    parser.add_argument("--classpath", required=True, help="NeoForge 1.21.1 compile classpath")
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    build(args.baseline, args.classpath, args.output)
