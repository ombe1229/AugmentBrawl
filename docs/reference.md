# 2.0.0 defaults

**English** · [한국어](ko/reference.md)

[Guides](README.md) · [Balance](balance.md) · [Patch history](patches.md)

A fresh server starts with 99 augments and 36 settings. Saved YAML values take precedence. Use IDs in commands. English names describe the Korean cards in the game.

[Silver](#silver) · [Gold](#gold) · [Prism](#prism) · [Match settings](#match-settings)

## Augment settings

Each ID in `augments.yml` starts with `enabled: true`. Times are in seconds. Write `key=value` entries as `key: value` in YAML. Run `./gradlew writeReference` to update both languages.

## Silver

30 augments

| ID | Augment | Type | Effect | Defaults |
| --- | --- | --- | --- | --- |
| `S01` | Extra Layer | Stat | Gain 14 max HP. | `hp=14` |
| `S02` | Stone Fist | Action | Gain 2 base sword damage. A fully charged sword swing can break one marked, cracked brick. Breaking cooldown 1s. | `attack=2` `cd=1` |
| `S03` | Warm Up | Stat | Charge sword attacks 15% faster. | `haste=15` |
| `S04` | Light Feet | Stat | Move 9% faster on the ground. | `speed=9` |
| `S05` | Lucky Shard | Stat | Gain 20 percentage points of sword and arrow critical chance. | `crit=20` |
| `S06` | Thick Soles | Action | Reduce enemy knockback by 20%. Stand still on the ground for 0.25s to reduce the next knockback by 70% instead. Brace cooldown 5s. | `resist=20` `brace=70` `charge=0.25` `cd=5` |
| `S07` | Feather Armor | Stat | Take 20% less projectile damage. | `reduction=20` |
| `S08` | Catch Your Breath | Stat | Out-of-combat regeneration begins after 3s instead of 5s. | `wait=3` |
| `S09` | Small Fangs | Stat | Lifesteal. Heal for 6% of enemy HP removed by attacks, arrows, augments, summons and damage over time. Overkill does not count. | `steal=6` |
| `S10` | Second Step | Action | Gain 1 extra midair jump before landing. | `jumps=1` |
| `S11` | Running Start | Action | Sprint 5 blocks on the ground before jumping to travel 2 extra blocks horizontally. | `sprint=5` `boost=2` |
| `S12` | Quiet Aim | Action | Arrows fired while crouching deal 20% more damage after traveling at least 8 blocks. | `range=8` `bonus=20` |
| `S13` | Primer | Action | Snowballs and fragments mark each enemy once per throw. Hit a marked target with a sword within 3s to consume the mark and heal 6 HP. | `window=3` `heal=6` |
| `S14` | Long Stride | Action | Automatically step up one-block ledges. Jump within 1.5s of stepping up to travel 3 extra blocks. Only the stronger of this boost and Running Start applies. Cooldown 5s. | `time=1.5` `boost=3` `cd=5` |
| `S15` | Uppercut | Action | During the ascent of a ground jump, land a sword hit to launch one enemy about 1.6 blocks upward. Once per jump. Each target is immune to another launch for 5s. | `lift=1.6` `cd=5` |
| `S16` | Stomp | Action | Land after dropping at least 2 blocks to push enemies within 2 blocks back 1.5 blocks. Cooldown 5s. | `fall=2` `radius=2` `push=1.5` `cd=5` |
| `S17` | Relay | Action | Alternate sword and bow hits within 4s to add 3 damage to the second hit. | `window=4` `damage=3` |
| `S18` | First Snow | Passive | After 5s out of combat, your next sword or arrow hit slows the target by 20% for 1.5s. | `wait=5` `time=1.5` `slow=20` |
| `S19` | Emergency Rations | Passive | At or below 35% HP, recover 12 HP over 3s. Cooldown 18s. | `threshold=35` `time=3` `heal=12` `cd=18` |
| `S20` | Third Bell | Passive | Land 3 sword or arrow hits on one enemy within 5s to deal 7 bonus damage and reset that enemy’s count. A volley counts once per enemy. | `window=5` `hits=3` `damage=7` |
| `S21` | Spare Change | Passive | Gain 4 shield when out-of-combat regeneration starts. Convert 50% of augment overhealing to shield. This shield caps at 10 and lasts 5s from the last gain. | `shield=4` `ratio=50` `cap=10` `time=5` |
| `S22` | Rabbit Hole | Passive | Taking damage grants 18% movement speed for 1.5s. Cooldown 7s. | `time=1.5` `speed=18` `cd=7` |
| `S23` | A Bite to Eat | Passive | Heal 9 HP on a kill or assist. Cooldown 3s. | `heal=9` `cd=3` |
| `S24` | Walnut Shell | Passive | Taking enemy damage grants 9 shield for 4s. Cooldown 12s. | `time=4` `shield=9` `cd=12` |
| `S25` | Lantern Fairy | Passive | Dealing HP damage calls a fairy for 4s. When healing or shield conversion is possible, it heals you and the lowest-health ally by HP percentage within 5 blocks for 4 each. The 6s cooldown begins only on use. | `radius=5` `heal=4` `time=4` `cd=6` |
| `S26` | Snow Pouch | Modifier | Carry up to 3 snowballs and recover one every 4s. | `capacity=3` `interval=4` |
| `S27` | Comet Trail | Modifier | Arrow hits outline the target for you and your allies for 2s. | `time=2` |
| `S28` | Wool Coat | Modifier | Repeated hits from the same enemy within 2s deal 12% less damage. Each hit refreshes that attacker’s window. The reduction does not stack. | `window=2` `reduction=12` |
| `S29` | Sticky Snow | Modifier | Snowballs hitting the ground slow enemies by 20% within 2 blocks for 2s. | `radius=2` `time=2` `slow=20` |
| `S30` | Sidestep | Active | Dodge up to 3 blocks in your movement direction, or backward when still. Works in midair without invulnerability. By default walls stop you and even zero travel costs the 9s cooldown. | `distance=3` `cd=9` |

## Gold

34 augments

| ID | Augment | Type | Effect | Defaults |
| --- | --- | --- | --- | --- |
| `G01` | Oak Heart | Stat | Gain 26 max HP and lose 4% movement speed. | `hp=26` `penalty=4` |
| `G02` | Golden Rhythm | Stat | Charge sword attacks 30% faster. | `haste=30` |
| `G03` | Bullseye | Stat | Add 30 percentage points to sword and arrow critical chance and 0.35 to the critical multiplier. | `crit=30` `critBonus=0.35` |
| `G04` | Warm Hands | Stat | Increase all healing you produce by 25%, including your out-of-combat regeneration. | `bonus=25` |
| `G05` | Half a Block | Stat | Gain 0.5 blocks of sword reach and lose 10% sword attack speed. P05 multiplies the remaining speed. | `reach=0.5` `attackPenalty=10` |
| `G06` | Down Cloak | Stat | In midair take 18% less damage and gain 25% acceleration when changing direction. | `reduction=18` `control=25` |
| `G07` | Heavy Blow | Stat | Increase sword knockback distance by 50%. | `bonus=50` |
| `G08` | Cloud Steps | Action | Gain 2 extra midair jumps before landing. | `jumps=2` |
| `G09` | Special Delivery | Action | Land after dropping 2 blocks to summon a slime for up to 4s. It leaps once at the closest enemy within 6 blocks for 9 damage. Cooldown 6s. | `fall=2` `radius=6` `damage=9` `time=4` `cd=6` |
| `G10` | Homeguard | Passive | Move 30% faster 3s after round start, respawn or last HP loss. Losing HP ends the boost immediately. Attacking and shield-only damage keep it active. | `wait=3` `speed=30` |
| `G11` | Low Stance | Action | Crouch for 1s and land a sword hit within 2s for 7 extra damage and a 30% slow lasting 1s. Cooldown 6s. | `charge=1` `window=2` `damage=7` `time=1` `slow=30` `cd=6` |
| `G12` | Airborne Sniper | Action | Arrows fired in midair deal 5 bonus damage on hit and lift you 1 blocks once per volley. Cooldown 4s. | `damage=5` `lift=1` `cd=4` |
| `G13` | Ringing Blade | Action | A fully charged sword hit grants you and allies within 4 blocks 6 shield for 3s. With charging disabled, trigger every 3 sword hits. Cooldown 6s. | `radius=4` `time=3` `shield=6` `hits=3` `cd=6` |
| `G14` | Narrow Escape | Action | Stop sprinting and crouch on the ground to reduce incoming damage by 40% for 1s. Cooldown 7s. | `time=1` `reduction=40` `cd=7` |
| `G15` | Winter Returns | Action | Snowballs and fragments mark each enemy once per throw, independently of S13. An arrow hit within 3s consumes the mark for 6 bonus damage and refunds 1 snowballs up to capacity. Partial refills preserve recharge progress. | `window=3` `damage=6` `refund=1` |
| `G16` | Growth Rings | Passive | The first kill or assist each regular round grants 3 max HP. Each subsequent contribution grants 1. Growth is uncapped and lasts until match end. | `hp=1` `first=3` |
| `G17` | Storm Forecast | Passive | Deal 30 damage to one enemy within 4s to mark their position. After 0.7s lightning deals 10 damage to enemies within 2 blocks of the mark. Cooldown 8s. | `window=4` `threshold=30` `delay=0.7` `radius=2` `damage=10` `cd=8` |
| `G18` | Last Button | Passive | While unshielded, taking damage that leaves you at or below 40% HP grants 16 shield for 4s. Cooldown 16s. | `threshold=40` `time=4` `shield=16` `cd=16` |
| `G19` | Beehive | Passive | Taking a hit summons a bee for up to 3s. After a 0.35s warning, it chases the attacker for one sting dealing 6 damage. Swing a sword at the approaching bee to swat it. Cooldown 5s. | `damage=6` `time=3` `delay=0.35` `cd=5` |
| `G20` | Drums of Pursuit | Passive | Drop an enemy below half HP to give yourself and allies within 6 blocks 25% speed for 3s. Cooldown 8s. | `radius=6` `time=3` `speed=25` `cd=8` |
| `G21` | Moonwell | Passive | Every 40 damage dealt creates a well at your feet for 3s. You and allies within 3 blocks heal 4 HP per second. Cooldown 8s. | `threshold=40` `radius=3` `time=3` `heal=4` `cd=8` |
| `G22` | Glass Bell | Passive | A hit of at least 12 before reductions deals 6 damage to enemies within 3 blocks and slows them by 25% for 2s. A rocket’s simultaneous direct and blast damage count together. Cooldown 9s. | `threshold=12` `radius=3` `damage=6` `time=2` `slow=25` `cd=9` |
| `G23` | Extra Dividend | Passive | Every fourth sword or arrow hit is a critical strike. A natural critical on that hit gains another 0.4 critical multiplier. | `critBonus=0.4` |
| `G24` | Skipping Stone | Passive | Every second successful arrow volley bounces once for 60% damage to another enemy within 5 blocks, or adds 6 damage to the original target if alone. | `radius=5` `ratio=60` `damage=6` |
| `G25` | Snowman’s Arm | Modifier | Snowball and fragment hits deal 5 extra damage and create a 2-block blizzard for 2s that slows by 30%. Once per enemy per throw. | `damage=5` `time=2` `radius=2` `slow=30` |
| `G26` | Clamshell | Modifier | A frontal hit reduces frontal damage by 60% for 1s, including that hit. Swing a sword up to 0.3s before impact to return one incoming frontal arrow along your aim. Try once every 1s. Rockets, rain and returning arrows cannot be reflected. Shared cooldown 6s. | `time=1` `reduction=60` `cd=6` `window=0.3` `interval=1` |
| `G27` | Wind Fletching | Modifier | Arrows fly 30% faster and pierce the first enemy to hit one more for 60% damage. Can also bounce with G24 without recursive projectiles. | `speed=30` `ratio=60` |
| `G28` | Honey Boots | Modifier | Sprint to leave honey for 3s. Enemies stick and slow by 25% for 1s. You and allies see safe honeycomb, can jump freely and heal 5 HP. Cooldown 5s per target. | `time=3` `duration=1` `slow=25` `heal=5` `cd=5` |
| `G29` | Pearl Leap | Active | Throw a reusable pearl to teleport without damage to a safe impact point within 10 blocks. Invalid or out-of-bounds destinations refund the 14s cooldown. | `range=10` `cd=14` |
| `G30` | Ice Partition | Active | Target ground within 7 blocks to raise an unbreakable 3×2 wall for 3s. It blocks projectiles and both teams without replacing terrain. Cooldown 16s. | `range=7` `time=3` `cd=16` |
| `G31` | Arrow Rain | Passive | After 0.45s, an arrow impact drops 15 arrows within 3 blocks in three waves spaced 0.2s apart. Each wave deals 4 damage. Roofs provide cover. Works with P32. Cooldown 6s. | `radius=3` `arrows=15` `damage=4` `delay=0.45` `interval=0.2` `cd=6` |
| `G32` | Hextech Blade | Action | Swing even in empty air to fire a blade wave up to 12 blocks. The first enemy hit takes 60% of sword damage. Cooldown 1.5s. | `range=12` `ratio=60` `cd=1.5` |
| `G33` | Crimson Pursuit | Passive | Land 3 sword hits within 4s on one enemy to inflict 2 damage per second for 3s. Sprinting toward a bleeding enemy grants 20% movement speed. Stacks are at least 0.4s apart. | `hits=3` `window=4` `interval=0.4` `time=3` `damage=2` `speed=20` |
| `G34` | Drowsy Quill | Modifier | A fully drawn arrow makes one target sleepy for 0.7s, then puts them to sleep for 1.2s. Damage wakes them. They are immune to sleep for 5s after waking. Machine Gun requires a one-second draw. Cooldown 12s. | `delay=0.7` `time=1.2` `duration=5` `cd=12` |

## Prism

35 augments

| ID | Augment | Type | Effect | Defaults |
| --- | --- | --- | --- | --- |
| `P01` | Giant’s Heart | Stat | Gain 45 max HP and 2 sword damage. Lose 8% movement speed. | `hp=45` `attack=2` `penalty=8` |
| `P02` | Glass Crown | Stat | Deal 32% more damage and take 15% more. | `bonus=32` `taken=15` |
| `P03` | Red Dice | Stat | Add 50 percentage points to sword and arrow critical chance and 0.25 to the critical multiplier. | `crit=50` `critBonus=0.25` |
| `P04` | Wind Master | Stat | Move 18% faster and halve the duration of slows on you. | `speed=18` |
| `P05` | One Block Further | Stat | Gain 1 blocks of sword reach and lose 20% sword attack speed. Sword hits beyond 3 blocks deal 15% more damage. | `reach=1` `distance=3` `bonus=15` `attackPenalty=20` |
| `P06` | Blue Pulse | Stat | Lifesteal. Heal for 10% of enemy HP removed, including summon, area and periodic damage. Regenerate 1% max HP per second even in combat. | `steal=10` `regen=1` |
| `P07` | Sky Ladder | Action | Gain 3 extra midair jumps before landing. | `jumps=3` |
| `P08` | Meteor Landing | Action | Land after dropping at least 2 blocks to deal 3 damage per block fallen to enemies within 4 blocks, capped at 30. Cooldown 6s. | `fall=2` `radius=4` `damage=3` `cap=30` `cd=6` |
| `P09` | Afterimage Sprint | Action | Sprint 8 blocks on the ground and land a sword hit within 3s. After 0.4s, an afterimage sweeps up to 5 blocks from impact in the original attack direction. It stops at a wall or deals 65% of the hit to the first enemy in its path. Cooldown 5s. | `sprint=8` `window=3` `delay=0.4` `ratio=65` `range=5` `cd=5` |
| `P10` | Alley King | Action | Knock an enemy into a wall with a sword within 0.45s of the hit to deal 8 extra damage and root them for 0.5s. Ice walls count. Steps and the border do not. Cooldown 6s per target. | `window=0.45` `damage=8` `time=0.5` `cd=6` |
| `P11` | Rewinding Bowstring | Action | Fully drawn arrows return on hit or at 20 blocks. After hitting an enemy and finishing any piercing, they pause for 0.2s before returning. An enemy can take 55% damage on the way back. | `range=20` `ratio=55` `delay=0.2` |
| `P12` | Hidden Spring | Action | Crouch in place for 1s to preview a spring. Stand up there to place it for 4s. Moving while crouched cancels the preview. You and allies within 4 blocks heal 6 HP per second. Cooldown 14s begins on placement. | `charge=1` `time=4` `radius=4` `heal=6` `cd=14` |
| `P13` | Snow Trail | Action | Ground beneath snowballs turns to slippery ice for 4s before reverting. You and allies move 35% faster on it and enemies slow by 25%. Cooldown 7s. | `time=4` `speed=35` `slow=25` `cd=7` |
| `P14` | Phoenix | Passive | Once per round and once separately in overtime, prevent lethal damage, restore 40% max HP and gain invulnerability for 1s. No death, kill, assist, score or corresponding rewards occur. | `hp=40` `time=1` |
| `P15` | Chain Lightning | Passive | Remove HP from one enemy twice within 3s to strike them with lightning. Chain to up to two more enemies within 5 blocks per hop for 8 damage each. One rocket’s simultaneous direct hit and blast count once. Cooldown 5s. | `window=3` `damage=8` `radius=5` `cd=5` |
| `P16` | Snow Workshop | Passive | After dealing 35 damage summon a snowman for 6s. Every 1s it fires a 4-damage snowball at the nearest enemy within 8 blocks. It inherits snowball augments and cannot summon another snowman. Cooldown 12s. | `threshold=35` `time=6` `interval=1` `radius=8` `damage=4` `cd=12` |
| `P17` | Cracked Bell | Passive | Damage breaking any shield deals 12 damage to enemies within 3 blocks. Expiration does not count. Entering combat unshielded grants 10 shield for 5s. Each effect has a separate 10s cooldown. | `radius=3` `damage=12` `time=5` `shield=10` `cd=10` |
| `P18` | Flood Warning | Passive | Sword hits heal 2 HP. Every 20 HP actually restored charges a wave. Your next sword hit releases one charge for 10 damage within 4 blocks. Regeneration and allied healing count. Wave cooldown 5s. | `heal=2` `threshold=20` `radius=4` `damage=10` `cd=5` |
| `P19` | Thorn Garden | Passive | After taking 25 enemy damage create a berry patch for 3s within 3 blocks. It traps enemies, deals 5 damage per second and slows by 20%. Allies and the owner see safe flowers. Cooldown 9s. | `threshold=25` `time=3` `radius=3` `damage=5` `slow=20` `cd=9` |
| `P20` | Hibernation | Passive | After 3s without dealing or taking damage, heal 12 HP and gain 12 shield for 6s. Once per engagement. Cooldown 12s. | `wait=3` `heal=12` `time=6` `shield=12` `cd=12` |
| `P21` | Deep Vein | Passive | Every 10 sword or arrow hits grant 2 max HP and 0.5 sword and arrow damage. Growth is uncapped and persists across deaths and rounds until match end. | `hits=10` `hp=2` `attack=0.5` |
| `P22` | Wolf’s Promise | Passive | When damage drops you or an ally within 6 blocks below 40% HP, a wolf guards that player for 5s, reducing damage by 30% and healing 4 HP per second. Cooldown 16s. | `radius=6` `threshold=40` `time=5` `reduction=30` `heal=4` `cd=16` |
| `P23` | Dusk | Passive | Every third direct hit creates a 3-block zone for 3s. Enemies inside deal 25% less damage from all sources, including ongoing effects. Check the owner’s position at damage time for summons. Cooldown 7s. | `time=3` `radius=3` `reduction=25` `cd=7` |
| `P24` | Unwound Sword | Modifier | Skip charging and deal 45% of full sword damage. The base interval of 0.25s per enemy increases with reach cards. Half of positive attack speed bonuses apply to damage. Lifesteal and on-hit effects still apply. | `ratio=45` `interval=0.25` |
| `P25` | Fan Bow | Modifier | Fire three arrows for 80% in the center and 45% on each side. Cap damage at 125% per enemy with a separate return cap. Count one hit per enemy per volley. | `center=80` `side=45` `cap=125` |
| `P26` | Midwinter Festival | Modifier | Snowballs split once into three fragments on impact. Each fragment hits one enemy for 7 damage and slows by 35% for 1s. At most two fragments hit each enemy. Applies to P16. No cooldown. | `damage=7` `time=1` `slow=35` |
| `P27` | Miner’s Helmet | Modifier | From the first hit, block 35% of damage before other defensive augments for 4s. Then gain half the blocked amount as shield for 5s, capped at 15. Works with P17. Cooldown 15s. | `time=4` `reduction=35` `cap=15` `duration=5` `cd=15` |
| `P28` | Echo Armor | Modifier | Store 18% of post-mitigation shield and HP loss for 4s, capped at 18. Your next sword or arrow hit spends it all as bonus damage. No cooldown. | `ratio=18` `time=4` `cap=18` |
| `P29` | Yesterday’s Self | Active | Locked for 3s after round start, overtime start or respawn. Return to your position 3s ago in this life, correcting walls to the nearest open space. Border fire and falls still apply. Restore up to 30 lost HP without rewinding cooldowns. Cooldown 22s. | `heal=30` `cd=22` |
| `P30` | Little Eclipse | Active | Create a vortex within 8 blocks for 3s. Each second pull enemies within 4 blocks inward by 1 blocks and deal 5 damage. Allies are immune. Cooldown 21s. | `range=8` `radius=4` `push=1` `damage=5` `cd=21` |
| `P31` | Machine Gun | Modifier | Hold the bow to fire every 0.35s for 45% of maximum bow damage. Releasing fires no extra shot. Shots after 1s can trigger P11. | `cd=0.35` `ratio=45` |
| `P32` | Fireworks Expert | Modifier | Fire rockets instead of arrows for 80% direct damage and 35% blast damage within 2.5 blocks on first impact. Also applies to G31. A direct rocket can break one marked brick per volley after damage resolves, once every 1s. | `direct=80` `splash=35` `radius=2.5` `interval=1` |
| `P33` | Breakthrough | Action | Sprint 3 blocks toward an enemy within 14 blocks while holding a sword. For 2s, a protective ring moves with you. Direct arrows and sword waves fired from outside its 4-block radius deal 65% less damage. Cooldown 9s. | `range=14` `sprint=3` `radius=4` `time=2` `reduction=65` `cd=9` |
| `P34` | Shrink Engine | Modifier | Body size and hitbox shrink to 75% of normal size. Eye height drops accordingly. Movement speed is unchanged. | `scale=75` |
| `P35` | Follow-up Slash | Action | After a sprinting sword hit, swing at the air while moving forward within 1.5s to dash up to 3 blocks along your aim. The dash stops at walls and deals 65% sword damage to the first enemy. Cooldown 7s. | `distance=3` `window=1.5` `ratio=65` `cd=7` |

## Match settings

Use integers in `config.yml`. Grade probabilities must sum to 100.

| Key | Setting | Default | Range or choices |
| --- | --- | --- | --- |
| `rounds` | Rounds | `7` | 1–50 |
| `round-seconds` | Round length (seconds) | `90` | 10–600 |
| `first-picks` | First-round picks | `2` | 1–10 |
| `next-picks` | Picks per later round | `1` | 0–5 |
| `pick-seconds` | Time per pick (seconds) | `15` | 3–120 |
| `cap` | Augment limit | `0` | 0 unlimited, 1–99 |
| `silver` | Silver chance (%) | `35` | 0–100 |
| `gold` | Gold chance (%) | `45` | 0–100 |
| `prism` | Prism chance (%) | `20` | 0–100 |
| `inactive` | Pick timeout | `0` (Random candidate) | 0 Random candidate / 1 Leftmost candidate |
| `teams` | Teams | `0` | 0 free-for-all, 2–16 teams |
| `team-mode` | Assignment | `0` (Player choice) | 0 Player choice / 1 Balanced random / 2 Host assignment |
| `unbalanced` | Uneven teams | `0` (Disallow) | 0 Disallow / 1 Allow |
| `team-size` | Players per team | `16` | 1–16 |
| `max-players` | Player limit | `16` | 2–16 |
| `arena` | Arena width | `0` (By player count) | 0 By player count / 1 32 blocks / 2 48 blocks / 3 64 blocks / 4 80 blocks |
| `shrink` | Overtime shrink time (seconds) | `60` | 5–300 |
| `tie` | Simultaneous elimination | `0` (Rematch survivors) | 0 Rematch survivors / 1 Shared win / 2 Regulation kills |
| `weaken-first` | Damage order | `0` (Attacker weakening first) | 0 Attacker weakening first / 1 Defender reduction first |
| `kit` | Loadout | `0` (Iron sword and leather) | 0 Iron sword and leather / 1 Iron sword and iron armor / 2 Diamond |
| `armor` | Base armor | `0` (Cosmetic) | 0 Cosmetic / 1 Flat 10% / 2 Equipment formula |
| `immunity` | Hit immunity | `0` (Per attacker) | 0 Per attacker / 1 Shared / 2 None |
| `hit-ticks` | Hit immunity (ticks) | `5` | 0–20 |
| `dash` | Dash collision | `0` (Travel as far as possible and spend cooldown) | 0 Travel as far as possible and spend cooldown / 1 Refund if unable to move / 2 Cancel and refund on obstruction / 3 Cancel and spend cooldown on obstruction |
| `rewind` | Rewind destination | `0` (Correct walls only) | 0 Correct walls only / 1 Find safe ground / 2 Cancel if unsafe / 3 Restore HP only if unsafe |
| `rewind-lock` | Rewind lock (seconds) | `3` | 0–30 |
| `health` | Starting HP | `100` | 10–500 |
| `sword` | Sword damage | `12` | 1–100 |
| `arrow` | Maximum bow damage | `12` | 1–100 |
| `respawn` | Respawn delay (seconds) | `3` | 1–30 |
| `protection` | Spawn protection (seconds) | `3` | 0–30 |
| `kill` | Points per kill | `3` | 1–20 |
| `assist` | Points per assist | `1` | 0–20 |
| `countdown` | Countdown (seconds) | `5` | 1–20 |
| `trace` | Detailed combat log | `0` (Off) | 0 Off / 1 On |
| `border-damage` | Border damage (% max HP per half second) | `9` | 1–100 |
