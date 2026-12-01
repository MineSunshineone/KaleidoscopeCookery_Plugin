package ict.minesunshineone.cookery.worldgen;

import ict.minesunshineone.kaleidoscope.util.BridgeBytecode;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.injector.WorldStorageInjector;
import net.momirealms.craftengine.libraries.bytebuddy.ByteBuddy;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.AsmVisitorWrapper;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.ClassWriter;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.MethodVisitor;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Type;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import net.momirealms.craftengine.libraries.bytebuddy.pool.TypePool;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** 26.3's native jigsaw placement phase. Standalone until the matching geometry and loot can be enabled together. */
public final class VillageKitchenPlacement implements AutoCloseable {
    private static final String MC = "net.minecraft.";
    private static final String TM = MC + "world.level.levelgen.structure.templatesystem.";
    private static final String POOL = MC + "world.level.levelgen.structure.pools.SinglePoolElement";
    private static final String TEMPLATE = TM+"StructureTemplate";
    private static final String LIQUID = MC+"world.level.block.LiquidBlockContainer";
    private static final String BRIDGE = VillageKitchenNativePhase.class.getName().replace('.','/');
    private static final String STYLE_PREFIX = "kaleidoscopecookery:village/houses/";
    private static final Map<String, Integer> COUNTS = Map.of(
            STYLE_PREFIX+"plains_kitchen",7, STYLE_PREFIX+"snowy_kitchen",10, STYLE_PREFIX+"savanna_kitchen",13,
            STYLE_PREFIX+"desert_kitchen",1, STYLE_PREFIX+"taiga_kitchen",10);

    public record Marker(int x, int y, int z, int level) {
        public Marker {
            if (level < 1 || level > 8 || x < 0 || x > 63 || y < 0 || y > 63 || z < 0 || z > 63)
                throw new IllegalArgumentException("invalid source kitchen marker");
        }
        Cell cell() { return new Cell(x,y,z); }
    }
    private record Cell(int x, int y, int z) {}

    private final Instrumentation agent;
    private final Native nms;
    private final VillageKitchenStates states;
    private final Map<String, Map<Cell, Integer>> layouts;
    private final Field callback;
    private final ResettableClassFileTransformer transformer;
    private boolean closed;

