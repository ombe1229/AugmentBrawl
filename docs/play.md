# Player and host guide

**English** · [한국어](ko/play.md)

[Guides](README.md) · [Card IDs and settings](reference.md) · [Balance](balance.md)

## Installation and permissions

Use Paper 1.21.11 and Java 21 on a server whose operator has accepted the [Minecraft EULA](https://www.minecraft.net/eula). Stop the server before putting the JAR in `plugins/`. Start Paper and check the ready message. Creating the arena world can delay the first match.

- Players have `brawl.play` by default. Open the menu with `/ab` or `/augmentbrawl`.
- `brawl.host` controls settings, team assignments, starts and stops. `brawl.admin` also allows practice and configuration reloads. Both default to operators.
- A running regular match is closed to new entrants. Leaving with `/ab leave` or disconnecting ends participation for that match. If automatic restoration fails, run `/ab restore` outside the match.

## First match

| Mode | Steps |
| --- | --- |
| Solo practice | In an empty lobby, an admin runs `/ab practice`. Pick once and try attacks against a stationary target for up to 600 seconds. |
| Three-way free-for-all | Set `/ab set teams 0`. All three run `/ab join`. The host runs `/ab start`. |
| Two vs two | `/ab set teams 2` → everyone joins → `/ab team 1` or `/ab team 2` → `/ab start` |
| One vs three | Use two teams and `/ab set unbalanced 1`. Assign at least one player to each team. |
| Host assignment | `/ab set team-mode 2` then `/ab assign PlayerName 1`. Use `/ab shuffle` to balance and lock assignments. |
| Check or end | `/ab status` reports the state. Hosts can use `/ab stop`. Practice and aborted matches stay out of regular statistics. |

Use the button below a card to reroll its slot. Fight with sword, bow and snowballs. By default `F` and `Shift+F` trigger active cards in acquisition order. Press jump again in midair to spend extra jumps. Check your build with `/ab list` or right-click the star in slot nine.

## Practice drills

Run each command separately after combat starts. Skip cards already owned. Use `/ab stop` and `/ab practice` to isolate a new test.

| Test | Commands | Expected result |
| --- | --- | --- |
| Return | `/ab give P11` | A fully drawn arrow returns after 20 blocks in open space. After the last hit it pauses for 0.2 seconds. Sidestep to steer it back. |
| Breach | `/ab give S02`, `/ab give P32` | Strike a cracked stone brick with a fully charged sword or hit it with a rocket. Each breaks one block. The next shot can pass through. |
| Pursuit | `/ab give G33`, `/ab give P35` | Land three sword hits in four seconds. Sprint at the bleeding target. After a sprint hit, move forward and swing into open air to dash. |
| Sleep | `/ab give G34` | A fully drawn shot puts the target to sleep after 0.7 seconds. Damage wakes it. |
| Size | `/ab give P34` | Check the lower eye level and smaller hitbox with F3+B. |
| Approach | `/ab give P33` | Sprint three blocks towards a visible enemy with your sword drawn. A moving ring reduces incoming damage from distant arrows and sword waves for two seconds. |
| Sightline | `/ab give P31`, `/ab give P25`, `/ab give P32` | Hold and release the bow. Check the clear center and a second player’s fireworks view, then turn after firing. |
| Landing | `/ab give S10`, `/ab give P08` | Drop at least two blocks. Enemies within four blocks take three damage per block, up to 30. Cooldown is six seconds. |
| Speed | `/ab give G10` | Wait three seconds after spawning or losing HP. Attacking or losing only shield retains the 30% speed boost. |
| Terrain | `/ab give P13`, `/ab give G28` | Snowball paths freeze for four seconds. Sprinting leaves honey for three seconds. Compare allied and hostile jumps. |
| Reach | `/ab give G05`, `/ab give P05` | Check 4.5-block reach and slower charging. Add `/ab give P24` to test the interval per enemy. |

Use `/ab give PlayerName G31` to target another player. The stationary target never initiates an attack. Test damage reactions and friendly protection with other players.

## Display and sound

Ten hearts and a number show HP. Blue diamonds indicate shields. Visible opponents and practice targets within 24 blocks have overhead bars with a short yellow trail for lost HP. Shield damage alone leaves no trail.

With the pack, cooldown icons above the hearts show seconds remaining and brighten in place when ready. More than ten icons rotate pages every three seconds. See `/ab list` for target-specific limits and effects waiting for another round.

Your own shot particles thin out near the crosshair automatically. `/ab fx` adjusts general effect density. `/ab sound 35` sets volume to 35%, `/ab sound 0` mutes effects and `/ab sound 100` restores them.

## Upgrading from 1.x

Back up the plugin folder before switching versions. The first successful catalog upgrade saves the previous file as `augments-before-2.0.yml`. The new arena has its own world ID. The old world stays on disk. If you roll back, restore the matching catalog, JAR and pack together.

## Resource pack

Host `AugmentBrawl-Icons-2.0.0.zip` where clients can reach it. Replace the example host in `server.properties`, keep the path and pack ID, and calculate SHA-1 from the actual ZIP.

```properties
resource-pack=https://example.org/augmentbrawl/icons.zip
resource-pack-id=3d36ef44-8bdb-56e1-ad1b-af258f52f962
resource-pack-sha1=f3a688a255a6107f3a29b211a83108b815968490
require-resource-pack=false
```

Restart after editing `server.properties`. For local play with `server-ip=127.0.0.1` the plugin serves `http://127.0.0.1:25566/augmentbrawl/icons.zip`. Remote clients need an externally reachable host.

Declining the pack keeps vanilla icons. After a successful download, toggle the custom set with `/ab icons`. For download problems, compare the hosted ZIP with `brawl-icons.zip` inside the JAR.
