# Development guide

**English** · [한국어](ko/development.md)

[Guides](README.md) · [Design](design.md) · [Patch history](patches.md) · [Release workflow](release.md)

## How the game evolved

1. Start each player with identical gear. Keep two active slots. Separate ownership, grades, rerolls and combination rules from card identity.
2. Model match state in pure Java so tests can run through arena sizing, scoring, respawns, overtime and simultaneous elimination without starting Paper.
3. Play the first 90 cards locally. Use one definition for each card’s numbers and in-game text. Refine ammo, arrow returns, borders, hit sounds and health feedback through live play.
4. Compare clients with different roles on an isolated Paper server. Inspect packets and damage separately for friendly terrain, enemy fields and shooter-only effects.
5. Add four ranged cards. Track hit counts and damage caps for split, returning and explosive shots. Trade reach for charge speed and clear the shooter’s sightline.

## From input to display

```text
Commands and menus → Lobby / Settings → Game → Draft / Loadout
Player input       → Inputs / Kit     → Battle
                                         ├─ Motion / Flights / ArrowRain / Fields
                                         └─ Combat → Defenses / OnHit
                                                        ↓
                     PaperArena ←───────────────── Arena interface
                       ├─ Terrain / GroundEffects / TerrainLedger
                       ├─ Visuals / Effects / EffectAudience / ShotSight
                       └─ Hud / HealthBars / CooldownHud
```

The base package is [moe.vespera.augmentbrawl](../src/main/java/moe/vespera/augmentbrawl/). The [core](../src/main/java/moe/vespera/augmentbrawl/core/) package owns the rules. For Machine Gun, `Flights.holdBow` receives draw ticks. `Volley` shares per-target records across projectiles from one shot. `Combat` resolves defenses and HP loss. `PaperArena` requests effects with shooter identity and `EffectAudience` applies filters and budgets per viewer.

## Invariants for contributors and coding agents

| Area | Preserve | Test after changes |
| --- | --- | --- |
| Match | `Game` copies `Rules` and `Tuning` at start. | Final ties, simultaneous deaths, departures and practice isolation |
| Reactions | `Path` tracks owner and augment pairs on the current branch. `Battle.react` queues reactions. | Prevent self-recursion while allowing new attacks and other owners. |
| Projectiles | `Volley` tracks outbound, return, explosion and target counts separately. | Combine P11, P25, P31 and P32. Check release, duplicate explosions and damage caps. |
| Terrain | Track original blocks and overlapping expiration. Show safe blocks to allies. | Reverse expiration order and compare enemy and friendly jumps. |
| Cooldowns | `Cooldown` reads combat deadlines and readiness conditions. | Same and different targets, respawn, next round and pack refusal |
| Sightlines | `ShotSight` tests points and segments during the shooter’s own visuals. | Shared positions, turning, vertical shots, summons, hostile attacks and warnings |
| Cleanup | `PlayerState` saves pre-match state. `AugmentBrawl.stop` clears the arena and UI. | Restore inventory, location and attributes on normal and exceptional exits. |

## Persistence

One match runs per server. YAML under `plugins/AugmentBrawl/` holds rules and card values. Presets store lobby combinations. `Reports` writes finished matches and statistics as JSON under `results/`. No external database or Redis service is required. Keep real player records out of source and releases.

Arena ownership checks compare `arena-id` with the world marker. Player persistent data stores the original state. Restoring a player after a restart cannot resume the match. Back up player data, worlds and plugin settings together.

## Add an augment

1. Add a stable, unused ID, type, defaults and Korean in-game copy in [Augment.java](../src/main/java/moe/vespera/augmentbrawl/core/Augment.java). Keep existing IDs assigned to their original effects.
2. Check units and limits in [Tuning.java](../src/main/java/moe/vespera/augmentbrawl/core/Tuning.java) and missing-field migration in [Settings.java](../src/main/java/moe/vespera/augmentbrawl/Settings.java). Preserve operator overrides.
3. Start with `Motion` for movement, `Combat` and `OnHit` for hits, `Flights` for projectiles or `Fields` for area effects. Forward owner and cause path through reactions.
4. Check deadlines, per-target limits and death or round resets. Update `Cooldown`, `CooldownHud`, the collection and [icon generator](../src/icons/java/). Refresh `docs/images/augments.png` from `build/icons/icons.png` when artwork changes.
5. Add an English row to [reference-en.txt](../tools/reference-en.txt) using `ID|Name|Effect` with numeric placeholders such as `{cd}`. Options use `ENUM_NAME|Label` followed by choice labels in numeric order. Run `./gradlew writeReference`. [Reference.java](../tools/Reference.java) builds both tables from game defaults.
6. Add regression tests. Update both language editions and patch notes. Use English Conventional Commits such as `fix(combat): prevent duplicate return hits`. Keep English at `README.md` and `docs/*.md` and Korean at `README.ko.md` and `docs/ko/*.md`. Follow the [release guide](release.md) for version changes.

## Verification

```sh
./gradlew test --tests '*RangedTest' --tests '*ShotSightTest' --tests '*EffectsTest'
./gradlew clean build
python3 -m unittest discover -s deploy/tests
python3 -m deploy.check_build
```

[Core tests](../src/test/java/moe/vespera/augmentbrawl/core/) cover drafting, growth, combat, overtime, cooldowns and reach. [Paper tests](../src/test/java/moe/vespera/augmentbrawl/) exercise MockBukkit events, terrain, HP, input, visibility, packs and restoration. `verifyReference` checks both generated tables. [Deployment tests](../deploy/tests/) cover invalid tags, corrupt artifacts, recovery and retries.

The 254 Java tests in 1.8.2 ran separately from the three-client Paper experiment. Use the [practice drills](play.md#practice-drills) to compare pack acceptance and refusal, full and reduced effects, first-person and spectator views, and actual sound.
