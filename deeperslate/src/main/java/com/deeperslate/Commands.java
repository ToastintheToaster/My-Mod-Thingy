package com.deeperslate;

import com.deeperslate.hazard.Blizzards;
import com.deeperslate.hazard.CaveIns;
import com.deeperslate.hazard.Hush;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** For trying things out: /deeperslate hush, blizzard, cave_in or calm. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public final class Commands {
    private interface Event {
        boolean start(ServerLevel level, BlockPos at);
    }

    private Commands() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("deeperslate").requires(source -> source.hasPermission(2))
                .then(command("hush", Hush::start))
                .then(command("blizzard", (level, at) -> Blizzards.start(level)))
                .then(command("cave_in", CaveIns::start))
                .then(command("calm", (level, at) -> {
                    Hush.stop(level);
                    return true;
                })));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> command(String name, Event what) {
        return net.minecraft.commands.Commands.literal(name).executes(context -> {
            boolean started = what.start(context.getSource().getLevel(), BlockPos.containing(context.getSource().getPosition()));
            context.getSource().sendSuccess(() -> Component.translatable("commands.deeperslate." + (started ? name : "busy")), true);
            return started ? 1 : 0;
        });
    }
}
