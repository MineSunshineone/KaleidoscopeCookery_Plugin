package ict.minesunshineone.cookery.effect;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.proxy.minecraft.core.BlockPosProxy;
import net.momirealms.craftengine.proxy.minecraft.core.MutableBlockPosProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.state.StateHolderProxy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.entity.LivingEntity;

/** Resolve source tags from the current registries; cache only immutable vanilla lit states. */
public final class WarmthHeatSources {
    public enum Result { HOT, COLD, UNKNOWN }
    private static final NamespacedKey HEAT_TAG = new NamespacedKey("kaleidoscope_cookery", "warmth_heat_source_blocks");
    private static final Key CE_HEAT_TAG = Key.of(HEAT_TAG.toString());
    private final Set<Object> defaultHeatBlocks;
    private final Object lit;
    private final Map<Object, Boolean> vanillaLit = new ConcurrentHashMap<>();
    public WarmthHeatSources() {
        try {
            Class<?> blocks = Class.forName("net.minecraft.world.level.block.Blocks");
            Set<Object> heat = Collections.newSetFromMap(new IdentityHashMap<>());
            for (String name : List.of("FIRE", "SOUL_FIRE", "LAVA", "MAGMA_BLOCK")) heat.add(blocks.getField(name).get(null));
            defaultHeatBlocks = Collections.unmodifiableSet(heat);
            lit = Class.forName("net.minecraft.world.level.block.state.properties.BlockStateProperties").getField("LIT").get(null);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Warmth native properties changed", error); }
    }
    private static boolean nativeTagPresent() {
        // An explicitly empty tag is authoritative too. Only a stock installation without any
        // provider needs the four default source members.
        return Bukkit.getTag(Tag.REGISTRY_BLOCKS, HEAT_TAG, Material.class) != null;
    }
    public boolean isHeat(Object rawState) {
        return isHeat(rawState, nativeTagPresent());
    }
    private boolean isHeat(Object rawState, boolean nativeTagPresent) {
        var custom = BlockStateUtils.getOptionalCustomBlockState(rawState).orElse(null);
        if (custom != null && !custom.isEmpty()) {
            // Do not inherit the tag/lit value from a CE block's vanilla carrier.
            var property = custom.getProperty("lit");
            return property != null && Boolean.TRUE.equals(custom.get(property))
                    || custom.settings().tags().contains(CE_HEAT_TAG);
        }
        if (vanillaLit.computeIfAbsent(rawState, state -> StateHolderProxy.INSTANCE.hasProperty(state, lit)
                && Boolean.TRUE.equals(StateHolderProxy.INSTANCE.getValue(state, lit)))) return true;
        return nativeTagPresent ? BlockStateUtils.isTag(rawState, CE_HEAT_TAG)
                : defaultHeatBlocks.contains(BlockStateUtils.getBlockOwner(rawState));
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
        boolean tagPresent = nativeTagPresent();
        for (int dx = -2; dx <= 2; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -2; dz <= 2; dz++) {
            if (y + dy < minY || y + dy >= maxY) continue;
            int bit = (((x + dx) >> 4) - minX) * 2 + ((z + dz) >> 4) - minZ;
            if ((known & 1 << bit) == 0) continue;
            MutableBlockPosProxy.INSTANCE.setWithOffset(cursor, center, dx, dy, dz);
            if (isHeat(BlockGetterProxy.INSTANCE.getBlockState(level, cursor), tagPresent)) return Result.HOT;
        }
        return unknown ? Result.UNKNOWN : Result.COLD;
    }
}
