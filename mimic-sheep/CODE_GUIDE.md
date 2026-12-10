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

- Loads the config first (`ModConfig.load()`), because the attributes and spawns below use it.
- Natural spawn weight and group size: `spawning.naturalSpawnWeight`, `naturalMinGroup` and
  `naturalMaxGroup` in the config, used at the `BiomeModifications.addSpawn` call.
- Entity sizes: the `.sized(width, height)` calls.

### `ModConfig.java` — the settings file
Reads and writes `config/mimicsheep.json` with Gson (which comes with Minecraft). Each setting
is a public field with its default value, grouped into `Spawning`, `BlackWidow`, `Spiders` and
`LightFear`. To add a setting: add a field here (and a range check in `validate`), then read it
with `ModConfig.get().<group>.<field>` where you need it. Do not copy it into a `static final`
constant, or a change to the file will not be seen.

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
- `edgeLight` (in `tick`): how bright it lets its own spot get before it stops creeping forward
  (two below the light limit).
- The light rules themselves are in `GiantSpiderEntity`: `lightLimit()`, `heldLightRange()`,
  `isLit`, `isHoldingLight` (which items count) and `isShieldedByLight`.

### `GiantSpiderEntity.java` — the main file
Long, so read it in sections.

Settings now live in `config/mimicsheep.json` (see `ModConfig.java`), read through the small
`spiders()`, `lightLimit()` and `heldLightRange()` helpers:
- `spiders.webCooldownTicks` (60): time between web shots. 20 ticks = 1 second.
- `spiders.webRange` (40): how far it shoots webs, in blocks.
- `spiders.huntRange` (75): how far away it notices players.
- `spiders.calmTicks` (200): wait after a kill before a woken mimic settles down.
- `blackWidow.maxHealth`, `attackDamage`, `movementSpeed`, `scale`: used in `createAttributes`.
Still a constant at the top:
- `MORPH_TICKS` (80): length of the transformation.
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
All of it is set under `spawning` in the config:
- `checkIntervalTicks`, `spawnChance`: how often.
- `minDistance`, `maxDistance`: how far from the player they appear.
- `maxNearby`: cap on mimics near a player.
- `minGroupSize`, `maxGroupSize` and `whiteWoolChance`: the group and the fleece colour.
- `extraSpawnsEnabled`: false turns the extra groups off.

## Files in `src/client/java/dev/mimic/client/` (looks only)

These affect only what you see, not behaviour.

- `MimicSheepClient.java`: registers the renderers.
- `GiantSpiderRenderer.java`: picks the texture and the glowing eyes.
- `GiantSpiderRenderState.java`: the values passed from the game to the model.
- `WolfSpiderRenderer.java`: the same job for the wolf spider (its own textures and eyes).
- `WolfSpiderModel.java`: **generated** by `tools/generate_wolf.py`. Do not edit by hand.
- `GiantSpiderModel.java`: **generated** by `tools/generate.py`. Do not edit it by hand,
  because your changes will be overwritten the next time the generator runs.

## Other files

- `tools/generate_wolf.py`: the same for the wolf spider. Run `python3 tools/generate_wolf.py`.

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
| Slower or faster webs | `spiders.webCooldownTicks` in the config |
| Shorter hunt range | `spiders.huntRange` in the config |
| Spawns farther or closer | `spawning.minDistance`, `maxDistance` in the config |
| Weaker or stronger bite | `blackWidow.attackDamage` in the config |
| Faster or slower spider | `blackWidow.movementSpeed` in the config |
| Longer morph | `MORPH_TICKS` |
| Easier or harder to wake | `PROVOKED_MORPH_CHANCE` |
| Pick mimics from farther away | `WAKE_RADIUS` in `NightWaker` |
| Braver or more timid around light | `lightFear` in the config |
| More items that scare it | `isLightItem` in `GiantSpiderEntity` |
| Stare from farther or turn slower | `RANGE`, `TURN_SPEED` in `StareAtPlayerGoal` |
| Longer calm-down | `spiders.calmTicks` in the config |

## Words you will meet

- **Tick:** one game step. There are 20 per second.
- **Entity:** any living thing or projectile in the world.
- **Goal:** one behaviour, such as "attack" or "wander". The entity picks the highest-priority
  goal that can run.
- **Attribute:** a number such as health or speed.
- **Server and client:** the server decides what happens, the client only draws it.

## Clinging: ceilings and overhangs (1.19.0)

Wall and roof climbing works in game. Ceiling crawling is the newest part, so expect to tune it.

- `spiders.ceilingCrawling` in the config: master switch. Set it to `false` and restart to turn
  ceiling crawling off completely (no rebuild needed).
- `GiantSpiderEntity`, the "Clinging" constants at the top: crawl speed (`CEILING_SPEED`),
  how long it can hang (`CEILING_MAX_TICKS`), how close above its target it lets go
  (`CEILING_DROP_RANGE`) and the pause before it can grab again (`CEILING_COOLDOWN_TICKS`).
- `grabCeiling`: called when it is climbing a wall and its head meets something solid.
- `ceilingMovement`: runs each tick while hanging. Chooses the direction, follows small steps in
  the roof, and decides when to let go.
- `startWrap` and `wrapMovement`: how it curls round the edge of an overhang and climbs over it.
- `CeilingStalkGoal`: the part that makes it go looking for a wall to climb to a cave roof. Its
  constants set the roof height range (`MAX_ROOF_HEIGHT`), how far away the wall can be (`MAX_WALL_DISTANCE`), the distance to its target and the odds (`ODDS`, lower = more often).
- Hanging is shown by the synched `CEILING` value. The client turns the model over in
  `GiantSpiderModel` (generated from `tools/generate.py`, in the "On a ceiling" block).
- The leg grip is also in `tools/generate.py`: look for `planted` and `grip`.

## Wolf spider (1.20.0)

- `WolfSpiderEntity` extends `GiantSpiderEntity`, so it keeps the light rules, climbing and
  ceilings. The base class has small hooks the wolf overrides: `addPounceGoal`, `hasQuickLeap`,
  `canShootWebs` and `scuttle`. The widow's behaviour is unchanged.
- Constants at the top: health, damage, speed, `BURST_*` (the sprint bursts) and `SHOOTS_WEBS`.
- The synched `LEAPING` flag shows the leap. The crouch uses the existing `POUNCING` flag.
  Both are set on the server, so multiplayer players see the crouch before the leap.
- `WolfPounceGoal`: crouch 20 ticks, then leap. Constants set the range, the height window and
  the cooldown (`COOLDOWN_MIN_TICKS` 100 plus up to `COOLDOWN_RANDOM_TICKS`). The leap aims ahead of a
  moving player and hits once on contact.
- Which kind wakes: `WOLF_SPIDER_CHANCE` in `MimicSheepEntity.transform`.
- Registration: `WOLF_SPIDER` in `MimicSheepMod`, with its attributes.
