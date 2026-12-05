package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.TundraClientPrediction;
import ict.minesunshineone.kaleido.tundra.OilPressClient;
import ict.minesunshineone.kaleido.tundra.TundraTrackedPayload;
import ict.minesunshineone.kaleido.tundra.TropicalClientPrediction;
import ict.minesunshineone.kaleido.tundra.LavaSwimClientPrediction;
import ict.minesunshineone.kaleido.tundra.TipsyClientPrediction;
import ict.minesunshineone.kaleido.tundra.NumbClientPrediction;
import ict.minesunshineone.kaleido.tundra.DreamClientPrediction;
import ict.minesunshineone.kaleido.tundra.GrassClientPrediction;
import ict.minesunshineone.kaleido.tundra.CaptainClientPrediction;
import ict.minesunshineone.kaleido.tundra.ReverseGravityClientPrediction;
import ict.minesunshineone.kaleido.tundra.MultiJumpClientPrediction;
import ict.minesunshineone.kaleido.tundra.ChefAppearanceClient;
import ict.minesunshineone.kaleido.tundra.GlasswareShapeConnection;
import ict.minesunshineone.kaleido.tundra.PaintingShapeConnection;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class TundraTagsMixin implements GlasswareShapeConnection, PaintingShapeConnection {
    @Unique private int kaleido$paintingMask;
    @Unique private boolean kaleido$hasPaintingMask;

    @Override public int kaleido$paintingShapeMask() { return kaleido$paintingMask; }
    @Unique private boolean kaleido$glasswareShapeEnabled;

    @Override public boolean kaleido$glasswareShape() { return kaleido$glasswareShapeEnabled; }

    @Inject(method = "handleUpdateTags", at = @At("RETURN"))
    private void kaleido$receive(ClientboundUpdateTagsPacket packet, CallbackInfo ci) {
        TundraClientPrediction.receive((ClientPacketListener) (Object) this, packet);
    }

    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V", at = @At("HEAD"), cancellable = true)
    private void kaleido$receiveTracked(CustomPacketPayload payload, CallbackInfo ci) {
        if (payload instanceof TundraTrackedPayload tracked) {
            var listener = (ClientPacketListener) (Object) this;
            if (tracked.type() == TundraTrackedPayload.TROPICAL_TYPE) TropicalClientPrediction.receive(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.LAVA_SWIM_TYPE) LavaSwimClientPrediction.receive(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.GRASS_TYPE) GrassClientPrediction.receive(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.DREAM_TYPE) DreamClientPrediction.receive(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.NUMB_TYPE) NumbClientPrediction.receive(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.TIPSY_TYPE) TipsyClientPrediction.receive(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.CAPTAIN_TYPE) CaptainClientPrediction.receive(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.CAPTAIN_OFFER) CaptainClientPrediction.offer(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.REVERSE_GRAVITY_TYPE) ReverseGravityClientPrediction.receive(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.LIQUOR_MOTION_OFFER) MultiJumpClientPrediction.offer(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.OIL_PRESS) OilPressClient.receive(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.CHEF_APPEARANCE) ChefAppearanceClient.receive(listener, tracked.data());
            else if (tracked.type() == TundraTrackedPayload.GLASSWARE_TYPE) {
                byte[] body = tracked.data();
                kaleido$glasswareShapeEnabled = body != null && body.length == 1 && body[0] == 1;
            }
            else if (tracked.type() == TundraTrackedPayload.PAINTING_SHAPES) {
                byte[] body = tracked.data();
                kaleido$hasPaintingMask = true;
                kaleido$paintingMask = body != null && body.length == 1 && (body[0] & ~0x3f) == 0 ? body[0] : 0;
            }
            else if (tracked.type() == TundraTrackedPayload.WET_FLOOR_PAINTING) {
                byte[] body = tracked.data();
                if (!kaleido$hasPaintingMask) kaleido$paintingMask = body != null && body.length == 1 && body[0] == 1 ? 1 : 0;
            }
            else if (tracked.type() == TundraTrackedPayload.MULTI_JUMP_TYPE) MultiJumpClientPrediction.receive(listener, tracked.data());
            else TundraClientPrediction.receiveTracked(listener, tracked.data());
            ci.cancel();
        }
    }

    @Inject(method = "handleRemoveEntities", at = @At("RETURN"))
    private void kaleido$forget(ClientboundRemoveEntitiesPacket packet, CallbackInfo ci) {
        var listener = (ClientPacketListener) (Object) this;
        packet.entityIds().forEach((int id) -> {
            TundraClientPrediction.forget(listener, id);
            TropicalClientPrediction.forget(listener, id);
            LavaSwimClientPrediction.forget(listener, id);
            TipsyClientPrediction.forget(listener, id);
            GrassClientPrediction.forget(listener, id);
            DreamClientPrediction.forget(listener, id);
            CaptainClientPrediction.forget(listener, id);
            ReverseGravityClientPrediction.forget(listener, id);
            ChefAppearanceClient.forget(listener, id);
        });
    }
}
