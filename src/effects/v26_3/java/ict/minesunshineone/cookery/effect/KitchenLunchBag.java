package ict.minesunshineone.cookery.effect;

import net.kaleidoscope.cookery.item.LunchBagContents;
import net.kaleidoscope.cookery.api.KaleidoscopeAdvancements;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.item.Item;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.UUID;

/** Version-specific native consumption retains every item's own effects and remainder handling. */
final class KitchenLunchBag {
    private final Method finish,level,handle;
    private final ThreadLocal<HashSet<UUID>> active=ThreadLocal.withInitial(HashSet::new);
    KitchenLunchBag() {
        try {
            finish=Class.forName("net.minecraft.world.item.ItemStack").getMethod("finishUsingItem",Class.forName("net.minecraft.world.level.Level"),Class.forName("net.minecraft.world.entity.LivingEntity"));
            level=Class.forName("net.minecraft.world.entity.Entity").getMethod("level");
            handle=Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer").getMethod("getHandle");
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Native lunch bag API unavailable",error);}
    }
    boolean active(Player player){var actors=active.get();boolean result=actors.contains(player.getUniqueId());if(actors.isEmpty())active.remove();return result;}
    ItemStack consume(LivingEntity entity,ItemStack stack) {
        Item bag=ItemStackUtils.wrap(stack);
        if(!LunchBagContents.isEatingForm(bag))return null;
        if(!(entity instanceof Player player)||!Bukkit.isOwnedByCurrentRegion(player)||!player.isValid()||player.isDead())return stack;
        HashSet<UUID> executing=active.get();if(!executing.add(player.getUniqueId()))return stack;
        EquipmentSlot hand=player.getActiveItemHand();
        boolean consumed=false;
        try {
            var contents=LunchBagContents.read(bag);
            if(contents.size()>LunchBagContents.MAX_SLOTS||contents.stream().anyMatch(item->item.count()>item.maxStackSize()))return ItemStackUtils.getBukkitStack(LunchBagContents.toBagForm(bag));
            for(Item stored:contents) {
                if(!LunchBagContents.canAdd(stored)||!LunchBagContents.canConsume(stored))continue;
                // Source consumes foods until full, then still consumes all drinkable potions.
                while(!stored.isEmpty()&&(!ItemStackUtils.getBukkitStack(stored).hasData(DataComponentTypes.FOOD)||player.getFoodLevel()<20)) {
                    if(!Bukkit.isOwnedByCurrentRegion(player)||!player.isValid()||player.isDead())return ItemStackUtils.getBukkitStack(LunchBagContents.toBagForm(bag));
                    Item one=stored.copyWithCount(1);ItemStack before=player.getInventory().getItem(hand).clone();
                    var event=new PlayerItemConsumeEvent(player,ItemStackUtils.getBukkitStack(one),hand);Bukkit.getPluginManager().callEvent(event);
                    if(!Bukkit.isOwnedByCurrentRegion(player)||!player.isValid()||player.isDead())return ItemStackUtils.getBukkitStack(LunchBagContents.toBagForm(bag));
                    if(!before.equals(player.getInventory().getItem(hand)))return player.getInventory().getItem(hand);
                    if(event.isCancelled())break;
                    stored.shrink(1);LunchBagContents.write(bag,contents);
                    player.getInventory().setItem(hand,ItemStackUtils.getBukkitStack(bag));
                    Object raw=ItemStackUtils.unwrap(event.getItem().asOne()),nativePlayer=handle.invoke(player);
                    Object result=finish.invoke(raw,level.invoke(nativePlayer),nativePlayer);
                    if(!Bukkit.isOwnedByCurrentRegion(player)||!player.isValid())return ItemStackUtils.getBukkitStack(LunchBagContents.toBagForm(bag));
                    ItemStack remainder=event.getReplacement()!=null?event.getReplacement():ItemStackUtils.getBukkitStack(result);
                    if((remainder==null||remainder.isEmpty())&&event.getReplacement()==null) {
                        var carrier=net.kaleidoscope.cookery.recipe.DishCarriers.of(ItemStackUtils.wrap(event.getItem()).id());
                        if(carrier!=null){var built=Item.byId(carrier);if(built!=null)remainder=ItemStackUtils.getBukkitStack(built.copyWithCount(1));}
                    }
                    if(remainder!=null&&!remainder.isEmpty()&&player.getGameMode()!=GameMode.CREATIVE)give(player,remainder,hand);
                    consumed=true;
                }
            }
            if(consumed)KaleidoscopeAdvancements.recordEvent(player,"use_transmutation_lunch_bag");
            return ItemStackUtils.getBukkitStack(LunchBagContents.toBagForm(bag));
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Native lunch bag consumption failed",error);}
        finally{executing.remove(player.getUniqueId());if(executing.isEmpty())active.remove();}
    }
    private static void give(Player player,ItemStack value,EquipmentSlot hand) {
        // The active hand is still replaced by completeUsingItem after this method returns.
        ItemStack remaining=value.clone();int reserved=hand==EquipmentSlot.HAND?player.getInventory().getHeldItemSlot():-1;
        for(int slot=0;slot<36&&remaining.getAmount()>0;slot++)if(slot!=reserved) {
            ItemStack current=player.getInventory().getItem(slot);
            if(current!=null&&current.isSimilar(remaining)) {
                int moved=Math.min(remaining.getAmount(),Math.max(0,Math.min(current.getMaxStackSize(),player.getInventory().getMaxStackSize())-current.getAmount()));
                if(moved>0){current.setAmount(current.getAmount()+moved);player.getInventory().setItem(slot,current);remaining.setAmount(remaining.getAmount()-moved);}
            }
        }
        for(int slot=0;slot<36&&remaining.getAmount()>0;slot++)if(slot!=reserved) {
            ItemStack current=player.getInventory().getItem(slot);
            if(current==null||current.isEmpty()){player.getInventory().setItem(slot,remaining);return;}
        }
        if(remaining.getAmount()>0)player.getWorld().dropItemNaturally(player.getLocation(),remaining);
    }
}
