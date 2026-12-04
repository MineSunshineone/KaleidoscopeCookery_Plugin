package ict.minesunshineone.kaleido.tundra;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;

/** Applies only to the local actor, using the source Mod's actual movement-support position and arithmetic. */
public final class TundraClientPrediction {
    private static final Identifier ACTIVE = Identifier.fromNamespaceAndPath(TundraPredictionWire.NAMESPACE, TundraPredictionWire.ACTIVE_TAG);
    private static final TundraPredictionWire.Session SESSION = new TundraPredictionWire.Session();

    private TundraClientPrediction() { }

    public static void receive(ClientPacketListener listener, ClientboundUpdateTagsPacket packet) {
        var entityTypes = packet.tags().get(Registries.ENTITY_TYPE);
        if (entityTypes == null) return;
        var mc = Minecraft.getInstance();
        // The gameplay handler calls this after applying the snapshot on its owning client thread.
        SESSION.accept(listener, mc.getConnection(), true, entityTypes.tags().get(ACTIVE), BuiltInRegistries.ENTITY_TYPE.getId(EntityTypes.PLAYER));
    }

    public static Float factor(Entity actor) {
        var mc = Minecraft.getInstance();
        if (actor != mc.player || !SESSION.enabled(mc.getConnection()) || !actor.isAlive() || actor.isSpectator()) return null;
        var block = actor.level().getBlockState(actor.getBlockPosBelowThatAffectsMyMovement()).getBlock();
        if (block != Blocks.SNOW && block != Blocks.SNOW_BLOCK && block != Blocks.POWDER_SNOW && block != Blocks.PACKED_ICE &&
                block != Blocks.ICE && block != Blocks.FROSTED_ICE && block != Blocks.BLUE_ICE) return null;
        return TundraPredictionWire.speed(block.getFriction());
    }
}
