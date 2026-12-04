package ict.minesunshineone.kaleido.tundra;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public final class TropicalClientPrediction {
    private static final TrackedClientEffect STATE = new TrackedClientEffect();

    private TropicalClientPrediction() { }

    public static void receive(ClientPacketListener listener, byte[] data) { STATE.receive(listener, data); }
    public static void forget(ClientPacketListener listener, int id) { STATE.forget(listener, id); }

    public static Float factor(LivingEntity actor) {
        // Source gates on the dimension resource key, not on dimension effects or an environment label.
        if (!actor.level().dimension().equals(Level.NETHER) || !STATE.active(actor)) return null;
        float friction = actor.level().getBlockState(actor.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction();
        return TundraPredictionWire.tropicalSpeed(friction, (float) actor.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY));
    }
}
