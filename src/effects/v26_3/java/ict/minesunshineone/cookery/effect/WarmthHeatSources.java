package ict.minesunshineone.cookery.effect;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.proxy.minecraft.core.BlockPosProxy;
import net.momirealms.craftengine.proxy.minecraft.core.MutableBlockPosProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.state.StateHolderProxy;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;

/** Cache immutable vanilla state classifications, never nearby results or reloadable CE definitions. */
public final class WarmthHeatSources {
    public enum Result { HOT, COLD, UNKNOWN }
    private final Set<Object> heatBlocks;
    private final Object lit;
    private final Map<Object, Boolean> vanillaStates = new ConcurrentHashMap<>();
    public WarmthHeatSources() {
        try {
            Class<?> blocks = Class.forName("net.minecraft.world.level.block.Blocks");
            Set<Object> heat = Collections.newSetFromMap(new IdentityHashMap<>());
            for (String name : List.of("FIRE", "SOUL_FIRE", "LAVA", "MAGMA_BLOCK")) heat.add(blocks.getField(name).get(null));
            heatBlocks = Collections.unmodifiableSet(heat);
            lit = Class.forName("net.minecraft.world.level.block.state.properties.BlockStateProperties").getField("LIT").get(null);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Warmth native properties changed", error); }
    }
    public boolean isHeat(Object rawState) {
        var custom = BlockStateUtils.getOptionalCustomBlockState(rawState).orElse(null);
        if (custom != null && !custom.isEmpty()) {
            var property = custom.getProperty("lit");
            return property != null && Boolean.TRUE.equals(custom.get(property));
        }
        Boolean cached = vanillaStates.get(rawState);
        if (cached != null) return cached;
        boolean hot = heatBlocks.contains(BlockStateUtils.getBlockOwner(rawState))
                || StateHolderProxy.INSTANCE.hasProperty(rawState, lit) && Boolean.TRUE.equals(StateHolderProxy.INSTANCE.getValue(rawState, lit));
        vanillaStates.putIfAbsent(rawState, hot);
        return hot;
    }
    public Result nearby(LivingEntity actor) {
        if (!Bukkit.isOwnedByCurrentRegion(actor)) return Result.UNKNOWN;
        var at = actor.getLocation(); var world = at.getWorld();
        int x = at.getBlockX(), y = at.getBlockY(), z = at.getBlockZ();
        int minX = (x - 2) >> 4, minZ = (z - 2) >> 4, known = 0;
        boolean unknown = false;
        for (int cx = minX; cx <= (x + 2) >> 4; cx++) for (int cz = minZ; cz <= (z + 2) >> 4; cz++) {
            if (world.isChunkLoaded(cx, cz) && Bukkit.isOwnedByCurrentRegion(world, cx, cz)) known |= 1 << ((cx - minX) * 2 + cz - minZ);
            else unknown = true;
        }
        Object level = BukkitAdaptor.adapt(world).minecraftWorld();
        Object center = BlockPosProxy.INSTANCE.newInstance(x, y, z), cursor = MutableBlockPosProxy.INSTANCE.newInstance();
        int minY = world.getMinHeight(), maxY = world.getMaxHeight();
        for (int dx = -2; dx <= 2; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -2; dz <= 2; dz++) {
            if (y + dy < minY || y + dy >= maxY) continue;
            int bit = (((x + dx) >> 4) - minX) * 2 + ((z + dz) >> 4) - minZ;
            if ((known & 1 << bit) == 0) continue;
            MutableBlockPosProxy.INSTANCE.setWithOffset(cursor, center, dx, dy, dz);
            if (isHeat(BlockGetterProxy.INSTANCE.getBlockState(level, cursor))) return Result.HOT;
        }
        return unknown ? Result.UNKNOWN : Result.COLD;
    }
}
