package ict.minesunshineone.kaleido.tundra;

import java.lang.ref.WeakReference;
import java.util.List;

/** Revision-1, server-to-client signal carried only in the recipient's native entity-type tag snapshot. */
public final class TundraPredictionWire {
    private TundraPredictionWire() { }
    public static final String NAMESPACE = "ict_kaleidoscope";
    public static final String ACTIVE_TAG = "tundra_prediction/v1";

    public static float speed(float friction) {
        return 1.1f + Math.max(1 - friction, 0) * .5f;
    }

    public static boolean active(List<Integer> memberIds, int playerType) {
        return playerType >= 0 && memberIds != null && memberIds.size() == 1 && memberIds.getFirst() == playerType;
    }

    /** Main-thread state; an old listener cannot enable movement for a different connection. */
    public static final class Session {
        private WeakReference<Object> enabledListener;

        public void accept(Object listener, Object currentListener, boolean hasEntitySnapshot, List<Integer> memberIds, int playerType) {
            if (listener == null || listener != currentListener || !hasEntitySnapshot) return;
            enabledListener = active(memberIds, playerType) ? new WeakReference<>(listener) : null;
        }

        public boolean enabled(Object currentListener) {
            return currentListener != null && enabledListener != null && enabledListener.get() == currentListener;
        }
    }
}
