package com.breakinblocks.graveless.client.gui;

import com.breakinblocks.graveless.client.gui.ui.Frost;
import com.breakinblocks.graveless.client.gui.ui.Quads;
import com.breakinblocks.graveless.client.render.GhostRenderTypes;
import com.breakinblocks.graveless.client.render.GraveMarkerRenderer;
import com.breakinblocks.graveless.config.GraveAppearance;
import com.breakinblocks.graveless.config.GravelessConfig;
import com.breakinblocks.graveless.event.GraveMenuHandlers;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

public class GraveDioramaRenderer<T extends GraveDioramaRenderState> extends PictureInPictureRenderer<T> {
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final int SIZE = GraveMenuHandlers.TERRAIN_SIZE;
    private static final int HEIGHT = GraveMenuHandlers.TERRAIN_HEIGHT;

    private final Class<T> type;
    private Object lastKey;

    public GraveDioramaRenderer(MultiBufferSource.BufferSource bufferSource, Class<T> type) {
        super(bufferSource);
        this.type = type;
    }

    @Override
    public Class<T> getRenderStateClass() {
        return type;
    }

    @Override
    protected String getTextureLabel() {
        return "graveless diorama";
    }

    @Override
    protected boolean textureIsReadyToBlit(T state) {
        return state.key().equals(lastKey);
    }

    @Override
    protected void blitTexture(T state, GuiRenderState target) {
        if (!(state instanceof GraveDioramaRenderState.Framed framed)) {
            super.blitTexture(state, target);
            return;
        }
        GuiRenderState probe = new GuiRenderState();
        super.blitTexture(state, probe);
        probe.forEachElement(
                element -> {
                    if (element instanceof BlitRenderState blit) {
                        frame(framed, blit, target);
                    }
                },
                GuiRenderState.TraverseRange.ALL);
    }

