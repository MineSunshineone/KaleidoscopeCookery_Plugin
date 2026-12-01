package ict.minesunshineone.cookery.worldgen;

import ict.minesunshineone.kaleidoscope.util.BridgeBytecode;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import net.momirealms.craftengine.libraries.bytebuddy.ByteBuddy;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.method.MethodDescription;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatcher;
import net.momirealms.craftengine.libraries.bytebuddy.pool.TypePool;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Adds the five source pieces to the actual installed house pools without replacing their resources or registry values. */
public final class VillageKitchenPools implements AutoCloseable {
    public static final List<String> STYLES = List.of("plains","snowy","savanna","desert","taiga");
    public static final String PROCESSORS = "kaleidoscopecookery:village_kitchen_crop_markers";
    public static final int WEIGHT = 4;
    private static final String MC = "net.minecraft.";
    private static final String POOLS = MC+"world.level.levelgen.structure.pools.";
    private static final String POOL = POOLS+"StructureTemplatePool";

    private final Instrumentation agent;
    private final Native access;
    private final Field redirects;
    private final ResettableClassFileTransformer transformer;
    private boolean closed;

    public static String houseId(String style) { return "minecraft:village/"+checkStyle(style)+"/houses"; }
    public static String kitchenId(String style) { return "kaleidoscopecookery:village/houses/"+checkStyle(style)+"_kitchen"; }
    private static String checkStyle(String style) {
        if (!STYLES.contains(Objects.requireNonNull(style))) throw new IllegalArgumentException("Unexpected village style "+style);
        return style;
    }

