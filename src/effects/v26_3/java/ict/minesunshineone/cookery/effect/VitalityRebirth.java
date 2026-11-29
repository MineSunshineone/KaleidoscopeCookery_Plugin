package ict.minesunshineone.cookery.effect;

import net.momirealms.craftengine.proxy.bukkit.craftbukkit.entity.CraftEntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/** Source vitality uses the causing living attacker, not only a direct player killer. */
public final class VitalityRebirth implements Listener,AutoCloseable {
    private final Predicate<UUID> active;
    private final Predicate<LivingEntity> villager;
    private final Class<?> ageable;
    private volatile boolean closed;
    public VitalityRebirth(Predicate<UUID> active){this(active,new NativeWorldRoll());}
    /** Deterministic test seam for existing source-outcome fixtures. */
    public VitalityRebirth(Predicate<UUID> active,BooleanSupplier villager){this(active,victim->villager.getAsBoolean());}
    private VitalityRebirth(Predicate<UUID> active,Predicate<LivingEntity> villager){
        this.active=active;this.villager=villager;
        try{ageable=Class.forName("net.minecraft.world.entity.AgeableMob");}
        catch(ClassNotFoundException error){throw new IllegalStateException("Native vitality ageable type changed",error);}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void death(EntityDeathEvent event){
        LivingEntity victim=event.getEntity();
        LivingEntity attacker=ict.minesunshineone.addons.util.RangedActors.attacker(event.getDamageSource());
        if(closed||!Bukkit.isOwnedByCurrentRegion(victim)||attacker==null
                ||!active.test(attacker.getUniqueId()))return;
        EntityType type=victim.getType();
        if(ageable.isInstance(CraftEntityProxy.INSTANCE.getEntity(victim))&&victim instanceof Ageable growing){if(!growing.isAdult())return;}
        else if(victim instanceof Zombie zombie){if(!zombie.isAdult())return;if(villager.test(victim))type=EntityType.VILLAGER;}
        else return;
        var entityClass=type.getEntityClass();if(closed||entityClass==null||!LivingEntity.class.isAssignableFrom(entityClass))return;
        var at=victim.getLocation();Location position=new Location(at.getWorld(),at.getX(),at.getY(),at.getZ());
        @SuppressWarnings("unchecked") Class<? extends LivingEntity> childClass=(Class<? extends LivingEntity>)entityClass;
        var child=at.getWorld().spawn(position,childClass,CreatureSpawnEvent.SpawnReason.CUSTOM,false,baby->{if(baby instanceof Ageable growing)growing.setBaby();});
        if(closed&&Bukkit.isOwnedByCurrentRegion(child))child.remove();
    }
    /** The source rolls the victim's native world for the adult-zombie village branch. */
    private static final class NativeWorldRoll implements Predicate<LivingEntity> {
        private final MethodHandle level, random, nextInt;
        NativeWorldRoll(){
            try{
                var lookup=MethodHandles.publicLookup();
                var entity=Class.forName("net.minecraft.world.entity.Entity");
                var world=Class.forName("net.minecraft.world.level.Level");
                var randomSource=Class.forName("net.minecraft.util.RandomSource");
                var objectGetter=MethodType.methodType(Object.class,Object.class);
                level=lookup.findVirtual(entity,"level",MethodType.methodType(world)).asType(objectGetter);
                random=lookup.findVirtual(world,"getRandom",MethodType.methodType(randomSource)).asType(objectGetter);
                nextInt=lookup.findVirtual(randomSource,"nextInt",MethodType.methodType(int.class,int.class))
                        .asType(MethodType.methodType(int.class,Object.class,int.class));
            }catch(ReflectiveOperationException error){throw new IllegalStateException("Vitality native world RNG changed",error);}
        }
        @Override public boolean test(LivingEntity victim){
            try{
                Object raw=CraftEntityProxy.INSTANCE.getEntity(victim);
                Object world=level.invokeExact(raw);
                Object source=random.invokeExact(world);
                return (int)nextInt.invokeExact(source,20)==0;
            }catch(Error error){throw error;}catch(Throwable error){throw new IllegalStateException("Cannot roll native Vitality branch",error);}
        }
    }
    @Override public void close(){closed=true;HandlerList.unregisterAll(this);}
}
