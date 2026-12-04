package ict.minesunshineone.kaleido.tundra;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FluidState;

public final class LavaSwimClientPrediction {
    private static final TrackedClientEffect STATE = new TrackedClientEffect();

    private LavaSwimClientPrediction() { }

    public static void receive(ClientPacketListener listener, byte[] data) { STATE.receive(listener, data); }
    public static void forget(ClientPacketListener listener, int id) { STATE.forget(listener, id); }
    public static boolean active(Entity entity) { return STATE.active(entity); }

    public static FluidState activeLava(Entity entity) {
        if (!active(entity)) return null;
        var state = entity.level().getFluidState(entity.blockPosition());
        return state.is(FluidTags.LAVA) ? state : null;
    }
}