    /** Call only after the complementary placement and loot bindings have been prepared and verified. */
    public VillageKitchenPools(Instrumentation agent,Map<String,?> activeHouses,Object processorHolder) {
        this.agent = Objects.requireNonNull(agent);
        try {
            access = new Native();
            Map<Object,Object> planned = access.compose(activeHouses,processorHolder);
            var loader = access.pool.getClassLoader();
            synchronized (loader) {
                var server = link(loader);
                redirects = server.getField("redirects");
                if (!((Map<?,?>)redirects.get(null)).isEmpty()) throw new IllegalStateException("Village kitchen pools are already bound");
                server.getField("calls").set(null,access.adaptedCalls);
                transformer = weave();
                redirects.set(null,planned);
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot bind 26.3 Jigsaw house pool overlay",unwrapped(error));
        }
    }

    private static Class<?> link(ClassLoader loader) throws ClassNotFoundException {
        String name = VillageKitchenPoolNative.class.getName();
        try { return Class.forName(name,false,loader); }
        catch (ClassNotFoundException absent) {
            var files = BridgeBytecode.locator(VillageKitchenPools.class.getClassLoader());
            return new ByteBuddy().redefine(TypePool.Default.of(files).describe(name).resolve(),files)
                    .make().load(loader,ClassLoadingStrategy.Default.INJECTION).getLoaded();
        }
    }

    private ResettableClassFileTransformer weave() {
        var observed = new AtomicBoolean();
        var error = new AtomicReference<Throwable>();
        ElementMatcher.Junction<MethodDescription> match = none();
        for (Method call : access.methods) match = match.or(named(call.getName()).and(takesArguments(call.getParameterTypes())).and(returns(call.getReturnType())));
        var methods = match;
        var target = access.pool;
        var installed = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String n,ClassLoader l,JavaModule m,boolean loaded,Throwable cause) {
                        if(n.equals(POOL)&&l==target.getClassLoader()) error.compareAndSet(null,cause);
                    }
                    @Override public void onTransformation(TypeDescription t,ClassLoader l,JavaModule m,boolean loaded,DynamicType result) {
                        if(t.getName().equals(POOL)&&l==target.getClassLoader()) observed.set(true);
                    }
                }).type(named(POOL)).transform((builder,type,loader,module,domain)->builder.visit(Advice.to(NativeRedirect.class).on(methods)))
                .installOn(agent);
        if (!observed.get() || error.get()!=null) {
            installed.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native village kitchen pool wrapper failed",error.get());
        }
        return installed;
    }

    public static final class NativeRedirect {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class)
        public static Object entry(@Advice.This Object base) { return VillageKitchenPoolNative.redirect(base); }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Object shadow,@Advice.Origin("#m") String method,
                @Advice.AllArguments Object[] args, @Advice.Return(readOnly=false,typing=Assigner.Typing.DYNAMIC) Object result) throws Throwable {
            if (shadow!=null) result = VillageKitchenPoolNative.invoke(shadow,method,args);
        }
    }

    @Override public void close() {
        synchronized (access.pool.getClassLoader()) {
            if (closed) return;
            try { redirects.set(null,Map.of()); }
            catch (IllegalAccessException error) { throw new IllegalStateException("Cannot retire village pool identity view",error); }
            closed = true;
            if (!transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))
                throw new IllegalStateException("Native village pool reset rejected");
        }
    }

    private static final class Native {
        final Class<?> pool = type(POOL), single = type(POOLS+"SinglePoolElement"), list = type(POOLS+"ListPoolElement"),
                holder = type(MC+"core.Holder"), nativeElement = type(POOLS+"StructurePoolElement");
        final Constructor<?> constructor;
        final Method fallback, first, second, pair, legacy, left, holderKey, keyId, holderValue;
        final Field raw, singleTemplate, listElements;
        final Object rigid;
        final List<Method> methods;
        final Map<String,MethodHandle> adaptedCalls;

        Native() throws ReflectiveOperationException {
            var projection = type(POOL+"$Projection");
            rigid=projection.getField("RIGID").get(null);
            var pairClass = type("com.mojang.datafixers.util.Pair");
            pair=pairClass.getMethod("of",Object.class,Object.class);
            first=pairClass.getMethod("getFirst"); second=pairClass.getMethod("getSecond");
            fallback=pool.getMethod("getFallback"); raw=field(pool,"rawTemplates");
            singleTemplate=field(single,"template"); listElements=field(list,"elements");
            left=singleTemplate.getType().getMethod("left");
            holderKey=holder.getMethod("unwrapKey"); holderValue=holder.getMethod("value");
            keyId=type(MC+"resources.ResourceKey").getMethod("identifier");
            legacy=nativeElement.getMethod("legacy",String.class,holder);
            constructor=pool.getConstructor(holder,List.class);
            var random = type(MC+"util.RandomSource");
            var templates = type(MC+"world.level.levelgen.structure.templatesystem.StructureTemplateManager");
            methods=List.of(pool.getMethod("size"),pool.getMethod("getMaxSize",templates),pool.getMethod("getRandomTemplate",random),
                    pool.getMethod("getShuffledTemplates",random));
            var calls = new HashMap<String,MethodHandle>();
            for (var method : methods) {
                var adapter = method.getParameterCount()==0 ? MethodType.methodType(Object.class,Object.class)
                        : MethodType.methodType(Object.class,Object.class,Object.class);
                calls.put(method.getName(),MethodHandles.publicLookup().unreflect(method).asType(adapter));
            }
            adaptedCalls = Map.copyOf(calls);
        }

        @SuppressWarnings("unchecked") Map<Object,Object> compose(Map<String,?> houses,Object processors) throws ReflectiveOperationException {
            if (!houses.keySet().equals(Set.copyOf(STYLES))) throw new IllegalArgumentException("Expected five live village house pools");
            if (!holder.isInstance(processors)) throw new IllegalArgumentException("Wrong village crop processor holder");
            Object key = ((Optional<?>)holderKey.invoke(processors)).orElseThrow(()->new IllegalArgumentException("Village processor is not a registered holder"));
            if (!PROCESSORS.equals(keyId.invoke(key).toString()) || holderValue.invoke(processors)==null)
                throw new IllegalArgumentException("Wrong village crop processor ID");
            var plan = new IdentityHashMap<Object,Object>();
            var reserved = new HashSet<String>();
            for (String style : STYLES) reserved.add(kitchenId(style));
            for (String style : STYLES) {
                Object base = houses.get(style);
                if (base == null || base.getClass()!=pool || plan.containsKey(base)) throw new IllegalArgumentException("Repeated or invalid native pool: "+style);
                List<?> entries = (List<?>)raw.get(base);
                var checked = Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
                for (Object row : entries) {
                    int weight = (int)second.invoke(row);
                    if (weight<1) throw new IllegalArgumentException("Invalid existing village pool weight");
                    rejectReserved(first.invoke(row),reserved,checked);
                }
                var make = (Function<Object,Object>)legacy.invoke(null,kitchenId(style),processors);
                var combined = new ArrayList<Object>(entries);
                combined.add(pair.invoke(null,make.apply(rigid),WEIGHT));
                var existingFallback=fallback.invoke(base);
                var shadow=constructor.newInstance(existingFallback,List.copyOf(combined));
                if(fallback.invoke(shadow)!=existingFallback) throw new IllegalStateException("Native clone changed the existing fallback holder");
                plan.put(base,shadow);
            }
            return Collections.unmodifiableMap(plan);
        }

        private void rejectReserved(Object element,Set<String> ids,Set<Object> checked) throws ReflectiveOperationException {
            if (!checked.add(element)) return;
            if (single.isInstance(element)) {
                var loc=(Optional<?>)left.invoke(singleTemplate.get(element));
                if (loc.isPresent()&&ids.contains(loc.get().toString()))
                    throw new IllegalArgumentException("Kitchen already exists in the installed house pool: "+loc.get());
            } else if (list.isInstance(element)) for (Object child : (List<?>)listElements.get(element)) rejectReserved(child,ids,checked);
        }

        private static Class<?> type(String name) throws ClassNotFoundException { return Class.forName(name); }
        private static Field field(Class<?> clazz,String name) throws ReflectiveOperationException {
            var field=clazz.getDeclaredField(name);
            if(!field.trySetAccessible()) throw new IllegalAccessException(clazz.getName()+"."+name);
            return field;
        }
    }

    private static Throwable unwrapped(ReflectiveOperationException error) {
        return error instanceof InvocationTargetException nested ? nested.getCause() : error;
    }
}
