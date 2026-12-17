# AugmentBrawl

**English** · [한국어](README.ko.md)

**Paper 1.21.11 · Java 21 · 2–16 players · Free-for-all, teams and solo practice**

Everyone starts with the same iron sword and bow. Draft augments between rounds to build your own playstyle. Pair returning arrows with lifesteal, or chain midair jumps into a damaging landing. Mix melee, ranged, movement and defensive cards in any order.

[Latest release](https://github.com/vespera-moe/AugmentBrawl/releases/latest) · [Play guide](docs/play.md) · [99 augments and 36 settings](docs/reference.md) · [Patch history](docs/patches.md) · [Developer guide](docs/development.md)

![Original icons for 30 Silver, 34 Gold and 35 Prism augments](docs/images/augments.png)

## Start a game

1. Build `AugmentBrawl-2.0.0.jar` [from source](#build-from-source) or [verify a published JAR](docs/release.md#verify-a-release). Stop Paper, back up the previous version and leave a single plugin JAR in `plugins/`.
2. Start Paper with Java 21. Check the console for the plugin’s ready message. The game UI is in Korean. The [optional resource pack](docs/play.md#resource-pack) adds icons and a cooldown row. You can play without a client mod or external database.
3. **Solo** — As an admin, run `/ab practice` and choose a card. Once combat starts, try `/ab give P11` and fully draw your bow. Move sideways to steer the returning arrow.
4. **Multiplayer** — Have everyone run `/ab join`. The host starts the match with `/ab start`.

## Match basics

Break a cracked stone brick with a fully charged S02 sword or a direct P32 rocket. Copper supports stay up. Knock a rival into one with P10, or open a firing lane for the next shot. The walls reset after each round.

By default, play seven 90-second rounds. Pick twice before round one and once before each subsequent round for eight cards total. Everyone rolls the same grade per pick and receives individual offers. Each ID can be owned once.

| Action | Control |
| --- | --- |
| Reroll an offer | Click below that slot once per pick |
| Check your build or browse all cards | `/ab list` or `/ab cards` |
| Use your first or second active | `F` or `Shift+F` by default |
| Reduce effects or set volume | `/ab fx` or `/ab sound 35` |
| Set up teams | Host runs `/ab set teams 2`. Players use `/ab team 1` or `/ab team 2`. |
| Stop the match | Host runs `/ab stop` |

Kills score three points and assists score one. A tie for first sends the leaders to overtime. The border shrinks and the last side standing wins.

## Build from source

Use JDK 21 and Python 3.11 or newer. On Windows use `gradlew.bat` in place of `./gradlew`.

```sh
./gradlew clean build
python3 -m unittest discover -s deploy/tests
python3 -m deploy.check_build
```

Find the JAR under `build/libs/` and the resource pack and source ZIP under `build/distributions/`. Only the JAR goes in `plugins/`.

[Documentation](docs/README.md) · [Balance and configuration](docs/balance.md) · [Releases and deployment](docs/release.md)

AugmentBrawl is an independent minigame. It is not an official Minecraft product and has no approval from Mojang or Microsoft.
