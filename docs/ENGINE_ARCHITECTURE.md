# Engine Architecture — Stockfish 19

## 1. Selected engine

| Property | Value | Evidence |
|---|---|---|
| Engine | Stockfish 19 (stable tag `sf_19`, published 2026-09-05) | GitHub API via Composio: release list; `sf_19` is the newest stable release, newer `stockfish-dev-20261130-96b1f64e` is a development build and was intentionally not used. |
| Source | `https://github.com/official-stockfish/Stockfish` | Official repository. |
| Source archive SHA-256 | `519b653d0d1ffb96531d982ccbe5c6a19425e8388e0e3c2f70f34b424ab32d76` | `sha256sum sf.tar.gz` in the Composio sandbox. |
| License file SHA-256 (`Copying.txt`) | `3972dc9744f6499f0f9b2dbf76696f2ae7ad8af9b23dde66d6af86c9dfb36986` | `sha256sum Copying.txt`. |
| Default network | `nn-1a298aa575a0.nnue` | `src/evaluate.h` `EvalFileDefaultName`. |
| Network SHA-256 | `1a298aa575a085434d29027978dc36867fe9c5bcea9376654b7a8eba1e52dfc2` | `sha256sum`, matches the filename prefix convention required by `scripts/net.sh`. |
| Version string | `Stockfish 19` | `src/misc.cpp` `constexpr std::string_view version = "19"` and runtime `id name Stockfish 19`. |
| License | GPL-3.0-or-later | Stockfish `Copying.txt`, README section "License". |

No binary is committed to this repository. `engine/stockfish/fetch-stockfish.sh` downloads the pinned source, verifies all hashes, and builds locally.

## 2. Host verification performed

In the Composio sandbox (x86_64, g++ 14.2.0, GNU make 4.4.1):
1. Downloaded the pinned archive and license; verified SHA-256 above.
2. Downloaded and verified the NNUE network.
3. Built with `make -j1 build ARCH=x86-64` from `Stockfish-sf_19/src`.
4. Result: ELF 64-bit LSB PIE x86-64 executable, dynamically linked; binary SHA-256 `f281e3e09f40e23ed7570589fb58eb9a25ebfb42022ff526810b9da9a5ae7b3c`.
5. UCI smoke test with `uci`, `isready`, `position fen <start>`, `go depth 8`, `quit` produced `id name Stockfish 19`, `uciok`, `readyok`, and `bestmove a2a3`.

This is a **host** verification only. It does not imply that a desktop binary runs on Android.

## 3. Transport evaluation

| Option | Assessment | Decision |
|---|---|---|
| Ship Stockfish.js/WASM in a WebView Worker (as ChessPilot-Copy does) | Requires AndroidX WebView, asset host, ~40 MB JS+WASM; works but is browser-bound and is not the target app's architecture. | Rejected: Catur is a native integration framework; no need to mirror ChessPilot's WebView. |
| JNI in-process native library | Best performance; requires C++ bridge code, NDK, and careful lifecycle handling. | Documented as the preferred future Android transport; not compiled here because no NDK is available. |
| UCI process transport (`ProcessEngineTransport`) | Portable, testable on the JVM, uses standard UCI text; on Android an executable placed in `nativeLibraryDir` can be launched with `ProcessBuilder` when `extractNativeLibs=true`, but OEM restrictions and executable-bit handling vary. | **Implemented** as the default transport, with `EngineTransport` abstraction so a JNI implementation can replace it without changing `EngineManager`. |
| Fake/scripted transport | Deterministic unit tests without an engine process. | Implemented for tests. |

## 4. Lifecycle and concurrency

`EngineManager` owns one transport and a single daemon worker thread:

1. `initialize()` — send `uci`, wait for exact `uciok`; send `setoption name Hash value N`, `setoption name Threads value N`, `isready`, wait for exact `readyok`. No sleeps.
2. `analyze(fen, depth, movetime, multipv, callback)` — validates FEN via `chess-core`, increments a generation counter, cancels an active search, and submits one task to the worker. Every callback is gated on `requestId == generation`, so A→B→A sequences cannot deliver stale results.
3. `runAnalysis()` — sends `setoption name MultiPV`, `position fen <six-field-fen>`, then `go depth N` or `go movetime N`; reads lines until `bestmove`; resets MultiPV to 1 for ranked searches.
4. `stop()` — sends `stop` and invalidates in-flight work without blocking the caller.
5. `restart()` — closes the transport and performs a fresh handshake.
6. `close()` — invalidates work, closes transport (`quit` where supported), shuts down the executor.

`UciParser` extracts depth, seldepth, multipv, score `cp`/`mate`, nodes, nps and PV; mate scores are mapped outside the centipawn range. Malformed recognized fields invalidate the line instead of producing partial results.

## 5. Android native strategy

Stockfish's own Makefile supports Android cross-compilation with NDK r27c or later:

```
make build ARCH=arm64-universal COMP=ndk
```

with `aarch64-linux-android29-clang++` from the NDK toolchain on `PATH`. The resulting `libstockfish.so` (or an executable in `lib/arm64-v8a/`, `extractNativeLibs=true`) targets **ARM64 (`arm64-v8a`)**, matching the analysis host architecture (`aarch64`) and modern Android devices. A 32-bit ARM build is not targeted.

**Blocked in this environment:** no Android SDK or NDK is installed, and the host has no `aarch64-linux-android*-clang++`. Therefore no ARM64 binary was built, and Android runtime loading is **NOT VERIFIED**. `native/android/README.md` documents the exact steps for a machine with the NDK.

## 6. Licensing

Stockfish 19 is GPL-3.0. Distributing an APK containing a Stockfish binary requires including the GPL license text and making the corresponding source available. `engine/stockfish/fetch-stockfish.sh` downloads and verifies `Copying.txt` alongside the source; `THIRD_PARTY_NOTICES.md` records the attribution.
