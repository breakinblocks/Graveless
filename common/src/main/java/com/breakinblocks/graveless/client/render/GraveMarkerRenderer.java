package com.breakinblocks.graveless.client.render;

import com.breakinblocks.graveless.Graveless;
import com.breakinblocks.graveless.config.GraveAppearance;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class GraveMarkerRenderer {
    private GraveMarkerRenderer() {}

    public static void submit(GraveAppearance appearance, PoseStack pose, SubmitNodeCollector collector, int light) {
        Minecraft minecraft = Minecraft.getInstance();
        var model = minecraft.getModelManager().getItemModel(Graveless.id("grave/" + appearance.id()));
        var state = new ItemStackRenderState();
        model.update(
                state,
                ItemStack.EMPTY,
                minecraft.getItemModelResolver(),
                ItemDisplayContext.NONE,
                minecraft.level,
                null,
                0);
        state.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
    }
}
