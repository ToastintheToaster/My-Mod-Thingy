package com.deeperslate;

import com.deeperslate.client.Shaking;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Deeperslate.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record Shake(float strength, int ticks) {}

    private Network() {}

    static void register() {
        CHANNEL.registerMessage(0, Shake.class,
                (msg, buf) -> {
                    buf.writeFloat(msg.strength);
                    buf.writeVarInt(msg.ticks);
                },
                buf -> new Shake(buf.readFloat(), buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Shaking.start(msg.strength, msg.ticks)));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void shake(ServerPlayer player, float strength, int ticks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Shake(strength, ticks));
    }
}
