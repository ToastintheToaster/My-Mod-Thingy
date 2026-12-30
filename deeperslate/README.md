# Deeperslate (Forge 1.20.1)

Overworld caves down to Y -250, in three layers of 104 blocks each: stone (62 to -42), deepslate (-42 to -146)
and deeperslate (-146 to -250). Only new worlds get the new layers.

- Deeperslate can only be broken with a diamond pickaxe or better, or by explosives.
- The third layer is freezing. With Injury Adaptation it cools the body; otherwise it freezes like powder snow.
- Terrain far above or below, or hidden by the frozen layer's fog, is not drawn (`verticalViewDistance` in the client config).

The world files are made at build time from Minecraft's own (`worldgen.gradle`), so none of them are stored here.
