package com.deeperslate.client;

import com.deeperslate.Deeperslate;
import com.deeperslate.Network;
import com.deeperslate.monster.Legs;
import com.deeperslate.monster.Reacher;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** What it is like in a Reacher's grip: the view is drawn to what it does, and the player can see their own body while it does it. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID, value = Dist.CLIENT)
public final class Held {
    private static final int FACES_FOR = 1100;
    private static final Set<String> GUNS = Set.of("flintnpowder", "tacz", "pointblank", "cgm", "scguns", "vic");
    private static long heldSince;
    private static long lastFrame;
    private static float facing;
    private static boolean wasJumping;
    private static boolean drawingSelf;
    private static float flash;
    private static float pressed;

    private Held() {}

    @Nullable
    private static Reacher holder() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.isAlive() && player.getVehicle() instanceof Reacher reacher && reacher.isHolding() ? reacher : null;
    }

    /** A yank, a bite or a blow just happened. */
    public static void jolt(Reacher reacher, byte kind) {
        if (holder() != reacher) return;
        boolean slam = kind == Reacher.SLAMMED;
        Shaking.start(slam ? 2.6F : kind == Reacher.MAULED ? 2.0F : 1.5F, slam ? 9 : 7);
        flash = slam ? 0.8F : kind == Reacher.MAULED ? 0.7F : 0.6F;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) return;
        flash *= 0.84F;
        pressed *= 0.7F;
        boolean jumping = mc.options.keyJump.isDown();
        if (jumping && !wasJumping && holder() != null) {
            Network.struggle();
            pressed = 1;
        }
        wasJumping = jumping;
    }

    /** What is worth looking at right now. */
    private static Vec3 sight(LocalPlayer player, Reacher reacher) {
        return switch (reacher.attack()) {
            case TEAR -> Reacher.limbEnd(player, Legs.facing(reacher), reacher.limb(), reacher.pull());
            case CHEW -> reacher.legs().head;
            default -> reacher.legs().head.add(0, -0.15, 0);
        };
    }

    /**
     * Turns the view towards it: firmly at first and whenever something happens, otherwise only so gently that the player can
     * look elsewhere. In every frame, like the mouse does, since Prototype: Pain undoes what turns the player in a tick.
     */
    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.START || mc.isPaused()) return;
        Reacher reacher = holder();
        if (reacher == null) {
            heldSince = 0;
            return;
        }
        LocalPlayer player = mc.player;
        long now = net.minecraft.Util.getMillis();
        float body = Mth.rotLerp(event.renderTickTime, reacher.yBodyRotO, reacher.yBodyRot);
        if (heldSince == 0) {
            heldSince = lastFrame = now;
            facing = body;
        }
        float yaw = Mth.wrapDegrees(body - facing);
        facing = body;
        float passed = Math.min(100, now - lastFrame);
        lastFrame = now;
        boolean first = now - heldSince < FACES_FOR;
        float pulls = first ? 9 : switch (reacher.attack()) {
            case MAUL -> 2.2F + 3 * reacher.jolt;
            case THROW -> 0.8F;
            case TEAR, CHEW -> 1.3F + 3.5F * reacher.work() * reacher.work() + 7 * reacher.jolt;
            default -> 1.5F;
        };
        float part = 1 - (float) Math.exp(-passed / 1000 * pulls);
        Vec3 to = sight(player, reacher).subtract(player.getEyePosition(event.renderTickTime));
        float goalYaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float goalPitch = (float) Mth.clamp(-Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())), reacher.isMauling() ? -88 : -60, 72);
        yaw += Mth.wrapDegrees(goalYaw - player.getYRot() - yaw) * part;
        float pitch = (goalPitch - player.getXRot()) * part;
        player.turn(yaw / 0.15, pitch / 0.15);
    }

    /** The own body, which the game leaves out in first person. Without a head, that would be in the way. */
    @SubscribeEvent
    public static void onLevel(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Reacher reacher = holder();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || reacher == null || !mc.options.getCameraType().isFirstPerson()
                || mc.getCameraEntity() != mc.player) return;
        LocalPlayer player = mc.player;
        float partial = event.getPartialTick();
        Vec3 back = Vec3.directionFromRotation(0, player.yBodyRot).scale(reacher.isMauling() ? 0 : -0.2);
        Vec3 at = player.getPosition(partial).add(back).subtract(event.getCamera().getPosition());
        PoseStack pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        var dispatcher = mc.getEntityRenderDispatcher();
        Inventory inventory = player.getInventory();
        ItemStack helmet = inventory.armor.get(3);
        ItemStack held = inventory.items.get(inventory.selected);
        ItemStack other = inventory.offhand.get(0);
        drawingSelf = true;
        // These would fill the whole view.
        inventory.armor.set(3, ItemStack.EMPTY);
        inventory.items.set(inventory.selected, ItemStack.EMPTY);
        inventory.offhand.set(0, ItemStack.EMPTY);
        dispatcher.setRenderShadow(false);
        try {
            dispatcher.render(player, at.x, at.y, at.z, player.yBodyRot, partial, pose, buffers, dispatcher.getPackedLightCoords(player, partial));
            buffers.endBatch();
        } finally {
            dispatcher.setRenderShadow(true);
            inventory.armor.set(3, helmet);
            inventory.items.set(inventory.selected, held);
            inventory.offhand.set(0, other);
            drawingSelf = false;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayer(RenderPlayerEvent.Pre event) {
        if (!drawingSelf) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        model.head.visible = model.hat.visible = false;
    }

    /** The hands are seen on the body instead, unless there is something to shoot with in them. */
    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (holder() != null && !shoots(event.getItemStack())) event.setCanceled(true);
    }

    private static boolean shoots(ItemStack stack) {
        return stack.getItem() instanceof ProjectileWeaponItem || GUNS.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
    }

    /** The game takes it for a horse and would show its health in place of the hunger bar. */
    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay() == VanillaGuiOverlay.MOUNT_HEALTH.type() && holder() != null) event.setCanceled(true);
    }

    /** Arms and legs of someone who is held. */
    public static void pose(PlayerModel<?> model, LivingEntity caught, float time) {
        if (!(caught.getVehicle() instanceof Reacher reacher) || !reacher.isHolding()) return;
        Reacher.Attack attack = reacher.attack();
        boolean limp = attack == Reacher.Attack.CARRY;
        float kick = limp ? 0.1F : 1;
        float fast = time * (limp ? 0.08F : 0.75F);
        // Arms push against it, legs kick.
        model.rightArm.xRot = limp ? 0.2F : -1.15F + 0.4F * Mth.sin(fast);
        model.leftArm.xRot = limp ? 0.2F : -1.15F + 0.4F * Mth.sin(fast + 2.4F);
        model.rightArm.yRot = -0.25F;
        model.leftArm.yRot = 0.25F;
        model.rightArm.zRot = 0.1F;
        model.leftArm.zRot = -0.1F;
        model.rightLeg.xRot = kick * (-0.25F + 0.5F * Mth.sin(fast * 1.1F + 1));
        model.leftLeg.xRot = kick * (-0.25F + 0.5F * Mth.sin(fast * 1.1F + 4));
        model.rightLeg.yRot = model.leftLeg.yRot = 0;
        model.rightLeg.zRot = 0.06F;
        model.leftLeg.zRot = -0.06F;
        if (attack == Reacher.Attack.MAUL) {
            // On their back, arms in front of the face
            float weak = 0.3F * Mth.sin(time * 0.9F);
            model.rightArm.xRot = -1.9F + weak;
            model.leftArm.xRot = -1.9F - weak;
            model.rightArm.yRot = -0.55F;
            model.leftArm.yRot = 0.55F;
            if (drawingSelf) {
                // Out to the sides, or they would be all there is to see
                model.rightArm.xRot = -0.9F + weak;
                model.leftArm.xRot = -0.9F - weak;
                model.rightArm.yRot = model.leftArm.yRot = 0;
                model.rightArm.zRot = 0.85F;
                model.leftArm.zRot = -0.85F;
            }
            model.rightLeg.xRot = -0.3F + 0.35F * Mth.sin(fast);
            model.leftLeg.xRot = -0.3F + 0.35F * Mth.sin(fast + 3);
            model.head.xRot = -0.25F;
            model.head.zRot = 0;
            model.hat.copyFrom(model.head);
        }
        if (attack == Reacher.Attack.TEAR) {
            boolean arm = reacher.limb() < 2;
            boolean left = reacher.limb() % 2 == 0;
            ModelPart part = arm ? left ? model.leftArm : model.rightArm : left ? model.leftLeg : model.rightLeg;
            if (!arm) {
                // Out of the way, so that they see what happens to the leg
                model.rightArm.xRot = -0.35F + 0.2F * Mth.sin(fast);
                model.leftArm.xRot = -0.35F + 0.2F * Mth.sin(fast + 2.4F);
                model.rightArm.zRot = 0.75F;
                model.leftArm.zRot = -0.75F;
            }
            float pull = reacher.pull();
            float shiver = (0.02F + 0.06F * pull) * Mth.sin(time * 2.7F);
            part.xRot = (arm ? -1.58F : -1.5F) - 0.12F * pull + shiver;
            part.yRot = shiver;
            part.zRot = 0;
            // Out of its joint it gives way, further every time.
            part.z = (arm ? 0 : 0.1F) - pull * (1.5F + 2.2F * reacher.stage());
        }
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Reacher reacher = holder();
        GuiGraphics graphics = event.getGuiGraphics();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        if (reacher != null && reacher.attack() == Reacher.Attack.CHEW && mc.options.getCameraType().isFirstPerson()) {
            // Its jaws come in from both sides.
            float close = reacher.work() * reacher.work();
            int shade = (int) (210 * close);
            int reach = (int) (width * (0.12F + 0.3F * close));
            sideways(graphics, 0, reach, height, shade, true);
            sideways(graphics, width, reach, height, shade, false);
        }
        if (flash > 0.03F) graphics.fill(0, 0, width, height, (int) (150 * flash) << 24 | 0x5A0606);
        if (reacher == null || mc.options.hideGui || reacher.attack() == Reacher.Attack.CARRY) return;
        int x = width / 2;
        int y = height - 74;
        int wide = 46;
        graphics.drawCenteredString(mc.font, Component.translatable("message.deeperslate.struggle", mc.options.keyJump.getTranslatedKeyMessage()), x, y - 12 - Math.round(2 * pressed),
                0xFFFFFF | 0xC0000000);
        graphics.fill(x - wide - 1, y - 1, x + wide + 1, y + 4, 0x90000000);
        graphics.fill(x - wide, y, x - wide + Math.round(2 * wide * reacher.struggled()), y + 3, 0xE0F0F0F0);
        // And how far it has got itself
        if (reacher.attack() != Reacher.Attack.DRAG) graphics.fill(x - wide, y + 5, x - wide + Math.round(2 * wide * reacher.work()), y + 6, 0xC0B01818);
    }

    private static void sideways(GuiGraphics graphics, int edge, int reach, int height, int shade, boolean left) {
        int strips = 14;
        for (int i = 0; i < strips; i++) {
            int from = reach * i / strips;
            int to = reach * (i + 1) / strips;
            int color = shade * (strips - i) / strips << 24 | 0x120203;
            if (left) graphics.fill(edge + from, 0, edge + to, height, color);
            else graphics.fill(edge - to, 0, edge - from, height, color);
        }
    }
}
