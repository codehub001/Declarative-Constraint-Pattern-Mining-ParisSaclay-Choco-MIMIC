package fr.parissaclay.dkai.mining.huim;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.NaiveMiner;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.HashMap;

/**
 * Milestone 4 — high-utility itemset mining (HUIM), a two-phase algorithm
 * based on Transaction-Weighted Utilization (TWU), which plays for utility
 * the role that frequency plays for Apriori: TWU is anti-monotone and
 * always upper-bounds the real utility (utility(X) &le; TWU(X)), which
 * allows correct pruning of the search space even though frequency itself
 * is not anti-monotone with respect to utility.
 *
 * Phase 1: level-wise generation (same structure as {@code AprioriMiner})
 * of "High Transaction-Weighted Utilization" itemsets (HTWUI), i.e. those
 * whose TWU &ge; delta.
 * Phase 2: recompute the real utility of each HTWUI, keeping only those
 * whose real utility &ge; delta (the "true" high-utility itemsets -- an
 * HTWUI is only a candidate, not necessarily a HUI).
 */
public final class HUIMMiner {

    private HUIMMiner() {
    }

    public static HUIMResult mine(UtilityDataset ud, long minUtilDelta) {
        // TODO Milestone 4: two phases, see the class Javadoc.
        //  Phase 1: level-wise generation (same structure as Apriori;
        //  aprioriGenJoin/allSubsetsPresent below are provided for you)
        //  of "HTWUI" candidates -- those whose twu(...) >= minUtilDelta.
        //  Warning: frequency is NOT anti-monotone with respect to real
        //  utility; it is TWU (anti-monotone, always upper-bounds real
        //  utility) that must be used for pruning here, never real utility
        //  directly.
        //  Phase 2: among the HTWUI, keep only those whose
        //  exactUtility(...) >= minUtilDelta (an HTWUI is only a candidate).

        long startTime = System.nanoTime();

        int nbTransactions = ud.structure.nbTransactions();
        long[] transactionUtility = new long[nbTransactions];
        for (int t=0; t< nbTransactions; t++){
            transactionUtility[t] = ud.transactionUtility(t);
        }
        List<BitSet> htwuis = new ArrayList<>();
        List<BitSet> huis = new ArrayList<>();

        // here
        int nbItems = ud.structure.nbItems();
        List<int[]> currentLevelCandidate = new ArrayList<>();
        List<int[]> nextLevelFrequent = new ArrayList<>();
        java.util.HashSet<BitSet> previousLevelBitSets = new java.util.HashSet<>();


        for (int i=0; i< nbItems; i++){
            int[] cand = new int[]{i};
            currentLevelCandidate.add(cand);
            nextLevelFrequent.add(cand);
            previousLevelBitSets.add(toBitSet(cand));
        }
        while (!currentLevelCandidate.isEmpty()){
            List<int[]> nextLevelFrequentPool = new ArrayList<>();
            java.util.HashSet<BitSet> nextLevelBitSets = new java.util.HashSet<>();

            for(int[] candArray : currentLevelCandidate){
                BitSet itemset = toBitSet(candArray);
                long currentTwu = twu(ud.structure, itemset, transactionUtility);

                if(currentTwu >= minUtilDelta){
                    htwuis.add(itemset);
                    nextLevelFrequentPool.add(candArray);
                    nextLevelBitSets.add(itemset);
                }
            }
            List<int[]> joined = aprioriGenJoin(nextLevelFrequentPool);
            currentLevelCandidate = new ArrayList<>();
            previousLevelBitSets = nextLevelBitSets;

            for (int[] cand : joined){
                if (allSubsetsPresent(cand, previousLevelBitSets)){
                    currentLevelCandidate.add(cand);
                }
            }
        }
        Map<BitSet, Long> utilityMap = new HashMap();
        for (BitSet htwui : htwuis){
            long realUtility = exactUtility(ud, htwui);
            if (realUtility >= minUtilDelta){
                huis.add(htwui);
                utilityMap.put(htwui, realUtility);
            }
        }
        long elapsedNanos = System.nanoTime() - startTime;
        return new HUIMResult(huis, utilityMap, elapsedNanos);
    }

    /** TWU(X) = sum, over the transactions covering X, of their total utility TU(t). */
    public static long twu(Dataset d, BitSet itemset, long[] transactionUtility) {
        // TODO Milestone 4: reuse NaiveMiner.cover(d, itemset), then sum
        // transactionUtility[t] for each transaction t in that cover.
        BitSet cover = NaiveMiner.cover(d, itemset);
        long totalTwu = 0;
        for (int t = cover.nextSetBit(0); t >=0; t = cover.nextSetBit(t+1)){
            totalTwu += transactionUtility[t];
        }
        return totalTwu;
    }

    /** utility(X) = sum, over the transactions covering X, of the sum (quantity x external utility) of the items of X. */
    public static long exactUtility(UtilityDataset ud, BitSet itemset) {
        // TODO Milestone 4: for each transaction in cover(itemset), sum
        // quantity(t, i) * externalUtility(i) for each item i of itemset.
        // This function must serve as an INDEPENDENT recomputation for the
        // Milestone 4 validation criterion (do not reuse mine(...) to
        // self-validate).
        BitSet cover = NaiveMiner.cover(ud.structure, itemset);
        long totalUtility = 0;

        for (int t = cover.nextSetBit(0); t >=0; t = cover.nextSetBit(t+1)){
            for (int i = itemset.nextSetBit(0); i >=0; i = itemset.nextSetBit(i+1)){
                totalUtility += (long) ud.quantity(t,i) * ud.externalUtility(i);
            }
        }
        return  totalUtility;
    }

    private static List<int[]> aprioriGenJoin(List<int[]> sortedItemsets) {
        List<int[]> candidates = new ArrayList<>();
        int m = sortedItemsets.size();
        for (int i = 0; i < m; i++) {
            for (int j = i + 1; j < m; j++) {
                int[] a = sortedItemsets.get(i);
                int[] b = sortedItemsets.get(j);
                int len = a.length;
                boolean samePrefix = true;
                for (int p = 0; p < len - 1; p++) {
                    if (a[p] != b[p]) {
                        samePrefix = false;
                        break;
                    }
                }
                if (samePrefix && a[len - 1] < b[len - 1]) {
                    int[] cand = new int[len + 1];
                    System.arraycopy(a, 0, cand, 0, len);
                    cand[len] = b[len - 1];
                    candidates.add(cand);
                }
            }
        }
        return candidates;
    }

    private static boolean allSubsetsPresent(int[] cand, Set<BitSet> previousLevel) {
        for (int omit = 0; omit < cand.length; omit++) {
            BitSet subset = new BitSet();
            for (int p = 0; p < cand.length; p++) {
                if (p != omit) subset.set(cand[p]);
            }
            if (!previousLevel.contains(subset)) return false;
        }
        return true;
    }

    private static BitSet toBitSet(int[] items) {
        BitSet b = new BitSet();
        for (int it : items) b.set(it);
        return b;
    }
}
