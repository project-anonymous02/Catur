#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
OUT="$ROOT/build/classes"
rm -rf "$OUT"
mkdir -p "$OUT"
find "$ROOT" -path "$ROOT/build" -prune -o -name '*.java' -type f -print \
  | grep -v '/android/app/src/main/java/' > "$ROOT/build/sources.txt"
javac --release 17 -encoding UTF-8 -d "$OUT" @"$ROOT/build/sources.txt"
CP="$OUT"
java -cp "$CP" com.catur.tests.TestSupport >/dev/null 2>&1 || true
java -cp "$CP" com.catur.chess.ChessCoreTest
java -cp "$CP" com.catur.uci.UciParserTest
java -cp "$CP" com.catur.engine.EngineManagerTest
java -cp "$CP" com.catur.normalizer.PositionNormalizerTest
java -cp "$CP" com.catur.android.ChessComAndroidProviderTest
java -cp "$CP" com.catur.android.AccessibilityBoardParserTest
java -cp "$CP" com.catur.android.ChessComPositionAdapterTest
