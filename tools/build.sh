#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_DIR="${OUT_DIR:-$ROOT_DIR/dist}"
SMALI_JAR="${SMALI_JAR:-}"

mkdir -p "$OUT_DIR"

echo "[*] Building static ARM64 suid binary..."
aarch64-linux-gnu-gcc -static -O2 -Wall -Wextra \
  "$ROOT_DIR/tools/suid.c" -o "$OUT_DIR/suid"
echo "[+] Built $OUT_DIR/suid"

if [ -z "$SMALI_JAR" ]; then
  for candidate in \
    "$ROOT_DIR/smali.jar" \
    "/usr/share/java/smali.jar" \
    "/tmp/opencode/smali.jar"; do
    if [ -f "$candidate" ]; then
      SMALI_JAR="$candidate"
      break
    fi
  done
fi

if [ -n "$SMALI_JAR" ] && [ -f "$SMALI_JAR" ]; then
  echo "[*] Assembling network-control.dex via $SMALI_JAR..."
  java -jar "$SMALI_JAR" assemble --api 34 \
    "$ROOT_DIR/tools/HonorNetworkControl.smali" -o "$OUT_DIR/network-control.dex"
  echo "[+] Built $OUT_DIR/network-control.dex"
else
  echo "[!] smali.jar not found; set SMALI_JAR=/path/to/smali.jar to build network-control.dex" >&2
  exit 1
fi
