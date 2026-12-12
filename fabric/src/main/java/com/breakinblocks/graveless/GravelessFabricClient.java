package com.breakinblocks.graveless;

import com.breakinblocks.graveless.client.ClientGhostHandlers;
import com.breakinblocks.graveless.client.GhostEffects;
import com.breakinblocks.graveless.client.GraveAppearanceCommand;
import com.breakinblocks.graveless.client.gui.GraveDioramaRenderer;
import com.breakinblocks.graveless.platform.FabricNetworkHelper;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;

public class GravelessFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        Graveless.initClient();
        ClientGhostHandlers.bindAll();
        FabricNetworkHelper.registerClientReceivers();
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, registry) -> GraveAppearanceCommand.register(dispatcher));

        PictureInPictureRendererRegistry.register(context -> new GraveDioramaRenderer(context.bufferSource()));

        ClientTickEvents.END_CLIENT_TICK.register(client -> GhostEffects.onClientTick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> GhostEffects.onDisconnect());
    }
}
