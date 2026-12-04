package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.TundraClientPrediction;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class TundraTagsMixin {
    @Inject(method = "handleUpdateTags", at = @At("RETURN"))
    private void kaleido$receive(ClientboundUpdateTagsPacket packet, CallbackInfo ci) {
        TundraClientPrediction.receive((ClientPacketListener) (Object) this, packet);
    }
}
