# Patch history

**English** · [한국어](ko/patches.md)

[Guides](README.md) · [Defaults](reference.md) · [Balance](balance.md)

These notes compare 18 retained source snapshots and playtest results. Versions before 1.8.2 were development builds. The first public GitHub release was 1.8.2.

## 1.8.3 · 2026-12-17 · Java package migration

- Gradle group `moe.vespera` and base package `moe.vespera.augmentbrawl`. Update imports and rebuild integrations that reference plugin classes directly.
- Keep the same plugin name, commands, data paths, settings, 94 card values and pack. Operators can replace the JAR directly.
- Check that the Paper entry point matches a packaged class. The receiver also accepts retries of 1.8.2.
- The republished release adds English guides and separate Korean editions. The JAR and pack are byte-identical to the first 1.8.3 publication.

## 1.8.2 · 2026-12-17 · Shooter visibility

Rapid fan shots and fireworks obscured targets. Filter the shooter’s own effects within about two blocks of their eyes and inside a narrow cone along their current aim. Its radius is `0.18 + 0.055 × forward distance` blocks plus particle spread. Test the segments between trail endpoints too.

Nearby allies, enemies, incoming fire, summons and danger warnings retain their effects. Arrow models and hit detection remain unchanged. Near the crosshair, small side sparks preserve firework sound. Turning away allows full bursts again. No command, pack or tuning change is required.

### Three-client comparison

An isolated Paper 1.21.11 test counted particle packets, each potentially carrying multiple particles. Center counts include the near-eye area and aim cone. These measurements do not measure frame rate.

| Scenario | Viewer and region | 1.8.1 | 1.8.2 |
| --- | --- | ---: | ---: |
| Normal bow | Shooter center | 17 | 0 |
| Returning arrow | Shooter center | 135 | 0 |
| Blade wave | Shooter center | 58 | 0 |
| Five automatic fan shots with fireworks and return | Shooter center | 462 | 0 |
| Same burst | Shooter total | 1,191 | 801 |
| Same burst | Ally / enemy totals | 1,191 / 1,191 | 1,191 / 1,191 |
| Counterattack | Recipient total | 27 | 27 |
| Arrow rain and lightning warnings | Shooter total | 99 | 99 |

Cumulative damage stayed at 109.68 for the shooter, 36 for the opponent and zero for the ally. Field of view and graphics settings affect perceived visibility.

## 1.8.1 · 2026-12-17 · Sword reach and speed

| Cards | Before | After | Retained |
| --- | --- | --- | --- |
| G05 | No penalty | `attackPenalty=10` | +0.5 reach |
| P05 | No penalty | `attackPenalty=20` | +1 reach and 15% more damage beyond three blocks |
| Both | 1.6 charges/s | 1.152 charges/s, down 28% | 4.5 reach |
| Both with P24 | 4 hits/s per enemy | 2.88 hits/s on average at maximum speed | 45% base damage and separate target intervals |

Speed penalties multiply. Migration fills missing penalty fields. P24 carries fractional ticks to the next eligible hit. See [worked examples](balance.md#reach-and-attack-speed).

## 1.8.0 · 2026-12-17 · Four ranged cards

The pool grew from 90 to 94 cards with 30 Silver, 32 Gold and 32 Prism. Grade weights stayed at 35/45/20. Given a Gold roll and full eligibility, the chance of seeing one specific Gold card in three initial offers changed from `3/30 = 10%` to `3/32 = 9.375%`. The same applies to Prism.

| Card | Initial tuning | Interaction |
| --- | --- | --- |
| G31 Arrow Rain | 0.45s delay, radius 3, 15 arrows in three waves 0.2s apart, 4 damage per wave, 6s cooldown | First collision marks the target. Roofs block waves. Damage is per wave. |
| G32 Hextech Blade | Range 12, 60% sword damage, 1.5s cooldown | Swing in the air to hit the first target. |
| P31 Machine Gun | 45% maximum bow damage every 0.35s | Release ends firing. P11 applies after one second of draw. |
| P32 Fireworks Expert | 80% direct, 35% splash within 2.5 blocks | Explode only on first collision. Works with G31. |

Migration adds missing entries. The resource pack gained four icons and cooldown displays.

## 1.7.0 through 1.4.3 · 2026-12-17

| Version | Change |
| --- | --- |
| 1.7.0 | Show remaining time for actives and passives above HP. Ready icons stay bright. Rotate pages every three seconds past ten slots. P17 separates shield and burst. |
| 1.6.0 | Expand hit, healing, summon, pick, overtime and result effects. Reserve warnings within per-viewer tick budgets of 64 packets and 320 particles, or 32 and 96 in reduced mode. |
| 1.5.0 | G28 and P19 use real honey and berries. Owners and allies see safe honeycomb and flowers. Overlapping enemy fields still apply. Suppress duplicate berry damage. |
| 1.4.4 | Distinguish weak, charged and sprint hits by sound. Restore directional reactions while preserving damage calculations. |
| 1.4.3 | Check external pack ID, path, digest and download success before enabling icons. |

## 1.4.2 through 1.0.0 · 2026-12-16

| Version | Change |
| --- | --- |
| 1.4.2 | G17 strikes the warning point. P15 strikes the first target and arcs to others. Prevent fire and duplicate lightning damage. |
| 1.4.1 | P13 leaves real ice below snowballs. Both sides slide. Each block reverts after four seconds. |
| 1.4.0 | G10 Homeguard replaces wall running. Remove the three-block sprint, two-second duration and five-second cooldown. Gain 30% speed three seconds after spawning or HP loss. Shield damage preserves it. |
| 1.3.1 | P11 range increased from 12 to 20 blocks. Return damage stayed at 55%. Fix missed hits at the turnaround point. Check existing YAML range values. |
| 1.3.0 | Display ten hearts, numeric HP and visible overhead bars within 24 blocks. HP loss leaves a trail for two ticks then fades over eight. |
| 1.2.0 | Add hit, trigger and phase sounds and particles with individual density and volume controls. |
| 1.1.1 | Fix missing ammunition after firing. Distinguish outbound and returning P11 shots and add a recovery sound. |
| 1.1.0 | Introduce the optional local pack and a one-way world border. Allow reentry and deal 9% max HP every half second outside. |
| 1.0.0 | First playable build with 90 cards, free-for-all, teams, host controls, practice, saved results and optional icons. |
