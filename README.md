# ROOK Chess

ROOK is a native Android chess application built with Kotlin and Jetpack Compose.

## Foundation 0.1.0
- Native Android application shell
- Dark, chess-focused interface
- Mode selection: Classical, Blitz, Rapid, Chess960 and Training
- Board presentation prototype and blindfold-mode entry point
- Selectable Grandmaster, Tactics, Opening, Endgame and Personal Coach profiles
- Basic settings panel
- GitHub Actions workflow for building and uploading a debug APK

## Build
Requires JDK 17 and Gradle 8.9:

```bash
gradle :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Roadmap
1. Implement complete legal chess rules, move history, check/checkmate and PGN.
2. Persist local games and analysis.
3. Integrate on-device Stockfish with configurable analysis depth.
4. Connect coach feedback to engine evaluations and player history.
5. Add puzzles, opening/endgame lessons, replay and clock controls.
6. Add online play and public-game import through a secure service.

**Current limitation:** the board is a UI prototype, not yet a playable chess engine. Coach profiles are selectable foundations; engine-backed coaching is planned.
