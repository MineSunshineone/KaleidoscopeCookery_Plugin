package ict.minesunshineone.cookery.effect;

import ict.minesunshineone.cookery.dish.SourceDishQuality;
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
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import java.util.concurrent.ThreadLocalRandom;

/** Source defaults are CE data; successful native consumption applies one current immutable profile. */
public final class KitchenFoodEffects extends IdSectionConfigParser {
    private record Effect(String id,int duration,int amplifier,double probability) { }
    private record Profile(List<Effect> effects,boolean quality) { }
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
        if(values.isEmpty()||values.size()>128)throw new IllegalArgumentException("Invalid Kitchen food effect count: "+id);
        pending.put(id.asString(),new Profile(List.copyOf(values),section.getBoolean("quality",false)));
    }
    private Effect effect(String id,ConfigSection data){
        int duration=data.getInt("duration",0),amplifier=data.getInt("amplifier",0);double probability=data.getDouble("probability",1);
        if(!effects.supportedIds().contains(id)||duration<1||amplifier<0||amplifier>255||!Double.isFinite(probability)||probability<0||probability>1)
            throw new IllegalArgumentException("Invalid Kitchen food effect profile: "+id);
        return new Effect(id,duration,amplifier,probability);
    }
    @Override public void postProcess(){if(!failed)profiles=Map.copyOf(pending);else plugin.getLogger().warning("Kitchen food effects reload failed; retaining previous snapshot");}
    public void consume(LivingEntity actor,ItemStack food){
        if(!food.hasData(DataComponentTypes.FOOD))return;
        var item=ItemStackUtils.wrap(food);var profile=profiles.get(item.id().asString());if(profile==null)return;
        int quality=profile.quality?SourceDishQuality.read(item):4;
        double ratio=quality<4?DishQuality.values()[quality].ratio():1;
        for(var effect:profile.effects){
            if(ThreadLocalRandom.current().nextDouble()>=effect.probability)continue;
            int duration=(int)Math.min(Integer.MAX_VALUE,Math.round(effect.duration*ratio));
            if(duration>0)effects.apply(actor,effect.id,duration,effect.amplifier);
        }
    }
}
