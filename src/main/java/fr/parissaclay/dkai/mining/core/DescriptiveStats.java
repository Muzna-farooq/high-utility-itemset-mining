package fr.parissaclay.dkai.mining.core;

/**
 * Milestone 1 — descriptive statistics on a loaded dataset: number of
 * transactions, number of distinct items, average transaction size,
 * density. Used in Section 4 of the project to characterize DIAGNOSES_ICD
 * (sparse) and PROCEDURES_ICD (dense) on real data, rather than relying on
 * numbers taken from a paper.
 */
public final class DescriptiveStats {

    public final int nbTransactions;
    public final int nbDistinctItems;
    public final double avgTransactionSize;
    public final double density;

    private DescriptiveStats(int nbTransactions, int nbDistinctItems, double avgTransactionSize, double density) {
        this.nbTransactions = nbTransactions;
        this.nbDistinctItems = nbDistinctItems;
        this.avgTransactionSize = avgTransactionSize;
        this.density = density;
    }

    public static DescriptiveStats of(Dataset d) {
        int nbTransactions = d.nbTransactions();
        int nbDistinctItems = d.nbItems();

        long totalItems = 0L;
        for (var transaction : d.transactions()) {
            totalItems += transaction.cardinality();
        }

        double avgTransactionSize = nbTransactions == 0
                ? 0.0
                : (double) totalItems / nbTransactions;

        double density = (nbTransactions == 0 || nbDistinctItems == 0)
                ? 0.0
                : (double) totalItems / ((double) nbTransactions * nbDistinctItems);

        return new DescriptiveStats(nbTransactions, nbDistinctItems, avgTransactionSize, density);
    }

    @Override
    public String toString() {
        return String.format(
                "transactions=%d, distinct_items=%d, avg_transaction_size=%.2f, density=%.4f",
                nbTransactions, nbDistinctItems, avgTransactionSize, density);
    }
}
