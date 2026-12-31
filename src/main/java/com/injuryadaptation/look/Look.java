package com.injuryadaptation.look;

import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.network.FriendlyByteBuf;

/** What others can see of a player's injuries, for every limb from 0 to 15. */
public record Look(byte[] values) {
    public enum Sign { WOUND, BRUISE, BLOOD, BURN, FROST, BANDAGE, DIRTY_BANDAGE }

    private static final int SIGNS = Sign.values().length;
    public static final int SIZE = Limb.values().length * SIGNS;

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
