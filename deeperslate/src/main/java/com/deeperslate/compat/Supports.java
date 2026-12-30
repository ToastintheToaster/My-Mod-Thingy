package com.deeperslate.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraftforge.fml.ModList;

/** MineCollapse's support beams also hold the roof during a cave-in. */
public final class Supports {
    private static final MethodHandle IS_SUPPORTED = find();

    private Supports() {}

    private static MethodHandle find() {
        if (!ModList.get().isLoaded("minecollapse")) return null;
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("net.zerodind.minecollapse.util.Support"), "isSupported",
                    MethodType.methodType(boolean.class, BlockGetter.class, BlockPos.class));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    public static boolean holds(BlockGetter level, BlockPos pos) {
        if (IS_SUPPORTED == null) return false;
        try {
            return (boolean) IS_SUPPORTED.invoke(level, pos);
        } catch (Throwable e) {
            return false;
        }
    }
}
