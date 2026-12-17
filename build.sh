#!/bin/bash
set -euo pipefail
base="$(realpath "$1")"
cd "$(dirname "$0")"
source classpath.sh
mkdir -p out
temp="$(mktemp -d)"
trap 'rm -rf -- "$temp"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -encoding UTF-8 -proc:none -cp "$CP" -d "$temp" $(find src/main/java/nl/townsandkingdoms/core/compat/spellbalance -name '*.java')
python3 -B assemble.py "$base" "$temp" "out/towns-and-kingdoms-workshop-1.1.16-neoforge-1.21.1.jar"
