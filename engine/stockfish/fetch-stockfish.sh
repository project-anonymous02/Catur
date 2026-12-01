#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
WORK=${CATUR_ENGINE_WORK:-"$ROOT/build/stockfish"}
TAG=sf_19
ARCHIVE=Stockfish-$TAG.tar.gz
ARCHIVE_SHA=519b653d0d1ffb96531d982ccbe5c6a19425e8388e0e3c2f70f34b424ab32d76
LICENSE_SHA=3972dc9744f6499f0f9b2dbf76696f2ae7ad8af9b23dde66d6af86c9dfb36986
NET=nn-1a298aa575a0.nnue
NET_SHA=1a298aa575a085434d29027978dc36867fe9c5bcea9376654b7a8eba1e52dfc2

mkdir -p "$WORK"
cd "$WORK"
sha() { sha256sum "$1" | cut -d' ' -f1; }
verify() { actual=$(sha "$1"); if [ "$actual" != "$2" ]; then echo "SHA-256 mismatch for $1: $actual" >&2; exit 1; fi; echo "verified $1"; }

if [ ! -f "$ARCHIVE" ] || [ "$(sha "$ARCHIVE")" != "$ARCHIVE_SHA" ]; then
  curl -fsSL -o "$ARCHIVE" "https://github.com/official-stockfish/Stockfish/archive/refs/tags/$TAG.tar.gz"
fi
verify "$ARCHIVE" "$ARCHIVE_SHA"

if [ ! -f Copying.txt ] || [ "$(sha Copying.txt)" != "$LICENSE_SHA" ]; then
  curl -fsSL -o Copying.txt "https://raw.githubusercontent.com/official-stockfish/Stockfish/$TAG/Copying.txt"
fi
verify Copying.txt "$LICENSE_SHA"

tar -xzf "$ARCHIVE"
SRC="$WORK/Stockfish-$TAG/src"
cd "$SRC"
if [ ! -f "$NET" ] || [ "$(sha "$NET")" != "$NET_SHA" ]; then
  curl -fsSL -o "$NET" "https://github.com/official-stockfish/networks/raw/master/$NET"
fi
verify "$NET" "$NET_SHA"

if [ "${CATUR_BUILD_ANDROID:-0}" = "1" ]; then
  make build ARCH=arm64-universal COMP=ndk
else
  make build ARCH=x86-64
fi

echo
echo "Stockfish 19 source and license verified. Binary: $SRC/stockfish"
echo "Host smoke test: printf 'uci\\nisready\\ngo depth 4\\nquit\\n' | $SRC/stockfish"
