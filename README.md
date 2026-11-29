# ROOKX

ROOKX is a native Android chess application built with Kotlin, Jetpack Compose and chesslib. The visual identity is intentionally traditional: a light paper-like interface, monochrome rook mark and warm wooden board colors.

## Working in the current Android build

- Legal standard chess for local two-player games on one device.
- Chess rules, legal move generation, check, checkmate, stalemate, draws, castling, en passant and promotion selection powered by chesslib.
- Adjustable clocks with bullet, blitz, rapid and classical presets, including 1+0, 1+1, 2+1, 3+0, 3+2, 5+0, 5+3, 10+0, 10+5, 15+10, 30+0, 60+0 and 90+30, plus custom controls.
- Local Stockfish 19 ARM64 engine opponent and position/game analysis. GitHub Actions compiles the engine from the official Stockfish source for the APK.
- Adjustable Stockfish skill setting (not represented as a claimed Elo rating).
- PGN import, export, replay into a legal board position and full-game analysis.
- Board rotation, blindfold SAN input, legal-move hints, board themes, coordinates, move feedback and undo/restart controls.
- Five offline coach profiles, authored beginner-friendly lessons, quiz questions and local lesson progress.
- Local Swiss, round-robin and knockout tournament management with pairings, results and standings.
- Local profile, statistics, achievements, XP, daily rewards, ROOK Coins and a cosmetic-only inventory/shop.
- First-run tutorial and persistent local preferences/progress.

## Build and tests

The repository's GitHub Actions workflow builds Stockfish 19 for Android ARM64, runs JVM unit tests and assembles a debug APK.

Local build prerequisites: JDK 17, Android SDK/NDK r27c and Gradle 8.9.

```bash
gradle :app:testDebugUnitTest :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Features that are not live yet

The following Masterplan items need a real ROOKX backend and must not be presented as working online features:

- E-mail registration and verification, login, password reset and cloud profiles.
- Live matchmaking and games against other people on separate devices.
- Server-authoritative Elo/rating pools, leaderboards, player statistics and title verification.
- Official and community online tournaments, live pairings and server-validated prizes.
- Online chat, reports, blocking, moderation and anti-spam enforcement.
- Cloud-synced inventory, XP and ROOK Coins. Local rewards are device-local and can be modified on that device; they are not secure competitive currency.
- Account deletion workflows, production privacy policy, operator contact details and release compliance.

A production online release requires a deployed backend, configured secrets, database rules, authentication policies, moderation operations, privacy/legal review and integration tests. No fake login, online opponent or official-title verification is substituted for those dependencies.

## Licensing

- chesslib is used under Apache License 2.0.
- Stockfish is GPLv3. The build downloads the official Stockfish source and builds it for ARM64. Distributions must provide the corresponding source and preserve all required GPL notices and license terms. See `app/src/main/assets/stockfish/Copying.txt`.

## Project direction

ROOKX is chess-only. The target product includes local play, engine analysis, lessons and coaches, player accounts, live online chess, rated time controls, tournaments, moderation, cosmetics and progress systems. Online functions are a separate backend milestone rather than local UI mockups.
