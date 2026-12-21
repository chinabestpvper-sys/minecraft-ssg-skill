#!/usr/bin/env python3
"""Read a local, saved Minecraft Java 1.16.1 world. No game or network access.

Exit 0: saved counters and end state match. 1: conflicting evidence.
Exit 2: missing, ambiguous, unsupported or unreadable evidence.
A match cannot establish the shot's target, the route, an RTA or leaderboard validity.
"""
import argparse
import gzip
import json
import math
from pathlib import Path
import struct
import sys
import uuid
import zlib

VERSION = 2567  # Java 1.16.1
LIMIT = 8 * 1024 * 1024
BOATS = ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak")
MODES = ("survival", "creative", "adventure", "spectator")
DIMENSIONS = ("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end")
READ_ERRORS = (OSError, EOFError, ValueError, OverflowError, RecursionError, zlib.error)


def read_level(path):
    """Read selected values in a bounded, gzip-compressed, big-endian NBT tree."""
    with gzip.open(path, "rb") as stream:
        data = stream.read(LIMIT + 1)
    if len(data) > LIMIT:
        raise ValueError()
    pos = 0
    result = {}
    wanted = {
        "Data.DataVersion", "Data.GameType", "Data.allowCommands",
        "Data.Player.UUID", "Data.Player.Dimension", "Data.Player.Health",
        "Data.Player.seenCredits", "Data.Player.playerGameType",
    }

    def take(n):
        nonlocal pos
        if n < 0 or pos + n > len(data):
            raise ValueError()
        pos += n
        return data[pos - n:pos]

    def num(fmt):
        return struct.unpack(">" + fmt, take(struct.calcsize(">" + fmt)))[0]

    def string():
        # All relevant tag names and dimension identifiers are ASCII.
        return take(num("H")).decode("utf-8", "replace")

    def tag(kind, key, depth):
        if depth > 64:
            raise ValueError()
        if 1 <= kind <= 6:
            value = num("bhiqfd"[kind - 1])
        elif kind == 8:
            value = string()
        elif kind in (7, 11, 12):
            raw = take(num("i") * {7: 1, 11: 4, 12: 8}[kind])
            if kind == 11 and len(raw) == 16 and key == "Data.Player.UUID":
                result[key] = str(uuid.UUID(bytes=raw))
            return
        elif kind == 9:
            typ, size = num("B"), num("i")
            if not 0 <= size <= 250000:
                raise ValueError()
            for _ in range(size):
                tag(typ, "", depth + 1)
            return
        elif kind == 10:
            while True:
                typ = num("B")
                if typ == 0:
                    return
                name = string()
                child = name if depth == 0 else key + "." + name
                tag(typ, child if child in ("Data", "Data.Player") or child in wanted else "", depth + 1)
        else:
            raise ValueError()
        if key in wanted and key != "Data.Player.UUID":
            result[key] = value

    if num("B") != 10:
        raise ValueError()
    string()
    tag(10, "", 0)
    if pos != len(data):
        raise ValueError()
    return result


def read_json(path):
    try:
        with path.open("rb") as stream:
            raw = stream.read(LIMIT + 1)
        if len(raw) <= LIMIT:
            doc = json.loads(raw)
            if isinstance(doc, dict):
                return doc
    except READ_ERRORS:
        pass
    return {}


def players(folder):
    try:
        return {p.stem.lower(): p for p in folder.glob("*.json") if p.is_file()}
    except READ_ERRORS:
        return {}


def integer(n):
    return n if type(n) is int and n >= 0 else None


def mode(v):
    return MODES[v] if integer(v) is not None and v < len(MODES) else None


def flag(v):
    return bool(v) if type(v) is int and v in (0, 1) else None


