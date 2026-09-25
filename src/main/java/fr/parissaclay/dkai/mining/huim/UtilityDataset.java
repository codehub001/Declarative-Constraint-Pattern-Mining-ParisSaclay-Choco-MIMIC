package fr.parissaclay.dkai.mining.huim;

import fr.parissaclay.dkai.mining.core.Dataset;
import java.util.BitSet;

/**
 * Milestone 4 — transactional dataset with utilities: each item of a
 * transaction has an internal quantity (e.g. prescribed dose/quantity),
 * and each item has an external utility (e.g. estimated unit cost, see
 * Section 4 of the project). Since MIMIC does not contain a real
 * per-medication cost, the external utility is a convention to be
 * documented and justified in the report — it is not real data.
 */
public final class UtilityDataset {

    /** Structural view (itemsets without quantities), reusable by cover()/NaiveMiner. */
    public final Dataset structure;
    /** quantities[t][item] = internal quantity of the item in transaction t (0 if absent). */
    private final int[][] quantities;
    /** externalUtility[item] = external utility (unit cost) of the item. */
    private final int[] externalUtility;

    public UtilityDataset(Dataset structure, int[][] quantities, int[] externalUtility) {
        this.structure = structure;
        this.quantities = quantities;
        this.externalUtility = externalUtility;
    }

    public int quantity(int transactionIdx, int item) {
        return quantities[transactionIdx][item];
    }

    public int externalUtility(int item) {
        return externalUtility[item];
    }

    /** Total utility of a transaction TU(t) = sum, over its items, of quantity x external utility. */
    public long transactionUtility(int transactionIdx) {
        // TODO Milestone 4: TU(t) = sum, over the items present in
        // transaction transactionIdx, of quantity(transactionIdx, item) *
        // externalUtility(item).
        long totalUtility = 0;
        Dataset d = structure;
        BitSet items = d.transaction(transactionIdx);

        for (int i= items.nextSetBit(0); i>=0; i = items.nextSetBit(i + 1)){
                        totalUtility += (long) quantity(transactionIdx, i) * externalUtility(i);
                    }
        return totalUtility;
    }
}
