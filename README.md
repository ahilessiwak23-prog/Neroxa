# ROOK Chess

ROOK is a native Android chess-training project built with Kotlin and Jetpack Compose.

## Current foundation
- Native Android app shell and chess-focused dark interface.
- Selectable play modes: Classical, Blitz, Rapid, Chess960 and Training (UI foundation).
- Board and blindfold-mode preview.
- Five selectable coach profiles: Grandmaster, Tactics, Opening, Endgame and Personal.
- Offline coach dialogue with thinking prompts and tailored drills.
- Training center with five tracks and eight authored lessons.
- Lesson objectives, explanations, challenges and coach tips.
- Local in-memory XP and lesson-completion progress.
- Spaced-repetition scheduling model for review cards.
- Weekly training-plan model.
- Time-control presets and clock state model.
- Move-review data model with quality categories.
- GitHub Actions workflow for building a debug APK.

## Build
Requires JDK 17 and Gradle 8.9:

```bash
gradle :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Important current limitations
This is an actively developed foundation, not yet a Chess.com replacement. The visible board is still a non-playable UI preview. The training lessons are explanatory content, and completing a lesson currently records demo progress in memory only. There is not yet a legal chess-rules engine, Stockfish integration, puzzle position validator, PGN importer, account system, online multiplayer, or cloud sync. No engine evaluation is claimed unless a real engine is connected.

## Development roadmap
1. Add complete legal chess rules, move history, check/checkmate, promotion, castling and en passant.
2. Connect an on-device Stockfish engine and show principal variations and evaluation.
3. Turn training lessons into interactive board exercises with validated answers.
4. Persist games, progress, settings and spaced-repetition cards locally.
5. Add PGN import/export, game replay, opening explorer and game analysis.
6. Add secure accounts, online matchmaking, ratings and tournaments.
7. Polish accessibility, animations, themes and performance.
