package ict.minesunshineone.cookery.ricebowl;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.item.recipe.BukkitRecipeManager;
import net.momirealms.craftengine.bukkit.util.KeyUtils;
import net.momirealms.craftengine.core.item.ItemBuildContext;
import net.momirealms.craftengine.core.item.recipe.CustomShapelessRecipe;
import net.momirealms.craftengine.core.item.recipe.input.CraftingInput;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.bytebuddy.ByteBuddy;
import net.momirealms.craftengine.libraries.bytebuddy.description.modifier.Visibility;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.MethodCall;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import org.bukkit.Bukkit;
import org.bukkit.event.*;
import org.bukkit.plugin.java.JavaPlugin;
import java.lang.invoke.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Replace only the five stock Kitchen recipe instances; no interception of ordinary crafting matches. */
public final class RiceBowlNativeRecipes implements Listener,AutoCloseable {
    private static final List<String> DISHES=List.of("braised_beef","fish_flavored_shredded_pork","scramble_egg_with_tomatoes","stir_fried_pork_with_peppers","sweet_and_sour_pork");
    private record Replacement(Object key,Object original,Object wrapped){}
    private final JavaPlugin plugin;private final Constructor<?> constructor,holderConstructor,mapConstructor;
    private final VarHandle recipes;
    private final Field byKey,byType;
    private final Method holderValue;
    private final Field result,ingredients,commonInfo,bookInfo,companion,matchesCallback,assembleCallback;private final MethodHandle toCE;
    private List<Replacement> replacements=List.of();
    public RiceBowlNativeRecipes(JavaPlugin plugin){this.plugin=plugin;try{
        Class<?> parent=Class.forName("net.momirealms.craftengine.bukkit.nms.v26_3.recipe.InjectedShapelessRecipe"),input=Class.forName("net.minecraft.world.item.crafting.CraftingInput"),shapeless=parent.getSuperclass(),normal=shapeless.getSuperclass();
        var target=parent.getConstructors()[0];if(target.getParameterCount()!=6||target.getParameterTypes()[0]!=CustomShapelessRecipe.class)throw new IllegalStateException("Rice-bowl native recipe constructor changed");
        Class<?> generated=new ByteBuddy().subclass(parent).name("ict.minesunshineone.generated.KitchenRiceBowlNativeRecipe")
            .defineField("ictMatches",BiPredicate.class,Visibility.PUBLIC).defineField("ictAssemble",Function.class,Visibility.PUBLIC)
            .method(named("matches").and(takesArguments(2)).and(takesArgument(0,input)))
            .intercept(MethodCall.invoke(BiPredicate.class.getMethod("test",Object.class,Object.class)).onField("ictMatches").withAllArguments().withAssigner(Assigner.DEFAULT,Assigner.Typing.DYNAMIC))
            .method(named("assemble").and(takesArguments(1)).and(takesArgument(0,input)))
            .intercept(MethodCall.invoke(Function.class.getMethod("apply",Object.class)).onField("ictAssemble").withAllArguments().withAssigner(Assigner.DEFAULT,Assigner.Typing.DYNAMIC))
            .make().load(parent.getClassLoader(),ClassLoadingStrategy.Default.WRAPPER).getLoaded();
        constructor=generated.getConstructor(target.getParameterTypes());matchesCallback=generated.getField("ictMatches");assembleCallback=generated.getField("ictAssemble");
        result=field(shapeless,"result");ingredients=field(shapeless,"ingredients");commonInfo=field(normal,"commonInfo");bookInfo=field(normal,"bookInfo");companion=field(parent,"companionRecipe");
        var helper=Class.forName("net.momirealms.craftengine.bukkit.nms.v26_3.recipe.RecipeHelper");toCE=MethodHandles.privateLookupIn(helper,MethodHandles.lookup()).findStatic(helper,"toCraftEngine",MethodType.methodType(CraftingInput.class,input)).asType(MethodType.methodType(CraftingInput.class,Object.class));
        Class<?> manager=Class.forName("net.minecraft.world.item.crafting.RecipeManager"),key=Class.forName("net.minecraft.resources.ResourceKey"),holder=Class.forName("net.minecraft.world.item.crafting.RecipeHolder");
        Class<?> map=Class.forName("net.minecraft.world.item.crafting.RecipeMap");
        recipes=MethodHandles.privateLookupIn(manager,MethodHandles.lookup()).findVarHandle(manager,"recipes",map);
        byKey=map.getField("byKey");byType=map.getField("byType");
        mapConstructor=map.getDeclaredConstructor(Multimap.class,Map.class);mapConstructor.setAccessible(true);
        holderValue=holder.getMethod("value");holderConstructor=holder.getConstructor(key,Class.forName("net.minecraft.world.item.crafting.Recipe"));
    }catch(ReflectiveOperationException error){throw new IllegalStateException("Rice-bowl native recipe API changed",error);}}
    private static Field field(Class<?> type,String name)throws ReflectiveOperationException{var value=type.getDeclaredField(name);value.setAccessible(true);return value;}
    private CraftingInput input(Object raw){try{return (CraftingInput)toCE.invokeExact(raw);}catch(Throwable error){throw new IllegalStateException("Cannot read native rice-bowl input",error);}}
    private Object key(Key id)throws ReflectiveOperationException{var type=Class.forName("net.minecraft.resources.ResourceKey");var identifier=KeyUtils.toIdentifier(id);return type.getMethod("create",type,identifier.getClass()).invoke(null,Class.forName("net.minecraft.core.registries.Registries").getField("RECIPE").get(null),identifier);}
    private boolean installed(Object manager,Object key,Object holder){
        if(!plugin.isEnabled())return false;
        try{return keyed(recipes.getAcquire(manager)).get(key)==holder;}
        catch(IllegalAccessException error){throw new IllegalStateException("Cannot read native rice-bowl holder",error);}
    }
    @SuppressWarnings("unchecked")
    private Map<Object,Object> keyed(Object map)throws IllegalAccessException{return (Map<Object,Object>)byKey.get(map);}

