package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.TropicalClientPrediction;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class TropicalSpeedMixin {
    @Inject(method = "getBlockSpeedFactor", at = @At("HEAD"), cancellable = true)
    private void kaleido$tropicalFactor(CallbackInfoReturnable<Float> cir) {
        Float value = TropicalClientPrediction.factor((LivingEntity) (Object) this);
        if (value != null) cir.setReturnValue(value);
    }
}
