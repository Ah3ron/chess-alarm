# Changelog

All notable changes to this project are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.6.0] - 2026-12-14

### Changed

- Alarm difficulty is picked by puzzle Elo range (under 1200, 1200–1600, 1600–2000, 2000+) instead of the Easy/Medium/Hard tiers, and puzzles are filtered by their exact rating.
- Ringtone preview is a play/stop toggle that shows which ringtone is playing, stops on its own when the excerpt ends, and uses the alarm volume so it sounds like the real alarm.
- The bundled puzzle pool grows from 1,200 to 6,000 curated mate puzzles, including about 1,000 in the 2000+ Elo range (up from 31), so hard alarms stop repeating the same few positions.
- Alarm list shows the next alarm countdown, keeps enabled alarms above disabled ones, dims disabled cards, splits the subtitle into two lines, offers Undo after deleting, and gives the empty state a Create alarm button.
- Alarm editor pins Save to a bottom bar, moves Delete to the top bar behind a confirmation dialog, makes whole ringtone rows selectable with a tonal preview button, and adds Weekdays / Weekend / Every day / Clear repeat presets.
- Settings show allowed/not-allowed icons on permission cards, and the Chess board section uses the shared header style.
- Ringing screen: clock digits no longer clip, the board no longer recomposes every second, short screens get a compact layout, puzzle history is capped with a "+N" counter, the Dismiss button says how many puzzles remain, and auto-dismiss waits 2.5 seconds.

### Fixed

- The puzzle history row aligns its pending dots and "+N" counter with the solved and failed icons instead of sitting higher.

### Removed

- The bundled puzzle asset drops the legacy three-tier column; difficulty now comes from the puzzle rating alone. The generator no longer writes a tier.

## [0.5.0] - 2026-12-14

### Fixed

- The full-screen alarm screen opens again: the ringing notification lived on a channel whose importance was too low for Android to launch full-screen intents, so only the silent notification appeared. The channel moves to `alarms_v3` with high importance and the old ones are deleted.
- Puzzle promotions are now played as written: the promotion piece was dropped when the puzzle asset was parsed, breaking the 33 promotion puzzles in the bundled set.
- The ringing screen can no longer get stuck or crash on malformed puzzle data: a puzzle that cannot be set up fails and the session moves on, and a missing opponent reply no longer leaves the screen waiting forever.
- One-shot alarms stay off after they fire instead of ringing again after a reboot; snoozing re-enables them.
- The ringtone keeps playing for the whole alarm instead of going silent once the device dozes five minutes in, and the gradual volume ramp no longer starts louder than the configured volume.
- Settings → About credits name the music that is actually bundled.

## [0.4.0] - 2026-12-12

### Changed

- Build toolchain: Gradle 9.9.4, Android Gradle Plugin 9.5.3 with built-in Kotlin 2.2.21, compileSdk 37.
- Dependencies: Room 2.6.1 → 2.8.5, detekt 1.23.7 → 1.23.8.
- CI actions: checkout 4 → 7, setup-java 4 → 6, gradle/actions 4 → 5, upload-artifact 4 → 7.

## [0.3.0] - 2026-12-12

### Added

- Five chess piece sets (Classic, Outline, Wood, Wood outline, Flat) and three board pictures (Brown, Green, Blue) from RhosGFX, with pickers in Settings → Chess board.
- Test alarm: a button in the alarm editor that rings right away with the edited settings (no scheduling, nothing persisted).
- The alarm always sounds from the built-in loudspeaker, even when headphones are connected.
- Live board preview in Settings that follows the board theme and coordinate toggles.
- GitHub project link in Settings → About.

### Changed

- The ringing notification now stays quiet in the background tray instead of popping up as a heads-up banner; the full-screen alarm screen still appears on its own.

### Fixed

- Selecting more than one puzzle per alarm now works: the ring screen received no puzzle count and always asked for a single puzzle.
- The ringing screen explains how to re-enable the full-screen alarm permission (Android 14+), and tapping the heads-up notification always opens it.
- The board always fits the available space (no overflow on short screens), and board coordinates as well as on-screen labels are more readable.
- The board preview background and labels span the full board again instead of collapsing into one square.
- Material You board squares have stronger contrast between light and dark squares.
- Swiping the ringing notification away brings it right back while the alarm is still ringing.
- The ringing screen clock and status texts are readable again: they fell back to black content color and vanished against the dark background.
- Built-in board themes (Material You, Classic, Dark) had light and dark squares swapped: a1 was painted light instead of dark.
- The ringing screen spacing: the clock keeps a comfortable gap from the top edge, and the board sits right under the puzzle text instead of floating far below it.
- The ringing screen closes itself shortly after all puzzles are done instead of waiting for a tap.
- A legal but wrong move now fails the puzzle and the session continues with the next one (illegal taps still just flash); the finished screen reports how many puzzles were solved.
- The ringing screen shows the result of every puzzle under the progress bar: a green check for solved, a red cross for failed, a grey dot for the ones still ahead.
- Failed puzzles no longer count towards the alarm: new puzzles keep coming until the required number is solved correctly, then the screen closes.
- Pieces now make a short wooden knock sound when they move (both your moves and the opponent's replies).
- Invalid moves (a piece cannot legally go there) are silently ignored: no red flash, no message, no penalty.
- A confetti burst rains over the ringing screen when the required puzzles are solved.

### Changed

- The ringtone list was replaced with eight freely licensed classical excerpts: Offenbach's Can-Can, Vivaldi's Winter, Grieg's Morning Mood, Tchaikovsky's Waltz of the Flowers, Chopin's Nocturne Op. 9 No. 2, Bizet's Carmen overture, Verdi's Requiem and Strauss's Sunrise.
- Piece sounds now use the same move, capture and pick-up sounds as Lichess instead of the synthesized knock.

## [0.2.0] - 2026-12-12

### Added

- Immersive fullscreen ring screen: pulsing glow, big clock, puzzle progress — everything on one screen.
- Alarm volume setting with optional 30-second gradual ramp-up.
- Board theme setting: Material You, Classic, Dark.
- Board toggles: coordinates, move animations, haptic feedback.

### Changed

- Board redesign: RhosGFX piece set (CC0) rendered as crisp vector-derived images.
- Pieces can be moved by dragging as well as tapping; animated moves, captures and error shake.
- ktlint and detekt wired into the build's `check` task.

## [0.1.0] - 2026-12-12

### Added

- Alarm clock with puzzle-based dismissal: solve mate-in-1/2/3 chess puzzles to stop the alarm.
- 1200 curated CC0 Lichess puzzles bundled offline (Easy/Medium/Hard tiers, 1–5 puzzles per alarm).
- Dependency-free chess engine in Kotlin (legal moves, castling, en passant, promotion, mate/stalemate detection).
- Exact alarms with rescheduling on boot, time and timezone changes.
- Full-screen ringing activity with looping classical ringtones (CC0, Kimiko Ishizaka) and vibration.
- Material You UI with dynamic color, light/dark/system themes.
- Unit tests for the chess engine, the puzzle database and alarm-time calculation.
- CI workflow (debug build + tests) and release workflow (signed APK on `v*` tags).
