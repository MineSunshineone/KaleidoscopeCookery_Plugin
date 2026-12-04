package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.ReverseGravityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
abstract class ReverseGravityRenderStateMixin implements ReverseGravityRenderState {
    @Unique private boolean kaleido$reverseGravity;

    @Override public boolean kaleido$reverseGravity() { return kaleido$reverseGravity; }
    @Override public void kaleido$reverseGravity(boolean active) { kaleido$reverseGravity = active; }
}
