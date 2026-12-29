package com.injuryadaptation;

import com.injuryadaptation.client.ClientState;
import com.injuryadaptation.prosthetic.Prosthetics;
import java.util.Optional;
import java.util.function.Supplier;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
    private static final String VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(InjuryAdaptation.MOD_ID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public record SwitchHandRequest() {}

    public record HandState(int entityId, boolean switched) {}

    public record BlockProgress(BlockPos pos, float progress) {}

    /** Fit the best carried prosthetic to a player's limb, or take one off yourself. */
    public record ProstheticRequest(int targetId, Limb limb, boolean remove) {}

    public record LedgeRequest(boolean hanging) {}

    public record HangingState(int entityId, boolean hanging) {}

    public static void register() {
        CHANNEL.registerMessage(0, SwitchHandRequest.class,
                (msg, buf) -> {},
                buf -> new SwitchHandRequest(),
                Network::handleSwitchRequest,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, HandState.class,
                (msg, buf) -> buf.writeVarInt(msg.entityId).writeBoolean(msg.switched),
                buf -> new HandState(buf.readVarInt(), buf.readBoolean()),
                Network::handleHandState,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, BlockProgress.class,
                (msg, buf) -> buf.writeBlockPos(msg.pos).writeFloat(msg.progress),
                buf -> new BlockProgress(buf.readBlockPos(), buf.readFloat()),
                Network::handleProgress,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(3, ProstheticRequest.class,
                (msg, buf) -> buf.writeVarInt(msg.targetId).writeEnum(msg.limb).writeBoolean(msg.remove),
                buf -> new ProstheticRequest(buf.readVarInt(), buf.readEnum(Limb.class), buf.readBoolean()),
                Network::handleProsthetic,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(4, LedgeRequest.class,
                (msg, buf) -> buf.writeBoolean(msg.hanging),
                buf -> new LedgeRequest(buf.readBoolean()),
                Network::handleLedge,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(5, HangingState.class,
                (msg, buf) -> buf.writeVarInt(msg.entityId).writeBoolean(msg.hanging),
                buf -> new HangingState(buf.readVarInt(), buf.readBoolean()),
                Network::handleHanging,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static void handleSwitchRequest(SwitchHandRequest msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && player.isAlive() && !player.isSpectator()
                    && !PainBridge.isUnconscious(player)) {
                WorkingHand.set(player, !WorkingHand.isSwitched(player));
            }
        });
        ctx.get().setPacketHandled(true);
    }

    private static void handleHandState(HandState msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientState.applyHand(msg.entityId, msg.switched)));
        ctx.get().setPacketHandled(true);
    }

    private static void handleProgress(BlockProgress msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientState.setProgress(msg.pos, msg.progress)));
        ctx.get().setPacketHandled(true);
    }

    private static void handleProsthetic(ProstheticRequest msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer sender = ctx.get().getSender();
            if (sender == null || !sender.isAlive() || sender.isSpectator() || PainBridge.isUnconscious(sender)
                    || !(sender.level().getEntity(msg.targetId) instanceof Player target)
                    || !target.isAlive() || target.distanceToSqr(sender) > 16.0) {
                return;
            }
            Limb slot = Prosthetics.data(target).map(d -> Prosthetics.slotFor(d, msg.limb)).orElse(msg.limb);
            if (msg.remove) {
                if (target == sender) Prosthetics.remove(target, slot);
            } else if (Prosthetics.canFit(target, slot)) {
                ItemStack carried = Prosthetics.findCarried(sender);
                if (!carried.isEmpty()) Prosthetics.fit(target, slot, carried.split(1));
            }
        });
        ctx.get().setPacketHandled(true);
    }

    private static void handleLedge(LedgeRequest msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            // Grabbing stops a fall, so make sure there really is a ledge.
            boolean hanging = msg.hanging && player.isAlive() && !PainBridge.isUnconscious(player)
                    && PainBridge.climbing(player) > 0 && Ledge.find(player, 0.8, 3.2).isPresent();
            if (hanging) player.resetFallDistance();
            ((WorkingHand.Holder) player).injuryAdaptation$setHanging(hanging);
            CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player), new HangingState(player.getId(), hanging));
        });
        ctx.get().setPacketHandled(true);
    }

    private static void handleHanging(HangingState msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientState.applyHanging(msg.entityId, msg.hanging)));
        ctx.get().setPacketHandled(true);
    }

    public static void requestProsthetic(Player target, Limb limb, boolean remove) {
        CHANNEL.sendToServer(new ProstheticRequest(target.getId(), limb, remove));
    }

    public static void sendLedge(boolean hanging) {
        CHANNEL.sendToServer(new LedgeRequest(hanging));
    }

    /** Client side: ask the server to switch the working hand. */
    public static void requestSwitch() {
        CHANNEL.sendToServer(new SwitchHandRequest());
    }

    public static void sendHandToAll(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new HandState(player.getId(), WorkingHand.isSwitched(player)));
    }

    public static void sendHandTo(ServerPlayer receiver, Player subject) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> receiver),
                new HandState(subject.getId(), WorkingHand.isSwitched(subject)));
    }

    public static void sendProgress(ServerLevel level, BlockPos pos, float progress) {
        if (!level.isLoaded(pos)) return;
        CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> level.getChunkAt(pos)),
                new BlockProgress(pos, progress));
    }

    public static void sendProgressTo(ServerPlayer player, BlockPos pos, float progress) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BlockProgress(pos, progress));
    }

    private Network() {}
}
