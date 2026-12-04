package ict.minesunshineone.kaleido.tundra;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

import java.lang.ref.WeakReference;

public final class CaptainClientPrediction {
    private static final TrackedClientEffect STATE = new TrackedClientEffect();
    private static WeakReference<ClientPacketListener> acknowledged = new WeakReference<>(null);
    private static final int[][] OFFSETS = {{1,0,1},{1,0,0},{1,-1,0},{1,0,-1},{0,0,1},{0,0,0},{0,-1,0},{0,0,-1},{-1,0,1},{-1,0,0},{-1,-1,0},{-1,0,-1}};

    private CaptainClientPrediction() { }
    public static void offer(ClientPacketListener listener, byte[] data) {
        if (data == null || data.length != 0 || Minecraft.getInstance().getConnection() != listener || acknowledged.get() == listener) return;
        acknowledged = new WeakReference<>(listener);
        // Answer only the explicit server offer. This advertises the predictor, not effect state or a move.
        listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(TundraTrackedPayload.CAPTAIN_OFFER.id())));
    }
    public static void receive(ClientPacketListener listener, byte[] data) { STATE.receive(listener, data); }
    public static void forget(ClientPacketListener listener, int id) { STATE.forget(listener, id); }

    public static Vec3 collide(Entity actor, Vec3 movement) {
        if (movement.y > 0 || actor.isShiftKeyDown() || !STATE.active(actor)) return movement;
        var level = actor.level(); var source = actor.blockPosition();
        var bounds = Shapes.create(actor.getBoundingBox().inflate(.5));
        double y = movement.y;
        for (var offset : OFFSETS) {
            BlockPos pos = source.offset(offset[0], offset[1], offset[2]);
            var fluid = level.getFluidState(pos);
            if (fluid.isEmpty() || !fluid.is(FluidTags.WATER)) continue;
            var shifted = Shapes.block().move(pos.getX(), pos.getY() + fluid.getOwnHeight(), pos.getZ());
            if (Shapes.joinIsNotEmpty(shifted, bounds, BooleanOp.AND))
                y = Math.max(y, shifted.max(Direction.Axis.Y) - actor.getY() - 1.0);
        }
        if (y <= movement.y) return movement;
        actor.fallDistance = 0;
        actor.setOnGround(true);
        return new Vec3(movement.x, y, movement.z);
    }
}
