package ict.minesunshineone.cookery.effect;

import net.momirealms.craftengine.proxy.bukkit.craftbukkit.entity.CraftEntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/** Source vitality uses the causing living attacker, not only a direct player killer. */
public final class VitalityRebirth implements Listener,AutoCloseable {
    private final Predicate<UUID> active;
    private final BooleanSupplier villager;
    private final Class<?> ageable;
    private volatile boolean closed;
    public VitalityRebirth(Predicate<UUID> active,BooleanSupplier villager){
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
        else if(victim instanceof Zombie zombie){if(!zombie.isAdult())return;if(villager.getAsBoolean())type=EntityType.VILLAGER;}
        else return;
        var entityClass=type.getEntityClass();if(closed||entityClass==null||!LivingEntity.class.isAssignableFrom(entityClass))return;
        var at=victim.getLocation();Location position=new Location(at.getWorld(),at.getX(),at.getY(),at.getZ());
        @SuppressWarnings("unchecked") Class<? extends LivingEntity> childClass=(Class<? extends LivingEntity>)entityClass;
        var child=at.getWorld().spawn(position,childClass,CreatureSpawnEvent.SpawnReason.CUSTOM,false,baby->{if(baby instanceof Ageable growing)growing.setBaby();});
        if(closed&&Bukkit.isOwnedByCurrentRegion(child))child.remove();
    }
    @Override public void close(){closed=true;HandlerList.unregisterAll(this);}
}
