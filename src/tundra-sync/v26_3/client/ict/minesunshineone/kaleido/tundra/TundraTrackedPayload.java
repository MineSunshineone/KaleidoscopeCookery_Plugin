package ict.minesunshineone.kaleido.tundra;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Native gameplay custom payload; the body is exactly a tracked transition or an empty reset. */
public record TundraTrackedPayload(byte[] data) implements CustomPacketPayload {
    public static final Type<TundraTrackedPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(
            TundraPredictionWire.NAMESPACE, TundraPredictionWire.TRACKED_CHANNEL));
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> CODEC = CustomPacketPayload.codec(
            (payload, buffer) -> buffer.writeBytes(payload.data), buffer -> {
                int length = buffer.readableBytes();
                if (length != 0 && length != TundraPredictionWire.TRACKED_BYTES) {
                    buffer.skipBytes(length);
                    return new TundraTrackedPayload(null);
                }
                byte[] body = new byte[length];
                buffer.readBytes(body);
                return new TundraTrackedPayload(body);
            });

    @Override public Type<TundraTrackedPayload> type() { return TYPE; }
}
