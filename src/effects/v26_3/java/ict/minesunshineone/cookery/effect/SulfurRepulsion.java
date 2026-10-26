package ict.minesunshineone.cookery.effect;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.lang.reflect.Method;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.util.BoundingBox;

/** Index committed targets, including silent native changes, instead of scanning living entities every pulse. */
public final class SulfurRepulsion implements AutoCloseable {
    private final Class<?> nativePhantom;
    private final Method setTarget;
    private final Map<UUID, UUID> targets = new ConcurrentHashMap<>();
    private final Map<UUID, Map<UUID, Phantom>> hunters = new ConcurrentHashMap<>();
    private volatile boolean closed;
    public SulfurRepulsion() {
        try {
            nativePhantom = Class.forName("net.minecraft.world.entity.monster.Phantom");
            setTarget = Class.forName("net.minecraft.world.entity.Mob").getMethod("setTarget", Class.forName("net.minecraft.world.entity.LivingEntity"), TargetReason.class);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native phantom target binding changed", error); }
    }
    public void nativeTarget(Object actor, Object target) {
        if (!closed && nativePhantom.isInstance(actor)) update((Phantom) EntityProxy.INSTANCE.getBukkitEntity(actor),
                target == null ? null : EntityProxy.INSTANCE.getUUID(target));
    }
    public void loaded(LivingEntity actor) {
        if (actor instanceof Phantom phantom && Bukkit.isOwnedByCurrentRegion(phantom)) {
            LivingEntity target = phantom.getTarget(); update(phantom, target == null ? null : target.getUniqueId());
        }
    }
    private void update(Phantom phantom, UUID target) {
        if (closed) return;
        UUID id = phantom.getUniqueId(), previous = target == null ? targets.remove(id) : targets.put(id, target);
        if (previous != null && !previous.equals(target)) hunters.computeIfPresent(previous, (key, group) -> {
            group.remove(id); return group.isEmpty() ? null : group;
        });
        if (target != null) hunters.compute(target, (key, group) -> {
            if (group == null) group = new ConcurrentHashMap<>(); group.put(id, phantom); return group;
        });
    }
    public void departed(LivingEntity actor) { if (actor instanceof Phantom phantom) update(phantom, null); }
    public void pulse(LivingEntity holder) {
        if (closed || !Bukkit.isOwnedByCurrentRegion(holder) || !holder.isValid()) return;
        var group = hunters.get(holder.getUniqueId()); if (group == null) return;
        var point = holder.getLocation(); int x = point.getBlockX(), y = point.getBlockY(), z = point.getBlockZ();
        var bounds = new BoundingBox(x - 8, y - 16, z - 8, x + 9, y + 17, z + 9);
        for (Phantom phantom : group.values()) {
            if (closed || !Bukkit.isOwnedByCurrentRegion(holder) || !holder.isValid()) return;
            // Native Folia targets must share the owning region; never read another region's mutable entity state.
            if (!Bukkit.isOwnedByCurrentRegion(phantom) || !phantom.isValid()) continue;
            LivingEntity target = phantom.getTarget();
            if (target != holder) { update(phantom, target == null ? null : target.getUniqueId()); continue; }
            if (phantom.getWorld() == holder.getWorld() && phantom.getBoundingBox().overlaps(bounds)) {
                // CraftMob.setTarget bypasses events in 26.3; use the native event-aware overload.
                try { setTarget.invoke(BukkitAdaptor.adapt(phantom).minecraftEntity(), null, TargetReason.FORGOT_TARGET); }
                catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot clear sulfur phantom target", error); }
            }
        }
    }
    @Override public void close() { closed = true; targets.clear(); hunters.clear(); }
}
