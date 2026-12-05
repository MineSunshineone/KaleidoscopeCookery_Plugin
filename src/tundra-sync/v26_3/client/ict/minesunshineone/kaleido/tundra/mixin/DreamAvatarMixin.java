package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.DreamClientPrediction;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class DreamAvatarMixin {
    @Inject(method="extractEntity",at=@At("RETURN"))
    private void kaleido$dreamRotateAsSwim(Entity actor,float partial,CallbackInfoReturnable<EntityRenderState> ci){
        if(ci.getReturnValue() instanceof AvatarRenderState avatar&&DreamClientPrediction.active(actor))avatar.isInWater=true;
    }
}
