package com.breakinblocks.graveless.client;

import com.breakinblocks.graveless.Graveless;
import com.breakinblocks.graveless.client.gui.CompassHud;
import com.breakinblocks.graveless.client.gui.GraveDioramaRenderState;
import com.breakinblocks.graveless.client.gui.GraveDioramaRenderer;
import com.breakinblocks.graveless.client.render.GhostRenderTypes;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

public class GravelessClient {

    public static void init(IEventBus eventBus) {
        eventBus.addListener(GravelessClient::registerPipelines);
        eventBus.addListener(GravelessClient::registerPipRenderers);
        eventBus.addListener(
                RegisterHudLayersEvent.class,
                event -> event.registerAboveAll(
                        Graveless.id("compass_display"), CompassHud::render));
        ClientGhostHandlers.bindAll();
    }

    private static void registerPipelines(RegisterRenderPipelinesEvent event) {
        for (RenderPipeline pipeline : GhostRenderTypes.pipelines()) {
            event.registerStaticPipeline(pipeline, RenderPassLayouts.COLOR_DEPTH);
        }
    }

    private static void registerPipRenderers(RegisterPictureInPictureRenderersEvent event) {
        event.register(
                GraveDioramaRenderState.Framed.class,
                () -> new GraveDioramaRenderer<>(GraveDioramaRenderState.Framed.class));
        event.register(
                GraveDioramaRenderState.Blurred.class,
                () -> new GraveDioramaRenderer<>(GraveDioramaRenderState.Blurred.class));
        event.register(
                GraveDioramaRenderState.Previews.class,
                () -> new GraveDioramaRenderer<>(GraveDioramaRenderState.Previews.class));
    }
}
