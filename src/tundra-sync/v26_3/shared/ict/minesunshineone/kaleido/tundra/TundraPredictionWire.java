package ict.minesunshineone.kaleido.tundra;

import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.UUID;

/** Server-to-client local projection markers and tracked entity transitions. */
public final class TundraPredictionWire {
    private TundraPredictionWire() { }
    public static final String NAMESPACE = "ict_kaleidoscope";
    public static final String ACTIVE_TAG = "tundra_prediction/v1";
    public static final String SYNTHETIC_SNOW_TAG = "tundra_prediction/synthetic_snow_v1";
    public static final String TRACKED_CHANNEL = "tundra_prediction/tracked_v1";
    public static final String TROPICAL_CHANNEL = "tropical_prediction/tracked_v1";
    public static final int TRACKED_BYTES = Integer.BYTES + 2 * Long.BYTES + 1;

    public record Tracked(int entityId, UUID identity, boolean enabled) {
        public byte[] encode() {
            return ByteBuffer.allocate(TRACKED_BYTES).putInt(entityId).putLong(identity.getMostSignificantBits())
                    .putLong(identity.getLeastSignificantBits()).put((byte) (enabled ? 1 : 0)).array();
        }

        public static Tracked read(byte[] data) {
            if (data == null || data.length != TRACKED_BYTES || data[TRACKED_BYTES - 1] < 0 || data[TRACKED_BYTES - 1] > 1) return null;
            var input = ByteBuffer.wrap(data);
            return new Tracked(input.getInt(), new UUID(input.getLong(), input.getLong()), input.get() == 1);
        }
    }

    public static Integer readJumpAmplifier(byte[] bytes) {
        if (bytes == null || bytes.length != Integer.BYTES) return null;
        int n = ByteBuffer.wrap(bytes).getInt();
        return n >= -1 && n <= 255 ? n : null;
    }

    /** Source jump counter: refill on support, consume only a fresh press in the falling direction. */
    public static final class MultiJump {
        private int remaining;
        private boolean held;

        public boolean step(int amplifier, boolean grounded, boolean climbable, boolean allowed, boolean falling, boolean jumping) {
            if (amplifier < 0) {remaining = 0; held = false; return false;}
            if (grounded || climbable) remaining = amplifier + 1;
            boolean use = !grounded && !held && remaining > 0 && allowed && falling && jumping;
            if (use) remaining--;
            held = jumping;
            return use;
        }
    }

    public static float speed(float friction) {
        return 1.1f + Math.max(1 - friction, 0) * .5f;
    }

    public static float tropicalSpeed(float friction, float movementEfficiency) {
        float bonus = 1.0f + Math.max(1.0f - friction, 0.0f) * .2f;
        return bonus + movementEfficiency * (1.0f - bonus);
    }

    public static double numbAngle(long nanoTime) { return nanoTime * 0.0000000022D; }
    public static float numbX(double angle) { return (float) (Math.cos(angle) * 24.0D); }
    public static float numbY(double angle) { return (float) (Math.sin(angle) * 24.0D); }

    /** Render-only self state. Both the packet listener and local actor must still be current. */
    public static final class SelfEffect {
        private WeakReference<Object> listener = new WeakReference<>(null);
        private WeakReference<Object> actor = new WeakReference<>(null);

        public void accept(Object from, Object current, Object local, int entityId, UUID id, byte[] payload) {
            if (from == null || from != current || local == null || payload == null) return;
            if (payload.length == 0) { clear(); return; }
            Tracked tracked = Tracked.read(payload);
            if (tracked == null || tracked.entityId() != entityId || !tracked.identity().equals(id)) return;
            if (!tracked.enabled()) { clear(); return; }
            listener = new WeakReference<>(from);
            actor = new WeakReference<>(local);
        }

        public boolean enabled(Object current, Object local) {
            return current != null && local != null && listener.get() == current && actor.get() == local;
        }

        private void clear() { listener.clear(); actor.clear(); }
    }

    public static float tipsyRoll(double tick) {
        return (float) (Math.sin(tick / 19.0) * 0.6 + Math.cos(tick / 13.0) * 0.3 + Math.sin(tick / 9.0) * 0.1);
    }

    public static boolean active(List<Integer> memberIds, int playerType) {
        return playerType >= 0 && memberIds != null && memberIds.size() == 1 && memberIds.getFirst() == playerType;
    }

    /** Main-thread state; an old listener cannot enable movement for a different connection. */
    public static final class Session {
        private WeakReference<Object> enabledListener;
        private boolean syntheticSnow;

        public void accept(Object listener, Object currentListener, boolean hasEntitySnapshot, List<Integer> memberIds, List<Integer> syntheticSnowIds, int playerType) {
            if (listener == null || listener != currentListener || !hasEntitySnapshot) return;
            enabledListener = active(memberIds, playerType) ? new WeakReference<>(listener) : null;
            syntheticSnow = enabledListener != null && active(syntheticSnowIds, playerType);
        }

        public boolean syntheticSnow(Object currentListener) {
            return syntheticSnow && enabled(currentListener);
        }

        public boolean enabled(Object currentListener) {
            return currentListener != null && enabledListener != null && enabledListener.get() == currentListener;
        }
    }
}
