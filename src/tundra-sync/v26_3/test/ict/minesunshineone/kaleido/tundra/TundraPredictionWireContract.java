package ict.minesunshineone.kaleido.tundra;

import java.util.List;

public final class TundraPredictionWireContract {
    public static void main(String[] args) {
        Object first = new Object(), other = new Object();
        var gate = new TundraPredictionWire.Session();
        require(!gate.enabled(first), "no handshake by default");
        gate.accept(first, first, true, List.of(159), 159);
        require(gate.enabled(first) && !gate.enabled(other), "only the signalling listener may project");
        gate.accept(first, first, false, null, 159);
        require(gate.enabled(first), "unrelated registries do not invalidate prediction");
        gate.accept(other, first, true, List.of(), 159);
        require(gate.enabled(first), "retired gameplay listener does not disable the current listener");
        gate.accept(first, other, true, List.of(159), 159);
        require(!gate.enabled(other), "queued foreign snapshot cannot enable a new connection");
        gate.accept(other, other, true, List.of(159), 159);
        require(gate.enabled(other) && !gate.enabled(first), "second connection needs its own authoritative state");
        gate.accept(other, other, true, List.of(), 159);
        require(!gate.enabled(other), "explicit restore clears");
        gate.accept(other, other, true, List.of(159, 159), 159);
        require(!gate.enabled(other), "reject malformed marker");
        gate.accept(other, other, true, List.of(159), 159);
        gate.accept(other, other, true, null, 159);
        require(!gate.enabled(other) && !gate.enabled(null), "missing marker in authoritative entity snapshot clears");
        require(TundraPredictionWire.speed(.60f) == 1.3f && TundraPredictionWire.speed(.98f) == 1.11f &&
                TundraPredictionWire.speed(.989f) == 1.1055f, "exact Java-float source coefficients");
        System.out.println("TUNDRA_PREDICTION_WIRE_CONTRACT_PASS");
    }

    private static void require(boolean accepted, String detail) {
        if (!accepted) throw new AssertionError(detail);
    }
}
