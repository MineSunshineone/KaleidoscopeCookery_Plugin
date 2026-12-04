package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.ReverseGravityClientPrediction;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class ReverseGravityLivingMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void kaleido$reverseAir(CallbackInfo ci) {
        if ((Object) this instanceof Player player && ReverseGravityClientPrediction.active(player)
                && !player.getAbilities().flying && !player.isInWater() && !player.isInLava()
                && !player.hasEffect(MobEffects.LEVITATION)) {
            double boost = player.hasEffect(MobEffects.SLOW_FALLING) ? .09 : .16;
            player.setDeltaMovement(player.getDeltaMovement().add(0.0, boost, 0.0));
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void kaleido$ceilingGround(CallbackInfo ci) {
        if ((Object) this instanceof Player player && ReverseGravityClientPrediction.active(player))
            player.setOnGround(!player.level().noCollision(player.getBoundingBox().move(0.0, .1, 0.0)));
    }

    @Inject(method = "travel", at = @At("TAIL"))
    private void kaleido$reverseLevitation(Vec3 input, CallbackInfo ci) {
        if ((Object) this instanceof Player player && ReverseGravityClientPrediction.active(player)
                && !player.getAbilities().flying && !player.isInWater() && !player.isInLava()) {
            var levitation = player.getEffect(MobEffects.LEVITATION);
            if (levitation != null) {
                var motion = player.getDeltaMovement();
                player.setDeltaMovement(motion.x, -.05 * (levitation.getAmplifier() + 1), motion.z);
            }
        }
    }

    @ModifyArg(method = "jumpFromGround", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private double kaleido$reverseJump(double velocityY) {
        // The native jump has already checked the threshold and taken max(jumpPower, currentY).
        return ReverseGravityClientPrediction.active((LivingEntity) (Object) this) ? -velocityY : velocityY;
    }

    @Inject(method = "calculateFallDamage", at = @At("HEAD"), cancellable = true)
    private void kaleido$ignoreReverseFall(double distance, float multiplier, CallbackInfoReturnable<Integer> cir) {
        if (ReverseGravityClientPrediction.active((LivingEntity) (Object) this)) cir.setReturnValue(0);
    }
}