    private static void frame(GraveDioramaRenderState.Framed state, BlitRenderState blit, GuiRenderState target) {
        ScreenRectangle window = state.window();
        boolean blurred = state instanceof GraveDioramaRenderState.Blurred;
        float shrink = blurred ? GraveDioramaRenderState.Blurred.SHRINK : 1;
        float width = (state.x1() - state.x0()) * shrink;
        float height = (state.y1() - state.y0()) * shrink;
        float left = window.left() + (window.width() - width) / 2;
        float top = window.top() + (window.height() - height) / 2;
        TextureSetup texture = blurred
                ? TextureSetup.singleTexture(
                        blit.textureSetup().texure0(),
                        RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
                : blit.textureSetup();
        Quads quads = new Quads(blit.pipeline(), texture, state.pose(), null);
        Frost.Blur sink = (x1, y1, x2, y2, dx, dy, color) -> {
            float u1 = (x1 + dx - left) / width;
            float u2 = (x2 + dx - left) / width;
            float v1 = Mth.lerp((y1 + dy - top) / height, blit.v0(), blit.v1());
            float v2 = Mth.lerp((y2 + dy - top) / height, blit.v0(), blit.v1());
            quads.vertex(x1, y1, u1, v1, color);
            quads.vertex(x1, y2, u1, v2, color);
            quads.vertex(x2, y2, u2, v2, color);
            quads.vertex(x2, y1, u2, v1, color);
        };
        if (blurred) {
            state.frost().behind(2, sink);
        } else {
            state.frost()
                    .around(
                            window.left() + 1,
                            window.top() + 1,
                            window.right() - 1,
                            window.bottom() - 1,
                            (x1, y1, x2, y2, coverage) -> sink.quad(x1, y1, x2, y2, 0, 0, -1));
        }
        if (!quads.isEmpty()) {
            target.addGlyphToCurrentLayer(quads);
        }
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected void renderToTexture(T state, PoseStack poseStack) {
        lastKey = state.key();
        if (state instanceof GraveDioramaRenderState.Previews looks) {
            renderPreviews(looks, poseStack);
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        GraveDioramaRenderState.View scene = state.view();
        DioramaView view = new DioramaView(scene.blocks());
        ModelBlockRenderer renderer = new ModelBlockRenderer(false, true, minecraft.getBlockColors());
        BlockStateModelSet models = minecraft.getModelManager().getBlockStateModelSet();

        float ghostFeet = groundLayer(scene.blocks());
        poseStack.translate(scene.shiftX(), scene.shiftY(), 0.0F);
        poseStack.scale(1.0F, -1.0F, -1.0F);
        poseStack.mulPose(
                new Quaternionf().rotationXYZ((float) Math.toRadians(30.0), (float) Math.toRadians(scene.yaw()), 0.0F));
        poseStack.translate(-(SIZE / 2.0F + 0.5F), -(ghostFeet + 0.9F), -(SIZE / 2.0F + 0.5F));

        renderPass(renderer, models, view, poseStack, false);
        this.bufferSource.endBatch();
        renderPass(renderer, models, view, poseStack, true);
        this.bufferSource.endBatch();
        GraveAppearance appearance = GravelessConfig.CLIENT.graveAppearance.get();
        if (appearance == GraveAppearance.SPIRIT) {
            renderGhost(scene, poseStack, ghostFeet);
        } else {
            BlockPos marker = new BlockPos(SIZE / 2, (int) ghostFeet, SIZE / 2);
            poseStack.pushPose();
            poseStack.translate(marker.getX() + 0.5, appearance.baseY(view, marker) + 0.5, marker.getZ() + 0.5);
            FeatureRenderDispatcher dispatcher = minecraft.gameRenderer.getFeatureRenderDispatcher();
            GraveMarkerRenderer.submit(appearance, poseStack, dispatcher.getSubmitNodeStorage(), FULL_BRIGHT);
            dispatcher.renderAllFeatures();
            poseStack.popPose();
        }
    }

    private void renderPreviews(GraveDioramaRenderState.Previews state, PoseStack poseStack) {
        float middleX = (state.x0() + state.x1()) / 2.0F;
        float middleY = (state.y0() + state.y1()) / 2.0F;
        for (GraveDioramaRenderState.Preview preview : state.previews()) {
            poseStack.pushPose();
            poseStack.translate(preview.x() - middleX, preview.y() - middleY, 0.0F);
            poseStack.scale(preview.scale(), -preview.scale(), -preview.scale());
            poseStack.mulPose(new Quaternionf()
                    .rotationXYZ((float) Math.toRadians(20.0), (float) Math.toRadians(preview.yaw()), 0.0F));
            if (preview.appearance() == GraveAppearance.SPIRIT) {
                poseStack.translate(-(SIZE / 2.0F + 0.5F), 0.0F, -(SIZE / 2.0F + 0.5F));
                renderGhost(state.view(), poseStack, 0);
            } else {
                poseStack.translate(0.0F, 0.5F, 0.0F);
                FeatureRenderDispatcher dispatcher =
                        Minecraft.getInstance().gameRenderer.getFeatureRenderDispatcher();
                GraveMarkerRenderer.submit(
                        preview.appearance(), poseStack, dispatcher.getSubmitNodeStorage(), FULL_BRIGHT);
                dispatcher.renderAllFeatures();
            }
            poseStack.popPose();
        }
    }

    private void renderGhost(GraveDioramaRenderState.View state, PoseStack poseStack, float ghostFeet) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
        FeatureRenderDispatcher dispatcher = minecraft.gameRenderer.getFeatureRenderDispatcher();
        AvatarRenderState avatar = new AvatarRenderState();
        avatar.skin = state.skin();
        avatar.ageInTicks = 0.0F;
        avatar.showCape = false;
        avatar.lightCoords = FULL_BRIGHT;
        poseStack.pushPose();
        poseStack.translate(SIZE / 2.0F + 0.5F, ghostFeet + 0.05F, SIZE / 2.0F + 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(205.0F));
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        Identifier texture = state.skin().body().texturePath();
        dispatcher
                .getSubmitNodeStorage()
                .submitModel(
                        state.model(),
                        avatar,
                        poseStack,
                        RenderTypes.entityTranslucentEmissive(texture),
                        FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY,
                        ARGB.color(245, 255, 255, 255),
                        null,
                        0,
                        null);
        dispatcher
                .getSubmitNodeStorage()
                .submitModel(
                        state.model(),
                        avatar,
                        poseStack,
                        GhostRenderTypes.ghostPreview(texture),
                        FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY,
                        ARGB.color(80, 160, 235, 255),
                        null,
                        0,
                        null);
        poseStack.popPose();
        dispatcher.renderAllFeatures();
    }

    private static int groundLayer(BlockState[] blocks) {
        int center = SIZE / 2;
        int feet = GraveMenuHandlers.TERRAIN_BELOW;
        while (feet > 0) {
            BlockState below = blocks[((feet - 1) * SIZE + center) * SIZE + center];
            if (!below.isAir()) {
                break;
            }
            feet--;
        }
        return feet;
    }

    private void renderPass(
            ModelBlockRenderer renderer,
            BlockStateModelSet models,
            DioramaView view,
            PoseStack poseStack,
            boolean translucent) {
        BlockQuadOutput output = (x, y, z, quad, instance) -> {
            boolean quadTranslucent = quad.materialInfo().layer() == ChunkSectionLayer.TRANSLUCENT;
            if (quadTranslucent != translucent) {
                return;
            }
            instance.setLightCoords(FULL_BRIGHT);
            VertexConsumer buffer = this.bufferSource.getBuffer(
                    switch (quad.materialInfo().layer()) {
                        case SOLID -> RenderTypes.solidMovingBlock();
                        case CUTOUT -> RenderTypes.cutoutMovingBlock();
                        case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
                    });
            poseStack.pushPose();
            poseStack.translate(x, y, z);
            buffer.putBakedQuad(poseStack.last(), quad, instance);
            poseStack.popPose();
        };

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = 0; y < HEIGHT; y++) {
            for (int z = 0; z < SIZE; z++) {
                for (int x = 0; x < SIZE; x++) {
                    BlockState blockState = view.getBlockState(cursor.set(x, y, z));
                    if (blockState.isAir()) {
                        continue;
                    }
                    BlockStateModel model = models.get(blockState);
                    renderer.tesselateBlock(
                            output, x, y, z, view, cursor.immutable(), blockState, model, blockState.getSeed(cursor));
                }
            }
        }
    }

    private static final class DioramaView implements BlockAndTintGetter {
        private final BlockState[] blocks;

        DioramaView(BlockState[] blocks) {
            this.blocks = blocks;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            int x = pos.getX();
            int y = pos.getY();
            int z = pos.getZ();
            if (x < 0 || x >= SIZE || z < 0 || z >= SIZE || y < 0 || y >= HEIGHT) {
                return Blocks.AIR.defaultBlockState();
            }
            return blocks[(y * SIZE + z) * SIZE + x];
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public CardinalLighting cardinalLighting() {
            return CardinalLighting.DEFAULT;
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return LevelLightEngine.EMPTY;
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver color) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null) {
                return -1;
            }
            Holder<Biome> biome = minecraft.level.getBiome(minecraft.player.blockPosition());
            return color.getColor(biome.value(), pos.getX(), pos.getZ());
        }

        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public int getMinY() {
            return 0;
        }
    }
}
