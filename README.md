# ROOKX

ROOKX is a native Android chess application built with Kotlin and Jetpack Compose. The interface uses a classic monochrome identity and a warm, traditional chessboard palette.

## Implemented in this build

### Chess board and games
- Legal local chess for two players on one device, backed by chesslib 1.3.7.
- Legal move generation and validation, check, checkmate, stalemate and draw detection.
- Castling, en passant and promotion, with a choice of queen, rook, bishop or knight.
- Board rotation, optional coordinates, legal-target highlighting and four board palettes (classic, walnut, slate and olive).
- Move list in SAN, undo, new game, haptic feedback and move / invalid-move sounds.
- Blindfold input using algebraic chess notation (SAN).
- Built-in clocks with increment and timeout handling. Presets cover bullet, blitz, rapid and classical play, and custom controls allow 1–180 minutes plus 0–60 seconds increment.
- PGN import through Android's file picker. Moves are replayed through legal chess rules. PGN export is also available.
- Current PGN is persisted locally and the position is restored when returning from another screen.
- The saved-game archive recognizes common opening prefixes from PGN (including Ruy Lopez, Italian, Sicilian, French, Caro-Kann, Queen's Gambit, King's Indian and others) and displays the opening name and ECO code where recognized.

### Stockfish and analysis
- Stockfish 19 is compiled for Android ARM64 during the APK workflow from the official `sf_19` source tag.
- Stockfish can play as Black against the user. Strength can be adjusted through 21 levels; these are engine settings, not claimed Elo ratings.
- Single-position evaluation shows the engine score, search depth and principal variation.
- Whole-game PGN analysis evaluates the position before and after each half-move and classifies centipawn loss as best, excellent, good, inaccuracy, mistake or blunder.
- Mate scores are not misrepresented as ordinary centipawn values. Brilliant-move classification is not yet implemented.

Stockfish is distributed under GPL-3.0-or-later. Its license notice and corresponding source reference are included under `app/src/main/assets/stockfish/`.

### Training and progression
- First-run walkthrough with six sections; it can be skipped and restarted from settings.
- Five offline coach profiles and a beginner-coach introduction.
- Five training tracks with eight lessons, knowledge questions, explanations and one-time completion rewards.
- XP, levels and ROOK Coins are persisted locally.
- Daily reward and game-completion rewards have local caps.
- One-time achievements include training, game-completion and Stockfish-win milestones.

### Local tournament tools
- Local tournament setup and participant management.
- Pairing logic for Swiss, knockout and round-robin formats.
- Bye handling, result entry, standings and a locally stored champion.
- Swiss standings now apply Buchholz as the first tie-break after tournament points, with the value shown beside each player.
- Unit tests cover tournament pairings and results.

### Profile, settings and shop
- Local player name, game statistics, last ten results and Stockfish win/loss/draw counts.
- Persistent board, coordinate, legal-move and sound settings.
- Cosmetic board themes and profile-frame inventory using ROOK Coins. Items do not change playing strength.

## What is not online or production-ready

This repository currently builds an offline/local Android app, not a fully hosted online chess service. The following Masterplan parts still need a separately deployed backend and integration:
- Real email registration, email verification, password reset and cloud account recovery.
- Online matchmaking, live games between different devices, reconnection and server clocks.
- Server-authoritative Elo, rankings, tournament results, XP, coins and item inventory.
- Official ROOKX tournaments, live online pairings and organizer/titleholder verification.
- Online chat, predefined chat messages, moderation, reports, blocking and anti-spam enforcement.
- Cloud profile/avatar/flag synchronization and secure account deletion.

These cannot be truthfully enabled by placing local screens or demo data in the APK. They need a real backend, database, hosting, authentication configuration, moderation policy and operator-owned privacy/legal details. Local XP, coins and results can be changed by clearing or modifying app data; they are not secure online currency or rankings.

Other planned game features not yet implemented include premoves, draw-arrow and square-marking gestures, voice/audio blindfold play, an opening explorer, full position-based tactic puzzles, brilliant-move detection and a complete replay browser. The current blindfold mode accepts SAN text rather than spoken moves. The beginner coach is a text introduction, not a live animated opponent.

The project has not been release-signed or prepared for public distribution. A store release still requires real operator details, privacy policy and terms, account/data-deletion workflows for any future online services, accessibility review and device testing.

## Build

The GitHub Actions workflow builds Stockfish 19 for Android ARM64 with Android NDK r27c, runs unit tests and assembles the debug APK.

For a local build, use JDK 17, Android SDK/NDK and Gradle 8.9:

```bash
gradle :app:testDebugUnitTest :app:assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`.

## Main source layout

- `app/src/main/java/com/rook/chess/game/`: board interaction, rules integration and clocks.
- `app/src/main/java/com/rook/chess/StockfishRunner.kt`: UCI engine runner and PGN evaluation.
- `app/src/main/java/com/rook/chess/tournament/`: local tournament pairing and scoring engine.
- `app/src/main/java/com/rook/chess/training/`: authored lessons and training models.
- `app/src/test/`: chess-rule, clock and tournament unit tests.
- `.github/workflows/build-apk.yml`: repeatable Android + Stockfish build pipeline.
