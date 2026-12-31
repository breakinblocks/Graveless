package com.breakinblocks.graveless.client;

import com.breakinblocks.graveless.Graveless;
import com.breakinblocks.graveless.client.gui.CompassHud;
import com.breakinblocks.graveless.client.render.GhostShaders;
import com.breakinblocks.graveless.client.render.GraveMarkerRenderer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.common.NeoForge;

public class GravelessClient {

    public static void init(IEventBus eventBus) {
        GraveMarkerRenderer.initialize((manager, id) -> manager.getModel(ModelResourceLocation.standalone(id)));
        eventBus.addListener(
                ModelEvent.RegisterAdditional.class,
                event ->
                        GraveMarkerRenderer.registerModels(id -> event.register(ModelResourceLocation.standalone(id))));
        NeoForge.EVENT_BUS.addListener(
                RegisterClientCommandsEvent.class, event -> GraveAppearanceCommand.register(event.getDispatcher()));
        eventBus.addListener(GravelessClient::registerShaders);
        eventBus.addListener(GravelessClient::clientSetup);
        eventBus.addListener(
                RegisterGuiLayersEvent.class,
                event -> event.registerAboveAll(
                        Graveless.id("compass_display"), (graphics, delta) -> CompassHud.render(graphics)));
        ClientGhostHandlers.bindAll();
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(CompassClientProperties::register);
    }

    private static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(), Graveless.id("ghost"), DefaultVertexFormat.NEW_ENTITY),
                    GhostShaders::setGhostShader);
        } catch (IOException e) {
            Graveless.LOGGER.error("Failed to load ghost shader; falling back to plain translucent rendering", e);
        }
    }
}
