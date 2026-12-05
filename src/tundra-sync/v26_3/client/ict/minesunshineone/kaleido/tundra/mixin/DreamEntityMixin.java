package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.DreamClientPrediction;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class DreamEntityMixin {
    @Inject(method="updateSwimming",at=@At("HEAD"),cancellable=true)
    private void kaleido$dreamSwim(CallbackInfo ci){
        var actor=(Entity)(Object)this;
        if(DreamClientPrediction.predicts(actor)){
            actor.setSwimming(actor.isSprinting()&&!actor.isPassenger());ci.cancel();
        }
    }
    @Inject(method="canSpawnSprintParticle",at=@At("HEAD"),cancellable=true)
    private void kaleido$dreamNoSprintDust(CallbackInfoReturnable<Boolean> ci){
        if(DreamClientPrediction.active((Entity)(Object)this))ci.setReturnValue(false);
    }
    @Inject(method="isVisuallyCrawling",at=@At("HEAD"),cancellable=true)
    private void kaleido$dreamNotCrawling(CallbackInfoReturnable<Boolean> ci){
        if(DreamClientPrediction.active((Entity)(Object)this))ci.setReturnValue(false);
    }
}
