#!/bin/bash
set -euo pipefail
if [ "$#" != 3 ]; then echo "Usage: ASM_CP=... bash check.sh old.jar new.jar preview.png" >&2; exit 1; fi
: "${ASM_CP:?Use a classpath with ASM and ASM Commons 9.10.1}"
root="$(dirname "$0")"
classes="$(mktemp -d)"
trap 'rm -rf -- "$classes"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -cp "$ASM_CP" -d "$classes" -proc:none "$root"/{Render,Compare,Verify}.java
java -Djava.awt.headless=true -cp "$classes:$ASM_CP" Verify "$1" "$2"
java -Djava.awt.headless=true -cp "$classes:$ASM_CP" Compare "$@"
