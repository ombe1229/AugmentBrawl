# Balance and configuration

**English** · [한국어](ko/balance.md)

[Guides](README.md) · [Defaults](reference.md) · [Patch history](patches.md)

## Choose where to change a value

| Goal | Change | Effective time |
| --- | --- | --- |
| Short match | `/ab set rounds 3` and `/ab set round-seconds 45` or `/ab preset fast` | Next match |
| More reading time | `/ab set pick-seconds 30` | 30 seconds per pick |
| Grade weights | `/ab odds 35 45 20` or `/ab odds 0 0 100` for Prism only | Update all three together, totaling 100 |
| Slower border | `/ab set shrink 90` | Overtime lasts 90 seconds before the border reaches minimum width |
| Reusable rules | `/ab save friends` then `/ab preset friends` | Restores lobby rules only |
| Server rules and card numbers | `config.yml` and `augments.yml` under `plugins/AugmentBrawl/` | Admin runs `/ab reload` in the lobby |
| Code, new cards or shipped defaults | Publish a stable release | Replace the tested JAR and restart |

In the host menu left-click increases, right-click decreases and Shift-click resets. Built-in presets are `default`, `fast`, `growth` and `prism`. Save temporary lobby settings before reloading because the reload replaces them.

### Try a 12% penalty

Back up both files. In the existing G05 entry of `augments.yml` change only `attackPenalty` from 10 to 12. Percentages use whole percent units. Time fields such as `cd`, `wait`, `duration` and `interval` use seconds.

```yaml
G05:
  enabled: true
  reach: 0.5
  attackPenalty: 12.0
```

1. Run `/ab reload` in the lobby. If validation fails check IDs, keys, types, ranges and grade totals.
2. Run `/ab practice`, pick a card and use `/ab give G05`. Then add P05. Expected charge rate is `1.6 × 0.88 × 0.80 = 1.1264` per second.
3. Restore the backup and reload to undo the experiment. Lobby presets leave card YAML intact.

## Reach and attack speed

A sword deals `0.2 + 0.8 × charge²` of full damage. A half-charged sword with base damage 12 deals 4.8 before defenses. Charge rate and the interval between hits on one enemy are independent.

| Cards | Reach in blocks | Speed factor | Full charges/s | P24 max hits/s per enemy |
| --- | ---: | ---: | ---: | ---: |
| None | 3 | 1.00 | 1.6 | 4 |
| G05 | 3.5 | 0.90 | 1.44 | 3.6 |
| P05 | 4 | 0.80 | 1.28 | 3.2 |
| Both | 4.5 | 0.72 | 1.152 | 2.88 |

- Add the 15% from S03 and 30% from G02 first. With both reach cards the result is `1.6 × 1.45 × 0.9 × 0.8 = 1.6704` charges/s. The combined penalty is 28%.
- P24 skips charging and uses 45% damage. Half the positive speed bonus multiplies damage. Reach penalties extend the per-target interval to `0.25 / 0.72 ≈ 0.347` seconds with both cards. Consecutive hits on the first eligible tick carry fractional ticks forward. Late hits cannot bank attacks.
- Default immunity for ordinary hits lasts five ticks per attacker. Shared or longer immunity can reduce actual hit rates.

## Combinations

| Mechanic | Default behavior |
| --- | --- |
| Critical hits | S05, G03 and P03 add 20, 30 and 50 percentage points for 100% total. The multiplier becomes `1.5 + 0.35 + 0.25 = 2.1` without a set bonus. |
| Jumping | S10, G08 and P07 add one, two and three jumps. Including takeoff that is seven. Landing refills jumps. |
| Growth | G16 grants one max HP per kill or assist. P21 grants two max HP and 0.5 sword and arrow damage per ten hits. Both grow without a separate cap until match end. |
| Defense and lifesteal | Apply attacker weakening, P27, other defenses, shields and HP in that order by default. Lifesteal uses actual HP loss, excluding absorption and overkill. |
| Returning fan | P25 deals 80% centrally and 45% per side, capped at 125% per enemy. P11 returns at 55% with its own cap. Base damage 12 can yield `12 × 1.25 × 1.55 = 23.25`. |
| Border | Outside players lose 9% max HP every ten ticks and can return. After the shrink ends, multiply by `1 + seconds since completion / 10`. |

## Validation and migration

[Option](../src/main/java/moe/vespera/augmentbrawl/core/Option.java) defines lobby limits. [Tuning](../src/main/java/moe/vespera/augmentbrawl/core/Tuning.java) validates card values. Most durations use `round(seconds × 20)` ticks.

- `attackPenalty` accepts 0–99. `reduction`, `resist`, `slow` and `penalty` accept 0–100. `jumps` accepts integers 1–12 and `arrows` integers 3–45.
- `interval` accepts 0.05–60 seconds. Most `cd` fields accept 0–600. P31’s `cd` and G31’s `delay` require at least 0.05 seconds.
- `enabled: false` removes a card. Leave at least one enabled card in each grade with positive weight.
- Saved values override defaults. Check older P11 files for `range: 12` and change it to 20 if desired. [Settings](../src/main/java/moe/vespera/augmentbrawl/Settings.java) removes obsolete G10 keys, fills a missing `wait` with 3 and adds missing ranged cards and attack penalties without overwriting custom values.

## Interpret results

Change one value at a time with the same equipment and distance. Compare pick rates with win rates among owners. `results/summary.json` mixes early and late picks and different builds. Check `results/matches/` before attributing a win rate to one card. `/ab set trace 1` adds combat records under `results/combat/`. Keep player names and UUIDs private.
