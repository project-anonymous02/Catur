# Third-party notices

## Stockfish 19

- Project: https://github.com/official-stockfish/Stockfish
- Stable tag: `sf_19`; version string: `Stockfish 19`
- License: GNU General Public License v3.0 (GPL-3.0-or-later); full text is `Copying.txt` in the upstream source archive.
- Pinned source SHA-256: `519b653d0d1ffb96531d982ccbe5c6a19425e8388e0e3c2f70f34b424ab32d76`
- Pinned `Copying.txt` SHA-256: `3972dc9744f6499f0f9b2dbf76696f2ae7ad8af9b23dde66d6af86c9dfb36986`
- NNUE network `nn-1a298aa575a0.nnue` SHA-256: `1a298aa575a085434d29027978dc36867fe9c5bcea9376654b7a8eba1e52dfc2`
- No Stockfish binary is committed to this repository. `engine/stockfish/fetch-stockfish.sh` downloads and verifies the source, license and network before building.

## ChessPilot-Copy (reference only)

- Project: https://github.com/project-anonymous02/ChessPilot-Copy
- No source code was copied. Design concepts adapted: strict FEN validation, metadata-incomplete labelling, protocol-token handshakes, generation-based stale-result rejection, pinned engine hashes.
- The reference uses `com.github.bhlangonijr:chesslib` (Apache-2.0); Catur implements its own dependency-free chess core and does not include that library.

## Target APK (analysis only)

- `com.chess` / Chess.com Android client; the APK is not redistributed, modified or included here.
- Only non-sensitive metadata (manifest structure, class names, method names, selected string constants) is published in `analysis/` and `docs/`.

## Catur framework code

- MIT License (see `LICENSE`). The MIT-licensed framework does not link GPL code at build time; the GPL obligations apply only when a Stockfish binary is distributed.
