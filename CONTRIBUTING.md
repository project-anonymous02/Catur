# Contributing

Contributions are welcome, with three rules:

1. **Never modify the original APK.** Do not commit the APK, extracted DEX, signing material, credentials or user data.
2. **No unverified claims.** When adding a feature, add a test and record the evidence in `docs/INTEGRATION.md` with an honest status (VERIFIED / PARTIAL / BLOCKED / NOT IMPLEMENTED).
3. **Respect licenses.** Stockfish is GPL-3.0; keep pinned hashes and notices intact. Catur framework code is MIT.

## Development

```sh
tests/run-tests.sh
sh engine/stockfish/fetch-stockfish.sh
```

Keep Java 17 compatible and dependency-free unless a dependency is justified in a documented decision. Avoid comments in code; prefer descriptive names and documentation in `docs/`.

## Scope

Analysis and import only. Do not add automated move submission, live-game instrumentation or anything that alters the target application's runtime behaviour.
