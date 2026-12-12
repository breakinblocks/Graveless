package com.breakinblocks.graveless.mixin;

import com.breakinblocks.graveless.event.DeathCaptureEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    @Inject(method = "die", at = @At("HEAD"))
    private void graveless$captureOnDeath(DamageSource source, CallbackInfo ci) {
        DeathCaptureEvents.onDeath((ServerPlayer) (Object) this, source);
    }

    @Inject(method = "die", at = @At("TAIL"))
    private void graveless$finishOnDeath(DamageSource source, CallbackInfo ci) {
        DeathCaptureEvents.finishDrops((ServerPlayer) (Object) this);
    }

    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void graveless$captureDeathDrop(ItemStack stack, boolean randomly, boolean thrownFromHand,
                                            CallbackInfoReturnable<ItemEntity> cir) {
        if (DeathCaptureEvents.captureDrop((ServerPlayer) (Object) this, stack)) {
            stack.setCount(0);
            cir.setReturnValue(null);
        }
    }
}
