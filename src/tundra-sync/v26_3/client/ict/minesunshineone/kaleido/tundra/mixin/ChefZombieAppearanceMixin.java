package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.ChefAppearanceClient;
import net.minecraft.client.renderer.entity.ZombieVillagerRenderer;
import net.minecraft.client.renderer.entity.state.ZombieVillagerRenderState;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ZombieVillagerRenderer.class)
abstract class ChefZombieAppearanceMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;Lnet/minecraft/client/renderer/entity/state/ZombieVillagerRenderState;F)V",
            at = @At("RETURN"))
    private void kaleido$skin(ZombieVillager entity, ZombieVillagerRenderState state, float delta, CallbackInfo ci) {
        state.villagerData = ChefAppearanceClient.skin(entity, state.villagerData, true);
    }
}
