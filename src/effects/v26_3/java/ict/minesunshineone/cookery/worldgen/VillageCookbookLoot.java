package ict.minesunshineone.cookery.worldgen;

import ict.minesunshineone.kaleidoscope.util.BridgeBytecode;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.BiFunction;
import net.kaleidoscope.cookery.item.ItemKeys;
import net.momirealms.craftengine.bukkit.item.BukkitItemManager;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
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

/** Binds the ordinary, single-pool kitchen table without changing its registry identity or native fill algorithm. */
public final class VillageCookbookLoot implements AutoCloseable {
    private static final String TABLE = "kaleidoscope_cookery:chest/village_chest";
    private static final String NMS = "net.minecraft.world.level.storage.loot.";
    private final Instrumentation agent;
    private final Native nativeAccess;
    private final Field callback;
    private final ResettableClassFileTransformer transformer;
    private final VillageCookbookSelector selector;
    private boolean closed;

    /** The caller must bind the verified ordinary table and the matching original registry/recipe snapshot. */
    public VillageCookbookLoot(Instrumentation agent,Object ordinaryTable,VillageCookbookSelector selector) {
        this.agent = Objects.requireNonNull(agent);
        this.selector = Objects.requireNonNull(selector);
        Objects.requireNonNull(ordinaryTable);
        try {
            nativeAccess = new Native();
            nativeAccess.requirePinnedShape(ordinaryTable);
            var serverLoader = nativeAccess.table.getClassLoader();
            synchronized (serverLoader) {
                callback = link(serverLoader).getField("binding");
                if (callback.get(null) != null) throw new IllegalStateException("Village cookbook loot is already bound");
                transformer = weave();
                callback.set(null,new Object[]{ordinaryTable,(BiFunction<Object,Consumer<Object>,Consumer<Object>>)this::receiver});
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot bind native village cookbook loot",error);
        }
    }

    private Consumer<Object> receiver(Object context,Consumer<Object> downstream) {
        return stack -> downstream.accept(inline(stack,context));
    }

    private Object inline(Object stack,Object context) {
        var item = ItemStackUtils.asCraftMirror(stack);
        if (item.isEmpty() || !BukkitItemManager.instance().wrap(item).id().equals(ItemKeys.RECIPE_ITEM_NO_RECIPE)) return stack;
        Object random = nativeAccess.random(context);
        var draw = selector.select(bound -> nativeAccess.nextInt(random,bound));
        if (draw.isEmpty()) return stack;
        var recorded = VillageCookbookItem.materialize(item,draw);
        if (recorded == item) throw new IllegalStateException("Pinned village recipe could not be written: "+draw.get().recipe().id());
        return ItemStackUtils.unwrap(recorded);
    }

    private static Class<?> link(ClassLoader server) throws ClassNotFoundException {
        String name = VillageCookbookLootBridge.class.getName();
        try { return Class.forName(name,false,server); }
        catch (ClassNotFoundException absent) {
            var bytes = BridgeBytecode.locator(VillageCookbookLoot.class.getClassLoader());
            return new ByteBuddy().redefine(TypePool.Default.of(bytes).describe(name).resolve(),bytes)
                    .make().load(server,ClassLoadingStrategy.Default.INJECTION).getLoaded();
        }
    }

    private ResettableClassFileTransformer weave() {
        var target = nativeAccess.table;
        var applied = new AtomicBoolean();
        var error = new AtomicReference<Throwable>();
        var signature = named("getRandomItemsRaw").and(takesArguments(nativeAccess.context,Consumer.class)).and(returns(void.class));
        var handle = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable failure) {
                        if (name.equals(target.getName()) && loader==target.getClassLoader()) error.compareAndSet(null,failure);
                    }
                    @Override public void onTransformation(TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,DynamicType bytes) {
                        if (type.getName().equals(target.getName()) && loader==target.getClassLoader()) applied.set(true);
                    }
                }).type(named(target.getName())).transform((builder,type,loader,module,domain) -> builder.visit(Advice.to(Cookbook.class).on(signature)))
                .installOn(agent);
        if (!applied.get() || error.get()!=null) {
            handle.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native village cookbook hook incomplete",error.get());
        }
        return handle;
    }

    public static final class Cookbook {
        @Advice.OnMethodEnter
        public static void enter(@Advice.This Object table,@Advice.Argument(0) Object context,
                                 @Advice.Argument(value=1,readOnly=false) Consumer<Object> receiver) {
            receiver = VillageCookbookLootBridge.decorate(table,context,receiver);
        }
    }

    @Override public void close() {
        synchronized (nativeAccess.table.getClassLoader()) {
            if (closed) return;
            try { callback.set(null,null); }
            catch (IllegalAccessException error) { throw new IllegalStateException("Cannot detach village cookbook loot",error); }
            closed = true;
            if (!transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))
                throw new IllegalStateException("Native village cookbook reset rejected");
        }
    }

    private static final class Native {
        final Class<?> table = Class.forName(NMS+"LootTable");
        final Class<?> context = Class.forName(NMS+"LootContext");
        final MethodHandle random, integer;
        final Field randomSequence, pools, tableModifier, entries, poolModifier, rowCondition;
        final Class<?> lootItem = Class.forName(NMS+"entries.LootItem");
        final Object chestParams;
        Native() throws ReflectiveOperationException {
            table.getMethod("getRandomItemsRaw",context,Consumer.class);
            var lookup = MethodHandles.publicLookup();
            random = lookup.unreflect(context.getMethod("getRandom")).asType(MethodType.methodType(Object.class,Object.class));
            integer = lookup.unreflect(Class.forName("net.minecraft.util.RandomSource").getMethod("nextInt",int.class))
                    .asType(MethodType.methodType(int.class,Object.class,int.class));
            randomSequence = field(table,"randomSequence"); pools = field(table,"pools"); tableModifier = field(table,"modifier");
            var pool = Class.forName(NMS+"LootPool");
            entries = field(pool,"entries"); poolModifier = field(pool,"modifier");
            rowCondition = field(Class.forName(NMS+"entries.LootPoolEntryContainer"),"condition");
            chestParams = Class.forName(NMS+"parameters.LootContextParamSets").getField("CHEST").get(null);
        }
        void requirePinnedShape(Object compiledTable) throws ReflectiveOperationException {
            if (compiledTable.getClass()!=table || table.getMethod("getParamSet").invoke(compiledTable)!=chestParams
                    || !((Optional<?>)randomSequence.get(compiledTable)).map(Object::toString).orElse("").equals(TABLE)
                    || ((Optional<?>)tableModifier.get(compiledTable)).isPresent()
                    || !(pools.get(compiledTable) instanceof java.util.List<?> list) || list.size()!=1)
                throw new IllegalArgumentException("Not the pinned village ordinary chest table");
            var pool = list.getFirst();
            if (((Optional<?>)poolModifier.get(pool)).isPresent() || !(entries.get(pool) instanceof java.util.List<?> rows) || rows.size()!=12)
                throw new IllegalArgumentException("Unexpected village ordinary chest modifier phase or entry count");
            for (Object row : rows) if (row.getClass()!=lootItem || ((Optional<?>)rowCondition.get(row)).isPresent())
                throw new IllegalArgumentException("Village chest must contain only unconditional, single item entries");
        }
        private static Field field(Class<?> owner,String name) throws ReflectiveOperationException {
            var field = owner.getDeclaredField(name);
            if (!field.trySetAccessible()) throw new IllegalAccessException(owner.getName()+"."+name);
            return field;
        }
        Object random(Object value) {
            try { return (Object)random.invokeExact(value); }
            catch (Throwable fail) { throw nativeError(fail); }
        }
        int nextInt(Object rng,int bound) {
            try { return (int)integer.invokeExact(rng,bound); }
            catch (Throwable fail) { throw nativeError(fail); }
        }
        private static RuntimeException nativeError(Throwable fail) {
            if (fail instanceof Error error) throw error;
            return fail instanceof RuntimeException error ? error : new IllegalStateException("Native village cookbook RNG unavailable",fail);
        }
    }
}
