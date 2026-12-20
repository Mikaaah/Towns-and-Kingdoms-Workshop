#!/bin/bash
# Keep test doubles off the real game and build classpaths.
# Use ORIGINAL_JAR and FIXED_JAR to pass absolute paths when using release names.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
original="${ORIGINAL_JAR:-$here/../original.jar}"
fixed="${FIXED_JAR:-$here/../fixed.jar}"
original="$(realpath "$original")"
fixed="$(realpath "$fixed")"
tmp="$(mktemp -d)"
trap 'rm -rf -- "$tmp"' EXIT
cd "$tmp"
python3 "$here/gen.py"
mkdir out
java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -proc:none \
    -cp "$original" -d out $(find gen -name '*.java') "$here/Check.java"
for name in "${@:-original}"; do
  case "$name" in
    original) jar="$original" ;;
    fixed) jar="$fixed" ;;
    *) echo "Expected original or fixed" >&2; exit 2 ;;
  esac
  java -Xverify:all -cp "out:$jar" nl.townsandkingdoms.core.market.Check "$name"
done
