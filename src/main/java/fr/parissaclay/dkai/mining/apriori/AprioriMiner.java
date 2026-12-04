package fr.parissaclay.dkai.mining.apriori;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.NaiveMiner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/**
 * Milestone 2 — full implementation of the Apriori algorithm: candidate
 * generation by join (aprioriGen), pruning via the Apriori property,
 * frequency counting, faithful to the algorithm presented in the course.
 *
 * A readable implementation rather than the most optimized one possible
 * (no inverted index, counting by a full dataset scan at each level, via
 * {@link NaiveMiner}) is accepted: it serves as the validation baseline
 * for LCM (Milestone 3) and HUIM (Milestone 4).
 */
public final class AprioriMiner {

    private AprioriMiner() {
    }

    /**
     * Extracts all frequent itemsets (freq >= minSupportAbs), level by
     * level, instrumenting the number of candidates, the number of
     * actually frequent itemsets and the cumulative time at each level k.
     */
    public static AprioriResult mine(Dataset d, int minSupportAbs) {
        long start = System.nanoTime();

        if (minSupportAbs < 0) {
            throw new IllegalArgumentException("minSupportAbs must be >= 0");
        }

        List<BitSet> allFrequent = new ArrayList<>();
        Map<Integer, Integer> candidatesPerLevel = new LinkedHashMap<>();
        Map<Integer, Integer> frequentPerLevel = new LinkedHashMap<>();
        Map<Integer, Double> cumulativeMillis = new LinkedHashMap<>();

        // Level 1: every individual item is a candidate.
        List<int[]> currentLevel = new ArrayList<>();
        candidatesPerLevel.put(1, d.nbItems());

        for (int item = 0; item < d.nbItems(); item++) {
            BitSet singleton = new BitSet();
            singleton.set(item);
            if (NaiveMiner.freq(d, singleton) >= minSupportAbs) {
                allFrequent.add(singleton);
                currentLevel.add(new int[]{item});
            }
        }

        frequentPerLevel.put(1, currentLevel.size());
        cumulativeMillis.put(1, (System.nanoTime() - start) / 1e6);

        // Larger levels: join, prune, then count support.
        int k = 2;
        while (!currentLevel.isEmpty()) {
            List<int[]> generated = aprioriGenJoin(currentLevel);
            candidatesPerLevel.put(k, generated.size());

            List<int[]> pruned = new ArrayList<>();
            Set<BitSet> previousLevel = new HashSet<>();
            for (int[] itemset : currentLevel) {
                previousLevel.add(toBitSet(itemset));
            }

            for (int[] candidate : generated) {
                if (allSubsetsFrequent(candidate, previousLevel)) {
                    pruned.add(candidate);
                }
            }

            List<int[]> nextLevel = new ArrayList<>();
            for (int[] candidate : pruned) {
                BitSet itemset = toBitSet(candidate);
                if (NaiveMiner.freq(d, itemset) >= minSupportAbs) {
                    allFrequent.add(itemset);
                    nextLevel.add(candidate);
                }
            }

            frequentPerLevel.put(k, nextLevel.size());
            cumulativeMillis.put(k, (System.nanoTime() - start) / 1e6);
            currentLevel = nextLevel;
            k++;
        }

        long elapsed = System.nanoTime() - start;
        return new AprioriResult(allFrequent, candidatesPerLevel, frequentPerLevel, cumulativeMillis, elapsed);
    }

    /**
     * aprioriGen: join of the frequent itemsets of size k-1 sharing their
     * first k-2 sorted items. Requires increasing item identifiers.
     */
    private static List<int[]> aprioriGenJoin(List<int[]> sortedItemsets) {
        List<int[]> result = new ArrayList<>();
        if (sortedItemsets.isEmpty()) {
            return result;
        }

        List<int[]> level = new ArrayList<>(sortedItemsets);
        level.sort(AprioriMiner::compareItemsets);

        int len = level.get(0).length;
        for (int i = 0; i < level.size(); i++) {
            int[] a = level.get(i);
            for (int j = i + 1; j < level.size(); j++) {
                int[] b = level.get(j);

                if (b.length != len) {
                    continue;
                }

                boolean samePrefix = true;
                for (int p = 0; p < len - 1; p++) {
                    if (a[p] != b[p]) {
                        samePrefix = false;
                        break;
                    }
                }

                if (!samePrefix) {
                    // Because the list is lexicographically sorted, later
                    // itemsets will not regain this prefix.
                    if (len > 1 && comparePrefix(a, b, len - 1) < 0) {
                        continue;
                    }
                    continue;
                }

                if (a[len - 1] >= b[len - 1]) {
                    continue;
                }

                int[] candidate = Arrays.copyOf(a, len + 1);
                candidate[len] = b[len - 1];
                result.add(candidate);
            }
        }
        return result;
    }

    /** Checks that all subsets of size |cand|-1 belong to the previous level. */
    private static boolean allSubsetsFrequent(int[] cand, Set<BitSet> previousLevel) {
        for (int removed = 0; removed < cand.length; removed++) {
            BitSet subset = new BitSet();
            for (int i = 0; i < cand.length; i++) {
                if (i != removed) {
                    subset.set(cand[i]);
                }
            }
            if (!previousLevel.contains(subset)) {
                return false;
            }
        }
        return true;
    }

    private static BitSet toBitSet(int[] items) {
        BitSet b = new BitSet();
        for (int it : items) b.set(it);
        return b;
    }

    private static int compareItemsets(int[] a, int[] b) {
        int len = Math.min(a.length, b.length);
        for (int i = 0; i < len; i++) {
            int c = Integer.compare(a[i], b[i]);
            if (c != 0) return c;
        }
        return Integer.compare(a.length, b.length);
    }

    private static int comparePrefix(int[] a, int[] b, int length) {
        for (int i = 0; i < length; i++) {
            int c = Integer.compare(a[i], b[i]);
            if (c != 0) return c;
        }
        return 0;
    }
}
