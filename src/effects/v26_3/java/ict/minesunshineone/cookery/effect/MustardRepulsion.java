package ict.minesunshineone.cookery.effect;

import com.destroystokyo.paper.entity.ai.*;
import java.lang.reflect.Constructor;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.*;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.bukkit.plugin.java.JavaPlugin;

/** Source AvoidEntityGoal, with a world-level empty-holder fast path and no separate AI timer. */
public final class MustardRepulsion implements AutoCloseable {
    public static final GoalKey<Creeper> KEY = GoalKey.of(Creeper.class, new NamespacedKey("kaleidoscope_chinesefood", "mustard_avoid"));
    private final JavaPlugin plugin;
    private final Constructor<?> avoid, paperGoal;
    private final Class<?> living;
    private record Carrier(UUID world, LivingEntity actor) { }
    private final Map<UUID, Carrier> carriers = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> worlds = new ConcurrentHashMap<>();
    private final Map<UUID, Binding> bindings = new ConcurrentHashMap<>();
    private volatile boolean closed;
    private record Binding(Creeper actor, Avoid goal) { }
    public MustardRepulsion(JavaPlugin plugin) {
        this.plugin = plugin;
        try {
            living = Class.forName("net.minecraft.world.entity.LivingEntity");
            avoid = Class.forName("net.minecraft.world.entity.ai.goal.AvoidEntityGoal").getConstructor(
                    Class.forName("net.minecraft.world.entity.PathfinderMob"), Class.class, float.class, double.class, double.class, Predicate.class);
            paperGoal = Class.forName("com.destroystokyo.paper.entity.ai.PaperGoal").getConstructor(Class.forName("net.minecraft.world.entity.ai.goal.Goal"));
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native mustard avoidance API changed", error); }
    }
    public void carrier(LivingEntity actor, boolean active) {
        if (closed) return;
        if (active && !Bukkit.isOwnedByCurrentRegion(actor)) {
            throw new IllegalStateException("Mustard world membership requires the entity region");
        }
        UUID id = actor.getUniqueId(), world = active ? actor.getWorld().getUID() : null;
        Carrier old = active ? carriers.put(id, new Carrier(world, actor)) : carriers.remove(id);
        if (old != null && !old.world.equals(world)) worlds.computeIfPresent(old.world, (key, ids) -> { ids.remove(id); return ids.isEmpty() ? null : ids; });
        if (world != null) worlds.compute(world, (key, ids) -> {
            if (ids == null) ids = ConcurrentHashMap.newKeySet(); ids.add(id); return ids;
        });
    }
    public void departed(LivingEntity actor) {
        carrier(actor, false);
        if (actor instanceof Creeper) bindings.remove(actor.getUniqueId());
    }
    @SuppressWarnings("unchecked")
    public void install(LivingEntity entity) {
        if (closed || !(entity instanceof Creeper creeper) || !Bukkit.isOwnedByCurrentRegion(creeper)) return;
        try {
            // The key belongs only to this addon; vanilla cat/ocelot avoidance goals remain untouched.
            Bukkit.getMobGoals().removeGoal(creeper, KEY);
            Object nativeGoal = avoid.newInstance(BukkitAdaptor.adapt(creeper).minecraftEntity(), living, 6f, 1d, 1.2d,
                    (Predicate<Object>) target -> carriers.containsKey(EntityProxy.INSTANCE.getUUID(target)));
            Goal<Creeper> delegate = (Goal<Creeper>) paperGoal.newInstance(nativeGoal);
            Avoid goal = new Avoid(creeper, delegate);
            Bukkit.getMobGoals().addGoal(creeper, 3, goal);
            bindings.put(creeper.getUniqueId(), new Binding(creeper, goal));
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot install native mustard avoidance", error); }
    }
    private final class Avoid implements Goal<Creeper> {
        private final Creeper actor;
        private final Goal<Creeper> delegate;
        private boolean running;
        Avoid(Creeper actor, Goal<Creeper> delegate) { this.actor = actor; this.delegate = delegate; }
        @Override public boolean shouldActivate() {
            if (closed || !plugin.isEnabled()) return false;
            var world = actor.getWorld(); var holders = worlds.get(world.getUID());
            if (holders == null) return false;
            var bounds = actor.getBoundingBox().expand(6, 3, 6);
            boolean nearby = false;
            for (UUID id : holders) {
                Carrier holder = carriers.get(id);
                if (holder != null && holder.actor != actor && Bukkit.isOwnedByCurrentRegion(holder.actor)
                        && holder.actor.isValid() && holder.actor.getWorld() == world && holder.actor.getBoundingBox().overlaps(bounds)) {
                    nearby = true; break;
                }
            }
            if (!nearby) return false;
            boolean ready = delegate.shouldActivate();
            return !closed && plugin.isEnabled() && ready;
        }
        // The original goal follows its existing path even if the smell expires while it is running.
        @Override public boolean shouldStayActive() { return !closed && plugin.isEnabled() && delegate.shouldStayActive(); }
        @Override public void start() { if (!closed && plugin.isEnabled()) { running = true; delegate.start(); } }
        @Override public void stop() {
            boolean active = running; running = false; delegate.stop();
            if (closed && active) actor.getPathfinder().stopPathfinding();
        }
        @Override public void tick() { if (!closed && plugin.isEnabled()) delegate.tick(); }
        @Override public GoalKey<Creeper> getKey() { return KEY; }
        @Override public EnumSet<GoalType> getTypes() { return delegate.getTypes(); }
    }
    @Override public void close() {
        closed = true; carriers.clear(); worlds.clear();
        var schedulerOwner = Bukkit.getPluginManager().getPlugin("CraftEngine");
        for (Binding binding : List.copyOf(bindings.values())) {
            Runnable remove = () -> {
                if (!binding.actor.isValid()) return;
                boolean running = binding.goal.running;
                Bukkit.getMobGoals().removeGoal(binding.actor, binding.goal);
                if (running) binding.actor.getPathfinder().stopPathfinding();
            };
            if (Bukkit.isOwnedByCurrentRegion(binding.actor)) remove.run();
            else if (schedulerOwner != null && schedulerOwner.isEnabled()) binding.actor.getScheduler().run(schedulerOwner, task -> remove.run(), null);
        }
        bindings.clear();
    }
}
