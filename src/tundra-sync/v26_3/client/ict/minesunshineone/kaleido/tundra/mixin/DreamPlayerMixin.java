package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.DreamClientPrediction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class DreamPlayerMixin {
    @Inject(method="travel",at=@At("HEAD"))
    private void kaleido$dreamLookLift(Vec3 input,CallbackInfo ci){
        var actor=(Player)(Object)this;
        if(!DreamClientPrediction.predicts(actor)||!actor.isSwimming()||actor.isPassenger()||actor.isJumping())return;
        double lookY=actor.getLookAngle().y;
        if(lookY<=0||!actor.level().getFluidState(BlockPos.containing(actor.getX(),actor.getY()+1-.1,actor.getZ())).isEmpty())return;
        var motion=actor.getDeltaMovement();
        actor.setDeltaMovement(motion.add(0,DreamClientPrediction.lift(motion.y,lookY),0));
    }
}
