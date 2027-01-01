package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.look.Look;
import com.injuryadaptation.look.Look.Sign;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/** Paints a player's injuries onto a see-through skin that is drawn over their own. Repainted only when they change. */
public final class WoundSkin {
    private static final int SIZE = 64;

    private static final class Painted {
        final DynamicTexture texture = new DynamicTexture(SIZE, SIZE, true);
        final ResourceLocation location;
        Look look;
        boolean slim;
        boolean dead;

        Painted(Object id) {
            location = Minecraft.getInstance().getTextureManager().register(InjuryAdaptation.MOD_ID + "_wounds_" + (id instanceof UUID ? "" : "body_") + id.toString().replace('-', '_'), texture);
        }
    }

    private static final Map<UUID, Look> LOOKS = new HashMap<>();
    /** Bodies lying around, by entity id. */
    private static final Map<Integer, Look> BODIES = new HashMap<>();
    private static final Map<Object, Painted> SKINS = new HashMap<>();

    private static int face;
    private static boolean subtle;
    /** The part being painted lies somewhere on its own. */
    private static boolean loose;

    private WoundSkin() {}

    public static void set(int entityId, Look look) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(entityId) instanceof AbstractClientPlayer player) {
            LOOKS.put(player.getUUID(), look);
            com.injuryadaptation.compat.Mauling.showBeheaded(player, look.isRaw(Look.HEAD));
        }
    }

    static void clear() {
        LOOKS.clear();
        BODIES.clear();
        SKINS.values().forEach(painted -> Minecraft.getInstance().getTextureManager().release(painted.location));
        SKINS.clear();
    }

    /** A body appeared, or null when it is gone. */
    public static void setBody(int entityId, @Nullable Look look) {
        if (look != null) {
            BODIES.put(entityId, look);
            return;
        }
        BODIES.remove(entityId);
        Painted painted = SKINS.remove(entityId);
        if (painted != null) Minecraft.getInstance().getTextureManager().release(painted.location);
    }

    @Nullable
    public static Look lookOf(@Nullable UUID player) {
        return player == null ? null : LOOKS.get(player);
    }

    static Iterable<Integer> bodies() {
        return BODIES.keySet();
    }

    @Nullable
    public static Look lookOfBody(int entityId) {
        return BODIES.get(entityId);
    }

    /** Null when there is nothing to see. */
    @Nullable
    public static ResourceLocation of(AbstractClientPlayer player) {
        return of(player.getUUID(), LOOKS.get(player.getUUID()), player.getModelName().equals("slim"), !player.isAlive());
    }

    /** The id is a player's UUID, or a number for a body. The living show their injuries more subtly than the dead. */
    @Nullable
    public static ResourceLocation of(Object id, @Nullable Look look, boolean slim, boolean dead) {
        return of(id, look, slim, dead, false);
    }

    /** Loose parts are raw where they came off. */
    @Nullable
    static ResourceLocation of(Object id, @Nullable Look look, boolean slim, boolean dead, boolean torn) {
        if (look == null || look.isClean()) return null;
        Painted painted = SKINS.computeIfAbsent(id, Painted::new);
        if (painted.look != look || painted.slim != slim || painted.dead != dead) {
            painted.look = look;
            painted.slim = slim;
            painted.dead = dead;
            subtle = !dead;
            loose = torn;
            // Everyone's face is hurt in different places.
            // A body's number can change, its injuries can't.
            face = (dead ? java.util.Arrays.hashCode(look.values()) : id.hashCode()) & 0xFFFF;
            paint(painted.texture.getPixels(), look, slim);
            painted.texture.upload();
        }
        return painted.location;
    }

    private static void paint(NativeImage image, Look look, boolean slim) {
        image.fillRect(0, 0, SIZE, SIZE, 0);
        int arm = slim ? 3 : 4;
        // Every part has a second, slightly larger layer for clothes, which would hide wounds on the first.
        box(image, look, 0, 0, 32, 0, 8, 8, 8, Limb.HEAD, Limb.HEAD, 99);
        box(image, look, 16, 16, 16, 32, 8, 12, 4, Limb.CHEST, Limb.CHEST, 99);
        box(image, look, 40, 16, 40, 32, arm, 12, 4, Limb.RIGHT_ARM, Limb.RIGHT_HAND, 9);
        box(image, look, 32, 48, 48, 48, arm, 12, 4, Limb.LEFT_ARM, Limb.LEFT_HAND, 9);
        box(image, look, 0, 16, 0, 32, 4, 12, 4, Limb.RIGHT_LEG, Limb.RIGHT_FOOT, 9);
        box(image, look, 16, 48, 0, 48, 4, 12, 4, Limb.LEFT_LEG, Limb.LEFT_FOOT, 9);
    }

    private static void box(NativeImage image, Look look, int u, int v, int u2, int v2, int w, int h, int d, Limb upper, Limb lower, int lowerFrom) {
        int around = 2 * (w + d);
        for (int y = 0; y < h; y++) {
            Limb limb = y >= lowerFrom ? lower : upper;
            for (int x = 0; x < around; x++) put(image, u + x, v + d + y, u2 + x, v2 + d + y, flesh(look, upper, x, y, w, h, d, color(look, limb, x, y, h, around, d)));
        }
        // The top continues the first row, the bottom the last one.
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                put(image, u + d + x, v + z, u2 + d + x, v2 + z, end(look, upper, x, z, w, d, true, color(look, upper, d + x, -1 - z, h, around, d)));
                put(image, u + d + w + x, v + z, u2 + d + w + x, v2 + z, end(look, upper, x, z, w, d, false, color(look, lowerFrom < h ? lower : upper, d + x, h - 1, h, around, d)));
            }
        }
    }

    private static void put(NativeImage image, int x, int y, int x2, int y2, int argb) {
        if (argb >>> 24 == 0) return;
        // Images store blue and red the other way round.
        int abgr = argb & 0xFF00FF00 | (argb & 0xFF) << 16 | argb >> 16 & 0xFF;
        image.setPixelRGBA(x, y, abgr);
        image.setPixelRGBA(x2, y2, abgr);
    }

    /** What one spot looks like. x runs around the limb and y down it. */
    private static int color(Look look, Limb limb, int x, int y, int height, int around, int depth) {
        int seed = limb.ordinal() * 131 + 17 + (limb == Limb.HEAD ? face : 0);
        float patch = blotch(x, y, seed, 3.1F);
        float grain = hash(x, y, seed);
        int color = 0;

        // How much of it shows, and how strongly.
        float spread = subtle ? 0.6F : 1;
        float strength = subtle ? 0.68F : 1;

        float bruise = shown(look.get(limb, Sign.BRUISE), 0.35F);
        if (subtle) {
            if (bruise > 0 && blotch(x + 40, y, seed, 3.6F) < 0.08F + bruise * 0.2F) color = over(color, 0x4A2A52, 0.08F + bruise * 0.14F);
        } else if (bruise > 0 && blotch(x + 40, y, seed, 3.6F) < 0.18F + bruise * 0.42F) {
            color = over(color, 0x4A2A52, 0.28F + bruise * 0.3F + grain * 0.08F);
        }

        float frost = look.get(limb, Sign.FROST);
        if (frost > 0 && blotch(x + 80, y, seed, 2.8F) < (0.2F + frost * 0.65F) * spread) {
            // White at first; dead tissue turns black.
            color = frost > 0.6F && blotch(x + 90, y, seed, 2.2F) < frost - 0.35F ? over(color, 0x1C2230, 0.8F * strength) : over(color, 0xC4DCEC, (0.45F + grain * 0.2F) * strength);
        }

        float burn = look.get(limb, Sign.BURN);
        if (burn > 0) {
            float spot = blotch(x + 120, y, seed, 2.9F);
            if (spot < (0.15F + burn * 0.6F) * spread) color = over(color, grain > 0.6F ? 0xC2553C : 0x9C3626, (0.6F + burn * 0.2F) * strength);
            if (burn > 0.45F && spot < burn * 0.42F * spread) color = over(color, grain > 0.5F ? 0x2A1814 : 0x3A221B, 0.88F * strength);
        }

        float wound = shown(look.get(limb, Sign.WOUND), 0.15F);
        if (wound > 0) {
            float edge = (0.1F + wound * 0.42F) * spread;
            if (patch < edge) color = over(color, grain > 0.72F ? 0xA8342E : 0x7C1616, 0.86F * strength);
            if (patch < edge * 0.62F) color = over(color, grain > 0.8F ? 0x8E2420 : 0x4A0B0C, 0.95F * strength);
        }

        float bandage = Math.max(look.get(limb, Sign.BANDAGE), look.get(limb, Sign.DIRTY_BANDAGE));
        boolean wrapped = bandage > 0 && isWrapped(limb, y, height);
        float blood = look.get(limb, Sign.BLOOD) * spread;
        if (wrapped) {
            boolean rag = look.get(limb, Sign.DIRTY_BANDAGE) > 0;
            // Turns overlap at a slant.
            boolean seam = Math.floorMod(y * 2 + x / 2, 5) == 0;
            int cloth = rag ? seam ? 0x7F6E52 : grain > 0.7F ? 0x988468 : 0xA69275 : seam ? 0xB9B2A2 : grain > 0.8F ? 0xD8D2C4 : 0xE6E1D5;
            color = over(color, cloth, Math.min(1, bandage * 1.2F));
            float soaked = Math.max(blood, wound * 0.5F);
            if (soaked > 0.1F && patch < soaked * 0.4F) color = over(color, 0x8C1B1B, 0.55F + soaked * 0.3F);
        } else if (blood > 0) {
            // Runs down in streaks of different lengths, from about where the wound is.
            float lane = hash(x, 0, seed + 5);
            float length = hash(x, 1, seed + 9) * (0.4F + blood) * height;
            float start = hash(x / 2, 2, seed + 3) * height * 0.5F;
            boolean streak = lane < blood * 0.62F && y >= start - 1 && y <= start + length;
            if (streak || patch < blood * 0.3F) color = over(color, grain > 0.65F ? 0x9E1414 : 0x7A0C0C, (0.72F + grain * 0.2F) * strength);
        }
        return color;
    }

    /** Torn edges on the sides of a part. The body's sides run right, front, left, back. */
    private static int flesh(Look look, Limb limb, int x, int y, int w, int h, int d, int color) {
        float edge = 99;
        int seed = limb.ordinal() * 57 + 5;
        if (loose) {
            edge = limb == Limb.HEAD ? h - 1 - y : y;
        } else if (limb == Limb.CHEST) {
            if (look.isRaw(Look.HEAD)) edge = y - (isBetween(x, d, w, 2) ? 1.5F : -0.5F);
            // From the side where the arm was, around to the front and the back
            int toRight = x < d ? 0 : x < d + w ? x - d + 1 : x < 2 * d + w ? 99 : around(d, w) - x;
            int toLeft = x < d ? 99 : x < d + w ? d + w - x : x < 2 * d + w ? 0 : x - 2 * d - w + 1;
            if (look.isRaw(Look.RIGHT_ARM)) edge = Math.min(edge, toRight + Math.max(0, y - 4));
            if (look.isRaw(Look.LEFT_ARM)) edge = Math.min(edge, toLeft + Math.max(0, y - 4));
            // Right is where x is small on the front, and the other way round on the back.
            boolean right = x < d + w / 2 || x >= 2 * d + w + w / 2;
            if (look.isRaw(right ? Look.RIGHT_LEG : Look.LEFT_LEG)) edge = Math.min(edge, h - 1 - y);
        }
        if (edge > 6) return color;
        float ragged = edge - 2.6F * hash(x, 7, seed);
        float grain = hash(x, y, seed + 1);
        if (ragged < 0.6F) return over(color, grain > 0.75F ? 0xB23A32 : grain > 0.35F ? 0x7E1213 : 0x4E0809, 0.97F);
        // And soaked below that
        float wet = 1 - ragged / 6;
        return hash(x, 3, seed + 2) < wet ? over(color, grain > 0.6F ? 0x8E1212 : 0x6A0A0B, 0.55F + 0.4F * wet) : color;
    }

    private static int around(int d, int w) {
        return 2 * (d + w);
    }

    private static boolean isBetween(int x, int from, int width, int margin) {
        return x >= from + margin && x < from + width - margin;
    }

    /** The cut itself: flesh around a bone. */
    private static int end(Look look, Limb limb, int x, int z, int w, int d, boolean top, int color) {
        boolean open;
        float middle = (w - 1) / 2.0F;
        float size = 1.1F;
        if (loose) {
            open = limb == Limb.HEAD ? !top : top;
        } else if (limb == Limb.CHEST && top) {
            open = look.isRaw(Look.HEAD) && x > 0 && x < w - 1;
        } else if (limb == Limb.CHEST) {
            boolean right = x < w / 2;
            open = look.isRaw(right ? Look.RIGHT_LEG : Look.LEFT_LEG);
            middle = right ? w / 4.0F - 0.5F : w * 0.75F - 0.5F;
        } else {
            open = false;
        }
        if (!open) return color;
        float far = Math.max(Math.abs(x - middle), Math.abs(z - (d - 1) / 2.0F));
        float grain = hash(x, z, limb.ordinal() + 91);
        if (far <= size * 0.6F) return 0xFFD8CBB0;
        return 0xFF000000 | (far <= size + 0.7F ? 0x5A0A0C : grain > 0.6F ? 0xB8403A : grain > 0.3F ? 0x97201F : 0x6E0E10);
    }

    /** Small injuries don't show on the living. */
    private static float shown(float amount, float least) {
        return subtle ? Math.max(0, (amount - least) / (1 - least)) : amount;
    }

    private static boolean isWrapped(Limb limb, int y, int height) {
        return switch (limb) {
            case HEAD -> y >= 1 && y <= 2;
            case CHEST -> y >= 3 && y <= 8;
            case LEFT_HAND, RIGHT_HAND, LEFT_FOOT, RIGHT_FOOT -> y >= 9;
            default -> y >= 2 && y <= 7;
        };
    }

    private static int over(int below, int rgb, float alpha) {
        float a = Mth.clamp(alpha, 0, 1);
        float under = (below >>> 24) / 255.0F * (1 - a);
        float all = a + under;
        if (all <= 0) return 0;
        int out = Math.round(all * 255) << 24;
        for (int shift = 0; shift <= 16; shift += 8) {
            out |= Math.round(((rgb >> shift & 255) * a + (below >> shift & 255) * under) / all) << shift;
        }
        return out;
    }

    private static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0F;
    }

    /** Smooth patches, 0 to 1, a few pixels across. */
    private static float blotch(int x, int y, int seed, float size) {
        float fx = x / size;
        float fy = y / size;
        int ix = Mth.floor(fx);
        int iy = Mth.floor(fy);
        float tx = fx - ix;
        float ty = fy - iy;
        return Mth.lerp(ty, Mth.lerp(tx, hash(ix, iy, seed), hash(ix + 1, iy, seed)), Mth.lerp(tx, hash(ix, iy + 1, seed), hash(ix + 1, iy + 1, seed)));
    }
}
