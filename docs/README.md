# AugmentBrawl guides

**English** · [한국어](ko/README.md)

[Project home](../README.md) · [Releases](https://github.com/vespera-moe/AugmentBrawl/releases)

| Guide | What you can find |
| --- | --- |
| [Game design](design.md) | Classless builds, shared grades, growth and tiebreaks |
| [Player and host guide](play.md) | Installation, permissions, controls, practice drills and resource packs |
| [Default values](reference.md) | [Silver](reference.md#silver), [Gold](reference.md#gold), [Prism](reference.md#prism) and [match settings](reference.md#match-settings) |
| [Balance](balance.md) | Reach, attack speed, damage order, reloads and migrations |
| [Patch history](patches.md) | Changes and measurements since 1.0.0 |
| [Development](development.md) | How the game evolved, code paths, contributor workflow and tests |
| [Release operations](release.md) | Signing, provenance, deployment and recovery |

## Trace a feature

Follow a round through [Game](../src/main/java/moe/vespera/augmentbrawl/core/Game.java), [Draft](../src/main/java/moe/vespera/augmentbrawl/core/Draft.java) and [Combat](../src/main/java/moe/vespera/augmentbrawl/core/Combat.java). For Machine Gun, look up P31’s interval in [Augment](../src/main/java/moe/vespera/augmentbrawl/core/Augment.java), follow bow ticks in [Flights](../src/main/java/moe/vespera/augmentbrawl/core/Flights.java) and check release behavior in [RangedTest](../src/test/java/moe/vespera/augmentbrawl/core/RangedTest.java).

Published values describe a new installation. Check the server’s YAML and lobby settings for live values.
