package ict.minesunshineone.cookery.dish;

import net.kaleidoscope.cookery.util.InteractGuard;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.item.behavior.BlockItemBehavior;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.context.*;
import org.bukkit.*;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import java.util.List;

public final class SourceDishItemBehavior extends BlockItemBehavior {
    private final ThreadLocal<BlockPlaceContext> active = new ThreadLocal<>();
    private final Key item;
    private static final class Rejected extends RuntimeException { }
    public SourceDishItemBehavior(Key block, Key item) { super(block); this.item = item; }
    @Override public InteractionResult useOnBlock(UseOnContext context) {
        if (context.getPlayer() == null || !Bukkit.isOwnedByCurrentRegion((Player) context.getPlayer().platformPlayer())) return InteractionResult.FAIL;
        World world = (World) context.getLevel().platformWorld();
        for (var pos : new net.momirealms.craftengine.core.world.BlockPos[]{context.getClickedPos(), context.getClickedPos().relative(context.getClickedFace())})
            if (!Bukkit.isOwnedByCurrentRegion(new Location(world, pos.x(), pos.y(), pos.z()))) return InteractionResult.FAIL;
        return super.useOnBlock(context);
    }
    @Override public InteractionResult place(BlockPlaceContext context) {
        var pos = context.getClickedPos(); Location at = new Location((World) context.getLevel().platformWorld(), pos.x(), pos.y(), pos.z());
        if (!Bukkit.isOwnedByCurrentRegion(at) || context.getPlayer() == null) return InteractionResult.FAIL;
        Player player = (Player) context.getPlayer().platformPlayer();
        if (!Bukkit.isOwnedByCurrentRegion(player) || !player.isValid() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR
                || !InteractGuard.canPlace(player, at)) return InteractionResult.FAIL;
        var previous = active.get(); active.set(context);
        try { return super.place(context); }
        catch (Rejected rejected) { return InteractionResult.FAIL; }
        finally { if (previous == null) active.remove(); else active.set(previous); }
    }
    @Override protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state, Item item) {
        return state.with(state.<Integer>getProperty("bites"), 0).with(state.<Integer>getProperty("quality"), SourceDishQuality.read(item));
    }
    @Override protected boolean placeBlock(Location at, ImmutableBlockState state, List<BlockState> revert) {
        var context = active.get(); if (context == null) throw new IllegalStateException("Dish placement context missing");
        Player player = (Player) context.getPlayer().platformPlayer();
        var hand = context.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        if (!Bukkit.isOwnedByCurrentRegion(at) || !Bukkit.isOwnedByCurrentRegion(player) || !player.isValid() || player.isDead()
                || !context.getLevel().getBlock(context.getClickedPos()).canBeReplaced(context) || !InteractGuard.canPlace(player, at)
                || context.getItem().isEmpty() || !context.getItem().id().equals(item)
                || !player.getInventory().getItem(hand).equals(ItemStackUtils.getBukkitStack(context.getItem()))) throw new Rejected();
        try {
            if (!super.placeBlock(at, state, revert)) throw new Rejected();
            return true;
        } catch (RuntimeException failure) {
            if (CraftEngineBlocks.getCustomBlockState(at.getBlock()) == state) for (BlockState old : revert) old.update(true, false);
            throw failure;
        }
    }
}
