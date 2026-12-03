#!/usr/bin/env bash
set -euo pipefail

project_dir=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
classes=$(mktemp -d "${TMPDIR:-/tmp}/weboard-core-test.XXXXXX")
trap 'rm -rf -- "$classes"' EXIT
mapfile -d '' sources < <(find "$project_dir/core/src/main/java" "$project_dir/core/src/test/java" -name '*.java' -print0)

if command -v javac >/dev/null 2>&1; then
    javac --release 17 -encoding UTF-8 -d "$classes" "${sources[@]}"
else
    # Some runtime bundles include jdk.compiler without the cross-release ct.sym.
    java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -encoding UTF-8 -d "$classes" "${sources[@]}"
fi
java -ea -cp "$classes" org.weboard.core.CoreTests
