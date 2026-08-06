# Encounter balance

Use existing monsters as the primary comparison. Random encounters are brief interruptions, not NPC boss fights.

## Baseline tiers

| Tier | Life | Attack | Defense | Agility | EXP | Flee chance |
|---|---:|---:|---:|---:|---:|---:|
| Common | 14-24 | 1-4 | 0-3 | 1-5 | 6-15 | 0.30-0.50 |
| Dangerous | 25-45 | 4-7 | 2-6 | 3-8 | 16-35 | 0.20-0.40 |

Treat these as starting ranges. Account for the project's D20 attack roll, player equipment, and region progression.

## Spawn frequency

- Common movement chance: `0.06..0.14`.
- Common idle chance: `0.02..0.05`.
- Idle chance must not exceed movement chance.
- Multiple monsters in one region compound encounter frequency. Lower individual chances when expanding a region.
- Keep the server cooldown at 5-15 seconds unless the feature request explicitly changes the global rule.

## Review checklist

- The monster usually survives long enough for at least one meaningful player choice.
- The opening attack creates tension without routinely killing a healthy low-level player.
- EXP reflects risk and remains below major NPC rewards.
- Defend and flee remain credible alternatives to attacking.
