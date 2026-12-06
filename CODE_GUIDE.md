# Code guide

A map of the mod for someone learning to read and change it. Open the file named in each
section and look for the constant or method named there. Line numbers shift as the code
changes, so search for the name instead of relying on a number.

## How to try a change

1. Edit one number or line.
2. Build: `gradlew build` (JDK 25). The jar appears in `build/libs/`.
3. Put the jar in your `mods` folder (replace the old one) and test in a creative or test world.
4. If something breaks, undo your change. Change one thing at a time so you know what caused it.

Tip: `/summon mimicsheep:mimic_sheep` spawns a sheep. `/time set day` then `/time set night`
makes it morph (it wakes when night falls, not while it is already night).

## The big picture

There are two creatures.

- **Mimic sheep** (`MimicSheepEntity`): looks and acts like a sheep, but stares at nearby
  players. When `NightWaker` picks it at nightfall, or when hit (25% chance), it replaces
  itself with the spider.
- **Giant spider** (`GiantSpiderEntity`): does all the hunting. It morphs in over 4 seconds,
  chases the nearest player, shoots webs, climbs and so on. In daylight it can turn back.

The rest of the files are helpers for those two.

## Files in `src/main/java/dev/mimic/`

### `MimicSheepMod.java` — start-up
Registers everything when the game loads: the two entities, the web projectile, the spawn
egg, attributes (health and so on), natural spawning, and the extra spawner.

- Natural spawn group size and weight: the line with `BiomeModifications.addSpawn`.
  The numbers are weight, minimum group, maximum group.
- Entity sizes: the `.sized(width, height)` calls.

### `MimicSheepEntity.java` — the disguise
- `PROVOKED_MORPH_CHANCE`: chance a hit wakes it (0.25 = 25%).
- `registerGoals()`: adds the staring goal on top of the normal sheep behaviour.
- `canWake()`: whether it may be picked tonight (adults only).
- `wakeUp(...)`: called by `NightWaker`; turns it into the spider.
- `hurtServer(...)`: runs when something damages it. This is where the 25% roll happens.
- `transform(...)`: creates the spider, copies the colour, name and sheared state, then
  removes the sheep.

### `NightWaker.java` — one mimic per night
Watches the Overworld. The tick it goes from light to dark, it picks one random mimic near
each player and wakes it.
- `WAKE_RADIUS` (64): how far from a player a mimic can be and still be picked.
- To wake more than one per player, call `wakeUp` on more of the `candidates` list.

### `StareAtPlayerGoal.java` — the tell
Makes a sheep-form mimic turn its head to watch the nearest player.
- `RANGE` (10): how close a player must be.
- `TURN_SPEED` (4): degrees per tick. Lower is slower and creepier.

### `FearOfLightGoal.java` — the torchlight counter
The spider's top-priority movement goal. It runs whenever the spider is standing in light
or its target is protected by light. It then flees to a dark spot, backs away from a held
torch, or creeps to the edge of the light and waits.
- `LURK_DISTANCE` (12): how close it waits to someone it cannot reach.
- `EDGE_LIGHT`: how bright it lets its own spot get before it stops creeping forward.
- The light rules themselves are in `GiantSpiderEntity`: `LIGHT_LIMIT`, `TORCH_FEAR_RANGE`,
  `isLit`, `isHoldingLight` (which items count) and `isShieldedByLight`.

### `GiantSpiderEntity.java` — the main file
Long, so read it in sections.

Constants near the top:
- `WEB_COOLDOWN_TICKS` (60): time between web shots. 20 ticks = 1 second.
- `WEB_RANGE` (40): how far it shoots webs, in blocks.
- `HUNT_RANGE` (75): how far away it notices players.
- `MORPH_TICKS` (80): length of the transformation.
- `CALM_TICKS` (200): wait after a kill before a woken mimic settles down.
- `WATER_SPEED_BOOST`: extra speed when swimming.

`createAttributes()`: health (70), bite damage (10), speed (0.36), step height and so on.
The comment next to each line says what it does.

`registerGoals()`: the list of behaviours, in priority order (0 is highest). Fear of light, pounce, tree
ambush, leap, melee attack, wandering and looking at players.

`tick()`: runs every game tick. In order it handles climbing, morphing, calming after a
kill, hunting, breaking leaves, scuttling, water and web shooting.

Smaller methods worth reading:
- `huntNearestPlayer`: picks the closest Survival or Adventure player in range.
- `huntablePlayerInRange`: used by the calm-down check.
- `breakLeavesInTheWay`: removes leaves blocking the path (respects mob griefing).
- `walkOnWater` and `swimFast`: water behaviour.
- `scuttle`: short bursts of speed.
- `turnBackIntoSheep`: the reverse of the sheep's `transform`.
- `playStepSound`: footstep sounds.
- `addAdditionalSaveData` / `readAdditionalSaveData`: what is saved when you quit.

