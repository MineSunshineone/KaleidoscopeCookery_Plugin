package ict.minesunshineone.cookery.effect;

import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.item.recipe.BukkitRecipeManager;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.*;

/** Native recipe lookup, with the ChineseFood block-budget override when that addon is enabled. */
public final class InstantSmelting implements Listener, AutoCloseable {
    private record Budget(LivingEntity actor,int remaining) { }
    private final ToIntFunction<LivingEntity> amplifier;
    private final BooleanSupplier chinesefood;
    private final Map<UUID,Budget> budgets=new ConcurrentHashMap<>();
    private final Map<UUID,LivingEntity> carriers=new ConcurrentHashMap<>();
    private volatile InstantSmeltingHooks hooks;
    private volatile boolean closed;
    private final Constructor<?> input,itemEntity;
    private final Method find,value,assemble,bukkitEntity;
    private final Object smelting;
    public InstantSmelting(JavaPlugin plugin,ToIntFunction<LivingEntity> amplifier,BooleanSupplier chinesefood){
        this.amplifier=amplifier;this.chinesefood=chinesefood;
        try{
            Class<?> stack=Class.forName("net.minecraft.world.item.ItemStack"),recipeInput=Class.forName("net.minecraft.world.item.crafting.RecipeInput"),type=Class.forName("net.minecraft.world.item.crafting.RecipeType");
            input=Class.forName("net.minecraft.world.item.crafting.SingleRecipeInput").getConstructor(stack);
            find=Class.forName("net.minecraft.world.item.crafting.RecipeManager").getMethod("getRecipeFor",type,recipeInput,Class.forName("net.minecraft.world.level.Level"));
            value=Class.forName("net.minecraft.world.item.crafting.RecipeHolder").getMethod("value");
            assemble=Class.forName("net.minecraft.world.item.crafting.Recipe").getMethod("assemble",recipeInput);
            itemEntity=Class.forName("net.minecraft.world.entity.item.ItemEntity").getConstructor(Class.forName("net.minecraft.world.level.Level"),double.class,double.class,double.class,stack);
            bukkitEntity=Class.forName("net.minecraft.world.entity.Entity").getMethod("getBukkitEntity");
            smelting=type.getField("SMELTING").get(null);
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Instant-smelting native recipe API changed",error);}
    }
    public void start(JavaPlugin plugin){synchronized(carriers){hooks=new InstantSmeltingHooks(this::nativeDrops);hooks.active(!carriers.isEmpty());}Bukkit.getPluginManager().registerEvents(this,plugin);}
    public void changed(LivingEntity actor,boolean active){if(actor instanceof Player)return;synchronized(carriers){if(closed)return;if(active)carriers.put(actor.getUniqueId(),actor);else carriers.remove(actor.getUniqueId(),actor);if(hooks!=null)hooks.active(!carriers.isEmpty());}}
    public void forget(LivingEntity actor){var before=budgets.get(actor.getUniqueId());if(before!=null&&before.actor==actor)budgets.remove(actor.getUniqueId(),before);changed(actor,false);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void click(PlayerInteractEvent event){
        if(closed||event.getAction()!=Action.LEFT_CLICK_BLOCK||!Bukkit.isOwnedByCurrentRegion(event.getPlayer()))return;
        var actor=event.getPlayer();int level=amplifier.applyAsInt(actor);
        if(level<0||!chinesefood.getAsBoolean()){forget(actor);return;}
        synchronized(carriers){if(!closed)budgets.put(actor.getUniqueId(),new Budget(actor,Math.multiplyExact(16,level+1)));}
    }
    @EventHandler public void quit(PlayerQuitEvent event){forget(event.getPlayer());}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void drops(BlockDropItemEvent event){
        if(closed)return;Player actor=event.getPlayer();
        if(!Bukkit.isOwnedByCurrentRegion(actor)||!Bukkit.isOwnedByCurrentRegion(event.getBlock()))return;
        int level=amplifier.applyAsInt(actor);if(level<0){forget(actor);return;}
        boolean override=chinesefood.getAsBoolean();int remaining=level+1;
        if(override){var budget=budgets.get(actor.getUniqueId());remaining=budget!=null&&budget.actor==actor?budget.remaining:Math.multiplyExact(16,level+1);}
        else if(!ore(event.getBlockState().getType()))return;
        if(remaining<=0)return;
        Map<org.bukkit.entity.Item,ItemStack> changes=new LinkedHashMap<>();List<org.bukkit.entity.Item> additional=new ArrayList<>();
        for(var entity:event.getItems()){
            if(!Bukkit.isOwnedByCurrentRegion(entity.getLocation()))continue;
            ItemStack before=entity.getItemStack();if(before.isEmpty())continue;
            ItemStack result=result(actor.getWorld(),before);if(result==null||result.isEmpty())continue;
            int count=override?before.getAmount():Math.min(remaining,before.getAmount());
            long total=(long)result.getAmount()*count;if(total<1||total>Integer.MAX_VALUE)continue;
            int first=(int)Math.min(total,result.getMaxStackSize());result.setAmount(first);changes.put(entity,result);
            for(long left=total-first;left>0;){int amount=(int)Math.min(left,result.getMaxStackSize());var extra=result.clone();extra.setAmount(amount);additional.add(copyDrop(entity,extra));left-=amount;}
            if(count<before.getAmount()){var remainder=before.clone();remainder.setAmount(before.getAmount()-count);additional.add(copyDrop(entity,remainder));}
            if(!override){remaining-=count;if(remaining<=0)break;}
        }
        synchronized(carriers){if(closed)return;changes.forEach(org.bukkit.entity.Item::setItemStack);event.getItems().addAll(additional);
            if(override&&!changes.isEmpty())budgets.put(actor.getUniqueId(),new Budget(actor,remaining-1));}
    }
    private ItemStack result(World world,ItemStack stack){
        try{
            var single=input.newInstance(ItemStackUtils.unwrap(stack));
            var recipe=(Optional<?>)find.invoke(BukkitRecipeManager.minecraftRecipeManager(),smelting,single,BukkitAdaptor.adapt(world).minecraftWorld());
            if(recipe.isEmpty())return null;
            return ItemStackUtils.getBukkitStack(assemble.invoke(value.invoke(recipe.get()),single)).clone();
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot assemble native instant-smelting recipe",error);}
    }
    @SuppressWarnings("unchecked") private List<?> nativeDrops(Object[] context){
        var original=(List<Object>)context[4];
        if(closed)return original;
        try{
            var entity=bukkitEntity.invoke(context[3]);
            if(!(entity instanceof LivingEntity actor)||actor instanceof Player||!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid()
                    ||carriers.get(actor.getUniqueId())!=actor||BukkitAdaptor.adapt(actor.getWorld()).minecraftWorld()!=context[1])return original;
            var pos=LocationUtils.fromBlockPos(context[2]);var at=new Location(actor.getWorld(),pos.x(),pos.y(),pos.z());
            if(!Bukkit.isOwnedByCurrentRegion(at)||!Boolean.TRUE.equals(actor.getWorld().getGameRuleValue(GameRule.DO_TILE_DROPS)))return original;
            int level=amplifier.applyAsInt(actor);if(level<0)return original;
            boolean override=chinesefood.getAsBoolean();int remaining=level+1;
            if(override){var budget=budgets.get(actor.getUniqueId());remaining=budget!=null&&budget.actor==actor?budget.remaining:16*(level+1);}
            else if(!ore(BlockStateUtils.fromBlockData(context[0]).getMaterial()))return original;
            if(remaining<=0)return original;
            var output=new ArrayList<Object>();boolean changed=false;
            for(Object raw:original){
                ItemStack before=ItemStackUtils.getBukkitStack(raw);ItemStack result=remaining>0&&!before.isEmpty()?result(actor.getWorld(),before):null;
                if(result==null||result.isEmpty()){output.add(raw);continue;}
                int count=override?before.getAmount():Math.min(remaining,before.getAmount());long total=(long)result.getAmount()*count;
                if(total<1||total>Integer.MAX_VALUE){output.add(raw);continue;}
                for(long left=total;left>0;){int amount=(int)Math.min(left,result.getMaxStackSize());var next=result.clone();next.setAmount(amount);output.add(ItemStackUtils.unwrap(next));left-=amount;}
                if(count<before.getAmount()){var remainder=before.clone();remainder.setAmount(before.getAmount()-count);output.add(ItemStackUtils.unwrap(remainder));}
                if(!override)remaining-=count;changed=true;
            }
            if(!changed)return original;
            synchronized(carriers){if(closed||carriers.get(actor.getUniqueId())!=actor)return original;
                if(override)budgets.put(actor.getUniqueId(),new Budget(actor,remaining-1));return output;}
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot convert native non-player smelting drops",error);}
    }
    private org.bukkit.entity.Item copyDrop(org.bukkit.entity.Item source,ItemStack stack){
        try{
            var at=source.getLocation();var item=(org.bukkit.entity.Item)bukkitEntity.invoke(itemEntity.newInstance(BukkitAdaptor.adapt(at.getWorld()).minecraftWorld(),at.getX(),at.getY(),at.getZ(),ItemStackUtils.unwrap(stack)));
            item.setVelocity(source.getVelocity());item.setPickupDelay(source.getPickupDelay());item.setOwner(source.getOwner());item.setThrower(source.getThrower());
            source.getPersistentDataContainer().copyTo(item.getPersistentDataContainer(),true);
            return item;
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot preserve split instant-smelting drops",error);}
    }
    private static boolean ore(Material material){
        Tag<Material> common=Bukkit.getTag(Tag.REGISTRY_BLOCKS,NamespacedKey.fromString("c:ores"),Material.class);
        return common!=null&&common.isTagged(material)||Tag.COAL_ORES.isTagged(material)||Tag.COPPER_ORES.isTagged(material)
                ||Tag.DIAMOND_ORES.isTagged(material)||Tag.EMERALD_ORES.isTagged(material)||Tag.GOLD_ORES.isTagged(material)
                ||Tag.IRON_ORES.isTagged(material)||Tag.LAPIS_ORES.isTagged(material)||Tag.REDSTONE_ORES.isTagged(material)
                ||material==Material.NETHER_QUARTZ_ORE||material==Material.ANCIENT_DEBRIS;
    }
    @Override public void close(){HandlerList.unregisterAll(this);InstantSmeltingHooks previous;synchronized(carriers){closed=true;previous=hooks;hooks=null;carriers.clear();budgets.clear();}if(previous!=null)previous.close();}
}
