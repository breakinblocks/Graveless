package com.breakinblocks.graveless;

import com.breakinblocks.graveless.client.ClientGhostHandlers;
import com.breakinblocks.graveless.client.CompassClientProperties;
import com.breakinblocks.graveless.client.GhostEffects;
import com.breakinblocks.graveless.client.GraveAppearanceCommand;
import com.breakinblocks.graveless.client.gui.CompassHud;
import com.breakinblocks.graveless.client.render.GhostRenderManager;
import com.breakinblocks.graveless.client.render.GhostShaders;
import com.breakinblocks.graveless.client.render.GraveMarkerRenderer;
import com.breakinblocks.graveless.platform.FabricNetworkHelper;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;

public class GravelessFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        Graveless.initClient();
        ClientGhostHandlers.bindAll();
        FabricNetworkHelper.registerClientReceivers();
        CompassClientProperties.register();
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, registry) -> GraveAppearanceCommand.register(dispatcher));
        GraveMarkerRenderer.initialize((manager, id) -> manager.getModel(id));
        ModelLoadingPlugin.register(context -> GraveMarkerRenderer.registerModels(context::addModels));

        CoreShaderRegistrationCallback.EVENT.register(context ->
                context.register(Graveless.id("ghost"), DefaultVertexFormat.NEW_ENTITY, GhostShaders::setGhostShader));

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            GhostRenderManager.renderGhosts(
                    context.matrixStack(), context.consumers(), context.camera().getPosition());
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
        });

        HudRenderCallback.EVENT.register((graphics, delta) -> CompassHud.render(graphics));
        ClientTickEvents.END_CLIENT_TICK.register(client -> GhostEffects.onClientTick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> GhostEffects.onDisconnect());
    }
}
