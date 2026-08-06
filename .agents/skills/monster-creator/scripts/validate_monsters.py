#!/usr/bin/env python3
import json
import re
import sys
from pathlib import Path

REQUIRED = {
    "id",
    "name",
    "description",
    "life",
    "experienceReward",
    "attributes",
    "avatar",
    "combatImage",
    "regions",
    "movementSpawnChance",
    "idleSpawnChance",
    "fleeChance",
}
ATTRIBUTES = {"attack", "defense", "agility", "wisdom"}


def fail(message: str) -> None:
    raise ValueError(message)


def validate(path: Path) -> int:
    monsters = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(monsters, list) or not monsters:
        fail("Monster catalog must be a non-empty JSON array.")

    ids: set[str] = set()
    for index, monster in enumerate(monsters):
        label = f"monster[{index}]"
        missing = REQUIRED - set(monster)
        if missing:
            fail(f"{label} is missing: {', '.join(sorted(missing))}.")
        monster_id = monster["id"]
        if not isinstance(monster_id, str) or not re.fullmatch(r"[a-z0-9-]+", monster_id):
            fail(f"{label}.id must use lowercase kebab-case.")
        if monster_id in ids:
            fail(f"Duplicate monster id: {monster_id}.")
        ids.add(monster_id)
        if monster["life"] <= 0 or monster["experienceReward"] < 0:
            fail(f"{monster_id} life must be positive and EXP non-negative.")
        if set(monster["attributes"]) != ATTRIBUTES:
            fail(f"{monster_id} attributes must be exactly: {', '.join(sorted(ATTRIBUTES))}.")
        if not monster["regions"]:
            fail(f"{monster_id} must belong to at least one region.")
        movement = monster["movementSpawnChance"]
        idle = monster["idleSpawnChance"]
        flee = monster["fleeChance"]
        if not (0 <= idle <= movement <= 1) or not (0 <= flee <= 1):
            fail(f"{monster_id} probabilities are invalid.")
        expected_prefix = "/images/monsters/"
        for field in ("avatar", "combatImage"):
            value = monster[field]
            if not value.startswith(expected_prefix) or not value.endswith(".webp"):
                fail(f"{monster_id}.{field} must be a WebP under {expected_prefix}.")
            asset = path.parent.parent / "static" / value.removeprefix("/")
            if not asset.is_file():
                fail(f"{monster_id}.{field} asset was not found: {asset}.")

    print(f"Validated {len(monsters)} monster(s): {', '.join(sorted(ids))}.")
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 2:
        print("Usage: validate_monsters.py <monsters.json>", file=sys.stderr)
        raise SystemExit(2)
    try:
        raise SystemExit(validate(Path(sys.argv[1])))
    except (OSError, json.JSONDecodeError, ValueError) as error:
        print(f"Validation failed: {error}", file=sys.stderr)
        raise SystemExit(1)
