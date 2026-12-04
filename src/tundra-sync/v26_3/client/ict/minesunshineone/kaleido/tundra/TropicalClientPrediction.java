package ict.minesunshineone.kaleido.tundra;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tracks authoritative carrier identities without mixing local and remote entity lifetimes. */
public final class TropicalClientPrediction {
    private static final Map<Integer, UUID> REMOTE = new HashMap<>();
    private static WeakReference<ClientLevel> trackedWorld = new WeakReference<>(null);
    private static WeakReference<ClientPacketListener> ownListener = new WeakReference<>(null);
    private static UUID ownCarrier;

    private TropicalClientPrediction() { }

    public static void receive(ClientPacketListener listener, byte[] data) {
        var mc = Minecraft.getInstance();
        if (data == null || mc.getConnection() != listener || mc.level == null) return;
        if (trackedWorld.get() != mc.level) {
            REMOTE.clear();
            trackedWorld = new WeakReference<>(mc.level);
        }
        if (data.length == 0) {
            REMOTE.clear();
            ownCarrier = null;
            ownListener.clear();
            return;
        }
        var update = TundraPredictionWire.Tracked.read(data);
        if (update == null) return;
        var own = mc.player;
        if (own != null && own.getId() == update.entityId() && own.getUUID().equals(update.identity())) {
            ownCarrier = update.enabled() ? update.identity() : null;
            ownListener = new WeakReference<>(listener);
        } else if (mc.level.getEntity(update.entityId()) instanceof LivingEntity actor && actor.getUUID().equals(update.identity())) {
            if (update.enabled()) REMOTE.put(update.entityId(), update.identity());
            else REMOTE.remove(update.entityId(), update.identity());
        }
    }

    public static void forget(ClientPacketListener listener, int id) {
        var mc = Minecraft.getInstance();
        if (mc.getConnection() == listener && mc.level != null && trackedWorld.get() == mc.level) REMOTE.remove(id);
    }

    public static Float factor(LivingEntity actor) {
        // Source gates on the resource dimension, not on dimension effects or an environment label.
        if (!actor.level().isClientSide() || !actor.level().dimension().equals(Level.NETHER)) return null;
        var mc = Minecraft.getInstance();
        if (actor.level() != mc.level) return null;
        boolean carrier = actor == mc.player
                ? mc.getConnection() != null && ownListener.get() == mc.getConnection() && actor.getUUID().equals(ownCarrier)
                : trackedWorld.get() == mc.level && actor.getUUID().equals(REMOTE.get(actor.getId()));
        if (!carrier) return null;
        float friction = actor.level().getBlockState(actor.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction();
        return TundraPredictionWire.tropicalSpeed(friction, (float) actor.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY));
    }
}
