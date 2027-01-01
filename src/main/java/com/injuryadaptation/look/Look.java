package com.injuryadaptation.look;

import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.network.FriendlyByteBuf;

/** What others can see of a player's injuries, for every limb from 0 to 15. */
public record Look(byte[] values) {
    public enum Sign { WOUND, BRUISE, BLOOD, BURN, FROST, BANDAGE, DIRTY_BANDAGE }

    private static final int SIGNS = Sign.values().length;
    /** At the end: what was torn off and is still raw, in two halves. */
    private static final int RAW = Limb.values().length * SIGNS;
    public static final int SIZE = RAW + 2;
    public static final int HEAD = 1;
    public static final int LEFT_ARM = 2;
    public static final int RIGHT_ARM = 4;
    public static final int LEFT_LEG = 8;
    public static final int RIGHT_LEG = 16;

    static void setRaw(byte[] into, int parts) {
        into[RAW] = (byte) (parts & 15);
        into[RAW + 1] = (byte) (parts >> 4 & 15);
    }

    /** Whether the body still bleeds from where this part used to be. */
    public boolean isRaw(int part) {
        return ((values[RAW] | values[RAW + 1] << 4) & part) != 0;
    }

    /** From bodies saved by earlier versions, too. */
    @org.jetbrains.annotations.Nullable
    public static Look of(byte[] saved) {
        return saved.length == SIZE ? new Look(saved) : saved.length == RAW ? new Look(java.util.Arrays.copyOf(saved, SIZE)) : null;
    }

    /** What a part that was torn off looks like: the same wounds, and soaked. */
    public Look soaked() {
        byte[] wet = values.clone();
        for (Limb limb : Limb.values()) {
            wet[index(limb, Sign.BLOOD)] = 15;
            wet[index(limb, Sign.WOUND)] = (byte) Math.max(wet[index(limb, Sign.WOUND)], 7);
        }
        return new Look(wet);
    }

    static int index(Limb limb, Sign sign) {
        return limb.ordinal() * SIGNS + sign.ordinal();
    }

    /** 0 to 1. */
    public float get(Limb limb, Sign sign) {
        return values[index(limb, sign)] / 15.0F;
    }

    public boolean isClean() {
        for (byte value : values) if (value != 0) return false;
        return true;
    }

    public void write(FriendlyByteBuf buf) {
        for (int i = 0; i < SIZE; i += 2) buf.writeByte(values[i] | (i + 1 < SIZE ? values[i + 1] << 4 : 0));
    }

    public static Look read(FriendlyByteBuf buf) {
        byte[] values = new byte[SIZE];
        for (int i = 0; i < SIZE; i += 2) {
            int pair = buf.readByte();
            values[i] = (byte) (pair & 15);
            if (i + 1 < SIZE) values[i + 1] = (byte) (pair >> 4 & 15);
        }
        return new Look(values);
    }
}
