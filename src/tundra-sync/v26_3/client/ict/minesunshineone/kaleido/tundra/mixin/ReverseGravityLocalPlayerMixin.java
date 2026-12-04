package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.ReverseGravityClientPrediction;
import ict.minesunshineone.kaleido.tundra.MultiJumpClientPrediction;
import ict.minesunshineone.kaleido.tundra.TundraPredictionWire;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class ReverseGravityLocalPlayerMixin {
    @Unique private final TundraPredictionWire.MultiJump kaleido$multiJump = new TundraPredictionWire.MultiJump();

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void kaleido$predictMultiJump(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        int level = MultiJumpClientPrediction.amplifier(self);
        if (level < 0) {
            kaleido$multiJump.step(-1, false, false, false, false, false);
            return;
        }
        boolean allowed = !self.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA) && !self.isFallFlying()
                && !self.isPassenger() && !self.isInWater() && !self.hasEffect(MobEffects.LEVITATION)
                && !self.getAbilities().flying;
        double y = self.getDeltaMovement().y;
        boolean falling = ReverseGravityClientPrediction.active(self) ? y > 0 : y < 0;
        if (kaleido$multiJump.step(level, self.onGround(), self.onClimbable(), allowed, falling, self.isJumping())) {
            self.jumpFromGround();
            self.fallDistance = 0;
        }
    }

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
