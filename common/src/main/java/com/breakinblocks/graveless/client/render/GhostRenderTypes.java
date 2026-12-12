package com.breakinblocks.graveless.client.render;

import com.breakinblocks.graveless.Graveless;
import com.breakinblocks.graveless.config.GravelessConfig;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

public final class GhostRenderTypes {
    private static final RenderPipeline.Snippet MATRICES_FOG = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .buildSnippet();

    private static RenderPipeline ghostPipeline(@Nullable OitStage stage) {
        return RenderPipelines.dynamicPipeline(stage, "graveless:ghost", oit -> {
            RenderPipeline.Builder builder = RenderPipeline.builder(MATRICES_FOG)
                    .withVertexShader(Graveless.id("core/ghost"))
                    .withFragmentShader(Graveless.id("core/ghost"))
                    .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                    .withVertexBinding(0, DefaultVertexFormat.ENTITY)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .withCull(false);
            if (oit == null) {
                return builder.withLocation(Graveless.id("pipeline/ghost"))
                        .withDepthStencilState(DepthStencilState.DEFAULT)
                        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                        .build();
            }
            return builder.withLocation(Graveless.id("pipeline/ghost_" + oit.name().toLowerCase(Locale.ROOT)))
                    .withSnippet(switch (oit) {
                        case DEPTH_BOUNDS -> RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
                        case TRANSMITTANCE -> RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
                        case ACCUMULATE -> RenderPipelines.OIT_ACCUMULATE_SNIPPET;
                    }).build();
        });
    }

    private static final RenderPipeline GHOST_PREVIEW_PIPELINE = RenderPipeline.builder(MATRICES_FOG)
            .withLocation(Graveless.id("pipeline/ghost_preview"))
            .withVertexShader("core/entity")
            .withFragmentShader("core/entity")
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withShaderDefine("EMISSIVE")
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withShaderDefine("PER_FACE_LIGHTING")
            .withBindGroupLayout(BindGroupLayouts.LIGHTING)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER1)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .build();

    private static final Function<Identifier, RenderType> GHOST_PREVIEW = Util.memoize(texture ->
            RenderType.create("graveless_ghost_preview", RenderSetup.nonOitBuilder(GHOST_PREVIEW_PIPELINE)
                    .withTexture("Sampler0", texture)
                    .useOverlay()
                    .sortOnUpload()
                    .createRenderSetup()));

    public static final RenderPipeline THREAD_PIPELINE = RenderPipeline.builder(MATRICES_FOG)
            .withLocation(Graveless.id("pipeline/astral_thread"))
            .withVertexShader("core/rendertype_lightning")
            .withFragmentShader("core/rendertype_lightning")
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build();

    private static final Function<Identifier, RenderType> GHOST = Util.memoize(texture ->
            RenderType.create("graveless_ghost", RenderSetup.builder(GhostRenderTypes::ghostPipeline)
                    .withTexture("Sampler0", texture)
                    .setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
                    .createRenderSetup()));

    private static final RenderType THREAD = RenderType.create("graveless_astral_thread",
            RenderSetup.builder(stage -> stage == null ? THREAD_PIPELINE : RenderPipelines.additiveVisualEffect(
                            new RenderPipelines.AdditiveVisualEffectParameters(PrimitiveTopology.QUADS, stage)))
                    .sortOnUpload()
                    .createRenderSetup());

    private static Object irisApi;
    private static Method shaderPackInUse;
    private static boolean irisChecked;

    private GhostRenderTypes() {
    }

    public static boolean shaderPackActive() {
        if (!irisChecked) {
            irisChecked = true;
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                irisApi = api.getMethod("getInstance").invoke(null);
                shaderPackInUse = api.getMethod("isShaderPackInUse");
            } catch (Throwable t) {
                irisApi = null;
            }
        }
        if (irisApi == null) {
            return false;
        }
        try {
            return (Boolean) shaderPackInUse.invoke(irisApi);
        } catch (Throwable t) {
            return false;
        }
    }

    private static final Identifier WHITE_TEXTURE = Graveless.id("textures/misc/white.png");

    public static RenderType thread() {
        return shaderPackActive() ? RenderTypes.entityTranslucentEmissive(WHITE_TEXTURE) : THREAD;
    }

    public static RenderType ghostPreview(Identifier texture) {
        return GHOST_PREVIEW.apply(texture);
    }

    public static boolean shadersEnabled() {
        return GravelessConfig.CLIENT.useShaders.get() && !shaderPackActive();
    }

    public static RenderType ghost(Identifier texture) {
        return shadersEnabled() ? GHOST.apply(texture) : RenderTypes.entityTranslucent(texture);
    }

    public static List<RenderPipeline> pipelines() {
        return List.of(ghostPipeline(null), THREAD_PIPELINE, GHOST_PREVIEW_PIPELINE);
    }
}
