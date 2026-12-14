# Chess Alarm

[![CI](https://github.com/Ah3ron/chess-alarm/actions/workflows/ci.yml/badge.svg)](https://github.com/Ah3ron/chess-alarm/actions/workflows/ci.yml)
[![Release](https://github.com/Ah3ron/chess-alarm/actions/workflows/release.yml/badge.svg)](https://github.com/Ah3ron/chess-alarm/actions/workflows/release.yml)

An Android alarm clock that can only be dismissed by solving chess puzzles.
When the alarm rings, you get a real mate-in-1/2/3 position — solve it (or all of them) and the alarm stops. Snoozing is one button away, but the honest way out is to play chess.

## Features

- **Puzzle-dismiss alarms** — 1–5 bundled Lichess puzzles per alarm, chosen from the puzzle Elo range you pick (under 1200, 1200–1600, 1600–2000, 2000+).
- **A real chess engine, no dependencies** — move generation, castling, en passant and promotion are implemented from scratch in Kotlin, so the whole app stays small and fast.
- **Always fires on time** — exact alarms via `AlarmManager.setAlarmClock` with a re-scheduling safety net on boot, time/timezone changes and app updates.
- **Full-screen ringing experience** — full-screen intent, alarm-category notification, looping classical music and vibration.
- **Classical music ringtones** — eight freely licensed orchestral and piano excerpts: Can-Can, Winter, Morning Mood, Waltz of the Flowers, Nocturne Op.9 No.2, Carmen overture, Requiem and Sunrise.
- **Modern Material You UI** — Jetpack Compose with dynamic color (Android 12+), theme follow system/light/dark.
- **Optimized builds** — R8 minification, resource shrinking and a startup baseline profile.

## How it works

1. Create an alarm: time, repeat days, difficulty (Elo range), number of puzzles, ringtone, vibration.
2. At the set time a full-screen alarm starts: the first move of a Lichess mate puzzle (the blunder) is played for you; you must find the winning line ending in mate.
3. Solve all puzzles → **Dismiss** unlocks. Or press **Snooze** (10 minutes) if you must.

The puzzle database (6000 curated mate puzzles) is bundled in the APK — the app works fully offline.

## Building

```bash
./gradlew :app:assembleDebug      # debug APK
./gradlew :app:testDebugUnitTest  # unit tests (engine, puzzles, alarm scheduling)
```

Requirements: JDK 17. The project builds with the Gradle wrapper.

### Signed releases

Release builds are produced by GitHub Actions on `v*` tags. The signing keystore lives in repository secrets:

- `KEYSTORE_BASE64` — base64 of a PKCS12 keystore
- `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`

To create a release: push a tag (e.g. `v0.1.0`) and the workflow attaches `ChessAlarm-<version>.apk` to a GitHub release with generated notes.

## Battery optimization note

Some vendors (Xiaomi, Huawei, etc.) aggressively kill background apps. For reliable alarms, allow **exact alarms** (offered in-app) and exclude the app from battery optimization (Android Settings → Apps → Chess Alarm → Battery).

## Credits & licenses

- **Chess puzzles**: [Lichess puzzle database](https://database.lichess.org/#puzzles), CC0 1.0
- **Chess pieces and boards**: [Vector Chess Pieces by RhosGFX](https://rhosgfx.itch.io/vector-chess-pieces) (George Gloyens), CC0 — five piece sets and the Brown/Green/Blue board images 1.0
- **Music (ringtones)**: "Galop Infernal" (Offenbach, public domain), Vivaldi's Four Seasons "Winter" played by John Harrison (CC BY-SA 4.0), "Morning Mood" (Grieg) by the Musopen Symphony (public domain), "Waltz of the Flowers" (Tchaikovsky) by the United States Air Force Band (public domain), Nocturne Op. 9 No. 2 (Chopin) played by Frank Levy (public domain), "Carmen" Prelude (Bizet) by Musopen (CC0 1.0), "Dies irae" (Verdi) by ICBSA (CC BY-SA 4.0), "Also sprach Zarathustra" opening (R. Strauss) by Kevin MacLeod ([incompetech.com](https://incompetech.com), CC BY 3.0) — all via Wikimedia Commons, trimmed to 45-second excerpts.
- **Piece sounds**: move, capture and select sounds from [Lichess](https://github.com/lichess-org/lila) (AGPL-3.0).
- **Code**: MIT — see [LICENSE](LICENSE)
