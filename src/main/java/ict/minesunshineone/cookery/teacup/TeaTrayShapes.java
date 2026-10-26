package ict.minesunshineone.cookery.teacup;

import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.proxy.minecraft.world.phys.AABBProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.shapes.ShapesProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.state.BlockBehaviourProxy;
import org.bukkit.event.*;
import java.util.*;

/** Source tray collision/selection is fixed; no block ticker is needed. */
public final class TeaTrayShapes implements BlockShape, Listener, AutoCloseable {
    private record Binding(BlockShape original, List<Object> states) { }
    private final Map<DelegatingBlock, Binding> bindings = new IdentityHashMap<>();
    private final Object shape = ShapesProxy.INSTANCE.create(AABBProxy.INSTANCE.newInstance(1d/16, 0, 1d/16, 15d/16, 2d/16, 15d/16));
    @EventHandler public void reload(CraftEngineReloadEvent event) {
        close();
        for (var block : CraftEngineBlocks.loadedBlocks().values()) {
            if (TeaTrayBehavior.from(block.defaultState()) == null) continue;
            for (var state : block.getPossibleStates(new CompoundTag())) {
                Object raw = state.customBlockState().minecraftState(); Object owner = BlockStateUtils.getBlockOwner(raw);
                if (!(owner instanceof DelegatingBlock delegate)) throw new IllegalStateException("Tea tray block cannot delegate its shape");
                bindings.computeIfAbsent(delegate, ignored -> new Binding(delegate.shapeDelegate().value(), new ArrayList<>())).states.add(raw);
                delegate.shapeDelegate().bindValue(this); BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.initCache(raw);
            }
        }
    }
    @Override public Object getShape(Object block, Object[] args) { return shape; }
    @Override public Object getCollisionShape(Object block, Object[] args) { return shape; }
    @Override public Object getSupportShape(Object block, Object[] args) { return shape; }
    // CE 26.10 uses typed shape arguments; retain its descriptors alongside the older published API.
    public Object getShape(Object block, Object state, Object world, Object pos, Object context) { return shape; }
    public Object getCollisionShape(Object block, Object state, Object world, Object pos, Object context) { return shape; }
    public Object getSupportShape(Object block, Object state, Object world, Object pos) { return shape; }
    @Override public void close() {
        bindings.forEach((block, binding) -> {
            if (block.shapeDelegate().value() != this) return;
            block.shapeDelegate().bindValue(binding.original); binding.states.forEach(state -> BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.initCache(state));
        }); bindings.clear();
    }
}
