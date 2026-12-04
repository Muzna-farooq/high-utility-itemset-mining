package fr.parissaclay.dkai.mining.core;

import java.util.BitSet;

/**
 * Milestone 1 — deliberately unoptimized computation of cover and
 * frequency. It serves as the correctness reference used to validate all
 * the algorithms of the following milestones (Apriori, LCM, HUIM): it is
 * the very first thing to implement, even before Apriori.
 */
public final class NaiveMiner {

    private NaiveMiner() {
    }

    /** cover(P) = set (as a BitSet of transaction indices) of the transactions containing P. */
    public static BitSet cover(Dataset d, BitSet itemset) {
        BitSet cover = new BitSet(d.nbTransactions());
        for (int transactionId = 0; transactionId < d.nbTransactions(); transactionId++) {
            if (contains(d.transaction(transactionId), itemset)) {
                cover.set(transactionId);
            }
        }
        return cover;
    }

    /** freq(P) = |cover(P)| */
    public static int freq(Dataset d, BitSet itemset) {
        return cover(d, itemset).cardinality();
    }

    /** True if transaction t contains itemset P (P is a subset of t). */
    public static boolean contains(BitSet transaction, BitSet itemset) {
        BitSet missing = (BitSet) itemset.clone();
        missing.andNot(transaction);
        return missing.isEmpty();
    }
}
