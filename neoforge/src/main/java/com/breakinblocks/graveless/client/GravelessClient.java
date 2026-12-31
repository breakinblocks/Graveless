package com.breakinblocks.graveless.client;

import com.breakinblocks.graveless.Graveless;
import com.breakinblocks.graveless.client.gui.CompassHud;
import com.breakinblocks.graveless.client.gui.GraveDioramaRenderState;
import com.breakinblocks.graveless.client.gui.GraveDioramaRenderer;
import com.breakinblocks.graveless.client.render.GhostRenderTypes;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

public class GravelessClient {

    public static void init(IEventBus eventBus) {
        eventBus.addListener(GravelessClient::registerPipelines);
        eventBus.addListener(GravelessClient::registerPipRenderers);
        eventBus.addListener(
                RegisterGuiLayersEvent.class,
                event -> event.registerAboveAll(
                        Graveless.id("compass_display"), (graphics, delta) -> CompassHud.render(graphics)));
        ClientGhostHandlers.bindAll();
    }

    private static void registerPipelines(RegisterRenderPipelinesEvent event) {
        for (RenderPipeline pipeline : GhostRenderTypes.pipelines()) {
            event.registerPipeline(pipeline);
        }
    }

    private static void registerPipRenderers(RegisterPictureInPictureRenderersEvent event) {
        event.register(
                GraveDioramaRenderState.Framed.class,
                buffers -> new GraveDioramaRenderer<>(buffers, GraveDioramaRenderState.Framed.class));
        event.register(
                GraveDioramaRenderState.Blurred.class,
                buffers -> new GraveDioramaRenderer<>(buffers, GraveDioramaRenderState.Blurred.class));
        event.register(
                GraveDioramaRenderState.Previews.class,
                buffers -> new GraveDioramaRenderer<>(buffers, GraveDioramaRenderState.Previews.class));
    }
}