    /** Layouts are the verified local coordinates of the five source templates, before the crop rule. */
    public VillageKitchenPlacement(Instrumentation agent, Map<String, List<Marker>> sourceLayouts) {
        this.agent = Objects.requireNonNull(agent);
        layouts = pin(sourceLayouts);
        states = VillageKitchenStates.bind(CraftEngineBlocks::byId);
        try {
            nms = new Native();
            var server = nms.pool.getClassLoader();
            synchronized (server) {
                var bridge = link(server);
                callback = bridge.getField("append");
                if (callback.get(null) != null) throw new IllegalStateException("Village kitchen placement is already bound");
                var place = MethodHandles.publicLookup().unreflect(nms.templatePlace).asType(MethodType.methodType(boolean.class,
                        Object.class,Object.class,Object.class,Object.class,Object.class,Object.class,int.class));
                bridge.getField("nativePlace").set(null,place);
                var liquid = MethodHandles.publicLookup().unreflect(nms.placeLiquid).asType(MethodType.methodType(boolean.class,
                        Object.class,Object.class,Object.class,Object.class,Object.class));
                bridge.getField("nativePlaceLiquid").set(null,liquid);
                transformer = weave();
                callback.set(null, (BiFunction<Object,Object,Object[]>) this::append);
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot bind the 26.3 kitchen processor", error);
        }
    }

    private static Map<String, Map<Cell, Integer>> pin(Map<String, List<Marker>> source) {
        if (!source.keySet().equals(COUNTS.keySet())) throw new IllegalArgumentException("expected five exact kitchen templates");
        var layouts = new HashMap<String, Map<Cell, Integer>>();
        source.forEach((id, list) -> {
            var positions = new HashMap<Cell,Integer>();
            for (var marker : list) if (positions.put(marker.cell(),marker.level()) != null)
                throw new IllegalArgumentException("duplicate village marker in "+id);
            if (positions.size() != COUNTS.get(id) || positions.values().stream().filter(n->n<=2).count()!=1)
                throw new IllegalArgumentException("unexpected source layout for "+id);
            layouts.put(id, Map.copyOf(positions));
        });
        return Map.copyOf(layouts);
    }

    private static Class<?> link(ClassLoader server) throws ClassNotFoundException {
        String name = VillageKitchenNativePhase.class.getName();
        try { return Class.forName(name, false, server); }
        catch (ClassNotFoundException absent) {
            var bytes = BridgeBytecode.locator(VillageKitchenPlacement.class.getClassLoader());
            return new ByteBuddy().redefine(TypePool.Default.of(bytes).describe(name).resolve(),bytes)
                    .make().load(server,ClassLoadingStrategy.Default.INJECTION).getLoaded();
        }
    }

    private ResettableClassFileTransformer weave() {
        var error = new AtomicReference<Throwable>();
        Set<String> applied = ConcurrentHashMap.newKeySet();
        var targets = Set.of(POOL,TEMPLATE);
        var poolSignature = named("place").and(takesArguments(nms.poolPlace.getParameterTypes())).and(returns(boolean.class));
        var templateSignature = named("placeInWorld").and(takesArguments(nms.templatePlace.getParameterTypes())).and(returns(boolean.class));
        String placeDescriptor = Type.getMethodDescriptor(nms.templatePlace);
        String liquidDescriptor = Type.getMethodDescriptor(nms.placeLiquid);
        var handle = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable failure) {
                        if (targets.contains(name) && loader == nms.pool.getClassLoader()) error.compareAndSet(null, failure);
                    }
                    @Override public void onTransformation(TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded, DynamicType bytes) {
                        if (targets.contains(type.getName()) && loader == nms.pool.getClassLoader()) applied.add(type.getName());
                    }
                }).type(namedOneOf(POOL,TEMPLATE)).transform((builder, type, loader, module, domain) -> {
                    var methods = new AsmVisitorWrapper.ForDeclaredMethods().writerFlags(ClassWriter.COMPUTE_MAXS);
                    return builder.visit(type.getName().equals(POOL)
                            ? methods.method(poolSignature,(t,m,base,ctx,types,w,r)->wrap(base,placeDescriptor))
                            : methods.method(templateSignature,(t,m,base,ctx,types,w,r)->maskLiquidCalls(base,liquidDescriptor)));
                }).installOn(agent);
        if (!applied.containsAll(targets) || error.get() != null) {
            handle.reset(agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native kitchen placement hook incomplete",error.get());
        }
        return handle;
    }

    private static MethodVisitor wrap(MethodVisitor downstream,String placeDescriptor) {
        return new MethodVisitor(Opcodes.ASM9,downstream) {
            int replacements;
            @Override public void visitMethodInsn(int opcode,String owner,String name,String descriptor,boolean isInterface) {
                if (opcode == Opcodes.INVOKEVIRTUAL && owner.equals(TEMPLATE.replace('.','/')) && name.equals("placeInWorld")
                        && descriptor.equals(placeDescriptor)) {
                    super.visitVarInsn(Opcodes.ALOAD,0);
                    String object = "Ljava/lang/Object;";
                    super.visitMethodInsn(Opcodes.INVOKESTATIC,BRIDGE,"place","("+object.repeat(6)+"I"+object+")Z",false);
                    replacements++;
                } else super.visitMethodInsn(opcode,owner,name,descriptor,isInterface);
            }
            @Override public void visitEnd() {
                if (replacements != 1) throw new IllegalStateException("Native jigsaw placement call layout changed: "+replacements);
                super.visitEnd();
            }
        };
    }

    private static MethodVisitor maskLiquidCalls(MethodVisitor downstream,String liquidDescriptor) {
        return new MethodVisitor(Opcodes.ASM9,downstream) {
            int replacements;
            @Override public void visitMethodInsn(int opcode,String owner,String name,String descriptor,boolean isInterface) {
                if (opcode == Opcodes.INVOKEINTERFACE && owner.equals(LIQUID.replace('.','/'))
                        && name.equals("placeLiquid") && descriptor.equals(liquidDescriptor)) {
                    // Keep the receiver/position/state/fluid unchanged for every unmarked cell.
                    super.visitVarInsn(Opcodes.ALOAD,0);
                    super.visitMethodInsn(Opcodes.INVOKESTATIC,BRIDGE,"placeLiquid","("+"Ljava/lang/Object;".repeat(6)+")Z",false);
                    replacements++;
                } else super.visitMethodInsn(opcode,owner,name,descriptor,isInterface);
            }
            @Override public void visitEnd() {
                if (replacements != 2) throw new IllegalStateException("Native template liquid call layout changed: "+replacements);
                super.visitEnd();
            }
        };
    }

    private Object[] append(Object element, Object settings) {
        var left = (Optional<?>) nms.call(nms.eitherLeft,nms.read(nms.elementTemplate, element));
        if (left.isEmpty()) return null; // inline templates have no ID and are never ours
        String id = left.get().toString();
        var layout = layouts.get(id);
        if (layout == null) return null;
        var dry = new Object[]{null,new HashSet<>()};
        var handler = (InvocationHandler) (proxy, method, args) -> {
            if (method.equals(nms.finalizeMethod)) return finalizeKitchen(id,layout,dry,args);
            if (method.isDefault()) return InvocationHandler.invokeDefault(proxy,method,args);
            return switch (method.getName()) {
                case "toString" -> "KaleidoscopeKitchenPlacement["+id+"]";
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                default -> throw new IllegalStateException("Transient village processor cannot be serialized: "+method);
            };
        };
        var proxy = Proxy.newProxyInstance(nms.processor.getClassLoader(),new Class<?>[]{nms.processor},handler);
        nms.call(nms.addProcessor,settings,proxy);
        return new Object[]{(Runnable) () -> nms.call(nms.popProcessor,settings,proxy),dry};
    }

    @SuppressWarnings("unchecked")
    private List<?> finalizeKitchen(String id, Map<Cell,Integer> layout, Object[] dry,Object[] args) {
        Object region = args[0], origin = args[1], settings = args[5];
        var source = (List<?>) args[3];
        var result = (List<?>) args[4];
        if (!nms.region.isInstance(region)) return result;
        Object bounds = nms.call(nms.boundingBox,settings);
        if (bounds == null || !((Enum<?>) nms.call(nms.mirror,settings)).name().equals("NONE"))
            throw new IllegalStateException("Unexpected native placement settings for "+id);

        // 26.3 may clip the native processor's input list before the finalizers run. Validate only this
        // slice, but compute its expected coordinates from the pinned full layout, never from observed lights.
        var needed = new HashMap<Object,Integer>();
        var sourceExpected = new HashMap<Cell,Integer>();
        layout.forEach((local,original) -> {
            Object at = nms.call(nms.offset,nms.call(nms.relative,null,settings,nms.pos(local)),origin);
            if (Boolean.TRUE.equals(nms.call(nms.inside,bounds,at))) {
                if (needed.put(at,original) != null) throw new IllegalStateException("Duplicate clipped kitchen marker in "+id);
                sourceExpected.put(local,original);
            }
        });
        if (needed.isEmpty()) return result;
        if (dry[0]!=null && dry[0]!=region) throw new IllegalStateException("Multiple native accessors in one kitchen placement");
        dry[0]=region;
        for (var info : source) {
            Object local = nms.call(nms.infoPos,info);
            Integer original = sourceExpected.remove(nms.cell(local));
            if (original == null) continue;
            if (nms.dryLevel(nms.call(nms.infoState,info)) != original || nms.call(nms.infoNbt,info) != null)
                throw new IllegalStateException("Source kitchen marker changed in "+id+" at "+local);
        }
        if (!sourceExpected.isEmpty()) throw new IllegalStateException("Missing clipped source kitchen markers in "+id+": "+sourceExpected.keySet());
        Object center = nms.call(nms.center,region);
        int cx = (int)nms.call(nms.chunkX,center), cz = (int)nms.call(nms.chunkZ,center);
        Object chunk = nms.call(nms.regionChunk,region,cx,cz);
        var blocks = new ArrayList<Object>(result.size());
        Set<Object> replaced = new HashSet<>();
        for (var info : result) {
            Object at = nms.call(nms.infoPos,info);
            Integer original = needed.remove(at);
            if (original == null) {
                if (replaced.contains(at)) throw new IllegalStateException("Duplicate processed kitchen marker in "+id+" at "+at);
                blocks.add(info);
                continue;
            }
            replaced.add(at);
            var pos = nms.cell(at);
            if ((pos.x() >> 4) != cx || (pos.z() >> 4) != cz || !WorldStorageInjector.isSectionInjected(nms.call(nms.getSection,chunk,nms.call(nms.sectionIndex,chunk,pos.y()))))
                throw new IllegalStateException("No owned CE generation section for "+id+" at "+at);
            int level = nms.dryLevel(nms.call(nms.infoState,info));
            if ((level != original && (original != 3 || (level != 4 && level != 5))) || nms.call(nms.infoNbt,info) != null)
                throw new IllegalStateException("Processed kitchen marker changed in "+id+" at "+at);
            // Feed the unturned CE state: native StructureTemplate mirrors/rotates this list afterwards.
            var state = states.resolve(id,VillageKitchenStates.Turn.NONE,level).customBlockState().minecraftState();
            // Source stove, crops and ristras are all dry. CE's proxy classes implement LiquidBlockContainer
            // even for those states; the native waterlogging pass must not ask such a proxy to place EMPTY.
            ((Set<Object>)dry[1]).add(at);
            blocks.add(nms.info(at,state));
        }
        if (!needed.isEmpty()) throw new IllegalStateException("Native crop chain omitted markers from "+id+": "+needed.keySet());
        return blocks;
    }

    @Override public void close() {
        synchronized (nms.pool.getClassLoader()) {
            if (closed) return;
            try { callback.set(null,null); }
            catch (IllegalAccessException error) { throw new IllegalStateException("Cannot detach village placement callback", error); }
            closed = true;
            if (!transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))
                throw new IllegalStateException("Native kitchen placement reset rejected");
        }
    }

    private static final class Native {
        final Class<?> pool = type(POOL), region = type(MC+"server.level.WorldGenRegion"), processor = type(TM+"StructureProcessor"), liquid = type(LIQUID);
        final Constructor<?> infoConstructor, posConstructor;
        final Field elementTemplate;
        final Method poolPlace, templatePlace, placeLiquid, eitherLeft, getBlock, getValue, finalizeMethod, addProcessor, popProcessor, boundingBox, mirror, inside,
                offset, relative, x, y, z, center, chunkX, chunkZ, regionChunk, sectionIndex, getSection, infoPos, infoState, infoNbt;
        final Object light, level, waterlogged;

        Native() throws ReflectiveOperationException {
            var settings = type(TM+"StructurePlaceSettings");
            var template = type(TM+"StructureTemplate");
            var state = type(MC+"world.level.block.state.BlockState");
            var pos = type(MC+"core.BlockPos");
            var vec = type(MC+"core.Vec3i");
            var box = type(MC+"world.level.levelgen.structure.BoundingBox");
            var info = type(TM+"StructureTemplate$StructureBlockInfo");
            var chunk = type(MC+"world.level.chunk.ChunkAccess");
            var chunkPos = type(MC+"world.level.ChunkPos");
            elementTemplate = pool.getDeclaredField("template");
            if (!elementTemplate.trySetAccessible()) throw new IllegalAccessException("SinglePoolElement.template");
            eitherLeft = elementTemplate.getType().getMethod("left");
            var accessor = type(MC+"world.level.ServerLevelAccessor");
            var random = type(MC+"util.RandomSource");
            var rotationType = type(MC+"world.level.block.Rotation");
            poolPlace = pool.getMethod("place",type(TM+"StructureTemplateManager"),type(MC+"world.level.WorldGenLevel"),
                    type(MC+"world.level.StructureManager"),type(MC+"world.level.chunk.ChunkGenerator"),pos,pos,
                    rotationType,box,random,type(TM+"LiquidSettings"),boolean.class);
            templatePlace = template.getMethod("placeInWorld",accessor,pos,pos,settings,random,int.class);
            placeLiquid = liquid.getMethod("placeLiquid",type(MC+"world.level.LevelAccessor"),pos,state,type(MC+"world.level.material.FluidState"));
            finalizeMethod = processor.getMethod("finalizeProcessing",accessor,pos,pos,List.class,List.class,settings);
            addProcessor = settings.getMethod("addProcessor",processor);
            popProcessor = settings.getMethod("popProcessor",processor);
            boundingBox = settings.getMethod("getBoundingBox"); mirror = settings.getMethod("getMirror");
            inside = box.getMethod("isInside",vec);
            relative = template.getMethod("calculateRelativePosition",settings,pos);
            offset = pos.getMethod("offset",vec);
            x = vec.getMethod("getX"); y = vec.getMethod("getY"); z = vec.getMethod("getZ");
            center = region.getMethod("getCenter"); chunkX = chunkPos.getMethod("x"); chunkZ = chunkPos.getMethod("z");
            regionChunk = region.getMethod("getChunk",int.class,int.class);
            sectionIndex = chunk.getMethod("getSectionIndex",int.class); getSection = chunk.getMethod("getSection",int.class);
            infoPos = info.getMethod("pos"); infoState = info.getMethod("state"); infoNbt = info.getMethod("nbt");
            infoConstructor = info.getConstructor(pos,state,type(MC+"nbt.CompoundTag"));
            posConstructor = pos.getConstructor(int.class,int.class,int.class);
            getBlock = state.getMethod("getBlock");
            getValue = state.getMethod("getValue",type(MC+"world.level.block.state.properties.Property"));
            light = type(MC+"world.level.block.Blocks").getField("LIGHT").get(null);
            var lightClass = type(MC+"world.level.block.LightBlock");
            level = lightClass.getField("LEVEL").get(null); waterlogged = lightClass.getField("WATERLOGGED").get(null);
        }
        private static Class<?> type(String name) throws ClassNotFoundException { return Class.forName(name); }
        Object call(Method method,Object owner,Object... args) {
            try { return method.invoke(owner,args); }
            catch (InvocationTargetException error) {
                if (error.getCause() instanceof RuntimeException failure) throw failure;
                if (error.getCause() instanceof Error failure) throw failure;
                throw new IllegalStateException("Native village placement: "+method,error.getCause());
            } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native village placement: "+method,error); }
        }
        Object read(Field field,Object owner) {
            try { return field.get(owner); }
            catch (IllegalAccessException error) { throw new IllegalStateException("Cannot read native template ID",error); }
        }
        Cell cell(Object v) { return new Cell((int)call(x,v),(int)call(y,v),(int)call(z,v)); }
        int dryLevel(Object state) {
            return call(getBlock,state)==light && Boolean.FALSE.equals(call(getValue,state,waterlogged)) ? (int)call(getValue,state,level) : -1;
        }
        Object pos(Cell cell) { return create(posConstructor,cell.x(),cell.y(),cell.z()); }
        Object info(Object at,Object state) { return create(infoConstructor,at,state,null); }
        private Object create(Constructor<?> constructor,Object... args) {
            try { return constructor.newInstance(args); }
            catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot create native village value "+constructor,error); }
        }
    }
}
