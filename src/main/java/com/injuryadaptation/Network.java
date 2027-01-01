package com.injuryadaptation;

import com.injuryadaptation.client.ClientState;
import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.body.Bodies;
import com.injuryadaptation.client.BodyScreen;
import com.injuryadaptation.client.BrainEffects;
import com.injuryadaptation.client.DefibrillatorScreen;
import com.injuryadaptation.heart.Shocks;
import com.injuryadaptation.client.LedgeHanging;
import com.injuryadaptation.client.RopeClimbing;
import com.injuryadaptation.client.WoundSkin;
import com.injuryadaptation.look.Look;
import com.injuryadaptation.rope.Ledges;
import com.injuryadaptation.rope.RopeEntity;
import com.injuryadaptation.rope.Ropes;
import com.injuryadaptation.wounds.Amputation;
import com.injuryadaptation.wounds.BrainEpisodes;
import com.injuryadaptation.wounds.Landing;
import java.util.Optional;
import java.util.function.Supplier;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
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
    private static final String VERSION = "12";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(InjuryAdaptation.MOD_ID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public record SwitchHandRequest() {}

    public record HandState(int entityId, boolean switched) {}

    public record BlockProgress(BlockPos pos, float progress) {}

    /** Fit the best carried prosthetic to a player's limb, or take one off yourself. */
    public record ProstheticRequest(int targetId, Limb limb, boolean remove) {}

    /** How far the amputation minigame has cut through a limb, 0 to 1. */
    public record CutProgress(int targetId, Limb limb, InteractionHand hand, float progress) {}

    /** A brain damage episode starts on this player's screen. */
    public record Episode(BrainEpisodes.Kind kind) {}

    /** Part of the sender's own ragdoll hit something, in blocks a second. */
    public record Impact(Landing.Part part, float speed) {}

    /** The sender grabs a rope, or lets go with -1. */
    public record Hold(int ropeId) {}

    /** The sender takes a rope back at its hook. */
    public record TakeRope(int ropeId) {}

    /** Knocked off the rope. */
    public record Slip() {}

    /** How injured a player looks. */
    public record Appearance(int entityId, Look look) {}

    /** The sender's defibrillator starts charging, or stops. */
    public record Charge(int targetId, InteractionHand hand, boolean start) {}

    /** A defibrillator went off. */
    public record Shocked(int userId, int targetId, Shocks.Result result) {}

    /** The sender hangs on to a ledge, or lets go. */
    public record Hang(boolean hanging) {}

    /** Someone else does. */
    public record Hanging(int entityId, boolean hanging) {}

    /** The sender examines a dead body. */
    public record CheckBody(int entityId) {}

    /** What they find. */
    public record Body(int entityId, CompoundTag record) {}

    /** How injured a dead body looks. */
    public record BodyLook(int entityId, Look look) {}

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
        CHANNEL.registerMessage(4, CutProgress.class,
                (msg, buf) -> buf.writeVarInt(msg.targetId).writeEnum(msg.limb).writeEnum(msg.hand).writeFloat(msg.progress),
                buf -> new CutProgress(buf.readVarInt(), buf.readEnum(Limb.class), buf.readEnum(InteractionHand.class), buf.readFloat()),
                Network::handleCut,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(5, Episode.class,
                (msg, buf) -> buf.writeEnum(msg.kind),
                buf -> new Episode(buf.readEnum(BrainEpisodes.Kind.class)),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BrainEffects.start(msg.kind)));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(6, Impact.class,
                (msg, buf) -> buf.writeEnum(msg.part).writeFloat(msg.speed),
                buf -> new Impact(buf.readEnum(Landing.Part.class), buf.readFloat()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player != null) Landing.onImpact(player, msg.part, msg.speed);
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    /** Second half of the messages. */
    static void registerMore() {
        CHANNEL.registerMessage(7, Hold.class,
                (msg, buf) -> buf.writeVarInt(msg.ropeId),
                buf -> new Hold(buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player != null) Ropes.hold(player, player.level().getEntity(msg.ropeId) instanceof RopeEntity rope ? rope : null);
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(8, Slip.class,
                (msg, buf) -> {},
                buf -> new Slip(),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> RopeClimbing::slip));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(9, Appearance.class,
                (msg, buf) -> {
                    buf.writeVarInt(msg.entityId);
                    msg.look.write(buf);
                },
                buf -> new Appearance(buf.readVarInt(), Look.read(buf)),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WoundSkin.set(msg.entityId, msg.look)));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    /** Third part of the messages. */
    static void registerHeart() {
        CHANNEL.registerMessage(10, Charge.class,
                (msg, buf) -> buf.writeVarInt(msg.targetId).writeEnum(msg.hand).writeBoolean(msg.start),
                buf -> new Charge(buf.readVarInt(), buf.readEnum(InteractionHand.class), buf.readBoolean()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player == null) return;
                        if (!msg.start) Shocks.stop(player);
                        else if (player.level().getEntity(msg.targetId) instanceof Player target) Shocks.start(player, target, msg.hand);
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(11, Shocked.class,
                (msg, buf) -> buf.writeVarInt(msg.userId).writeVarInt(msg.targetId).writeEnum(msg.result),
                buf -> new Shocked(buf.readVarInt(), buf.readVarInt(), buf.readEnum(Shocks.Result.class)),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> DefibrillatorScreen.onShock(msg.userId, msg.targetId, msg.result)));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void registerLedges() {
        CHANNEL.registerMessage(12, Hang.class,
                (msg, buf) -> buf.writeBoolean(msg.hanging),
                buf -> new Hang(buf.readBoolean()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player != null) Ledges.set(player, msg.hanging);
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(13, Hanging.class,
                (msg, buf) -> buf.writeVarInt(msg.entityId).writeBoolean(msg.hanging),
                buf -> new Hanging(buf.readVarInt(), buf.readBoolean()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LedgeHanging.setOther(msg.entityId, msg.hanging)));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void registerBodies() {
        CHANNEL.registerMessage(17, TakeRope.class,
                (msg, buf) -> buf.writeVarInt(msg.ropeId),
                buf -> new TakeRope(buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        System.err.println("TAKEPACKET " + player + " id " + msg.ropeId + " is " + (player == null ? null : player.level().getEntity(msg.ropeId)));
                        try { if (player != null && player.level().getEntity(msg.ropeId) instanceof RopeEntity rope) { Ropes.takeBack(player, rope); System.err.println("TAKEPACKET done alive " + rope.isAlive() + " eye " + player.getEyePosition() + " out " + PainBridge.isUnconscious(player)); } } catch (Throwable t) { t.printStackTrace(); }
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(14, CheckBody.class,
                (msg, buf) -> buf.writeVarInt(msg.entityId),
                buf -> new CheckBody(buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player != null) Bodies.check(player, player.level().getEntity(msg.entityId));
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(15, Body.class,
                (msg, buf) -> buf.writeVarInt(msg.entityId).writeNbt(msg.record),
                buf -> new Body(buf.readVarInt(), buf.readNbt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BodyScreen.open(msg.entityId, msg.record)));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(16, BodyLook.class,
                (msg, buf) -> {
                    buf.writeVarInt(msg.entityId);
                    msg.look.write(buf);
                },
                buf -> new BodyLook(buf.readVarInt(), Look.read(buf)),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WoundSkin.setBody(msg.entityId, msg.look)));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendCheckBody(int entityId) {
        CHANNEL.sendToServer(new CheckBody(entityId));
    }

    public static void sendBody(ServerPlayer player, int entityId, CompoundTag record) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Body(entityId, record));
    }

    public static void sendBodyLook(ServerPlayer player, int entityId, Look look) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BodyLook(entityId, look));
    }

    public static void sendHang(boolean hanging) {
        CHANNEL.sendToServer(new Hang(hanging));
    }

    public static void sendHanging(ServerPlayer player, boolean hanging) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player), new Hanging(player.getId(), hanging));
    }

    public static void sendCharge(Player target, InteractionHand hand, boolean start) {
        CHANNEL.sendToServer(new Charge(target.getId(), hand, start));
    }

    public static void sendShocked(ServerPlayer user, Player target, Shocks.Result result) {
        Shocked message = new Shocked(user.getId(), target.getId(), result);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> user), message);
        if (target != user && target instanceof ServerPlayer patient) CHANNEL.send(PacketDistributor.PLAYER.with(() -> patient), message);
    }

    public static void sendHold(int ropeId) {
        CHANNEL.sendToServer(new Hold(ropeId));
    }

    public static void sendTakeRope(int ropeId) {
        System.err.println("TAKEPACKET sending " + ropeId); CHANNEL.sendToServer(new TakeRope(ropeId));
    }

    public static void sendSlip(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Slip());
    }

    public static void sendLook(ServerPlayer player, Look look) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new Appearance(player.getId(), look));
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

    public static void sendEpisode(ServerPlayer player, BrainEpisodes.Kind kind) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Episode(kind));
    }

    private static void handleCut(CutProgress msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer sender = ctx.get().getSender();
            if (sender != null && sender.isAlive() && !sender.isSpectator()
                    && sender.level().getEntity(msg.targetId) instanceof Player target
                    && target.isAlive() && target.distanceToSqr(sender) <= 16.0) {
                Amputation.update(sender, target, msg.limb, msg.hand, msg.progress);
            }
        });
        ctx.get().setPacketHandled(true);
    }

    public static void sendCut(Player target, Limb limb, InteractionHand hand, float progress) {
        CHANNEL.sendToServer(new CutProgress(target.getId(), limb, hand, progress));
    }

    public static void requestProsthetic(Player target, Limb limb, boolean remove) {
        CHANNEL.sendToServer(new ProstheticRequest(target.getId(), limb, remove));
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

    public static void sendImpact(Landing.Part part, float speed) {
        CHANNEL.sendToServer(new Impact(part, speed));
    }

    private Network() {}
}
