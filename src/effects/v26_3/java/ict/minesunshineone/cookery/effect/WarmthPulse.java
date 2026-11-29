package ict.minesunshineone.cookery.effect;

import net.momirealms.craftengine.proxy.bukkit.craftbukkit.entity.CraftEntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** The source uses the living actor's RNG and vanilla float healing, not a parallel Bukkit heal transaction. */
final class WarmthPulse {
    private final MethodHandle health, maximum, heal, level, dimension, random, nextInt;
    private final Object nether;

    WarmthPulse() {
        try {
            var lookup = MethodHandles.publicLookup();
            var living = Class.forName("net.minecraft.world.entity.LivingEntity");
            var entity = Class.forName("net.minecraft.world.entity.Entity");
            var world = Class.forName("net.minecraft.world.level.Level");
            var dimensionKey = Class.forName("net.minecraft.resources.ResourceKey");
            var randomSource = Class.forName("net.minecraft.util.RandomSource");
            health = lookup.findVirtual(living, "getHealth", MethodType.methodType(float.class))
                    .asType(MethodType.methodType(float.class, Object.class));
            maximum = lookup.findVirtual(living, "getMaxHealth", MethodType.methodType(float.class))
                    .asType(MethodType.methodType(float.class, Object.class));
            heal = lookup.findVirtual(living, "heal", MethodType.methodType(void.class, float.class))
                    .asType(MethodType.methodType(void.class, Object.class, float.class));
            level = lookup.findVirtual(entity, "level", MethodType.methodType(world))
                    .asType(MethodType.methodType(Object.class, Object.class));
            dimension = lookup.findVirtual(world, "dimension", MethodType.methodType(dimensionKey))
                    .asType(MethodType.methodType(Object.class, Object.class));
            random = lookup.findVirtual(entity, "getRandom", MethodType.methodType(randomSource))
                    .asType(MethodType.methodType(Object.class, Object.class));
            nextInt = lookup.findVirtual(randomSource, "nextInt", MethodType.methodType(int.class, int.class))
                    .asType(MethodType.methodType(int.class, Object.class, int.class));
            nether = world.getField("NETHER").get(null);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Warmth native bindings changed", error);
        }
    }

    void tick(LivingEntity actor, WarmthHeatSources sources) {
        if (!Bukkit.isOwnedByCurrentRegion(actor)) return;
        try {
            Object nativeActor = CraftEntityProxy.INSTANCE.getEntity(actor);
            if ((float)health.invokeExact(nativeActor) >= (float)maximum.invokeExact(nativeActor)) return;
            switch (sources.nearby(actor)) {
                case HOT -> heal.invokeExact(nativeActor, 1f);
                case COLD -> {
                    Object world = level.invokeExact(nativeActor);
                    Object actualDimension = dimension.invokeExact(world);
                    if (nether.equals(actualDimension)) {
                        Object source = random.invokeExact(nativeActor);
                        if ((int)nextInt.invokeExact(source, 4) == 0) heal.invokeExact(nativeActor, .5f);
                    }
                }
                case UNKNOWN -> { /* A foreign/unloaded chunk is not evidence of an absent heat source. */ }
            }
        } catch (Error error) {
            throw error;
        } catch (Throwable error) {
            throw new IllegalStateException("Could not apply native Warmth pulse", error);
        }
    }
}
