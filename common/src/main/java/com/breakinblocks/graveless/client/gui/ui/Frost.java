package com.breakinblocks.graveless.client.gui.ui;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public final class Frost implements AutoCloseable {
    private static final int LEVELS = 4;
    private final RenderTarget[] targets = new RenderTarget[LEVELS];
    private boolean ready;

    public void capture() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        for (int i = 0; i < LEVELS; i++) {
            int w = Math.max(1, main.width >> i + 1);
            int h = Math.max(1, main.height >> i + 1);
            if (targets[i] == null) {
                targets[i] = new TextureTarget(w, h, false, Minecraft.ON_OSX);
                targets[i].setFilterMode(GL11.GL_LINEAR);
            } else if (targets[i].width != w || targets[i].height != h) {
                targets[i].resize(w, h, Minecraft.ON_OSX);
                targets[i].setFilterMode(GL11.GL_LINEAR);
            }
        }
        copy(main, targets[0]);
        for (int i = 1; i < LEVELS; i++) {
            copy(targets[i - 1], targets[i]);
        }
        for (int i = LEVELS - 1; i > 0; i--) {
            copy(targets[i], targets[i - 1]);
        }
        targets[0].bindWrite(false);
        RenderSystem.colorMask(false, false, false, true);
        RenderSystem.clearColor(0, 0, 0, 1);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.colorMask(true, true, true, true);
        main.bindWrite(true);
        ready = true;
    }

    private static void copy(RenderTarget from, RenderTarget to) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(
                0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
    }

    void fill(Ui ui, int x, int y, int w, int h, int radius) {
        if (!ready) {
            return;
        }
        ui.flush();
        Matrix4f pose = ui.graphics().pose().last().pose();
        float unit = ui.unit();
        float width = ui.graphics().guiWidth();
        float height = ui.graphics().guiHeight();
        RenderSystem.setShaderTexture(0, targets[0].getColorTextureId());
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferBuilder buffer =
                Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        Shapes.fill(x, y, w, h, radius, (x1, y1, x2, y2, coverage) -> {
            int color = Colors.withAlpha(0xFFFFFF, Math.round(255 * coverage * ui.alpha()));
            float[][] corners = {{x1, y1}, {x1, y2}, {x2, y2}, {x2, y1}};
            for (float[] corner : corners) {
                Vector3f at = pose.transformPosition(corner[0] / unit, corner[1] / unit, 0, new Vector3f());
                buffer.addVertex(at.x, at.y, at.z)
                        .setUv(at.x / width, 1f - at.y / height)
                        .setColor(color);
            }
        });
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.disableBlend();
    }

    @Override
    public void close() {
        ready = false;
        for (int i = 0; i < LEVELS; i++) {
            if (targets[i] != null) {
                targets[i].destroyBuffers();
                targets[i] = null;
            }
        }
    }
}
