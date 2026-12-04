package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.GlasswareShapeConnection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class GlasswareShapeMixin {
    @Unique private static final ResourceKey<Block> kaleido$carrier =
            ResourceKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("oxidized_cut_copper_slab"));
    @Unique private static final VoxelShape kaleido$glassware = Block.box(4, 0, 4, 12, 10, 12);

    @Unique private boolean kaleido$isGlassware(BlockGetter level) {
        if (!(level instanceof ClientLevel)) return false;
        var state = (BlockState) (Object) this;
        if (!(state.getBlock() instanceof SlabBlock) || state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE || !state.is(kaleido$carrier)) return false;
        var client = Minecraft.getInstance();
        return client != null && level == client.level && client.getConnection() instanceof GlasswareShapeConnection scope
                && scope.kaleido$glasswareShape();
    }

    @Inject(method = {
            "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;"
    }, at = @At("HEAD"), cancellable = true)
    private void kaleido$glasswareShape(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        if (kaleido$isGlassware(level)) cir.setReturnValue(kaleido$glassware);
    }

    @Inject(method = {
            "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            "getBlockSupportShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;"
    }, at = @At("HEAD"), cancellable = true)
    private void kaleido$glasswareCachedShape(BlockGetter level, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        if (kaleido$isGlassware(level)) cir.setReturnValue(kaleido$glassware);
    }

    @Inject(method = "isCollisionShapeFullBlock", at = @At("HEAD"), cancellable = true)
    private void kaleido$glasswareNotFull(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (kaleido$isGlassware(level)) cir.setReturnValue(false);
    }
}
