package ict.minesunshineone.kaleido.tundra;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;

import java.lang.ref.WeakReference;
import java.util.UUID;

/** The server owns the effect clock; only this session's LocalPlayer can consume its jump budget. */
public final class MultiJumpClientPrediction {
    private static WeakReference<ClientPacketListener> owner = new WeakReference<>(null);
    private static UUID identity;
    private static int amplifier = -1;

    private MultiJumpClientPrediction() { }

    public static void offer(ClientPacketListener listener, byte[] data) {
        if (data == null || data.length != 0 || Minecraft.getInstance().getConnection() != listener) return;
        listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(TundraTrackedPayload.LIQUOR_MOTION_OFFER.id())));
    }

    public static void receive(ClientPacketListener listener, byte[] data) {
        var mc = Minecraft.getInstance();
        if (mc.getConnection() != listener || mc.player == null) return;
        Integer n = TundraPredictionWire.readJumpAmplifier(data);
        if (n == null) return;
        owner = new WeakReference<>(listener);
        identity = mc.player.getUUID();
        amplifier = n;
    }

    public static int amplifier(LocalPlayer actor) {
        var mc = Minecraft.getInstance();
        return mc.player == actor && mc.getConnection() != null && mc.getConnection() == owner.get()
                && actor.getUUID().equals(identity) ? amplifier : -1;
    }
}
