package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.CaptainClientPrediction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class CaptainCollisionMixin {
    @Inject(method = "collide", at = @At("RETURN"), cancellable = true)
    private void kaleido$nativeWaterSurface(Vec3 requested, CallbackInfoReturnable<Vec3> cir) {
        Vec3 original = cir.getReturnValue();
        Vec3 result = CaptainClientPrediction.collide((Entity) (Object) this, original);
        if (result != original) cir.setReturnValue(result);
    }
}
