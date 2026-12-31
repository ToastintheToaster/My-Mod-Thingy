package com.injuryadaptation.client.face;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.mind.Fear;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.jetbrains.annotations.Nullable;

/** The player's own fear faces: a picture for each stage, drawn over their skin. Kept in config/injury_adaptation/faces. */
public final class FearFaces {
    private static final int LARGEST = 32;
    private static final Map<Fear.Stage, Face> FACES = new EnumMap<>(Fear.Stage.class);
    private static boolean loaded;

    /** Colours are alpha, red, green, blue. See-through spots show the skin. */
    public static final class Face {
        public final int size;
        public final int[] pixels;
        @Nullable private DynamicTexture texture;
        @Nullable private ResourceLocation location;

        Face(int size, int[] pixels) {
            this.size = size;
            this.pixels = pixels;
        }

        Face copy() {
            return new Face(size, pixels.clone());
        }

        ResourceLocation texture() {
            if (texture == null) {
                texture = new DynamicTexture(size, size, true);
                location = Minecraft.getInstance().getTextureManager().register(InjuryAdaptation.MOD_ID + "_face", texture);
                upload();
            }
            return location;
        }

        void upload() {
            if (texture == null) return;
            for (int i = 0; i < pixels.length; i++) texture.getPixels().setPixelRGBA(i % size, i / size, swap(pixels[i]));
            texture.upload();
        }

        void release() {
            if (location != null) Minecraft.getInstance().getTextureManager().release(location);
            texture = null;
            location = null;
        }
    }

    private FearFaces() {}

    /** Images store blue and red the other way round. */
    private static int swap(int color) {
        return color & 0xFF00FF00 | (color & 0xFF) << 16 | color >> 16 & 0xFF;
    }

    private static Path file(Fear.Stage stage) {
        return FMLPaths.CONFIGDIR.get().resolve(InjuryAdaptation.MOD_ID).resolve("faces").resolve(stage.name().toLowerCase(Locale.ROOT) + ".png");
    }

    /** Null while the player hasn't changed this one. */
    @Nullable
    public static Face custom(Fear.Stage stage) {
        if (!loaded) {
            loaded = true;
            for (Fear.Stage each : Fear.Stage.values()) {
                Face face = Files.isRegularFile(file(each)) ? read(file(each)) : null;
                if (face != null) FACES.put(each, face);
            }
        }
        return FACES.get(stage);
    }

    /** Any picture works; it is squeezed into a square of at most 32 pixels. */
    @Nullable
    static Face read(Path path) {
        try (InputStream in = Files.newInputStream(path); NativeImage image = NativeImage.read(in)) {
            int size = Mth.clamp(Mth.smallestEncompassingPowerOfTwo(Math.max(image.getWidth(), image.getHeight())), 8, LARGEST);
            int[] pixels = new int[size * size];
            for (int i = 0; i < pixels.length; i++) {
                pixels[i] = swap(image.getPixelRGBA(i % size * image.getWidth() / size, i / size * image.getHeight() / size));
            }
            return new Face(size, pixels);
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger(InjuryAdaptation.MOD_ID).warn("Could not read {}", path, e);
            return null;
        }
    }

    static void set(Fear.Stage stage, Face face) {
        Face old = FACES.put(stage, face);
        if (old != null && old != face) old.release();
        face.upload();
        try (NativeImage image = new NativeImage(face.size, face.size, true)) {
            for (int i = 0; i < face.pixels.length; i++) image.setPixelRGBA(i % face.size, i / face.size, swap(face.pixels[i]));
            Files.createDirectories(file(stage).getParent());
            image.writeToFile(file(stage));
        } catch (IOException e) {
            LogManager.getLogger(InjuryAdaptation.MOD_ID).warn("Could not save {}", file(stage), e);
        }
    }

    static void reset(Fear.Stage stage) {
        Face old = FACES.remove(stage);
        if (old != null) old.release();
        try {
            Files.deleteIfExists(file(stage));
        } catch (IOException e) {
            LogManager.getLogger(InjuryAdaptation.MOD_ID).warn("Could not remove {}", file(stage), e);
        }
    }

    /** The expression everyone starts with, eight pixels wide. Glance is where paranoid eyes look: -1, 0 or 1. */
    public static int[] standard(Fear.Stage stage, int glance) {
        int[] face = new int[64];
        switch (stage) {
            case PARANOID -> {
                for (int eye : new int[] {1, 5}) {
                    fill(face, eye, 4, 2, 1, 0xFFFFFFFF);
                    boolean left = eye == 1 ? glance <= 0 : glance < 0;
                    fill(face, left ? eye : eye + 1, 4, 1, 1, 0xFF20181C);
                }
            }
            case SCARED -> {
                fill(face, 1, 4, 2, 1, 0xFFFFFFFF);
                fill(face, 5, 4, 2, 1, 0xFFFFFFFF);
                fill(face, 3, 6, 2, 1, 0xFF3A1418);
            }
            case PANICKED -> {
                fill(face, 1, 3, 2, 2, 0xFFFFFFFF);
                fill(face, 5, 3, 2, 2, 0xFFFFFFFF);
                fill(face, 3, 6, 2, 2, 0xFF3A1418);
            }
            case TERRIFIED -> {
                for (int eye : new int[] {1, 5}) fill(face, eye, 3, 2, 2, 0xFFFFFFFF);
                fill(face, 2, 4, 1, 1, 0xFF20181C);
                fill(face, 5, 4, 1, 1, 0xFF20181C);
                fill(face, 2, 6, 4, 2, 0xFF2A0C10);
            }
            default -> {}
        }
        return face;
    }

    private static void fill(int[] face, int x, int y, int width, int height, int color) {
        for (int i = 0; i < width; i++) for (int j = 0; j < height; j++) face[(y + j) * 8 + x + i] = color;
    }
}
