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
- **Cave-ins:** at random underground, or sometimes after an explosion. The ground shakes, then rocks, gravel and spikes fall.
  The rocks vanish when it ends.
- **MineCollapse (optional):** deeperslate collapses and slides like its other stone, and its support beams stop falling rocks.
- **Cave gas:** lies in low spots and in pockets inside the rock. It smothers and hurts whoever breathes it, sinks and thins out
  when disturbed, and explodes near torches, flames, burning things, explosions and Flint'N'Powder bullets. Lanterns are safe.
- **Thin ice:** covers pits with stalagmites. It breaks almost at once when stepped on; leather boots give 1.5 seconds.
- **Dangerous ground:** about a sixth of the bottom layer has most of the gas and thin ice.
- **Structures:** dark oak mineshafts, monster rooms, geodes and fossils also generate in the bottom layer. Minecraft's own
  mineshafts and strongholds can lie at any depth.

New blocks and structures only appear in newly generated chunks.

## Config

- `caveIns`, `randomCaveInMinutes` (20), `explosionCaveInChance` (0.35), `fallingRockDamage`
- `gasAndThinIce` (1.0, 0 for none, new chunks only), `gasCaveInChance` (0.08)
- `screenShake` (client config)

To move a layer or the bottom of the world, change `Depths.java` only; the build and older worlds follow it.

The world files are made at build time from Minecraft's own (`worldgen.gradle`), so none of them are stored here.
