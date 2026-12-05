package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.DreamClientPrediction;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LocalPlayer.class)
abstract class DreamLocalPlayerMixin {
    // Dream counts as fluid for the swim-sprint gate. NeoForge's separate sneak-to-sink
    // branch deliberately excludes EMPTY_TYPE, so aiStep's actual water check stays native.
    @Redirect(method="shouldStopSwimSprinting",at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;isInWater()Z"))
    private boolean kaleido$dreamSwimSprintGate(LocalPlayer player){return player.isInWater()||DreamClientPrediction.predicts(player);}
}
