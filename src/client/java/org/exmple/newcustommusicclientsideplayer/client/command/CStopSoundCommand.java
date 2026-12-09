package org.exmple.newcustommusicclientsideplayer.client.command;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.exmple.newcustommusicclientsideplayer.client.bootstrap.NewcustommusicclientsideplayerClient;
import org.exmple.newcustommusicclientsideplayer.client.playback.CPlaySoundController;

public final class CStopSoundCommand {
    private CStopSoundCommand() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> {
            dispatcher.register(
                    ClientCommands.literal("cstopsound")
                            .executes(commandContext -> executeStop(commandContext.getSource()))
            );

            dispatcher.register(
                    ClientCommands.literal("stopsong")
                            .executes(commandContext -> executeStop(commandContext.getSource()))
            );
        });
    }

    private static int executeStop(FabricClientCommandSource source) {
        if (!CPlaySoundController.hasCurrentSession()) {
            source.sendError(Component.translatable("command.custommusicclientsideplayer.cstopsound.not_found").withStyle(ChatFormatting.RED));
            return 0;
        }

        return NewcustommusicclientsideplayerClient.killSession(source.getClient()) ? 1 : 0;
    }
}
