package fr.parissaclay.dkai.mining.core;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Representation of a transactional dataset.
 *
 * Each transaction is represented by a {@link BitSet} over a dense universe
 * of item identifiers {@code 0 .. nbItems-1} (Milestone 1: "prefer a
 * BitSet-based structure over a simple list or a HashSet").
 *
 * The original item labels (e.g. an ICD-9 code, or a raw FIMI identifier)
 * are kept in {@link #itemLabels} so that the corresponding business code
 * can be recovered from a dense id.
 */
public final class Dataset {

    private final List<BitSet> transactions;
    private final String[] itemLabels;

    public Dataset(List<BitSet> transactions, String[] itemLabels) {
        this.transactions = transactions;
        this.itemLabels = itemLabels;
    }

    public int nbTransactions() {
        return transactions.size();
    }

    public int nbItems() {
        return itemLabels.length;
    }

    public BitSet transaction(int i) {
        return transactions.get(i);
    }

    public List<BitSet> transactions() {
        return transactions;
    }

    public String label(int itemId) {
        return itemLabels[itemId];
    }

    public String[] itemLabels() {
        return itemLabels;
    }

    /** Human-readable representation of an itemset (uses the item labels). */
    public String toString(BitSet itemset) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (int i = itemset.nextSetBit(0); i >= 0; i = itemset.nextSetBit(i + 1)) {
            if (!first) sb.append(", ");
            sb.append(itemLabels[i]);
            first = false;
        }
        return sb.append("}").toString();
    }
}
