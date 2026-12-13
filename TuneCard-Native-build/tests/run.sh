#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" app/src/main/java/com/tunecard/nativeapp/Lyrics.java tests/LyricsTest.java
java -cp "$tmp" LyricsTest
javac -d "$tmp" tests/ParseSources.java
java -cp "$tmp" ParseSources app/src/main/java

java -cp "$tmp" ParseSources app/src/androidTest/java
