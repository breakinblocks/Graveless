package com.breakinblocks.graveless;

import com.breakinblocks.graveless.client.ClientGhostHandlers;
import com.breakinblocks.graveless.client.GhostEffects;
import com.breakinblocks.graveless.client.GraveAppearanceCommand;
import com.breakinblocks.graveless.client.gui.CompassHud;
import com.breakinblocks.graveless.client.gui.GraveDioramaRenderState;
import com.breakinblocks.graveless.client.gui.GraveDioramaRenderer;
import com.breakinblocks.graveless.platform.FabricNetworkHelper;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;

public class GravelessFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        Graveless.initClient();
        ClientGhostHandlers.bindAll();
        FabricNetworkHelper.registerClientReceivers();
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, registry) -> GraveAppearanceCommand.register(dispatcher));

        PictureInPictureRendererRegistry.register(
                context -> new GraveDioramaRenderer<>(context.bufferSource(), GraveDioramaRenderState.Framed.class));
        PictureInPictureRendererRegistry.register(
                context -> new GraveDioramaRenderer<>(context.bufferSource(), GraveDioramaRenderState.Blurred.class));
        PictureInPictureRendererRegistry.register(
                context -> new GraveDioramaRenderer<>(context.bufferSource(), GraveDioramaRenderState.Previews.class));

        HudElementRegistry.addLast(Graveless.id("compass_display"), (graphics, delta) -> CompassHud.render(graphics));
        ClientTickEvents.END_CLIENT_TICK.register(client -> GhostEffects.onClientTick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> GhostEffects.onDisconnect());
    }
}
