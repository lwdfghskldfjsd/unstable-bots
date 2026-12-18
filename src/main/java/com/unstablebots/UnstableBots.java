package com.unstablebots;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public class UnstableBots implements ModInitializer {
    public static final int MAX_PER_SPAWN = 40;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(ActionPayload.ID, ActionPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ActionPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            var server = context.server();
            switch (payload.action()) {
                case "set_team" -> {
                    Team t = Team.fromId(payload.team());
                    BotManager.setPlayerTeam(server, player, t);
                    player.sendMessage(Text.literal("[Bots] You are now on: " + t.display), false);
                }
                case "spawn" -> {
                    Team t = Team.fromId(payload.team());
                    if (t == Team.NONE) return;
                    int n = Math.max(1, Math.min(MAX_PER_SPAWN, payload.count()));
                    BotManager.enqueueSpawn(player, t, n);
                    player.sendMessage(Text.literal("[Bots] Spawning " + n + " " + t.display + " bot(s)..."), false);
                }
                case "clear" -> {
                    int n = BotManager.clearAll(server);
                    player.sendMessage(Text.literal("[Bots] Removed " + n + " bot(s)."), false);
                }
                default -> { }
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(BotManager::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> BotManager.reset());
    }
}
