# Integration Capability Matrix

Statuses: VERIFIED (observed in this environment), PARTIAL (evidence exists but runtime path unverified), BLOCKED (no legitimate interface available), NOT IMPLEMENTED (no code exists).

| Capability | Status | Evidence |
|---|---|---|
| APK analysis | VERIFIED | `docs/APK_ANALYSIS.md`; decoded manifest, DEX inventory of 8 DEX files, asset inspection; original SHA-256 `4e9400fe…` preserved. |
| Manifest/component inventory | VERIFIED | `analysis/manifest/AndroidManifest.decoded.xml`; 182 activities, 23 services, 26 receivers, 12 non-exported providers. |
| DEX class/method inventory | VERIFIED | `analysis/decompiled/dex_focused_inventory.txt`, `dex_string_evidence.txt`; custom Python DEX parser, no fabricated decompilation. |
| Full bytecode decompilation | BLOCKED | JADX/APKTool not installed on the analysis host; focused inventories committed instead of fabricated method bodies. |
| Native library analysis of target | BLOCKED | No `.so` in the supplied base APK; ABI split (`base__abi`) not supplied. |
| Position extraction (automatic, live) | BLOCKED | No exported provider/service/receiver/API in the target manifest; internal FEN/PGN objects are inaccessible without modifying the app. Not implemented. |
| Share-intent position input | PARTIAL | Target app contains `onSharePGNClicked`, `SharePgn(pgn=`, `android.intent.action.SEND`, `text/plain`, `createChooser`; Catur implements `ShareTextPositionProvider`. End-to-end device share test not run (no Android runtime here). |
| Clipboard/manual FEN input | PARTIAL | Target contains `CopyFen(fen=)`, `CopyFenClicked`; Catur implements `ManualPositionProvider` and `FilePositionProvider`. Manual paste tested via unit tests. |
| FEN support | VERIFIED | `Fen.parse`/`toFen` strict six-field handling; 43 chess-core checks pass, including metadata validation and rejection cases. |
| PGN support | VERIFIED | `PgnDocument` parses headers/comments/variations, SAN replay with per-ply FEN snapshots; verified against known final FENs. |
| UCI move-sequence replay | VERIFIED | `PgnDocument.replayUci` verified against expected FEN. |
| Legal moves / castling / en passant / promotion / mate / stalemate | VERIFIED | `ChessCoreTest` (43 checks) with known positions. |
| Stockfish execution (host) | VERIFIED | Stockfish 19 built from pinned official source in the Composio sandbox; `uciok`, `readyok`, `bestmove a2a3` observed. |
| UCI protocol layer | VERIFIED | `UciParserTest` (19 checks) and `EngineManagerTest` (17 checks) with a scripted transport; handshake uses protocol tokens, not sleeps. |
| Engine manager lifecycle (init/cancel/restart/close) | VERIFIED | `EngineManagerTest`; stale-result rejection and non-blocking `stop()` asserted. |
| Engine manager against real Stockfish process | PARTIAL | Java transport and real engine were each verified separately; cross-filesystem constraints prevented running the Java manager against the sandbox-built binary. |
| Android ARM64 engine build | BLOCKED | No Android NDK/SDK in this environment. Upstream command documented (`make build ARCH=arm64-universal COMP=ndk`). |
| Android device runtime / accessibility check | NOT IMPLEMENTED | No physical device/emulator available; accessibility board announcer exists in resources but was not runtime-verified. |
| Automated move submission to target app | BLOCKED | Deliberately out of scope: requires modifying/instrumenting the target app and raises Fair Play concerns. |

## Honest conclusion

Catur is a **verified integration framework with user-driven position input**. It is not a live, automatic connection to the Chess.com APK: the supplied application exposes no external position API. Any claim of automatic live extraction would be false.
