package ict.minesunshineone.cookery.effect;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.core.block.DelegatingBlock;
import net.momirealms.craftengine.proxy.minecraft.core.BlockPosProxy;
import net.momirealms.craftengine.proxy.minecraft.core.MutableBlockPosProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.Vec3Proxy;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;

/** 1.21.1 randomTeleport's floor/collision rules, without moving the entity during the search. */
public final class DodgeLanding {
    private final Method solid, bounds, collision, liquid, broadcast, sound;
    private final Object cobweb, bamboo, teleportSound;
    private final Class<?> pathfinder;
    private final Map<Object, Boolean> vanillaFloor = new ConcurrentHashMap<>();
    public DodgeLanding() {
        try {
            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity"), level = Class.forName("net.minecraft.world.level.Level");
            Class<?> box = Class.forName("net.minecraft.world.phys.AABB");
            solid = Class.forName("net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase").getMethod("isSolid");
            bounds = entity.getDeclaredMethod("makeBoundingBox", Class.forName("net.minecraft.world.phys.Vec3")); bounds.setAccessible(true);
            collision = Class.forName("net.minecraft.world.level.CollisionGetter").getMethod("noCollision", entity, box);
            liquid = level.getMethod("containsAnyLiquid", box);
            broadcast = level.getMethod("broadcastEntityEvent", entity, byte.class);
            sound = entity.getMethod("playSound", Class.forName("net.minecraft.sounds.SoundEvent"), float.class, float.class);
            teleportSound = Class.forName("net.minecraft.sounds.SoundEvents").getField("ENDERMAN_TELEPORT").get(null);
            pathfinder = Class.forName("net.minecraft.world.entity.PathfinderMob");
            var blocks = Class.forName("net.minecraft.world.level.block.Blocks");
            cobweb = blocks.getField("COBWEB").get(null); bamboo = blocks.getField("BAMBOO_SAPLING").get(null);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Dodge landing API changed", error); }
    }
    private boolean floor(Object state) throws ReflectiveOperationException {
        Object block = BlockStateUtils.getBlockOwner(state);
        if (block == cobweb || block == bamboo) return false;
        if (block instanceof DelegatingBlock) return (boolean) solid.invoke(state);
        Boolean cached = vanillaFloor.get(state); if (cached != null) return cached;
        boolean value = (boolean) solid.invoke(state); vanillaFloor.putIfAbsent(state, value); return value;
    }
    private boolean known(LivingEntity actor, Location candidate) {
        if (!Bukkit.isOwnedByCurrentRegion(actor) || !actor.isValid() || actor.getWorld() != candidate.getWorld()) return false;
        try { candidate.checkFinite(); } catch (IllegalArgumentException invalid) { return false; }
        var world = candidate.getWorld();
        if (!world.getWorldBorder().isInside(candidate)) return false;
        var origin = actor.getLocation(); var box = actor.getBoundingBox();
        double dx = candidate.getX() - origin.getX(), dz = candidate.getZ() - origin.getZ();
        // Native block collision queries also inspect neighboring cells for shapes extending beyond their block.
        for (int cx = ((int) Math.floor(box.getMinX() + dx - 1)) >> 4; cx <= ((int) Math.floor(box.getMaxX() + dx + 1)) >> 4; cx++)
            for (int cz = ((int) Math.floor(box.getMinZ() + dz - 1)) >> 4; cz <= ((int) Math.floor(box.getMaxZ() + dz + 1)) >> 4; cz++)
                if (!world.isChunkLoaded(cx, cz) || !Bukkit.isOwnedByCurrentRegion(world, cx, cz)) return false;
        return true;
    }
    public boolean safe(LivingEntity actor, Location candidate) {
        if (!known(actor, candidate)) return false;
        try {
            Object level = BukkitAdaptor.adapt(candidate.getWorld()).minecraftWorld();
            Object rawActor = BukkitAdaptor.adapt(actor).minecraftEntity();
            Object rawBox = bounds.invoke(rawActor, Vec3Proxy.INSTANCE.newInstance(candidate.getX(), candidate.getY(), candidate.getZ()));
            return (boolean) collision.invoke(level, rawActor, rawBox) && !(boolean) liquid.invoke(level, rawBox);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot check dodge collision", error); }
    }
    public Location find(LivingEntity actor, Location candidate) {
        if (!known(actor, candidate)) return null;
        var world = candidate.getWorld();
        Object level = BukkitAdaptor.adapt(world).minecraftWorld();
        Object top = BlockPosProxy.INSTANCE.newInstance(candidate.getBlockX(), candidate.getBlockY(), candidate.getBlockZ());
        Object cursor = MutableBlockPosProxy.INSTANCE.newInstance();
        try {
            for (int y = candidate.getBlockY(); y > world.getMinHeight(); y--) {
                MutableBlockPosProxy.INSTANCE.setWithOffset(cursor, top, 0, y - candidate.getBlockY() - 1, 0);
                if (!floor(BlockGetterProxy.INSTANCE.getBlockState(level, cursor))) continue;
                var landing = candidate.clone(); landing.setY(candidate.getY() - (candidate.getBlockY() - y));
                return safe(actor, landing) ? landing : null;
            }
            return null;
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot check dodge landing", error); }
    }
    public void arrived(LivingEntity actor) {
        try {
            Object raw = BukkitAdaptor.adapt(actor).minecraftEntity();
            broadcast.invoke(BukkitAdaptor.adapt(actor.getWorld()).minecraftWorld(), raw, (byte) 46);
            if (pathfinder.isInstance(raw) && actor instanceof org.bukkit.entity.Mob mob) mob.getPathfinder().stopPathfinding();
            sound.invoke(raw, teleportSound, 1f, 1f);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot emit dodge arrival", error); }
    }
}
