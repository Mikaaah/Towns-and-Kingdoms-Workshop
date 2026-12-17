#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1-}" in
  livecheck|verify) probe="tests/$1";;
  *) echo 'Choose verify or livecheck, then supply the test server mods directory.' >&2; exit 1;;
esac
source classpath.sh
CP="$CP:$(find -L "$2" -name '*.jar' | paste -sd:)"
mkdir -p "$probe/build/META-INF"
java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -proc:none -cp "$CP" -d "$probe/build" "$probe/Probe.java"
cat > "$probe/build/META-INF/neoforge.mods.toml" <<'TOML'
modLoader="javafml"
loaderVersion="[4,)"
license="All rights reserved"
[[mods]]
modId="tnkcombatprobe"
version="1.0"
displayName="TNK Combat Diagnostic Test Only"
description="Spawns transient mobs on test worlds. Never deploy to a real server."
TOML
(cd "$probe/build" && python3 -m zipfile -c ../tnkcombatprobe.jar META-INF dev)
