package fr.parissaclay.dkai.mining.lcm;

import java.util.BitSet;
import java.util.Set;

public final class LCMResult {
    public final Set<BitSet> closedFrequentItemsets;
    public final long elapsedNanos;

    public LCMResult(Set<BitSet> closedFrequentItemsets, long elapsedNanos) {
        this.closedFrequentItemsets = closedFrequentItemsets;
        this.elapsedNanos = elapsedNanos;
    }

    public double elapsedMillis() {
        return elapsedNanos / 1_000_000.0;
    }
}
