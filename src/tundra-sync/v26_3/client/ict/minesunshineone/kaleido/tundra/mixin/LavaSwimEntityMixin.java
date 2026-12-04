package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.LavaSwimClientPrediction;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class LavaSwimEntityMixin {
    @Inject(method = "isInWater", at = @At("HEAD"), cancellable = true)
    private void kaleido$lavaAsWater(CallbackInfoReturnable<Boolean> cir) {
        if (LavaSwimClientPrediction.activeLava((Entity) (Object) this) != null) cir.setReturnValue(true);
    }

    @Inject(method = "isInLava", at = @At("HEAD"), cancellable = true)
    private void kaleido$hideLavaFlag(CallbackInfoReturnable<Boolean> cir) {
        if (LavaSwimClientPrediction.active((Entity) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "getFluidHeight", at = @At("HEAD"), cancellable = true)
    private void kaleido$useNativeLavaHeight(TagKey<Fluid> tag, CallbackInfoReturnable<Double> cir) {
        var actor = (Entity) (Object) this;
        var lava = LavaSwimClientPrediction.activeLava(actor);
        if (lava != null) cir.setReturnValue((double) lava.getHeight(actor.level(), actor.blockPosition()));
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void kaleido$lavaFallDistance(CallbackInfo ci) {
        var actor = (Entity) (Object) this;
        if (LavaSwimClientPrediction.activeLava(actor) != null) actor.fallDistance = 0;
    }
}
