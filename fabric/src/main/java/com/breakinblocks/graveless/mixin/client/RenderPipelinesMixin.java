package com.breakinblocks.graveless.mixin.client;

import com.breakinblocks.graveless.client.render.GhostRenderTypes;
import com.mojang.blaze3d.pipeline.PipelineCache;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.stream.Stream;

@Mixin(RenderPipelines.class)
public abstract class RenderPipelinesMixin {

    @Inject(method = "staticPipelinesToPrecompile", at = @At("RETURN"), cancellable = true)
    private static void graveless$addPipelines(CallbackInfoReturnable<Stream<PipelineCache.Key>> cir) {
        cir.setReturnValue(Stream.concat(cir.getReturnValue(), GhostRenderTypes.pipelines().stream()
                .map(pipeline -> new PipelineCache.Key(pipeline, RenderPassLayouts.COLOR_DEPTH.subpass(0)))));
    }
}