### `PounceGoal.java`
Leaps down at a player from a height. Constants at the top set the range, wind-up time,
cooldown and the minimum height advantage (`MIN_HEIGHT_ADVANTAGE`).

### `TreeAmbushGoal.java`
When the player is far away, the spider may climb a tall tree and wait. The constants set
how tall a tree must be, how far it searches and how long it waits.

### `WebShotEntity.java`
The projectile. In `onHitEntity` you can change the damage (2) and the slowness (level and
duration), and where the cobweb is placed.

### `MimicSpawner.java`
Spawns extra mimics near players every 30 seconds.
- `CHECK_INTERVAL_TICKS`, `SPAWN_CHANCE`: how often.
- `MIN_DISTANCE`, `MAX_DISTANCE`: how far from the player they appear.
- `MAX_NEARBY`: cap on mimics near a player.
- In `spawnGroup`: the group size and the chance of a coloured fleece.

## Files in `src/client/java/dev/mimic/client/` (looks only)

These affect only what you see, not behaviour.

- `MimicSheepClient.java`: registers the renderers.
- `GiantSpiderRenderer.java`: picks the texture and the glowing eyes.
- `GiantSpiderRenderState.java`: the values passed from the game to the model.
- `GiantSpiderModel.java`: **generated** by `tools/generate.py`. Do not edit it by hand,
  because your changes will be overwritten the next time the generator runs.

## Other files

- `tools/generate.py`: generates the model and textures. Change `HEIGHT_BLOCKS` to resize the
  spider, then run `python3 tools/generate.py` and rebuild. Also change the hitbox size in
  `MimicSheepMod.java` so the two match.
- `src/main/resources/fabric.mod.json`: mod name, description, version and requirements.
- `src/main/resources/assets/mimicsheep/lang/en_us.json`: the names shown in game.
- `src/main/resources/data/mimicsheep/loot_table/entities/mimic_sheep.json`: sheep drops.
- `gradle.properties`: the mod version and the Minecraft, Loader and API versions.

## Good first experiments

| Want to | Change |
| --- | --- |
| Slower or faster webs | `WEB_COOLDOWN_TICKS` |
| Shorter hunt range | `HUNT_RANGE` |
| Spawns farther or closer | `MIN_DISTANCE`, `MAX_DISTANCE` |
| Weaker or stronger bite | `ATTACK_DAMAGE` in `createAttributes` |
| Faster or slower spider | `MOVEMENT_SPEED` in `createAttributes` |
| Longer morph | `MORPH_TICKS` |
| Easier or harder to wake | `PROVOKED_MORPH_CHANCE` |
| Pick mimics from farther away | `WAKE_RADIUS` in `NightWaker` |
| Braver or more timid around light | `LIGHT_LIMIT`, `TORCH_FEAR_RANGE` in `GiantSpiderEntity` |
| More items that scare it | `isLightItem` in `GiantSpiderEntity` |
| Stare from farther or turn slower | `RANGE`, `TURN_SPEED` in `StareAtPlayerGoal` |
| Longer calm-down | `CALM_TICKS` |

## Words you will meet

- **Tick:** one game step. There are 20 per second.
- **Entity:** any living thing or projectile in the world.
- **Goal:** one behaviour, such as "attack" or "wander". The entity picks the highest-priority
  goal that can run.
- **Attribute:** a number such as health or speed.
- **Server and client:** the server decides what happens, the client only draws it.

## Clinging: ceilings and overhangs (1.19.0)

All of this is new and has not been played in game yet, so expect to tune it.

- `GiantSpiderEntity.CEILING_ENABLED`: master switch. Set it to `false` and rebuild to turn
  ceiling crawling off completely.
- `GiantSpiderEntity`, the "Clinging" constants at the top: crawl speed (`CEILING_SPEED`),
  how long it can hang (`CEILING_MAX_TICKS`), how close above its target it lets go
  (`CEILING_DROP_RANGE`) and the pause before it can grab again (`CEILING_COOLDOWN_TICKS`).
- `grabCeiling`: called when it is climbing a wall and its head meets something solid.
- `ceilingMovement`: runs each tick while hanging. Chooses the direction, follows small steps in
  the roof, and decides when to let go.
- `startWrap` and `wrapMovement`: how it curls round the edge of an overhang and climbs over it.
- `CeilingStalkGoal`: the part that makes it go looking for a wall to climb to a cave roof. Its
  constants set the roof height range, the distance to its target and the odds.
- Hanging is shown by the synched `CEILING` value. The client turns the model over in
  `GiantSpiderModel` (generated from `tools/generate.py`, in the "On a ceiling" block).
- The leg grip is also in `tools/generate.py`: look for `planted` and `grip`.