    // Both native indexes must see the same holders, in their existing match order. Never mutate a
    // map that a region may be iterating. Vanilla's public add/remove/finalize methods also invoke
    // global PlayerList.reloadResources(), which touches region-owned player advancement data.
    // CE already rebuilt/sent the client recipe data, and we preserve keys, display and placement data.
    @SuppressWarnings("unchecked")
    private void publish(Object manager,Object current,Map<Object,Object> keys,Map<Object,Object> replacements)throws ReflectiveOperationException{
        if(replacements.isEmpty())return;
        var types=LinkedHashMultimap.<Object,Object>create();
        var remaining=Collections.newSetFromMap(new IdentityHashMap<>());
        remaining.addAll(replacements.keySet());
        for(var entry:((Multimap<Object,Object>)byType.get(current)).entries()){
            var old=entry.getValue();var replacement=replacements.get(old);
            if(replacement!=null)remaining.remove(old);
            types.put(entry.getKey(),replacement!=null?replacement:old);
        }
        if(!remaining.isEmpty())throw new IllegalStateException("Rice-bowl native recipe indexes disagree");
        Object next=mapConstructor.newInstance(types,keys);
        if(!recipes.compareAndSet(manager,current,next))throw new IllegalStateException("Native recipe map changed during rice-bowl publication");
    }

    @EventHandler(priority=EventPriority.MONITOR) public void reload(CraftEngineReloadEvent event){
        var manager=BukkitRecipeManager.minecraftRecipeManager();
        var current=recipes.getAcquire(manager);
        var pending=new ArrayList<Replacement>();
        var changed=new IdentityHashMap<Object,Object>();
        try{
            var keys=new LinkedHashMap<>(keyed(current));
            // CE normally replaces its holders first. Unwrap only identities still owned by us.
            for(var old:replacements)if(keys.get(old.key)==old.wrapped){keys.put(old.key,old.original);changed.put(old.wrapped,old.original);}
            for(String dish:DISHES){
                var id=Key.of("kaleidoscopecookery:craftless_"+dish+"_rice_bowl");
                var source=CraftEngine.instance().recipeManager().recipeById(id).orElse(null);
                if(!(source instanceof RiceBowlRecipe recipe))continue;
                var key=key(id);var original=keys.get(key);
                if(original==null)throw new IllegalStateException("Rice-bowl native recipe missing: "+id);
                var previous=holderValue.invoke(original);
                Object wrapped=constructor.newInstance(recipe,result.get(previous),commonInfo.get(previous),bookInfo.get(previous),ingredients.get(previous),ingredients.get(companion.get(previous)));
                var holder=holderConstructor.newInstance(key,wrapped);
                matchesCallback.set(wrapped,(BiPredicate<Object,Object>)(raw,level)->installed(manager,key,holder)&&recipe.matches(input(raw)));
                assembleCallback.set(wrapped,(Function<Object,Object>)raw->(installed(manager,key,holder)?recipe.assemble(input(raw),ItemBuildContext.empty()):net.momirealms.craftengine.core.item.Item.empty()).minecraftItem());
                changed.put(keys.put(key,holder),holder);
                pending.add(new Replacement(key,original,holder));
            }
            // If CE left any of our old holders in place, publish old wrapper -> new wrapper, not
            // old wrapper -> original -> new wrapper. Neither index ever exposes a half-installed batch.
            for(var old:replacements)if(changed.containsKey(old.wrapped)){
                var next=changed.remove(old.original);
                if(next!=null)changed.put(old.wrapped,next);
            }
            publish(manager,current,keys,changed);
            replacements=List.copyOf(pending);
        }catch(ReflectiveOperationException|RuntimeException failure){throw new IllegalStateException("Cannot install native rice-bowl recipes",failure);}
    }

    @Override public void close(){
        HandlerList.unregisterAll(this);
        if(Bukkit.isStopping()||replacements.isEmpty()){replacements=List.of();return;}
        var manager=BukkitRecipeManager.minecraftRecipeManager();
        var current=recipes.getAcquire(manager);
        try{
            var keys=new LinkedHashMap<>(keyed(current));
            var changed=new IdentityHashMap<Object,Object>();
            for(var entry:replacements)if(keys.get(entry.key)==entry.wrapped){keys.put(entry.key,entry.original);changed.put(entry.wrapped,entry.original);}
            publish(manager,current,keys,changed);
        }catch(ReflectiveOperationException|RuntimeException failure){throw new IllegalStateException("Cannot restore native rice-bowl recipes",failure);}
        finally{replacements=List.of();}
    }
}
