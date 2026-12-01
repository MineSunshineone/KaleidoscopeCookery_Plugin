package ict.minesunshineone.cookery.worldgen;

import ict.minesunshineone.kaleidoscope.util.BridgeBytecode;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import net.momirealms.craftengine.libraries.bytebuddy.ByteBuddy;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import net.momirealms.craftengine.libraries.bytebuddy.pool.TypePool;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Prevent unresolved markers or an unopened village chest from being consumed during startup. */
final class VillageKitchenColdFence {
    private static final String POOL="net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement";
    private static final String CONTAINER="net.minecraft.world.RandomizableContainer";
    private static final Set<String> TABLES=Set.of("kaleidoscope_cookery:chest/village_chest","kaleidoscope_cookery:chest/village_hide_chest");
    private final Field ready;

    VillageKitchenColdFence(Instrumentation agent) {
        try {
            var pool=Class.forName(POOL);var container=Class.forName(CONTAINER);var loader=pool.getClassLoader();
            var elementPath=pool.getDeclaredField("template");
            if(!elementPath.trySetAccessible()) throw new IllegalAccessException("SinglePoolElement.template");
            var left=elementPath.getType().getMethod("left");
            var nativeKey=Class.forName("net.minecraft.resources.ResourceKey").getMethod("identifier");
            var getTable=container.getMethod("getLootTable");
            var unpack=container.getMethod("unpackLootTable",Class.forName("net.minecraft.world.entity.player.Player"),boolean.class);
            var place=pool.getMethod("place",Class.forName("net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager"),
                    Class.forName("net.minecraft.world.level.WorldGenLevel"),Class.forName("net.minecraft.world.level.StructureManager"),
                    Class.forName("net.minecraft.world.level.chunk.ChunkGenerator"),Class.forName("net.minecraft.core.BlockPos"),
                    Class.forName("net.minecraft.core.BlockPos"),Class.forName("net.minecraft.world.level.block.Rotation"),
                    Class.forName("net.minecraft.world.level.levelgen.structure.BoundingBox"),Class.forName("net.minecraft.util.RandomSource"),
                    Class.forName("net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings"),boolean.class);
            Set<String> ids=new HashSet<>(); for(String style:VillageKitchenPools.STYLES) ids.add(VillageKitchenPools.kitchenId(style));
            synchronized(loader) {
                var bridge=link(loader);ready=bridge.getField("ready");
                var kitchen=bridge.getField("kitchen");var chest=bridge.getField("unopenedBox");
                if(kitchen.get(null)!=null||chest.get(null)!=null) throw new IllegalStateException("Village cold fence is already installed");
                var kitchenScope=(Predicate<Object>)object->{
                    try {return ((java.util.Optional<?>)left.invoke(elementPath.get(object))).map(Object::toString).filter(ids::contains).isPresent();}
                    catch(ReflectiveOperationException failure){throw nativeFailure(failure);}
                };
                var chestScope=(Predicate<Object>)object->{
                    try {Object key=getTable.invoke(object);return key!=null&&TABLES.contains(nativeKey.invoke(key).toString());}
                    catch(ReflectiveOperationException failure){throw nativeFailure(failure);}
                };
                var transform=weave(agent,loader,place,unpack);
                try {
                    kitchen.set(null,kitchenScope); chest.set(null,chestScope); ready.setBoolean(null,false);
                } catch(IllegalAccessException error) {
                    transform.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
                    throw error;
                }
            }
        } catch(ReflectiveOperationException error) { throw nativeFailure(error); }
    }

    void ready(boolean value){try{ready.setBoolean(null,value);}catch(IllegalAccessException problem){throw nativeFailure(problem);}}

    private static Class<?> link(ClassLoader loader) throws ClassNotFoundException {
        String n=VillageKitchenColdNative.class.getName();
        try{return Class.forName(n,false,loader);}
        catch(ClassNotFoundException absent){
            var files=BridgeBytecode.locator(VillageKitchenColdFence.class.getClassLoader());
            return new ByteBuddy().redefine(TypePool.Default.of(files).describe(n).resolve(),files).make()
                    .load(loader,ClassLoadingStrategy.Default.INJECTION).getLoaded();
        }
    }

    private static ResettableClassFileTransformer weave(Instrumentation agent,ClassLoader loader,Method place,Method unpack){
        Set<String> targets=Set.of(POOL,CONTAINER), done=ConcurrentHashMap.newKeySet();
        AtomicReference<Throwable> rejected=new AtomicReference<>();
        var result=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter(){
                    @Override public void onError(String name,ClassLoader seen,JavaModule module,boolean loaded,Throwable error){
                        if(seen==loader&&targets.contains(name))rejected.compareAndSet(null,error);
                    }
                    @Override public void onTransformation(TypeDescription type,ClassLoader seen,JavaModule module,boolean loaded,DynamicType data){
                        if(seen==loader&&targets.contains(type.getName()))done.add(type.getName());
                    }
                }).type(namedOneOf(POOL,CONTAINER)).transform((builder,type,seen,module,domain)->type.getName().equals(POOL)
                        ? builder.visit(Advice.to(GuardPlacement.class).on(named(place.getName()).and(takesArguments(place.getParameterTypes())).and(returns(boolean.class))))
                        : builder.visit(Advice.to(GuardUnpack.class).on(named(unpack.getName()).and(takesArguments(unpack.getParameterTypes())).and(returns(void.class)))))
                .installOn(agent);
        if(rejected.get()!=null||!done.containsAll(targets)){
            result.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Could not install native village boot fence",rejected.get());
        }
        return result;
    }

    public static final class GuardPlacement {
        @Advice.OnMethodEnter public static void entry(@Advice.This Object element){VillageKitchenColdNative.checkKitchen(element);}
    }
    public static final class GuardUnpack {
        @Advice.OnMethodEnter public static void entry(@Advice.This Object chest){VillageKitchenColdNative.checkChest(chest);}
    }
    private static IllegalStateException nativeFailure(ReflectiveOperationException problem){
        return new IllegalStateException("Native village startup fence could not read the existing record",problem instanceof InvocationTargetException e?e.getCause():problem);
    }
}
