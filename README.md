# ROOK Chess

ROOK is a native Android chess-training app built with Kotlin and Jetpack Compose.

## Implemented foundation

- Native Android app shell and chess-focused dark interface.
- Interactive local two-player board powered by **chesslib 1.3.7 (Apache-2.0, JitPack)** (Apache-2.0).
- Legal move generation, move execution, side-to-move display, check/checkmate/stalemate/draw status.
- Chess rules delegated to the library, including castling, en passant and promotion move generation.
- Selectable play-mode UI: Classical, Blitz, Rapid, Chess960 and Training (mode-specific rules/clocks are not yet wired).
- Blindfold-mode preview.
- Five selectable coach profiles and offline coaching prompts.
- Training center with five tracks and eight authored lessons.
- Lesson objectives, explanations, challenges and coach tips.
- In-memory lesson XP/progress demo.
- Spaced-repetition scheduling model, weekly training-plan model, time-control presets and move-review data model.
- GitHub Actions workflow for a debug APK.

## Build

Requires JDK 17 and Gradle 8.9:

```bash
gradle :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Important limitations

This is an actively developed app, **not yet a finished Chess.com replacement**. The board supports legal local two-player moves, but there is no Stockfish engine or computer opponent yet. The visible training lessons are not yet interactive position puzzles. Lesson progress is currently in memory and resets when the app process ends. There is no full move-history/replay UI, PGN import/export UI, opening explorer, persistent Room database, online multiplayer, account system or cloud sync. Chess960 mode is only a selector and does not yet activate Chess960 rules. The blindfold screen is a preview, not a complete audio/notation game mode.

The app must not be described as fully tested or release-ready until the Android build and automated tests have passed.

## Development roadmap

1. Complete board interaction: move history, undo, promotion selection, board orientation and accessible input.
2. Integrate and validate an on-device Stockfish UCI engine.
3. Turn training lessons into interactive board exercises with validated answers.
4. Persist games, progress, settings and spaced-repetition cards locally.
5. Add PGN import/export, game replay, opening explorer and game analysis.
6. Add secure accounts, online matchmaking, ratings and tournaments.
7. Polish accessibility, animations, themes, performance and release signing.
