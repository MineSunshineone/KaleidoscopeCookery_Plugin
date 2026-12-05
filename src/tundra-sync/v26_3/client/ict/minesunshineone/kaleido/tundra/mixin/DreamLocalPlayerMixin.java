package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.DreamClientPrediction;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LocalPlayer.class)
abstract class DreamLocalPlayerMixin {
    // Keep the sprint-held swim and original descend key paths, without changing water, eyes or air supply.
    @Redirect(method={"shouldStopSwimSprinting","aiStep"},at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;isInWater()Z"))
    private boolean kaleido$dreamWaterInput(LocalPlayer player){return player.isInWater()||DreamClientPrediction.predicts(player);}
}
