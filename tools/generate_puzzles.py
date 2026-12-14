#!/usr/bin/env python3
"""Select a curated subset of Lichess mate puzzles (CC0) for the bundled asset.

Input:  lichess puzzle database CSV (only mateIn1/2/3 rows, gzip allowed)
Output: puzzles.dat, one puzzle per line:
        <id>|<fen with spaces replaced by _>|<uci solution moves>|<rating>|<mateIn>

Lichess semantics: the FEN is one ply before the opponent's blunder and the
FIRST solution move belongs to the opponent (the blunder). The app applies
that first move at load time; the user then plays the remaining moves
(their count is always odd and equals the mate-in number).

Selection is deterministic: highest popularity first, only stable ratings.
"""

import gzip
import sys
from collections import defaultdict

INPUT = sys.argv[1] if len(sys.argv) > 1 else "mate_puzzles.csv.gz"
OUTPUT = sys.argv[2] if len(sys.argv) > 2 else "puzzles.dat"

QUOTAS = {
    ("mateIn1", "under1200"): 800,
    ("mateIn1", "1200-1600"): 600,
    ("mateIn1", "1600-2000"): 300,
    ("mateIn1", "2000+"): 200,
    ("mateIn2", "under1200"): 800,
    ("mateIn2", "1200-1600"): 600,
    ("mateIn2", "1600-2000"): 600,
    ("mateIn2", "2000+"): 400,
    ("mateIn3", "under1200"): 400,
    ("mateIn3", "1200-1600"): 400,
    ("mateIn3", "1600-2000"): 500,
    ("mateIn3", "2000+"): 400,
}


def band_of(rating: int) -> str:
    if rating < 1200:
        return "under1200"
    if rating < 1600:
        return "1200-1600"
    if rating < 2000:
        return "1600-2000"
    return "2000+"


def main() -> None:
    opener = gzip.open if INPUT.endswith(".gz") else open
    buckets = defaultdict(list)  # (theme, Elo band) -> rows
    seen = set()
    with opener(INPUT, "rt", encoding="utf-8") as fh:
        for line in fh:
            line = line.rstrip("\n")
            if not line or line.startswith("PuzzleId"):
                continue
            parts = line.split(",")
            if len(parts) < 9:
                continue
            pid, fen, moves, rating, rd, popularity, nb_plays, themes = parts[:8]
            if pid in seen:
                continue
            if int(rd) > 100 or int(popularity) < 90 or int(nb_plays) < 20:
                continue
            theme = next(
                (t for t in ("mateIn1", "mateIn2", "mateIn3") if t in themes.split()),
                None,
            )
            if theme is None:
                continue
            seen.add(pid)
            r = int(rating)
            buckets[(theme, band_of(r))].append(
                (int(popularity), int(nb_plays), pid, fen, moves, r, theme)
            )

    chosen = []
    for key in sorted(QUOTAS):
        rows = sorted(buckets[key], key=lambda x: (-x[0], -x[1], x[2]))[: QUOTAS[key]]
        print(f"{key[0]} {key[1]}: {len(rows)} of {len(buckets[key])} available")
        for _, _, pid, fen, moves, r, theme in rows:
            mate = int(theme[-1])
            ply = moves.split()
            # solution = [opponent blunder, solver, reply, ..., solver mate]
            # so it must be even and contain mateIn solver moves (mateIn*2 - 1 ply after the blunder)
            if len(ply) != 2 * mate:
                continue
            chosen.append(f"{pid}|{fen.replace(' ', '_')}|{moves}|{r}|{mate}")

    with open(OUTPUT, "w", encoding="utf-8") as out:
        out.write("\n".join(chosen) + "\n")
    print(f"TOTAL: {len(chosen)} puzzles written to {OUTPUT}")


if __name__ == "__main__":
    main()
