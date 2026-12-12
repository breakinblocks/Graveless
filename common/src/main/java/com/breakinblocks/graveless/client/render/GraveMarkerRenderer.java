package com.breakinblocks.graveless.client.render;

import com.breakinblocks.graveless.Graveless;
import com.breakinblocks.graveless.config.GraveAppearance;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;

public final class GraveMarkerRenderer {
    private static final Map<GraveAppearance, ResourceLocation> MODELS = new EnumMap<>(GraveAppearance.class);
    private static BiFunction<ModelManager, ResourceLocation, BakedModel> lookup;

    private GraveMarkerRenderer() {}

    public static void initialize(BiFunction<ModelManager, ResourceLocation, BakedModel> modelLookup) {
        lookup = modelLookup;
        for (GraveAppearance style : GraveAppearance.values()) {
            if (style != GraveAppearance.SPIRIT) {
                MODELS.put(style, Graveless.id("block/grave/" + style.id()));
            }
        }
    }

    public static void registerModels(Consumer<ResourceLocation> register) {
        MODELS.values().forEach(register);
    }

    public static void render(GraveAppearance style, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft client = Minecraft.getInstance();
        BakedModel model = lookup.apply(client.getModelManager(), MODELS.get(style));
        client.getBlockRenderer()
                .getModelRenderer()
                .renderModel(
                        pose.last(),
                        buffers.getBuffer(Sheets.solidBlockSheet()),
                        null,
                        model,
                        1,
                        1,
                        1,
                        light,
                        OverlayTexture.NO_OVERLAY);
    }
}
