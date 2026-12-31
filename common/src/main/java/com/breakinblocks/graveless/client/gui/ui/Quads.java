package com.breakinblocks.graveless.client.gui.ui;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

public final class Quads implements GuiElementRenderState {
    private final RenderPipeline pipeline;
    private final TextureSetup textures;
    private final Matrix3x2f pose;
    private final @Nullable ScreenRectangle scissor;
    private final boolean textured;
    private float[] points = new float[256];
    private int[] colors = new int[64];
    private int count;
    private float minX = Float.MAX_VALUE;
    private float minY = Float.MAX_VALUE;
    private float maxX = -Float.MAX_VALUE;
    private float maxY = -Float.MAX_VALUE;

    public Quads(RenderPipeline pipeline, TextureSetup textures, Matrix3x2f pose, @Nullable ScreenRectangle scissor) {
        this.pipeline = pipeline;
        this.textures = textures;
        this.pose = pose;
        this.scissor = scissor;
        this.textured = textures.texure0() != null;
    }

    public void vertex(float x, float y, float u, float v, int color) {
        if (count == colors.length) {
            colors = Arrays.copyOf(colors, count * 2);
            points = Arrays.copyOf(points, count * 8);
        }
        points[count * 4] = x;
        points[count * 4 + 1] = y;
        points[count * 4 + 2] = u;
        points[count * 4 + 3] = v;
        colors[count++] = color;
        Vector2f at = pose.transformPosition(x, y, new Vector2f());
        minX = Math.min(minX, at.x);
        minY = Math.min(minY, at.y);
        maxX = Math.max(maxX, at.x);
        maxY = Math.max(maxY, at.y);
    }

    public boolean isEmpty() {
        return count == 0;
    }

    @Override
    public void buildVertices(VertexConsumer consumer) {
        for (int i = 0; i < count; i++) {
            VertexConsumer vertex = consumer.addVertexWith2DPose(pose, points[i * 4], points[i * 4 + 1]);
            if (textured) {
                vertex.setUv(points[i * 4 + 2], points[i * 4 + 3]);
            }
            vertex.setColor(colors[i]);
        }
    }

    @Override
    public RenderPipeline pipeline() {
        return pipeline;
    }

    @Override
    public TextureSetup textureSetup() {
        return textures;
    }

    @Override
    public @Nullable ScreenRectangle scissorArea() {
        return scissor;
    }

    @Override
    public @Nullable ScreenRectangle bounds() {
        int left = Mth.floor(minX);
        int top = Mth.floor(minY);
        ScreenRectangle bounds = new ScreenRectangle(left, top, Mth.ceil(maxX) - left, Mth.ceil(maxY) - top);
        return scissor == null ? bounds : scissor.intersection(bounds);
    }
}
