# Android native integration notes

## Goal

Run the pinned Stockfish 19 engine on Android ARM64 (`arm64-v8a`) without modifying the Chess.com APK.

## Options evaluated

1. **Executable in `lib/arm64-v8a/` + `ProcessBuilder`** — `ProcessEngineTransport` already speaks UCI to any process. Place the NDK-built Stockfish executable in `src/main/jniLibs/arm64-v8a/` and set `android:extractNativeLibs="true"` so the installer unpacks it with an executable bit. Limits: some OEMs restrict executable memory/processes; startup cost per analysis session is higher; stdout must be drained continuously (already handled by the reader thread).
2. **JNI in-process engine** — wrap Stockfish's UCI loop (`uci.h`/`uci.cpp`) in a small JNI library exposing `send(String)` and a blocking `readLine()`; implement `EngineTransport` with those calls. Best latency and no process restrictions, but requires NDK build + C++ bridge that cannot be compiled in this environment.
3. **Stockfish.js/WASM Worker** — portable but browser-bound; not chosen for a native framework.

## Verified and unverified

- VERIFIED: upstream Stockfish 19 Makefile supports `COMP=ndk` with NDK r27c+ and selects `aarch64-linux-android29-clang++` for `ARCH=arm64-universal`.
- VERIFIED: host x86_64 Stockfish 19 build and UCI handshake/search.
- NOT VERIFIED: ARM64 artifact, Android `ProcessBuilder` execution, JNI loading. No SDK/NDK/device is available here.

## Build command (on a machine with NDK r27c+)

```
make build ARCH=arm64-universal COMP=ndk
```

The resulting binary must be checked with `readelf -h` for `Machine: AArch64` before packaging, and its SHA-256 recorded in the release notes. Do not ship a desktop binary as an Android library.

## Licensing

Stockfish is GPL-3.0. Distributing the ARM64 binary in an APK obliges the distributor to provide the GPL license text and corresponding source. `engine/stockfish/fetch-stockfish.sh` verifies both at build time.
