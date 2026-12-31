package com.injuryadaptation.client;

import com.injuryadaptation.mixin.pain.HealthScreenAccessor;
import com.injuryadaptation.wounds.Wounds;
import com.mojang.authlib.GameProfile;
import net.adinvas.prototype_pain.client.gui.CPRButton;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.adinvas.prototype_pain.client.gui.ItemWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** The medical check for a dead body: everything can be looked at, nothing can be treated. */
public class BodyScreen extends HealthScreen {
    private final Entity body;
    /** Holds what the body was like for the menu, which only knows players. Never enters the world. */
    private final RemotePlayer patient;
    private final Component died;

    private BodyScreen(Entity body, RemotePlayer patient, Component died) {
        super(Minecraft.getInstance().player.getUUID());
        this.body = body;
        this.patient = patient;
        this.died = died;
        ((HealthScreenAccessor) this).injuryAdaptation$setTarget(patient);
    }

    public static void open(int entityId, CompoundTag record) {
        Minecraft mc = Minecraft.getInstance();
        Entity body = mc.level == null ? null : mc.level.getEntity(entityId);
        if (body == null || mc.player == null || mc.screen != null) return;
        RemotePlayer patient = new RemotePlayer(mc.level, new GameProfile(record.getUUID("Owner"), record.getString("Name")));
        patient.setPos(body.position());
        Wounds.health(patient).ifPresent(health -> health.deserializeNBT(record.getCompound("Health")));
        long minutes = Math.max(0, record.getLong("Age")) / 1200;
        Component cause = Component.Serializer.fromJson(record.getString("Cause"));
        mc.setScreen(new BodyScreen(body, patient, Component.translatable("gui.injury_adaptation.body.died",
                cause == null ? Component.literal(record.getString("Name")) : cause, minutes)));
    }

    @Override
    protected void init() {
        super.init();
        // No thumping heart.
        ((HealthScreenAccessor) this).injuryAdaptation$setHeartBeatSound(null);
        hideTools();
    }

    @Override
    public void tick() {
        if (body.isRemoved()) {
            onClose();
            return;
        }
        patient.setPos(body.position());
        super.tick();
        hideTools();
    }

    private void hideTools() {
        for (GuiEventListener child : children()) {
            if (child instanceof ItemWidget item) item.visible = false;
            else if (child instanceof CPRButton cpr) cpr.visible = false;
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        for (GuiEventListener child : children()) if (child instanceof Button && child.mouseClicked(x, y, button)) return true;
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int middle = Math.min(width / 2 + 66, width - font.width(died) / 2 - 4);
        graphics.drawCenteredString(font, Component.translatable("gui.injury_adaptation.body.dead"), width / 2 + 66, 21, 0xFFFF5050);
        graphics.drawCenteredString(font, died, middle, height - 14, 0xFFB0B0B0);
    }
}
