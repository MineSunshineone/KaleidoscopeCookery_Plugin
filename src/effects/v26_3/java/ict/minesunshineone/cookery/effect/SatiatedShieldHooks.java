package ict.minesunshineone.cookery.effect;

import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.*;
import java.util.function.BiConsumer;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import org.bukkit.event.entity.EntityDamageEvent;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** After Bukkit listeners, before native callers cache final damage and apply absorption. */
public final class SatiatedShieldHooks implements AutoCloseable {
    private final Instrumentation instrumentation;
    private final ResettableClassFileTransformer transformer;
    public SatiatedShieldHooks() {
        try {
            Class.forName("net.minecraft.world.entity.LivingEntity").getDeclaredMethod("handleEntityDamage",
                    Class.forName("net.minecraft.world.damagesource.DamageSource"), float.class, float.class);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native satiated shield damage phase changed", error); }
        Instrumentation agent;
        try { agent = ByteBuddyAgent.getInstrumentation(); } catch (IllegalStateException unavailable) { agent = ByteBuddyAgent.install(); }
        instrumentation = agent;
        AtomicReference<Throwable> failure = new AtomicReference<>(); AtomicBoolean applied = new AtomicBoolean();
        transformer = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) { failure.compareAndSet(null, error); }
                    @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded,
                                                          net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic) { applied.set(true); }
                }).type(named("net.minecraft.world.entity.LivingEntity"))
                .transform((builder, type, loader, module, domain) -> builder.visit(Advice.to(DamageAdvice.class).on(named("handleEntityDamage").and(takesArguments(3)))))
                .installOn(instrumentation);
        if (failure.get() != null || !applied.get()) {
            transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native satiated shield damage hook not installed", failure.get());
        }
    }
    @Override public void close() { if (!transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) throw new IllegalStateException("Native satiated shield reset rejected"); }
    public static final class DamageAdvice {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object actor, @Advice.Return EntityDamageEvent event) throws ReflectiveOperationException {
            if (event.isCancelled() || !(event.getEntity() instanceof org.bukkit.entity.Player)) return;
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeCookeryPlugin"); if (plugin == null || !plugin.isEnabled()) return;
            Object callback = plugin.getClass().getMethod("ictSatiatedShield").invoke(plugin);
            if (callback instanceof BiConsumer consumer) consumer.accept(actor, event);
        }
    }
}
