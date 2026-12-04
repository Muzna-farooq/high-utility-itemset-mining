package fr.parissaclay.dkai.mining.apriori;

import java.util.List;
import java.util.Map;
import java.util.BitSet;

/**
 * Instrumented result of an Apriori run (Milestone 2): the extracted
 * frequent itemsets, along with the number of candidates generated and the
 * number of frequent itemsets retained at each level k, the cumulative time
 * at the end of each level k, and the total execution time.
 */
public final class AprioriResult {

    public final List<BitSet> frequentItemsets;
    public final Map<Integer, Integer> candidatesPerLevel;
    public final Map<Integer, Integer> frequentPerLevel;
    /** Milliseconds from the start of the run through the end of level k. */
    public final Map<Integer, Double> cumulativeMillisPerLevel;
    public final long elapsedNanos;

    public AprioriResult(List<BitSet> frequentItemsets,
                          Map<Integer, Integer> candidatesPerLevel,
                          Map<Integer, Integer> frequentPerLevel,
                          long elapsedNanos) {
        this(frequentItemsets, candidatesPerLevel, frequentPerLevel, Map.of(), elapsedNanos);
    }

    public AprioriResult(List<BitSet> frequentItemsets,
                          Map<Integer, Integer> candidatesPerLevel,
                          Map<Integer, Integer> frequentPerLevel,
                          Map<Integer, Double> cumulativeMillisPerLevel,
                          long elapsedNanos) {
        this.frequentItemsets = frequentItemsets;
        this.candidatesPerLevel = candidatesPerLevel;
        this.frequentPerLevel = frequentPerLevel;
        this.cumulativeMillisPerLevel = cumulativeMillisPerLevel;
        this.elapsedNanos = elapsedNanos;
    }

    public double elapsedMillis() {
        return elapsedNanos / 1_000_000.0;
    }

    /** Total number of candidates generated over all levels. */
    public int totalCandidates() {
        return candidatesPerLevel.values().stream().mapToInt(Integer::intValue).sum();
    }
}
