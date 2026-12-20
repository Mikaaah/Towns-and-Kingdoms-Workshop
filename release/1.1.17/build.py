"""Rebuild Workshop 1.1.17 using Python 3 and OpenJDK 21."""
from copy import copy
from hashlib import sha256
from pathlib import Path
from subprocess import run
from sys import argv
from tempfile import TemporaryDirectory
from zipfile import ZipFile

BASE = "ad36abb32c01a7c664c90dcf8d3244bb984262854bd27d1ba8041d8a90bf0e52"
META = "META-INF/neoforge.mods.toml"
PKG = "nl/townsandkingdoms/core/market/"
OUT = "towns-and-kingdoms-workshop-1.1.17-neoforge-1.21.1.jar"
EXPORT = "--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED"

def build(original, output_dir):
    if sha256(original.read_bytes()).hexdigest() != BASE:
        raise ValueError("Expected the unmodified Workshop 1.1.16 jar.")
    output_dir.mkdir(parents=True, exist_ok=True)
    dest = output_dir / OUT
    source = Path(__file__).with_name("ShopArrivalPatch.java")
    with TemporaryDirectory() as work, ZipFile(original) as base:
        run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", EXPORT, "-proc:none",
             "-d", work, str(source)], check=True)
        run(["java", EXPORT, "-cp", work, "ShopArrivalPatch", str(original), work], check=True)
        edits = {PKG + name + ".class": (Path(work) / PKG / (name + ".class")).read_bytes()
                 for name in ("TradeService$1", "TradeStoneEntity")}
        if any(data[:8] != bytes.fromhex("cafebabe00000041") for data in edits.values()):
            raise ValueError("Unexpected class version")
        metadata = base.read(META)
        if metadata.count(b'version="1.1.16"') != 1:
            raise ValueError("Unexpected mod version")
        edits[META] = metadata.replace(b'version="1.1.16"', b'version="1.1.17"')
        with ZipFile(dest, "x") as jar:
            for info in base.infolist():
                jar.writestr(copy(info), edits.get(info.filename, base.read(info)))
        with ZipFile(dest) as jar:
            if jar.testzip() is not None or base.namelist() != jar.namelist():
                raise ValueError("Archive check failed")
            different = {p for p in jar.namelist() if jar.read(p) != base.read(p)}
            if different != set(edits) or any(jar.read(p) != v for p, v in edits.items()):
                raise ValueError("Unexpected changes")
            print("Unchanged entries:", len(jar.namelist()) - len(edits))
            print("Changed entries:", *sorted(different), sep="\n")
        print(sha256(dest.read_bytes()).hexdigest(), dest)

if __name__ == "__main__":
    if len(argv) not in (2, 3):
        raise SystemExit("python3 build.py <workshop-1.1.16.jar> [output-directory]")
    build(Path(argv[1]), Path(argv[2]) if len(argv) == 3 else Path("out"))
