package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.LavaSwimClientPrediction;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class LavaSwimPlayerMixin {
    @Inject(method = "isSwimming", at = @At("HEAD"), cancellable = true)
    private void kaleido$lavaSwimming(CallbackInfoReturnable<Boolean> cir) {
        var actor = (Player) (Object) this;
        if (LavaSwimClientPrediction.activeLava(actor) != null)
            cir.setReturnValue(actor.isInWater() && actor.getDeltaMovement().lengthSqr() > .001);
    }
}
