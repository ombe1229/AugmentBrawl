# Why the game has no classes

**English** · [한국어](ko/design.md)

[Guides](README.md) · [Defaults](reference.md) · [Development](development.md)

## Starting point

How can the same player fight differently every match? Arena and ARAM Mayhem in League of Legends inspired the short choices between encounters. Here those choices change familiar Minecraft actions such as charging a sword, drawing a bow, jumping and throwing snowballs. The cards, numbers and icons were made for this game.

A minecart escort mode was an early idea. A round-based brawl let us test combinations with different group sizes on one map. Three players can fight individually and four can split into pairs. Each server runs one match at a time.

## Building a playstyle

| First pick | Later picks | Decision |
| --- | --- | --- |
| S10 Second Step | P08 Meteor Landing, G08 Cloud Steps | Stay airborne to escape or fall at least two blocks to deal damage. |
| P11 Rewinding Bowstring | P25 Fan Bow, S09 Small Fangs | Move after firing to steer the return through enemies and recover HP. |
| G10 Homeguard | G05 Half a Block, G02 Golden Rhythm | Approach after three seconds without HP loss and offset the speed cost of longer reach. |
| G28 Honey Boots | P19 Thorn Garden, P06 Blue Pulse | Slow a choke point while keeping it open for teammates. |

Everyone starts with identical gear. Each pick rolls one grade for the lobby. Individual offers come from unowned cards in that grade, so a lucky grade roll benefits everyone.

- Up to three offers appear. Reroll each slot once from the unused part of the shuffled pool. Discarded cards stay out for that pick.
- Each ID is unique. Similar effects across grades stack. All three jump cards allow seven jumps including takeoff.
- Two active slots keep controls manageable. Further actives leave the pool once both slots fill. Many effects trigger through ordinary actions such as swinging, sprinting or landing.
- After 15 seconds the default timeout picks a random remaining offer. Players at capacity or without eligible cards skip that pick.

## What survives a transition

Regulation includes respawns. Kills award three points and assists award one. Within the last five seconds, dealing at least 10% of the victim’s max HP, applying control or supporting a direct contributor can qualify for an assist. Team scores sum individual points.

| Transition | Kept | Reset |
| --- | --- | --- |
| Respawn | Points, cards, match growth and some cooldowns | HP, life-specific buffs, shields and movement history |
| Next round | Points, cards and match growth | Combat state, terrain, cooldowns and Phoenix charge |
| First-place tie | Cards and growth | Tied leaders start fresh with one more Phoenix charge, no draft and no ordinary respawn |
| Match end | Original player state and saved display preferences | Cards and growth |

Default widths are 32, 48, 64 and 80 blocks for groups of 1–4, 5–8, 9–12 and 13–16. In overtime the world border contracts to six blocks over 60 seconds. Anyone outside can return. If the last sides die simultaneously, the default rematch brings back the final contenders without refreshing Phoenix again.

## Lessons from playtesting

The original wall-running bonus rarely triggered on the map. Homeguard rewards avoiding HP loss instead. Unlimited ammunition kept the rhythm of drawing a bow. Longer sword reach now costs attack speed so opponents have a chance to close in.

Honey and berries show where enemies lose mobility while allies retain movement. Lightning marks the warned point without fire or duplicate damage. Rapid shots leave the shooter’s crosshair clear while other players still see the full effect. See the [measurements](patches.md).
