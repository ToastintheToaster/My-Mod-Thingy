# Deeperslate (Forge 1.20.1)

Overworld caves down to Y -250, in three layers of 104 blocks each: stone (62 to -42), deepslate (-42 to -146)
and deeperslate (-146 to -250). Only new worlds get the new layers.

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
- **Structures:** dark oak mineshafts, monster rooms, geodes and fossils also generate in the bottom layer. Minecraft's own
  mineshafts and strongholds can lie at any depth.

New blocks and structures only appear in newly generated chunks.

## Config

- `caveIns`, `randomCaveInMinutes` (20), `explosionCaveInChance` (0.35), `fallingRockDamage`
- `screenShake` (client config)

The world files are made at build time from Minecraft's own (`worldgen.gradle`), so none of them are stored here.
