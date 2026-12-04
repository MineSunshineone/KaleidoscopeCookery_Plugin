package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.ReverseGravityClientPrediction;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class ReverseGravityLocalPlayerMixin {
    @Inject(method = "applyInput", at = @At("RETURN"))
    private void kaleido$reverseStrafe(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (ReverseGravityClientPrediction.active(self)) self.xxa = -self.xxa;
    }

    @ModifyArg(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private Vec3 kaleido$reverseFlyingInput(Vec3 desired) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (!ReverseGravityClientPrediction.active(self)) return desired;
        return desired.add(0.0, -2.0 * (desired.y - self.getDeltaMovement().y), 0.0);
    }
}
