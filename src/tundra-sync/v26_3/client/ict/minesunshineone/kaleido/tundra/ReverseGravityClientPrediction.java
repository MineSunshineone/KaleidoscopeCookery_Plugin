package ict.minesunshineone.kaleido.tundra;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** World Liquor's authoritative transition is independent of the camera target and of Tipsy. */
public final class ReverseGravityClientPrediction {
    private static final TrackedClientEffect STATE = new TrackedClientEffect();

    private ReverseGravityClientPrediction() { }

    public static void receive(ClientPacketListener listener, byte[] data) { STATE.receive(listener, data); }
    public static void forget(ClientPacketListener listener, int id) { STATE.forget(listener, id); }
    public static boolean active(Entity entity) { return entity instanceof Player && STATE.active(entity); }
    public static float cameraRoll() { return active(Minecraft.getInstance().player) ? 540.35394F : 0.0F; }
    public static Vec3 offsetEye(Entity entity, Vec3 position) {
        return position.add(0.0, entity.getBbHeight() - 2.0 * entity.getEyeHeight(), 0.0);
    }
}
