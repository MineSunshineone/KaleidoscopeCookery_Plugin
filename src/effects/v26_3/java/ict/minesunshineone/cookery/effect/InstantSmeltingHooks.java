package ict.minesunshineone.cookery.effect;

import net.momirealms.craftengine.libraries.bytebuddy.ByteBuddy;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.asm.MemberSubstitution;
import net.momirealms.craftengine.libraries.bytebuddy.description.modifier.*;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.MethodCall;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.*;
import java.util.List;
import java.util.concurrent.atomic.*;
import java.util.function.Function;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Only real dropResources calls are redirected; public loot previews remain untouched. */
public final class InstantSmeltingHooks implements AutoCloseable {
    private final Instrumentation instrumentation;
    private final ResettableClassFileTransformer transformer;
    private final Field callback;
    private final Function<Object[],List<?>> handler;
    public InstantSmeltingHooks(Function<Object[],List<?>> handler){
        this.handler=handler;
        try{
            Class<?> block=Class.forName("net.minecraft.world.level.block.Block"),state=Class.forName("net.minecraft.world.level.block.state.BlockState"),level=Class.forName("net.minecraft.world.level.Level"),
                serverLevel=Class.forName("net.minecraft.server.level.ServerLevel"),pos=Class.forName("net.minecraft.core.BlockPos"),blockEntity=Class.forName("net.minecraft.world.level.block.entity.BlockEntity"),
                entity=Class.forName("net.minecraft.world.entity.Entity"),item=Class.forName("net.minecraft.world.item.ItemStack"),instance=Class.forName("net.minecraft.world.item.ItemInstance");
            block.getDeclaredMethod("dropResources",state,level,pos,blockEntity,entity,item,boolean.class);
            Method original=block.getDeclaredMethod("getDrops",state,serverLevel,pos,blockEntity,entity,instance);
            String name="net.minecraft.world.level.block.IctKitchenSmeltingDrops";Class<?> bridge;
            try{bridge=Class.forName(name,false,block.getClassLoader());}
            catch(ClassNotFoundException absent){bridge=new ByteBuddy().subclass(Object.class).name(name)
                .defineField("callback",Function.class,Visibility.PUBLIC,Ownership.STATIC,FieldManifestation.VOLATILE)
                .defineMethod("drops",List.class,Visibility.PUBLIC,Ownership.STATIC).withParameters(original.getParameterTypes())
                .intercept(MethodCall.invoke(original).withAllArguments())
                .visit(Advice.to(DropsAdvice.class).on(named("drops")))
                .make().load(block.getClassLoader(),ClassLoadingStrategy.UsingLookup.of(MethodHandles.privateLookupIn(block,MethodHandles.lookup()))).getLoaded();}
            callback=bridge.getField("callback");callback.set(null,null);Method replacement=bridge.getMethod("drops",original.getParameterTypes());
            Instrumentation agent;try{agent=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){agent=ByteBuddyAgent.install();}instrumentation=agent;
            var failure=new AtomicReference<Throwable>();var changed=new AtomicBoolean();
            transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION).with(new AgentBuilder.Listener.Adapter(){
                @Override public void onError(String type,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){if(type.equals(block.getName()))failure.compareAndSet(null,error);}
                @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){if(type.getName().equals(block.getName()))changed.set(true);}
            }).type(named(block.getName())).transform((builder,type,loader,module,domain)->builder.visit(MemberSubstitution.strict()
                .method(named("getDrops").and(isDeclaredBy(block)).and(takesArguments(original.getParameterTypes())))
                .replaceWith(replacement).on(named("dropResources").and(takesArguments(7)))))
                .installOn(instrumentation);
            if(failure.get()!=null||!changed.get()){transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native non-player smelting hook incomplete",failure.get());}
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot bind native non-player smelting drops",error);}
    }
    public void active(boolean active){try{callback.set(null,active?handler:null);}catch(IllegalAccessException error){throw new IllegalStateException("Cannot update smelting fast path",error);}}
    @Override public void close(){active(false);if(!transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Native smelting reset rejected");}
    public static final class DropsAdvice {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes","unchecked"})
        public static void exit(@Advice.Argument(0) Object state,@Advice.Argument(1) Object level,@Advice.Argument(2) Object pos,@Advice.Argument(4) Object actor,
                                @Advice.FieldValue("callback") Function callback,@Advice.Return(readOnly=false) List drops){
            if(callback!=null&&actor!=null&&!drops.isEmpty()&&!actor.getClass().getName().equals("net.minecraft.server.level.ServerPlayer"))
                drops=(List)callback.apply(new Object[]{state,level,pos,actor,drops});
        }
    }
}
