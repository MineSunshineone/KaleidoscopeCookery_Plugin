package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.ReverseGravityClientPrediction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class ReverseGravityEntityMixin {
    @Inject(method = "turn(DD)V", at = @At("HEAD"), cancellable = true)
    private void kaleido$invertMouse(double yaw, double pitch, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!ReverseGravityClientPrediction.active(self)) return;
        float dy = (float) (-yaw * .15F);
        float dx = (float) (-pitch * .15F);
        self.setXRot(Mth.clamp(self.getXRot() + dx, -90F, 90F));
        self.setYRot(self.getYRot() + dy);
        self.xRotO = Mth.clamp(self.xRotO + dx, -90F, 90F);
        self.yRotO += dy;
        ci.cancel();
    }

    @Inject(method = "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"), cancellable = true)
    private void kaleido$reversePickEye(float partialTick, CallbackInfoReturnable<Vec3> cir) {
        Entity self = (Entity) (Object) this;
        if (ReverseGravityClientPrediction.active(self))
            cir.setReturnValue(ReverseGravityClientPrediction.offsetEye(self, cir.getReturnValue()));
    }
}
