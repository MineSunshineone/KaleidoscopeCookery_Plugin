package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.WetFloorPaintingConnection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class WetFloorPaintingShapeMixin {
    @Unique private static final VoxelShape kaleido$wetFloor = Block.box(1, 0, 1, 15, 1, 15);

    @Unique private boolean kaleido$isWetFloorPainting(BlockGetter level) {
        if (!(level instanceof ClientLevel)) return false;
        var state = (BlockState) (Object) this;
        if (!state.is(Blocks.IRON_TRAPDOOR) || state.getValue(TrapDoorBlock.HALF) != Half.BOTTOM
                || state.getValue(TrapDoorBlock.FACING) != Direction.EAST || state.getValue(TrapDoorBlock.OPEN)
                || !state.getValue(TrapDoorBlock.POWERED) || !state.getValue(TrapDoorBlock.WATERLOGGED)) return false;
        var client = Minecraft.getInstance();
        return client != null && level == client.level && client.getConnection() instanceof WetFloorPaintingConnection scope
                && scope.kaleido$wetFloorPainting();
    }

    @Inject(method = {
            "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;"
    }, at = @At("HEAD"), cancellable = true)
    private void kaleido$wetFloorShape(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        if (kaleido$isWetFloorPainting(level)) cir.setReturnValue(kaleido$wetFloor);
    }

    @Inject(method = {
            "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            "getBlockSupportShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;"
    }, at = @At("HEAD"), cancellable = true)
    private void kaleido$wetFloorCachedShape(BlockGetter level, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        if (kaleido$isWetFloorPainting(level)) cir.setReturnValue(kaleido$wetFloor);
    }

    @Inject(method = "isCollisionShapeFullBlock", at = @At("HEAD"), cancellable = true)
    private void kaleido$wetFloorNotFull(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (kaleido$isWetFloorPainting(level)) cir.setReturnValue(false);
    }

    @Inject(method = "isFaceSturdy(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/SupportType;)Z",
            at = @At("HEAD"), cancellable = true)
    private void kaleido$wetFloorSturdy(BlockGetter level, BlockPos pos, Direction direction, SupportType support, CallbackInfoReturnable<Boolean> cir) {
        if (kaleido$isWetFloorPainting(level)) cir.setReturnValue(support.isSupporting((BlockState) (Object) this, level, pos, direction));
    }

    @Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
    private void kaleido$wetFloorHardness(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (kaleido$isWetFloorPainting(level)) cir.setReturnValue(0.8F);
    }

    @Inject(method = "getDestroyProgress", at = @At("HEAD"), cancellable = true)
    private void kaleido$wetFloorProgress(Player player, BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (kaleido$isWetFloorPainting(level)) {
            // The source painting is untagged and does not require a tool. Keep the normal
            // player-side speed calculation (attributes, penalties and effects), not the iron tool bonus.
            cir.setReturnValue(player.getDestroySpeed(Blocks.STRUCTURE_VOID.defaultBlockState()) / 0.8F / 30.0F);
        }
    }
}
