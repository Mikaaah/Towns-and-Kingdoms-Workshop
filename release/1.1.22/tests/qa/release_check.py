"""Check the packaged XP implementation in isolation before publishing Workshop."""
import os
from pathlib import Path
import subprocess
import tempfile

from check import HERE, metadata, one
from fixtures import fixtures


def main():
    jar = one(HERE.parent.parent, "towns-and-kingdoms-workshop-1.1.22-neoforge-1.21.1.jar")
    metadata(jar)
    with tempfile.TemporaryDirectory() as work:
        sources = []
        for name, body in fixtures.items():
            package, cls = name.rsplit(".", 1)
            path = Path(work) / (cls + ".java")
            path.write_text("package " + package + ";\n" + body, encoding="utf-8")
            sources.append(path)
        subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main",
                        "-proc:none", "-source", "21", "-target", "21", "-encoding", "UTF-8",
                        "-d", work, "-cp", jar, *sources, HERE / "Behavior.java"], check=True)
        subprocess.run(["java", "-ea", "-Xverify:all", "-cp",
                        work + os.pathsep + str(jar), "Behavior"], check=True)


if __name__ == "__main__":
    main()
