"""Build Workshop 1.1.10 with the Sculksaur health and damage fix."""

import argparse
import hashlib
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory
import tomllib
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo


ROOT = Path(__file__).resolve().parents[1]
BASELINE_SHA256 = "00bd35ec5e2715fb8b5407ebcfe9e9a0a5a4d5bd5668c60daaa407e1ee3c08f4"
METADATA = "META-INF/neoforge.mods.toml"
SOURCE = ROOT / "src/main/java/nl/townsandkingdoms/core/compat/archiedinosaurs/SculksaurHealthFix.java"


def build(baseline_path: Path, classpath: str, output: Path) -> None:
    with baseline_path.open("rb") as source:
        if hashlib.file_digest(source, "sha256").hexdigest() != BASELINE_SHA256:
            raise ValueError("Expected the Workshop 1.1.9 JAR with the Spiral Abyss reconnect fix")
    if baseline_path.resolve() == output.resolve():
        raise ValueError("Choose a separate output path for the Workshop 1.1.10 JAR")

    compiler = ["javac"] if shutil.which("javac") else ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main"]
    output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=output.parent) as directory:
        directory = Path(directory)
        classes = directory / "classes"
        classes.mkdir()
        subprocess.run(
            [*compiler, "--release", "21", "-proc:none", "-classpath", classpath,
             "-d", str(classes), str(SOURCE)],
            check=True,
        )

        archive = directory / "workshop.jar"
        with ZipFile(baseline_path) as baseline, ZipFile(archive, "w") as updated:
            metadata = baseline.read(METADATA).decode("utf-8").replace('version="1.1.9"', 'version="1.1.10"', 1)
            mod = tomllib.loads(metadata)["mods"][0]
            if (mod["modId"], mod["version"]) != ("tnkcore", "1.1.10"):
                raise ValueError("Could not set the Workshop version")
            for entry in baseline.infolist():
                content = metadata.encode("utf-8") if entry.filename == METADATA else baseline.read(entry)
                updated.writestr(entry, content)

            timestamp = baseline.getinfo(METADATA).date_time
            for path in sorted(classes.rglob("*.class")):
                entry = ZipInfo(path.relative_to(classes).as_posix(), timestamp)
                updated.writestr(entry, path.read_bytes(), ZIP_DEFLATED)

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
