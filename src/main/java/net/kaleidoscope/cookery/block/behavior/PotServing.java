package net.kaleidoscope.cookery.block.behavior;

import net.momirealms.craftengine.core.util.Key;

import java.util.Objects;

/** Finished-pot output consumes exact held carrier IDs, never their underlying vanilla material. */
final class PotServing {
    private PotServing() {}

    static boolean matches(Key carrier, Key heldItem) {
        return Objects.equals(carrier, heldItem);
    }

    static boolean covers(Key carrier, Key heldItem, int heldCount, int portions) {
        return portions > 0 && matches(carrier, heldItem) && (carrier == null || heldCount >= portions);
    }
}
