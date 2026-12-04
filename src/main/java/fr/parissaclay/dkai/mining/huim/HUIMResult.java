package fr.parissaclay.dkai.mining.huim;

import java.util.BitSet;
import java.util.List;
import java.util.Map;

public final class HUIMResult {
    /** High-utility itemsets (real utility >= threshold delta). */
    public final List<BitSet> highUtilityItemsets;
    /** Real utility of each returned HUI (same keys as highUtilityItemsets). */
    public final Map<BitSet, Long> utility;
    public final long elapsedNanos;

    public HUIMResult(List<BitSet> highUtilityItemsets, Map<BitSet, Long> utility, long elapsedNanos) {
        this.highUtilityItemsets = highUtilityItemsets;
        this.utility = utility;
        this.elapsedNanos = elapsedNanos;
    }

    public double elapsedMillis() {
        return elapsedNanos / 1_000_000.0;
    }
}
