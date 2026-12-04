package fr.parissaclay.dkai.mining.lcm;

import fr.parissaclay.dkai.mining.core.Dataset;

import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;

/**
 * Milestone 3 uses LCM to enumerate closed frequent itemsets using
 * <em>prefix-preserving closure extension</em> (ppc), from Uno, Kiyomi
 * and Arimura, "LCM ver. 2" (FIMI'04).
 *
 * <h2>Enumeration</h2>
 * Items are totally ordered by their dense identifier. Write
 * {@code X<e} for the items of X smaller than e.
 * <ul>
 *   <li>Root: {@code P0 = closure(∅)} (items present in every transaction).
 *       It is output only if non-empty (convention C3).</li>
 *   <li>From a closed itemset P generated with "core item" {@code core(P)}
 *       (−1 for the root), for each item {@code e > core(P)}, {@code e ∉ P}:
 *       compute {@code Q = closure(P ∪ {e})}, with
 *       {@code cover(Q) = cover(P) ∩ cover(e)}. Q is kept only if
 *       {@code freq(Q) >= alpha} and the extension preserves the prefix.
 *       {@code Q<e == P<e} (the closure added no item smaller than e).
 *       Q is then output and explored recursively with {@code core(Q) = e}.</li>
 * </ul>
 *
 * <h2>Non-redundancy (informal proof)</h2>
 * For a closed itemset Q ≠ P0, define {@code e(Q)} as the smallest item e
 * such that {@code closure(Q≤e) = Q}, and {@code parent(Q) = closure(Q<e(Q))}.
 * (Uno et al., Lemma 1): parent(Q) is closed, has a strictly larger cover,
 * {@code e(Q) > core(parent(Q))}, and Q is exactly the ppc extension of
 * parent(Q) by e(Q). Conversely, if Q = ppc(P, e) then {@code Q<e = P<e}
 * forces {@code P = parent(Q)} and {@code e = e(Q)}. Each closed itemset
 * therefore has one path from P0, so no deduplication step is needed.
 * The old Milestone 3 approach computed the closure of each frequent itemset
 * and used a set to discard repeated closures.
 *
 * Since {@code cover(Q) ⊆ cover(parent(Q))},
 * support cannot increase along that path, so pruning an infrequent branch
 * preserves all frequent closed itemsets.
 */
public final class LCMMiner {

    private LCMMiner() {
    }

    public static LCMResult mineClosedFrequent(Dataset d, int minSupportAbs) {
        long start = System.nanoTime();
        if (minSupportAbs < 0) throw new IllegalArgumentException("minSupportAbs must be >= 0");

        int nbItems = d.nbItems();
        int nbTransactions = d.nbTransactions();

        // Vertical representation: cover of each single item.
        BitSet[] itemCover = new BitSet[nbItems];
        for (int i = 0; i < nbItems; i++) itemCover[i] = new BitSet(nbTransactions);
        for (int t = 0; t < nbTransactions; t++) {
            BitSet tr = d.transaction(t);
            for (int i = tr.nextSetBit(0); i >= 0; i = tr.nextSetBit(i + 1)) itemCover[i].set(t);
        }

        Set<BitSet> closed = new HashSet<>();
        // Root: closure of the empty itemset, whose cover is the whole dataset.
        if (nbTransactions >= minSupportAbs && nbTransactions > 0) {
            BitSet allTransactions = new BitSet(nbTransactions);
            allTransactions.set(0, nbTransactions);
            BitSet root = closureOfCover(d, allTransactions, nbItems);
            if (!root.isEmpty()) closed.add(root); // convention C3: never the empty itemset
            expand(d, itemCover, root, allTransactions, -1, minSupportAbs, closed);
        }

        long elapsed = System.nanoTime() - start;
        return new LCMResult(closed, elapsed);
    }

    /** Explores the ppc extensions of the closed itemset p (cover pCover) with items e > core. */
    private static void expand(Dataset d, BitSet[] itemCover, BitSet p, BitSet pCover, int core,
                               int minSupportAbs, Set<BitSet> out) {
        for (int e = core + 1; e < itemCover.length; e++) {
            if (p.get(e)) continue;
            BitSet qCover = (BitSet) pCover.clone();
            qCover.and(itemCover[e]);
            if (qCover.cardinality() < minSupportAbs || qCover.isEmpty()) continue;

            BitSet q = closureOfCover(d, qCover, itemCover.length);
            if (!prefixPreserved(p, q, e)) continue; // Q<e must equal P<e

            boolean added = out.add(q);
            assert added : "LCM generated the same closed itemset twice: " + q;
            expand(d, itemCover, q, qCover, e, minSupportAbs, out);
        }
    }

    /** Intersection of the transactions of a non-empty cover (= closure of any itemset with that cover). */
    private static BitSet closureOfCover(Dataset d, BitSet cover, int nbItems) {
        int first = cover.nextSetBit(0);
        if (first < 0) {
            BitSet universe = new BitSet(nbItems);
            universe.set(0, nbItems);
            return universe;
        }
        BitSet result = (BitSet) d.transaction(first).clone();
        for (int t = cover.nextSetBit(first + 1); t >= 0; t = cover.nextSetBit(t + 1)) {
            result.and(d.transaction(t));
        }
        return result;
    }

    /** ppc test: q and p contain exactly the same items strictly smaller than e. */
    private static boolean prefixPreserved(BitSet p, BitSet q, int e) {
        BitSet diff = (BitSet) q.clone();
        diff.xor(p);
        int firstDiff = diff.nextSetBit(0);
        return firstDiff < 0 || firstDiff >= e;
    }
}
