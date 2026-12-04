package fr.parissaclay.dkai.mining.huim;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.NaiveMiner;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HUIM with singleton TWU pruning and utility lists. A tighter remaining-utility
 * bound prunes canonical suffix extensions. Requires nonnegative utilities.
 * Exact utility alone is never used to prune an extension.
 */
public final class HUIMMiner {

    private HUIMMiner() {
    }

    public static HUIMResult mine(UtilityDataset ud, long minUtilDelta) {
        if (minUtilDelta <= 0) throw new IllegalArgumentException("delta must be positive");
        long start = System.nanoTime();
        Dataset d = ud.structure;
        long[] transactionUtilities = new long[d.nbTransactions()];
        for (int i = 0; i < d.nbItems(); i++) {
            if (ud.externalUtility(i) < 0) {
                throw new IllegalArgumentException("TWU requires nonnegative utilities");
            }
        }
        for (int t = 0; t < d.nbTransactions(); t++) {
            for (int i = d.transaction(t).nextSetBit(0); i >= 0;
                 i = d.transaction(t).nextSetBit(i + 1)) {
                if (ud.quantity(t, i) < 0) throw new IllegalArgumentException("Negative quantity");
            }
            transactionUtilities[t] = ud.transactionUtility(t);
        }
        // Increasing TWU order makes the remaining-utility bound tighter.
        List<Integer> order = new ArrayList<>();
        long[] singletonTwu = new long[d.nbItems()];
        for (int i = 0; i < d.nbItems(); i++) {
            singletonTwu[i] = twu(d, toBitSet(new int[]{i}), transactionUtilities);
            if (singletonTwu[i] >= minUtilDelta) order.add(i);
        }
        order.sort(java.util.Comparator.comparingLong((Integer i) -> singletonTwu[i]).thenComparingInt(i -> i));
        List<UtilityList> roots = new ArrayList<>();
        for (int i : order) roots.add(new UtilityList(toBitSet(new int[]{i}), new ArrayList<>()));
        for (int t = 0; t < d.nbTransactions(); t++) {
            long remaining = 0;
            for (int i : order) {
                if (d.transaction(t).get(i)) remaining += (long) ud.quantity(t, i) * ud.externalUtility(i);
            }
            for (int k = 0; k < order.size(); k++) {
                int i = order.get(k);
                if (!d.transaction(t).get(i)) continue;
                long value = (long) ud.quantity(t, i) * ud.externalUtility(i);
                remaining -= value;
                roots.get(k).entries.add(new UtilityEntry(t, value, remaining));
            }
        }
        List<BitSet> highUtility = new ArrayList<>();
        Map<BitSet, Long> utility = new LinkedHashMap<>();
        search(null, roots, minUtilDelta, highUtility, utility);
        return new HUIMResult(highUtility, utility, System.nanoTime() - start);
    }

    private record UtilityEntry(int transaction, long utility, long remaining) {}
    private record UtilityList(BitSet items, List<UtilityEntry> entries) {}

    private static void search(UtilityList prefix, List<UtilityList> extensions, long delta,
                               List<BitSet> results, Map<BitSet, Long> utilities) {
        for (int i = 0; i < extensions.size(); i++) {
            UtilityList x = extensions.get(i);
            long exact = 0, bound = 0;
            for (UtilityEntry e : x.entries) {
                exact = Math.addExact(exact, e.utility);
                bound = Math.addExact(bound, Math.addExact(e.utility, e.remaining));
            }
            if (exact >= delta) { results.add(x.items); utilities.put(x.items, exact); }
            // Bound on canonical suffix extensions; never prune on exact utility alone.
            if (bound < delta) continue;
            List<UtilityList> next = new ArrayList<>();
            for (int j = i + 1; j < extensions.size(); j++) {
                UtilityList joined = join(prefix, x, extensions.get(j));
                if (!joined.entries.isEmpty()) next.add(joined);
            }
            search(x, next, delta, results, utilities);
        }
    }

    private static UtilityList join(UtilityList prefix, UtilityList x, UtilityList y) {
        BitSet items = (BitSet) x.items.clone();
        items.or(y.items);
        List<UtilityEntry> entries = new ArrayList<>();
        int a = 0, b = 0, p = 0;
        while (a < x.entries.size() && b < y.entries.size()) {
            UtilityEntry ex = x.entries.get(a), ey = y.entries.get(b);
            if (ex.transaction < ey.transaction) { a++; continue; }
            if (ey.transaction < ex.transaction) { b++; continue; }
            long shared = 0;
            if (prefix != null) {
                while (prefix.entries.get(p).transaction < ex.transaction) p++;
                shared = prefix.entries.get(p).utility;
            }
            entries.add(new UtilityEntry(ex.transaction,
                    Math.subtractExact(Math.addExact(ex.utility, ey.utility), shared), ey.remaining));
            a++; b++;
        }
        return new UtilityList(items, entries);
    }

    /** TWU(X) = sum, over the transactions covering X, of their total utility TU(t). */
    public static long twu(Dataset d, BitSet itemset, long[] transactionUtility) {
        BitSet cover = NaiveMiner.cover(d, itemset);
        long sum = 0;
        for (int t = cover.nextSetBit(0); t >= 0; t = cover.nextSetBit(t + 1)) {
            sum = Math.addExact(sum, transactionUtility[t]);
        }
        return sum;
    }

    /** utility(X) = sum, over the transactions covering X, of the sum (quantity x external utility) of the items of X. */
    public static long exactUtility(UtilityDataset ud, BitSet itemset) {
        // Independent direct scan: deliberately does not call mine() or twu().
        long sum = 0;
        for (int t = 0; t < ud.structure.nbTransactions(); t++) {
            if (!NaiveMiner.contains(ud.structure.transaction(t), itemset)) continue;
            for (int i = itemset.nextSetBit(0); i >= 0; i = itemset.nextSetBit(i + 1)) {
                sum = Math.addExact(sum, (long) ud.quantity(t, i) * ud.externalUtility(i));
            }
        }
        return sum;
    }

    private static BitSet toBitSet(int[] items) {
        BitSet b = new BitSet();
        for (int it : items) b.set(it);
        return b;
    }
}
