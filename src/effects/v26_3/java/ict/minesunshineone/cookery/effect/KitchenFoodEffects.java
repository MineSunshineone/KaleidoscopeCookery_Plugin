package ict.minesunshineone.cookery.effect;

import ict.minesunshineone.cookery.dish.SourceDishQuality;
import ict.minesunshineone.addons.effect.FoodPreservation;
import net.kaleidoscope.cookery.recipe.DishQuality;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.config.*;
import net.momirealms.craftengine.core.plugin.config.lifecycle.*;
import net.momirealms.craftengine.core.util.Key;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import java.util.concurrent.ThreadLocalRandom;

/** Source defaults are CE data; successful native consumption applies one current immutable profile. */
public final class KitchenFoodEffects extends IdSectionConfigParser {
    private record Effect(String id,PotionEffectType vanilla,int duration,int amplifier,double probability) { }
    private record Profile(List<Effect> effects,List<String> declared,List<Effect> placed,List<String> placedDeclared,List<Key> extraLoot,int magicDamage,boolean clearHarmful,boolean quality) { }
    private static final org.bukkit.damage.DamageSource MAGIC=org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MAGIC).build();
    private final JavaPlugin plugin;private final KitchenEffects effects;
    private final LoadingStage stage=new LoadingStage("Kitchen source food effects");
    private final Map<String,Profile> pending=new LinkedHashMap<>();
    private volatile Map<String,Profile> profiles=Map.of();private boolean failed;
    public KitchenFoodEffects(JavaPlugin plugin,KitchenEffects effects){this.plugin=plugin;this.effects=effects;}
    @Override public Key type(){return Key.of("kaleidoscopecookery:source_food_effects");}
    @Override public String[] sectionId(){return new String[]{type().asString()};}
    @Override public LoadingStage loadingStage(){return stage;}
    @Override public List<LoadingStage> dependencies(){return List.of(LoadingStages.ITEM);}
    @Override public int count(){return pending.size();}
    @Override public void preProcess(){pending.clear();clearIdToPath();failed=false;}
    @Override public void setErrorHandler(Consumer<ResourceException> handler){super.setErrorHandler(error->{failed=true;handler.accept(error);});}
    @Override protected void parseSection(Pack pack,Path path,Key id,ConfigSection section){
        List<Effect> values=section.get("effects")==null
                ? List.of(effect(section.getNonNullIdentifier("effect").asString(),section))
                : section.getList("effects",value->{var data=value.getAsSection();return effect(data.getNonNullIdentifier("id").asString(),data);});
        int damage=section.getInt("magic_damage",0);
        boolean clear=section.getBoolean("clear_harmful",false);
        if(damage<0||damage>100||values.size()>128||values.isEmpty()&&section.get("placed_food")==null&&damage==0&&!clear)throw new IllegalArgumentException("Invalid Kitchen food effect count: "+id);
        var placed=section.getList("placed_effects",value->{var data=value.getAsSection();return effect(data.getNonNullIdentifier("id").asString(),data);});
        if(placed.size()>128)throw new IllegalArgumentException("Invalid Kitchen placed food effect count: "+id);
        var extra=section.getStringList("extra_loot").stream().map(Key::of).toList();
        if(extra.size()>128||extra.stream().anyMatch(key->net.momirealms.craftengine.core.item.Item.byId(key)==null))throw new IllegalArgumentException("Invalid Kitchen extra loot: "+id);
        pending.put(id.asString(),new Profile(List.copyOf(values),values.stream().map(Effect::id).toList(),List.copyOf(placed),placed.stream().map(Effect::id).toList(),extra,damage,clear,section.getBoolean("quality",false)));
    }
    private Effect effect(String id,ConfigSection data){
        int duration=data.getInt("duration",0),amplifier=data.getInt("amplifier",0);double probability=data.getDouble("probability",1);
        PotionEffectType vanilla=id.startsWith("minecraft:")?Registry.EFFECT.get(NamespacedKey.fromString(id)):null;
        if((vanilla==null&&!effects.supportedIds().contains(id))||duration<1||amplifier<0||amplifier>255||!Double.isFinite(probability)||probability<0||probability>1)
            throw new IllegalArgumentException("Invalid Kitchen food effect profile: "+id);
        return new Effect(id,vanilla,duration,amplifier,probability);
    }
    @Override public void postProcess(){if(!failed)profiles=Map.copyOf(pending);else plugin.getLogger().warning("Kitchen food effects reload failed; retaining previous snapshot");}
    public void consume(LivingEntity actor,ItemStack food){
        var item=ItemStackUtils.wrap(food);var profile=profiles.get(item.id().asString());if(profile==null)return;
        if(profile.clearHarmful)clearHarmful(actor);
        if(!food.hasData(DataComponentTypes.FOOD))return;
        giveExtras(actor,profile.extraLoot);
        apply(actor,item,profile.effects,profile.quality);
    }
    @SuppressWarnings("unchecked") private static void clearHarmful(LivingEntity actor){
        if(!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid())return;
        for(var effect:actor.getActivePotionEffects())if(effect.getType().getEffectCategory()==PotionEffectType.Category.HARMFUL)actor.removePotionEffect(effect.getType());
        for(var owner:Bukkit.getPluginManager().getPlugins())if(owner.isEnabled()&&owner.getName().startsWith("Kaleidoscope"))try{
            var callback=owner.getClass().getMethod("ictEffectDurations").invoke(owner);
            if(callback instanceof java.util.function.Function<?,?> query)for(String id:((java.util.function.Function<LivingEntity,Map<String,Integer>>)query).apply(actor).keySet())ict.minesunshineone.addons.effect.CEEffectFunctions.removeHarmful(actor,id);
        }catch(NoSuchMethodException unrelated){}catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot cure source harmful effects",error);}
    }
    public void before(LivingEntity actor,ItemStack food){
        if(!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid()||!food.hasData(DataComponentTypes.FOOD))return;
        var profile=profiles.get(ItemStackUtils.wrap(food).id().asString());
        if(profile!=null&&profile.magicDamage>0)actor.damage(profile.magicDamage,MAGIC);
    }
    private void giveExtras(LivingEntity actor,List<Key> extra) {
        if(extra.isEmpty()||!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid())return;
        for(var key:extra) {
            var item=net.momirealms.craftengine.core.item.Item.byId(key);if(item==null||item.isEmpty())continue;
            var stack=ItemStackUtils.getBukkitStack(item.copyWithCount(1));
            if(actor instanceof Player player) {
                var inventory=player.getInventory();
                // finishUsingItem's caller still replaces the active hand after this callback returns.
                int reserved=player.hasActiveItem()&&player.getActiveItemHand()==EquipmentSlot.HAND?inventory.getHeldItemSlot():-1;
                for(int slot=0;slot<36&&stack.getAmount()>0;slot++) {
                    if(slot==reserved)continue;
                    var existing=inventory.getItem(slot);
                    if(existing!=null&&existing.isSimilar(stack)) {
                        int moved=Math.min(stack.getAmount(),Math.max(0,Math.min(existing.getMaxStackSize(),inventory.getMaxStackSize())-existing.getAmount()));
                        if(moved>0){existing.setAmount(existing.getAmount()+moved);inventory.setItem(slot,existing);stack.setAmount(stack.getAmount()-moved);}
                    }
                }
                for(int slot=0;slot<36&&stack.getAmount()>0;slot++)if(slot!=reserved) {
                    var existing=inventory.getItem(slot);
                    if(existing==null||existing.isEmpty()){inventory.setItem(slot,stack);stack=stack.clone();stack.setAmount(0);}
                }
            }
            if(stack.getAmount()>0)actor.getWorld().dropItemNaturally(actor.getLocation(),stack);
        }
    }
    public void placed(LivingEntity actor,ItemStack food){
        var item=ItemStackUtils.wrap(food);var profile=profiles.get(item.id().asString());if(profile==null)return;
        apply(actor,item,profile.placed,true);
        FoodPreservation.declaredEffects(actor,food,profile.placedDeclared);
    }
    private void apply(LivingEntity actor,net.momirealms.craftengine.core.item.Item item,List<Effect> values,boolean graded){
        int quality=graded?SourceDishQuality.read(item):4;
        double ratio=quality<4?DishQuality.values()[quality].ratio():1;
        for(var effect:values){
            if(effect.probability<1&&ThreadLocalRandom.current().nextDouble()>=effect.probability)continue;
            int duration=(int)Math.min(Integer.MAX_VALUE,Math.round(effect.duration*ratio));
            if(duration>0){if(effect.vanilla!=null)actor.addPotionEffect(new PotionEffect(effect.vanilla,duration,effect.amplifier));else effects.apply(actor,effect.id,duration,effect.amplifier);}
        }
    }
    public void preserve(LivingEntity actor,ItemStack food){
        var profile=profiles.get(ItemStackUtils.wrap(food).id().asString());if(profile!=null)FoodPreservation.declaredEffects(actor,food,profile.declared);
    }
}
