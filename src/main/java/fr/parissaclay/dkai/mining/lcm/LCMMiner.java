package fr.parissaclay.dkai.mining.lcm;

import fr.parissaclay.dkai.mining.core.Dataset;

import java.util.HashSet;

/**
 * Milestone 3 — extraction of closed frequent itemsets.
 *
 * Simplified version accepted by the project assignment sheet: the
 * pedagogical goal is to understand and correctly exploit the notion of
 * closure, not to reproduce the most optimized implementation of LCM
 * (which directly enumerates closed sets via prefix-preserving extension,
 * without ever materializing all the frequent itemsets).
 *
 * Duplicate-free enumeration strategy used here: we reuse the frequent
 * itemsets already extracted by Apriori (Milestone 2), and compute the
 * closure of each one. Two frequent itemsets with the same cover have the
 * same closure; by deduplicating via a {@link HashSet} (BitSet correctly
 * implements equals/hashCode), we obtain exactly the set of closed
 * frequent itemsets, without redundancy and without having to enumerate
 * all the possible duplicates ourselves.
 *
 * (Informal) proof of non-redundancy: by construction, every element
 * inserted into the result set is a closure -- hence a closed itemset by
 * definition (idempotence of the closure operator: closure(closure(P))
 * = closure(P)). The HashSet guarantees that no closed itemset appears
 * twice in the final result, regardless of how many distinct frequent
 * itemsets share that same closure.
 */
public final class LCMMiner {

    private LCMMiner() {
    }

    public static LCMResult mineClosedFrequent(Dataset d, int minSupportAbs) {
        // TODO Milestone 3: duplicate-free enumeration strategy described
        // in the Javadoc above -- reuse AprioriMiner.mine (Milestone 2) to
        // get the frequent itemsets, compute the closure of each one
        // (ClosureOperator.closure), and deduplicate (a Set<BitSet>, e.g.
        // a HashSet, is enough: BitSet implements equals/hashCode). Don't
        // forget to measure the elapsed time (System.nanoTime()) for the
        // returned LCMResult.

        long startTime = System.nanoTime();

        var baseItemset =fr.parissaclay.dkai.mining.apriori.AprioriMiner.mine(d,minSupportAbs);
        java.util.HashSet<java.util.BitSet> closedItemsets = new java.util.HashSet<>();

        for(java.util.BitSet itemSet:baseItemset.frequentItemsets){
            java.util.BitSet closure = ClosureOperator.closure(d,itemSet);
            closedItemsets.add(closure);
        }
        long totalTime = System.nanoTime() - startTime ;
        return new LCMResult (closedItemsets,totalTime);
    }
}
