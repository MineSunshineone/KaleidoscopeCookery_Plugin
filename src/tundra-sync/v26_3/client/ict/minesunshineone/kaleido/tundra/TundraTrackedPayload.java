package ict.minesunshineone.kaleido.tundra;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Native gameplay payload with an expected body size for each prediction channel. */
public record TundraTrackedPayload(Type<TundraTrackedPayload> type, byte[] data) implements CustomPacketPayload {
    public static final Type<TundraTrackedPayload> TYPE = type(TundraPredictionWire.TRACKED_CHANNEL);
    public static final Type<TundraTrackedPayload> TROPICAL_TYPE = type(TundraPredictionWire.TROPICAL_CHANNEL);
    public static final Type<TundraTrackedPayload> CAPTAIN_TYPE = type("captain_prediction/tracked_v1");
    public static final Type<TundraTrackedPayload> CAPTAIN_OFFER = type("captain_collision_v1");
    public static final Type<TundraTrackedPayload> GRASS_TYPE = type("grass_stealth_render/tracked_v1");
    public static final Type<TundraTrackedPayload> DREAM_TYPE = type("dream_motion/tracked_v1");
    public static final Type<TundraTrackedPayload> NUMB_TYPE = type("numb_crosshair/self_v1");
    public static final Type<TundraTrackedPayload> TIPSY_TYPE = type("tipsy_prediction/tracked_v1");
    public static final Type<TundraTrackedPayload> LAVA_SWIM_TYPE = type("lava_swim_prediction/tracked_v1");
    public static final Type<TundraTrackedPayload> REVERSE_GRAVITY_TYPE = type("reverse_gravity_prediction/gated_v1");
    public static final Type<TundraTrackedPayload> LIQUOR_MOTION_OFFER = type("liquor_motion_v1");
    public static final Type<TundraTrackedPayload> CHEF_APPEARANCE = type("chef_appearance/tracked_v1");
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> CHEF_APPEARANCE_CODEC = codec(CHEF_APPEARANCE);
    public static final Type<TundraTrackedPayload> GLASSWARE_TYPE = type("glassware_shape/v1");
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> GLASSWARE_CODEC = codec(GLASSWARE_TYPE, 1, false);
    public static final Type<TundraTrackedPayload> WET_FLOOR_PAINTING = type("painting_wet_floor/v1");
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> WET_FLOOR_PAINTING_CODEC = codec(WET_FLOOR_PAINTING, 1, false);
    public static final Type<TundraTrackedPayload> PAINTING_SHAPES = type("painting_shapes/v1");
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> PAINTING_SHAPES_CODEC = codec(PAINTING_SHAPES, 1, false);
    public static final Type<TundraTrackedPayload> MULTI_JUMP_TYPE = type("multi_jump_prediction/self_v1");
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> LIQUOR_MOTION_OFFER_CODEC = codec(LIQUOR_MOTION_OFFER, 0, false);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> MULTI_JUMP_CODEC = codec(MULTI_JUMP_TYPE, Integer.BYTES, false);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> REVERSE_GRAVITY_CODEC = codec(REVERSE_GRAVITY_TYPE);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> CODEC = codec(TYPE);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> TROPICAL_CODEC = codec(TROPICAL_TYPE);

    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> CAPTAIN_CODEC = codec(CAPTAIN_TYPE);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> CAPTAIN_OFFER_CODEC = codec(CAPTAIN_OFFER);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> GRASS_CODEC = codec(GRASS_TYPE);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> DREAM_CODEC = codec(DREAM_TYPE);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> NUMB_CODEC = codec(NUMB_TYPE);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> TIPSY_CODEC = codec(TIPSY_TYPE);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> LAVA_SWIM_CODEC = codec(LAVA_SWIM_TYPE);

    public static final Type<TundraTrackedPayload> OIL_PRESS = type(OilPressMotion.CHANNEL);
    public static final StreamCodec<FriendlyByteBuf, TundraTrackedPayload> OIL_PRESS_CODEC = codec(OIL_PRESS, OilPressMotion.WIRE_BYTES, false);

    private static Type<TundraTrackedPayload> type(String path) {
        return new Type<>(Identifier.fromNamespaceAndPath(TundraPredictionWire.NAMESPACE, path));
    }

    private static StreamCodec<FriendlyByteBuf, TundraTrackedPayload> codec(Type<TundraTrackedPayload> type) {
        return codec(type, TundraPredictionWire.TRACKED_BYTES, true);
    }

    private static StreamCodec<FriendlyByteBuf, TundraTrackedPayload> codec(Type<TundraTrackedPayload> type, int bytes, boolean allowReset) {
        return CustomPacketPayload.codec((payload, buffer) -> buffer.writeBytes(payload.data), buffer -> {
            int length = buffer.readableBytes();
            if (length != bytes && !(length == 0 && allowReset)) {
                buffer.skipBytes(length);
                return new TundraTrackedPayload(type, null);
            }
            byte[] body = new byte[length];
            buffer.readBytes(body);
            return new TundraTrackedPayload(type, body);
        });
    }
}
