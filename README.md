⚠️ Spoiler Warning: Browsing the src/main/resources/assets/ folders will reveal the nighttime creature textures! Download the mod on CurseForge (https://www.google.com/url?sa=i&source=web&rct=j&url=https://www.curseforge.com/minecraft/mc-mods/shepherds-curse?googsrc%3Dai-uk&ved=2ahUKEwi51uirvr-YAxVpS0EAHRwSLVkQy_kOegYIAggOEAY&opi=89978449&cd&psig=AOvVaw2yeEFgecGXR09ppH0PLYNb&ust=1796670775042000) to experience it blind.


# Mimic Sheep (Fabric, Minecraft 26.3)

By day it is a normal-looking sheep. Each night one of them, near each player, becomes a giant
black widow-style spider that shoots webs and bites. At sunrise it turns back.

**Status: Play-tested. Works fine**

## Build
1. Install JDK 25.
2. In this folder: `./gradlew build` (Windows: `gradlew.bat build`).
3. Take `build/libs/mimic-sheep-1.19.0.jar`.

No JDK? Push this folder to a GitHub repo. The included workflow builds the jar
(Actions tab > latest run > Artifacts).

## Install
Put the jar and Fabric API (for 26.3) in your `mods` folder. Needs Fabric Loader 0.20.1+.

## Try it
- `/summon mimicsheep:mimic_sheep` or use the Mimic Sheep Spawn Egg
  (find it by searching in the creative inventory).
- `/time set day`, then `/time set night` to transform it (it wakes as night *falls*, so
  setting night while it is already night does nothing). `/time set day` turns it back.
  With several mimics near you, only one random one wakes.
- Be in Survival, not Peaceful.

## Behaviour
- One per night: when it gets dark, one random adult mimic within 64 blocks of each player
  wakes (`NightWaker`, `WAKE_RADIUS`). The others stay sheep all night. Loading a world that
  is already dark does not wake one; the next nightfall does.
- The tell: a mimic in sheep form slowly turns to stare at any player within 10 blocks, and
  does not graze while it stares (`StareAtPlayerGoal`, `RANGE`, `TURN_SPEED`).
- The counter, torchlight (`FearOfLightGoal`, `LIGHT_LIMIT`, `TORCH_FEAR_RANGE`):
  - It will not stay where block light is 10 or more (about 4 blocks from a torch, 5 from a
    lantern). If it ends up there it runs to a dark spot. Sunlight and moonlight do not count.
  - It never bites, leaps or pounces at a player standing in light. It creeps to the edge of
    the light and waits there, watching. It does not shoot webs into lit areas either.
  - It keeps at least 8 blocks from a player holding a torch, soul torch, lantern or soul
    lantern in either hand, and will not bite or shoot webs at them.
  - It prefers to hunt players in the dark, and only stalks a protected one if no one else
    is within range.
- When woken, the sheep morphs over 4 seconds: legs sprout, the sheep body shrinks away
  and a black widow-style spider grows to 2.5x the size of a vanilla spider (about 2.25 blocks tall,
  3.5 wide). The sheep form is vanilla sheep size.
  At sunrise the morph plays in reverse.
- Locks on to the nearest Survival or Adventure player within 75 blocks, even through
  walls, sneaking or invisible. Runs fast, pounces, climbs walls, takes no fall damage.
- Extra spawns: every 30 seconds each Survival player has a 50% chance of a group of 1-2
  mimics appearing on grass 45-75 blocks away (Overworld, not Peaceful). At most 8 mimics
  (either form) near a player at once. Tune the constants at the top of MimicSpawner.
- Hitting a sheep-form mimic has a 25% chance per hit to wake it: it morphs at once, even in
  daylight, targets you, and stays a spider (it does not turn back at sunrise). 10 seconds
  after it kills the player it was hunting it calms down and, in daylight, morphs back into a
  sheep (`CALM_TICKS`), but only if no other living player is within 75 blocks. At night it stays a spider.
- Fully grown spiders plan routes up walls and tree trunks (WallClimberNavigation); the
  sheep form and a half-finished morph never climb.
- Clinging (new in 1.19.0, untested in game, see `CEILING_ENABLED`):
  - Climbing a wall into a ceiling or an overhang, it takes hold of the underside and crawls
    along it, upside down, toward its target (about 9 blocks a second, up to 20 seconds).
  - If a ledge or overhang (slabs, trapdoors, stairs, a stone lip) blocks the way to its target, it
    crawls out from under the overhang, curls round the edge and climbs over the top.
  - In roofed places (caves, buildings; not under open sky or treetops) a hunting spider
    that is 10-40 blocks from its target sometimes runs at a wall that reaches the roof, climbs it
    and creeps across the ceiling (`CeilingStalkGoal`).
  - Directly above its target it lets go and lands on it. It also lets go if its target holds a
    light or stands in light, if the ceiling ends, or if it gets stuck.
  - Its claws kick up crumbs from the block it grips, and its feet hook in as they plant on a
    wall or ceiling (leg grip animation, `tools/generate.py`).
- Leaves in its way are broken (with the normal leaf-breaking sound, no drops) while it hunts.
  Respects the mobGriefing game rule.
- If you are 30+ blocks away it may climb a tall tree (6+ logs) and wait in the canopy
  instead of charging you (see TreeAmbushGoal).
- Pounce: from 8-20 blocks away and 3+ blocks higher than you, it squats, hisses and leaps at you.
  It takes no fall damage.
- Spider-style walk cycle: legs step in two alternating groups of four, feet lift and
  swing forward, body sways and bobs. Speed is `WALK_SPEED` (via tools/generate.py).
- Climbing animation: it lies flat on the wall, belly to the surface, head up, legs fanned out
  in the wall's plane and stepping in alternating groups. Leg speed follows climbing speed.
- Scuttling: while chasing it moves in short fast bursts (about 1.4x speed) with brief
  near-stops (about 0.6x), legs twitching and body low. Not used when within 4 blocks.
- Morph sounds, both directions: warped bleat, creaking joints, hisses rising in pitch and a deep
  final hiss when growing; the reverse ending in a bleat when shrinking (playMorphSounds).
- Footstep sounds: deep spider steps while walking, louder and sharper while scuttling, plus a
  scrabble at the start of each burst and tapping while climbing (see playStepSound).
- Water: while hunting you it runs across the surface of still water at full land speed
  (water source blocks count as solid ground for it, like lava for a strider), with splashes.
  If it falls into flowing water it swims at roughly 90% of land speed (`WATER_SPEED_BOOST`).
  It only does this while it has a target; otherwise it sinks and swims like any mob.
- Eight white eyes that glow in the dark.
- 70 health (35 hearts). Bite does 10 damage (5 hearts); armour reduces it.
- Web every 3 seconds, within 40 blocks and in sight: 1 heart, Slowness III, leaves a cobweb.
- Cobwebs stay until you break them.
- Thunderstorms count as darkness, so it can transform then too.
- Spawns naturally in groups of 1-2 where sheep spawn (mostly in newly explored land).
- In sheep form, uses the vanilla sheep drops: 1-2 raw mutton (cooked if on fire) and
  wool of its colour unless sheared. The spider form drops no items.

## Tweaks
- Shape, size (`HEIGHT_BLOCKS`, currently 2.25) and textures: edit `tools/generate.py`, then run it.
  Also adjust `.sized(...)` in MimicSheepMod (hitbox). The script holds a copy of the
  morph timing for its preview; change the Java text in it too.
- Damage, health, hunting range and morph length: top of GiantSpiderEntity.
- Spawn rate: the `4` in `BiomeModifications.addSpawn`.

See `CODE_GUIDE.md` for a map of the source files and good first things to change.
