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
        // TODO Milestone 1: nbTransactions/nbDistinctItems can be read
        // directly from d; avgTransactionSize = average transaction size
        // (sum of cardinalities / number of transactions); density is
        // computed relative to the TOTAL number of distinct items in the
        // dataset (d.nbItems()), not relative to the size of a given
        // transaction -- common pitfall, see the assignment sheet.
        int nbTransactions = d.nbTransactions();
        int nbDistinctItems = d.nbItems();
        int totalSize = 0;
        for (int i = 0; i < d.nbTransactions(); i++) {
            totalSize += d.transaction(i).cardinality();
        }

        double avgTransactionSize = (double) totalSize / d.nbTransactions();
        double density = ((double) totalSize) / (((double) d.nbTransactions()) * d.nbItems());
        return new DescriptiveStats(nbTransactions, nbDistinctItems, avgTransactionSize, density);
    }

    @Override
    public String toString() {
        return String.format(
                "transactions=%d, distinct_items=%d, avg_transaction_size=%.2f, density=%.4f",
                nbTransactions, nbDistinctItems, avgTransactionSize, density);
    }
}