def check(world):
    try:
        data = read_level(world / "level.dat")
    except READ_ERRORS:
        data = {}
    files = players(world / "stats")
    advances = players(world / "advancements")
    player = data.get("Data.Player.UUID")
    linked = player is not None and player in files and player in advances
    if player is None:
        # Show a sole profile's counters, without certifying ownership.
        ids = files.keys() | advances.keys()
        if len(ids) == 1:
            player = next(iter(ids))
    stats_doc = read_json(files[player]) if player in files else {}
    adv_doc = read_json(advances[player]) if player in advances else {}
    versions = [integer(data.get("Data.DataVersion")),
                integer(stats_doc.get("DataVersion")), integer(adv_doc.get("DataVersion"))]
    supported = all(v == VERSION for v in versions)
    stats = stats_doc.get("stats")
    if not isinstance(stats, dict) or versions[1] != VERSION:
        stats = {}

    def stat(group, key):
        section = stats.get("minecraft:" + group)
        if isinstance(section, dict):
            return integer(section.get("minecraft:" + key))
        return None

    def advancement(key):
        entry = adv_doc.get("minecraft:end/" + key)
        if versions[2] == VERSION and isinstance(entry, dict) and type(entry.get("done")) is bool:
            return entry["done"]
        return None

    play = stat("custom", "play_one_minute")
    alive = stat("custom", "time_since_death")
    deaths = stat("custom", "deaths")
    # Zero counters are normally absent. Infer zero only when the two clocks
    # corroborate it; a first-tick offset of one is normal in this version.
    custom = stats.get("minecraft:custom")
    inferred = (deaths is None and isinstance(custom, dict) and "minecraft:deaths" not in custom
                and play is not None and alive is not None and play > 0 and 0 <= play - alive <= 1)
    if inferred:
        deaths = 0
    boats = [stat("used", wood + "_boat") for wood in BOATS]
    dim = data.get("Data.Player.Dimension")
    hp = data.get("Data.Player.Health")
    if type(hp) not in (int, float) or not math.isfinite(hp):
        hp = None
    evidence = {
        "java_1_16_1": True if supported else None,
        "player_linked": True if linked else None,
        "world_mode": mode(data.get("Data.GameType")),
        "player_mode": mode(data.get("Data.Player.playerGameType")),
        "commands_allowed": flag(data.get("Data.allowCommands")),
        "bow_uses": stat("used", "bow"),
        "dragon_kills": stat("killed", "ender_dragon"),
        "deaths": deaths,
        "zero_deaths_inferred": inferred if deaths is not None else None,
        "boat_uses": sum(n for n in boats if n is not None) if any(n is not None for n in boats) else None,
        "boat_distance_cm": stat("custom", "boat_one_cm"),
        "pearl_uses": stat("used", "ender_pearl"),
        "entered_end": advancement("root"),
        "dragon_advancement": advancement("kill_dragon"),
        "dimension": dim if dim in DIMENSIONS else None,
        "health": hp,
        "seen_credits": flag(data.get("Data.Player.seenCredits")),
        "play_ticks": play,
        "ticks_since_death": alive,
    }
    required = {
        "world_mode": "survival", "player_mode": "survival", "commands_allowed": False,
        "bow_uses": 1, "dragon_kills": 1, "deaths": 0, "entered_end": True,
        "dragon_advancement": True, "dimension": "minecraft:overworld", "seen_credits": True,
    }
    mismatches = [k for k, v in required.items() if evidence[k] is not None and evidence[k] != v]
    for key in ("boat_uses", "boat_distance_cm", "pearl_uses", "health", "play_ticks", "ticks_since_death"):
        if evidence[key] is not None and evidence[key] <= 0:
            mismatches.append(key)
    unknown = [k for k, v in evidence.items() if v is None]
    status = "unknown" if unknown else "mismatch" if mismatches else "match"
    return {
        "status": status, "evidence": evidence, "mismatches": mismatches, "unknown": unknown,
        "limits": ("Cumulative save counters and final state only. RTA cannot be derived from tick totals. "
                   "These files cannot prove what the arrow hit, the route, the use or absence "
                   "of automation, or leaderboard eligibility."),
    }


class Parser(argparse.ArgumentParser):
    def error(self, message):
        self.print_usage(sys.stderr)
        self.exit(2, "Expected a world directory and optionally --json.\n")


def main():
    parser = Parser(prog="verify_run.py", description=__doc__)
    parser.add_argument("world", type=Path, help="Local save folder containing level.dat")
    parser.add_argument("--json", action="store_true", help="Print JSON with null for unknown values")
    args = parser.parse_args()
    result = check(args.world)
    if args.json:
        print(json.dumps(result, indent=2, allow_nan=False))
    else:
        print("Saved evidence:", result["status"])
        for key, value in result["evidence"].items():
            print("  {}: {}".format(key, value if value is not None else "unknown"))
        if result["mismatches"]:
            print("Conflicting fields:", ", ".join(result["mismatches"]))
        print(result["limits"])
    return {"match": 0, "mismatch": 1, "unknown": 2}[result["status"]]


if __name__ == "__main__":
    sys.exit(main())
