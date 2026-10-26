package ict.minesunshineone.cookery.effect;

import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import org.bukkit.event.entity.EntityTargetEvent;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

public final class SulfurHooks implements AutoCloseable {
    private final Instrumentation instrumentation;
    private final ResettableClassFileTransformer transformer;
    public SulfurHooks() {
        try {
            Class<?> mob = Class.forName("net.minecraft.world.entity.Mob");
            mob.getDeclaredMethod("setTarget", Class.forName("net.minecraft.world.entity.LivingEntity"), EntityTargetEvent.TargetReason.class);
            mob.getDeclaredField("target");
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native sulfur target binding changed", error); }
        Instrumentation agent;
        try { agent = ByteBuddyAgent.getInstrumentation(); } catch (IllegalStateException unavailable) { agent = ByteBuddyAgent.install(); }
        instrumentation = agent;
        AtomicReference<Throwable> failure = new AtomicReference<>();
        var applied = new java.util.concurrent.atomic.AtomicBoolean();
        transformer = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) { failure.compareAndSet(null, error); }
                    @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded,
                                                          net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic) { applied.set(true); }
                }).type(named("net.minecraft.world.entity.Mob"))
                .transform((builder, type, loader, module, domain) -> builder.visit(Advice.to(TargetAdvice.class).on(named("setTarget").and(takesArguments(2)))))
                .installOn(instrumentation);
        if (failure.get() != null || !applied.get()) {
            transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native sulfur target index not installed", failure.get());
        }
    }
    @Override public void close() { if (!transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) throw new IllegalStateException("Native sulfur reset rejected"); }
    public static final class TargetAdvice {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object actor, @Advice.FieldValue("target") Object target) throws ReflectiveOperationException {
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeCookeryPlugin"); if (plugin == null || !plugin.isEnabled()) return;
            Object callback = plugin.getClass().getMethod("ictSulfurTarget").invoke(plugin);
            if (callback instanceof BiConsumer consumer) consumer.accept(actor, target);
        }
    }
}
