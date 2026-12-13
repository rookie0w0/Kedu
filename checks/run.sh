#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
kotlinc app/src/main/java/com/rylan/kedu/domain/Annotations.kt checks/AnnotationChecks.kt -include-runtime -d "$tmp/check.jar"
java -jar "$tmp/check.jar"
