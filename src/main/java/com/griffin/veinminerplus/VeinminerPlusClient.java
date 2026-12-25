package com.griffin.veinminerplus;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public final class VeinminerPlusClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        VeinminerPlusConfig.load();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                client.execute(() -> VeinminerPlusConfig.get().syncToVeinminerClient())
        );

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                AlwaysOnController.reset()
        );
    }
}
