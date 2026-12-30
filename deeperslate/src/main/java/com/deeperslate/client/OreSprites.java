package com.deeperslate.client;

import com.deeperslate.Deeperslate;
import com.deeperslate.mixin.SpriteSourcesInvoker;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.apache.logging.log4j.LogManager;

/**
 * Makes each deeperslate ore from the game's own deepslate ore with only the stone behind it swapped.
 * Done while textures load, so resource packs that change deepslate ores change these too.
 */
public record OreSprites(List<String> ores) implements SpriteSource {
    private static final Codec<OreSprites> CODEC =
            Codec.STRING.listOf().fieldOf("ores").xmap(OreSprites::new, OreSprites::ores).codec();
    private static SpriteSourceType type;

    /** Stone is almost grey; ore pixels are clearly colored or much brighter. */
    private static final int COLORFUL = 10;
    private static final int BRIGHT = 135;
    private static final float SHADOW = 0.9F;

    public static void register() {
        type = SpriteSourcesInvoker.deeperslate$register(Deeperslate.ID + ":ore", CODEC);
    }

    @Override
    public SpriteSourceType type() {
        return type;
    }

    @Override
    public void run(ResourceManager resources, Output output) {
        for (String ore : ores) {
            ResourceLocation id = new ResourceLocation(Deeperslate.ID, "block/deeperslate_" + ore + "_ore");
            output.add(id, () -> combine(resources, id, ore));
        }
    }

    private static SpriteContents combine(ResourceManager resources, ResourceLocation id, String ore) {
        try (NativeImage stone = read(resources, new ResourceLocation(Deeperslate.ID, "block/deeperslate"));
                NativeImage oldStone = read(resources, new ResourceLocation("block/deepslate"));
                NativeImage oldOre = read(resources, new ResourceLocation("block/deepslate_" + ore + "_ore"))) {
            int size = Math.max(stone.getWidth(), oldOre.getWidth());
            NativeImage result = new NativeImage(size, size, false);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    int behind = sample(stone, x, y, size);
                    int pixel = sample(oldOre, x, y, size);
                    if (isOre(pixel)) behind = pixel;
                    else if (pixel != sample(oldStone, x, y, size)) behind = darken(behind);
                    result.setPixelRGBA(x, y, behind | 0xFF000000);
                }
            }
            return new SpriteContents(id, new FrameSize(size, size), result, AnimationMetadataSection.EMPTY);
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger(Deeperslate.ID).warn("Could not make the texture for {}", id, e);
            return null;
        }
    }

    private static NativeImage read(ResourceManager resources, ResourceLocation name) throws IOException {
        try (InputStream in = resources.open(new ResourceLocation(name.getNamespace(), "textures/" + name.getPath() + ".png"))) {
            return NativeImage.read(in);
        }
    }

    /** The first frame only, at whatever resolution the resource pack uses. */
    private static int sample(NativeImage image, int x, int y, int size) {
        int width = image.getWidth();
        return image.getPixelRGBA(x * width / size, Math.min(image.getHeight() - 1, y * width / size));
    }

    private static boolean isOre(int pixel) {
        int r = pixel & 255;
        int g = pixel >> 8 & 255;
        int b = pixel >> 16 & 255;
        int most = Math.max(r, Math.max(g, b));
        return most - Math.min(r, Math.min(g, b)) >= COLORFUL || most >= BRIGHT;
    }

    private static int darken(int pixel) {
        int r = (int) ((pixel & 255) * SHADOW);
        int g = (int) ((pixel >> 8 & 255) * SHADOW);
        int b = (int) ((pixel >> 16 & 255) * SHADOW);
        return b << 16 | g << 8 | r;
    }
}
