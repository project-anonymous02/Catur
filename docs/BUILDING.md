# Building Catur

## Requirements

| Tool | Purpose | Available in this analysis environment? |
|---|---|---|
| JDK 17+ | Compile and run the Java 17 framework and tests | Yes (OpenJDK 17.0.20) |
| POSIX shell, `sha256sum`, `curl` | Pinned engine download and verification | `sha256sum` local; `curl` in the Composio sandbox |
| GNU make + g++/clang++ | Build host Stockfish for UCI verification | In the Composio sandbox |
| Android SDK + NDK r27c+ | Build the ARM64 Android engine and an APK | **No — not available here** |
| Gradle + Android SDK 35 | Build the real companion APK | **No locally**; CI job `android-app` builds it on ubuntu-latest |
| Composio sandbox | Heavy GitHub API calls and Stockfish native build | Used |

## 1. Framework (portable Java 17, no external dependencies)

```sh
tests/run-tests.sh
```

The script compiles every portable `.java` file into `build/classes` (Android-only sources under `android/app/src/main/java/` are excluded) and runs seven suites: chess rules (43 checks), UCI parsing (19), engine lifecycle (17), normalization/controller (11), Chess.com Android share/file provider (13), accessibility parser/sync (22), and position adapter (13). Total: 138 checks. All tests are plain Java with a small assertion helper; no JUnit download is required.

### Android companion module (real Gradle app)

`android/` is a standalone Gradle project (`settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`) that assembles a real debug APK. It reuses the portable Java modules through `sourceSets` instead of duplicating code:

- `android/integration/` — provider, parser, adapter, sync/state (portable, unit-tested locally);
- `android/app/` — manifest, `ChessComShareActivity`, `CaturAccessibilityService`, `IntegrationActivity`, resources;
- `chess-core`, `engine/uci`, `engine/engine-manager`, `integration/*` — shared Java sources.

```sh
gradle -p android --no-daemon :app:assembleDebug
```

Local build is not possible here (no SDK/Gradle). CI job `android-app` performs this heavy step on GitHub Actions and uploads `app-debug.apk`. See `docs/CHESSCOM_ANDROID_INTEGRATION.md`.

## 2. Stockfish 19 (host verification build)

```sh
sh engine/stockfish/fetch-stockfish.sh
```

The script pins the official `sf_19` source archive, the GPL `Copying.txt`, and the NNUE network with the SHA-256 hashes recorded in `docs/ENGINE_ARCHITECTURE.md`, verifies each before use, then builds with `make build ARCH=x86-64`. The resulting binary is a **host** executable used to verify real UCI traffic; it is not shipped in an Android APK.

Optional smoke test:

```sh
printf 'uci\nisready\nposition fen rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1\ngo depth 6\nquit\n' | build/stockfish/Stockfish-sf_19/src/stockfish
```

## 3. Android ARM64 engine (requires NDK, not verifiable here)

With NDK r27c+ installed and `aarch64-linux-android29-clang++` on `PATH`:

```sh
CATUR_BUILD_ANDROID=1 sh engine/stockfish/fetch-stockfish.sh
```

This runs `make build ARCH=arm64-universal COMP=ndk`, the Android cross-compile mode declared by upstream Stockfish. Place the resulting executable under `src/main/jniLibs/arm64-v8a/` with `android:extractNativeLibs="true"`, or wrap the engine in JNI as described in `native/android/README.md`.

## 4. Repository hygiene

- `build/` and downloaded engine artifacts are ignored by `.gitignore`.
- No APK, binary, signing key or credential is committed.
- The original `/sdcard/Download/Catur/Catur.apk` is never copied into the repository.
