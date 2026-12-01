package ict.minesunshineone.cookery.util;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.world.BlockPos;

/** Optional newer CE hook. Callers retain their region-owned load/validation retry on the older API. */
public final class ChunkLoadSubscriptions {
    private static final Method SUBSCRIBE = find();
    private ChunkLoadSubscriptions() {}

    private static Method find() {
        try { return BlockEntityController.class.getMethod("subscribeChunkLoad", BlockPos.class, Runnable.class); }
        catch (NoSuchMethodException olderApi) { return null; }
    }

    public static void whenAvailable(BlockEntityController owner, BlockPos pos, Runnable callback) {
        if (SUBSCRIBE == null) return;
        try { SUBSCRIBE.invoke(owner, pos, callback); }
        catch (InvocationTargetException error) {
            if (error.getCause() instanceof RuntimeException failure) throw failure;
            if (error.getCause() instanceof Error failure) throw failure;
            throw new IllegalStateException("Cannot subscribe to neighbor chunk", error.getCause());
        } catch (IllegalAccessException error) { throw new IllegalStateException("Cannot access CE chunk subscription", error); }
    }
}
