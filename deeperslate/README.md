# Deeperslate (Forge 1.20.1)

Overworld caves down to about Y -500, in three layers: stone (62 to -42), deepslate (-42 to -146) and deeperslate
(-146 to the bottom). In worlds made with a shallower version, explored chunks are filled up below with solid rock and
new chunks get the full depth. Superflat worlds are not converted.

- Deeperslate can only be broken with a diamond pickaxe or better, or by explosives.
- The third layer is freezing. With Injury Adaptation it cools the body; otherwise it freezes like powder snow.
- Terrain far above or below, or hidden by the frozen layer's fog, is not drawn (`verticalViewDistance` in the client config).
- **Mobs:** zombies, strays, spiders, creepers and others spawn in the bottom layer; Flint'N'Powder cultists stay the most common group.
- **Deeperslate gravel:** falls. One makes gravel, four in a square make two flint.
- **Suspicious deeperslate:** mines a little faster, but breaking one block breaks the whole connected vein.
- **Spikes:** stalactites fall when disturbed.
- **Cave-ins:** only in unstable areas, patches of about a sixth of all caves where the rock creaks and dust falls. They start
  rarely on their own, and after 5% of explosions there. Half a minute of rumbling comes first, then rocks, gravel and
  spikes fall. The rocks vanish when it ends.
- **Blizzards:** in the frozen layer. The wind rises for a minute, then snow, fog and deadly cold last one to three minutes.
  Spikes fall. Walls and fires protect.
- **MineCollapse (optional):** deeperslate collapses and slides like its other stone, and its support beams stop falling rocks.
- **Cave gas:** lies in low spots and in pockets inside the rock. It smothers and hurts whoever breathes it, sinks and thins out
  when disturbed, and explodes near torches, flames, burning things, explosions and Flint'N'Powder bullets. Lanterns are safe.
- **Thin ice:** covers pits with stalagmites. It breaks almost at once when stepped on; leather boots give 1.5 seconds.
- **Dangerous ground:** about a sixth of the bottom layer has most of the gas and thin ice.
- **Supply crates:** in low, narrow passages. Four critical hits with an axe (jump and strike on the way down) break one, for one to
  three of Prototype: Pain's supplies. Without that mod they hold a few ordinary things.
- **The Reacher:** rare, blind and fast. It climbs floors, walls and ceilings on six legs and hunts by sound: running carries 28 blocks,
  walking 14, sneaking 3. When it raises its arms it is about to grab; step back, hide behind something or hold up a shield. Once it has
  you it pulls at a limb (out of its joint, then broken, then gone), chews on your face, beats you against the rock, hurls
  you across the cave, or leaves you somewhere to die. From further away it rises, roars and charges: step aside (a wall behind you stops
  it hard) or raise a shield, or it pins you down and mauls you. Wait long enough and it takes your head. Mash jump, hit it, or shoot it: one shot is often enough. Hard hits make
  it stagger. The injuries need Injury Adaptation 0.17.0; without it they are plain damage. They live in all the deep caves, mostly the frozen ones.
- **Ancient wood:** old timber frames in narrow tunnels. Ancient logs and planks work like any other wood.
- **Traps:** jaw traps (use them repeatedly to pry them open, or to set them again), tripline charges (jump over the line, or cut it with
  shears) and swinging logs (they come down when someone walks underneath). All can be crafted.
- **Ruins:** mine camp, ice shaft, Reacher's lair and vault, always next to a cave. About one in every 7 by 7 chunks.
  `/locate structure deeperslate:vault` and so on.
- **Commands** for trying things out: `/deeperslate blizzard`, `cave_in`.
- **Structures:** dark oak mineshafts, monster rooms, geodes and fossils also generate in the bottom layer. Minecraft's own
  mineshafts and strongholds can lie at any depth.

New blocks and structures only appear in newly generated chunks.

## Config

- `caveIns`, `unstableAreaCaveInMinutes` (40), `unstableAreaExplosionChance` (0.05), `fallingRockDamage`
- `blizzardMinutes` (25)
- `gasAndThinIce` (1.0, 0 for none, new chunks only)
- `reachersInCaves` (16), 0 for never
- `supplyCrates` (1.0, 0 for none, new chunks only)
- `screenShake` (client config)

To move a layer or the bottom of the world, change `Depths.java` only; the build and older worlds follow it.

The world files are made at build time from Minecraft's own (`worldgen.gradle`), so none of them are stored here.
- **MineCollapse (optional):** slabs hold up the ceiling too, a bit less far than its support beams.
