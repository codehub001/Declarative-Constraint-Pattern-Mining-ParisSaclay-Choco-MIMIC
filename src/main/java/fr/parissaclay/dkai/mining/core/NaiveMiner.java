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
        // TODO Milestone 1: full scan of d (all transactions), reusing
        // contains(...) below for each transaction.
        
        BitSet cover = new BitSet(d.nbTransactions());
        for (int i = 0; i < d.nbTransactions(); i++) {
            BitSet transaction = d.transaction(i);
            if (contains(transaction, itemset)) {
                cover.set(i);
            }
        }
        return cover;
    }

    /** freq(P) = |cover(P)| */
    public static int freq(Dataset d, BitSet itemset) {
        // TODO Milestone 1: can be expressed in one line from cover(...).
        return cover(d, itemset).cardinality();
    }

    /** True if transaction t contains itemset P (P is a subset of t). */
    public static boolean contains(BitSet transaction, BitSet itemset) {
        // TODO Milestone 1: P subset of t <=> (P \ t) is empty. Be careful
        // not to modify itemset or transaction in place (clone before andNot).

        BitSet i = (BitSet) itemset.clone();
        i.andNot(transaction);
        return i.isEmpty();
    }
}
