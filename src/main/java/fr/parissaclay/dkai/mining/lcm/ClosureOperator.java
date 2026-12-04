package fr.parissaclay.dkai.mining.lcm;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.NaiveMiner;

import java.util.BitSet;

/**
 * Milestone 3 — closure operator: the closure of an itemset P in D, written
 * closure(P), is the intersection of all the transactions in cover(P). It
 * is the largest itemset having the same cover (and therefore the same
 * frequency) as P.
 */
public final class ClosureOperator {

    private ClosureOperator() {
    }

    public static BitSet closure(Dataset d, BitSet itemset) {
        BitSet cover = NaiveMiner.cover(d, itemset);

        // By convention, the intersection over an empty cover is the full universe.
        if (cover.isEmpty()) {
            BitSet universe = new BitSet(d.nbItems());
            universe.set(0, d.nbItems());
            return universe;
        }

        // Start with the first supporting transaction, then intersect all others.
        int firstTransaction = cover.nextSetBit(0);
        BitSet result = (BitSet) d.transaction(firstTransaction).clone();
        for (int tid = cover.nextSetBit(firstTransaction + 1);
             tid >= 0;
             tid = cover.nextSetBit(tid + 1)) {
            result.and(d.transaction(tid));
        }
        return result;
    }

    /** An itemset is closed iff it is equal to its own closure. */
    public static boolean isClosed(Dataset d, BitSet itemset) {
        return itemset.equals(closure(d, itemset));
    }
}
