package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.DreamClientPrediction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class DreamLivingMixin {
    @Shadow protected abstract double getEffectiveGravity();
    @Shadow protected abstract void travelInWater(Vec3 input,double gravity,boolean sinking,double y);
    @Inject(method="shouldTravelInFluid",at=@At("HEAD"),cancellable=true)
    private void kaleido$dreamFluidEntry(FluidState fluid,CallbackInfoReturnable<Boolean> ci){
        if((Object)this instanceof Player actor&&DreamClientPrediction.fluid(actor,fluid))ci.setReturnValue(true);
    }
    @Inject(method="travelInFluid",at=@At("HEAD"),cancellable=true)
    private void kaleido$dreamAirAsFluid(Vec3 input,CallbackInfo ci){
        if((Object)this instanceof Player actor&&DreamClientPrediction.predicts(actor)&&
                DreamClientPrediction.fluid(actor,actor.level().getFluidState(actor.blockPosition()))){
            travelInWater(input,getEffectiveGravity(),actor.getDeltaMovement().y<=0,actor.getY());ci.cancel();
        }
    }
}
