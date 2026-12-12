# Changelog

All notable changes to this project are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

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
