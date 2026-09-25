package fr.parissaclay.dkai.mining.apriori;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.NaiveMiner;

import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Set;

/**
 * Milestone 2 — full implementation of the Apriori algorithm: candidate
 * generation by join (aprioriGen), pruning via the Apriori property,
 * frequency counting, faithful to the algorithm presented in the course
 * (cours2_fouille_motifs_DKAI.tex, Section "The Apriori algorithm").
 *
 * A readable implementation rather than the most optimized one possible
 * (no inverted index, counting by a full dataset scan at each level, via
 * {@link NaiveMiner}) is accepted: it serves as the validation baseline
 * for LCM (Milestone 3) and HUIM (Milestone 4).
 */
public final class AprioriMiner {

    private AprioriMiner() {
    }

    /**
     * Extracts all frequent itemsets (freq &gt;= minSupportAbs), level by
     * level, instrumenting the number of candidates and the number of
     * actually frequent itemsets at each level k (see {@link AprioriResult}).
     */
    public static AprioriResult mine(Dataset d, int minSupportAbs) {
        // TODO Milestone 2:
        //  1. Level 1: test each single item with NaiveMiner.freq (or an
        //     equivalent structure), keep the ones that are frequent.
        //  2. While the current level is not empty: generate candidates of
        //     size k by join (see aprioriGenJoin below -- to be
        //     implemented), prune BEFORE counting (see allSubsetsFrequent
        //     -- common pitfall: pruning after counting makes the
        //     instrumentation misleading), then count the frequency of
        //     each pruned candidate.
        //  3. Fill in candidatesPerLevel/frequentPerLevel at each level,
        //     and build an AprioriResult with the elapsed time
        //     (System.nanoTime()).
        long startTime = System.nanoTime();
        HashMap<Integer, Integer> candidatesPerLevel = new java.util.HashMap<>();
        HashMap<Integer, Integer> frequentPerLevel = new java.util.HashMap<>();

        int k = 1;
        List<int[]>[] L = new List[d.nbItems() + 1]; //L[0] useless but it's easier to read this way
        L[k] = new java.util.ArrayList<>();
        candidatesPerLevel.put(k, d.nbItems());
        for(int i = 0; i < d.nbItems(); i++) {
            BitSet itemset = new BitSet(); 
            itemset.set(i); //a, b, c...
            if (NaiveMiner.freq(d, itemset) >= minSupportAbs) {
                frequentPerLevel.put(k, frequentPerLevel.getOrDefault(k, 0) + 1);
                L[k].add(new int[]{i});
            }
        }
        
        //init done, now main loop
        while(!L[k].isEmpty() && k < d.nbItems()) {
            List<int[]> C = aprioriGenJoin(L[k]);
            k++;
            candidatesPerLevel.put(k, C.size());
            L[k] = new java.util.ArrayList<>();
            for(int[] candidate : C) {
                //conversion to bitset
                BitSet itemset = new BitSet();
                for(int item : candidate) {
                    itemset.set(item);
                }

                if(NaiveMiner.freq(d, itemset) >= minSupportAbs) {
                    frequentPerLevel.put(k, frequentPerLevel.getOrDefault(k, 0) + 1);
                    L[k].add(candidate);
                }
            }
        }

        //convert L_ks to a single list of bitsets
        List<BitSet> frequentItemsets = new java.util.ArrayList<>();
        for(int i = 1; i <= k; i++) {
            for(int[] itemset : L[i]) {
                BitSet b = new BitSet();
                for(int item : itemset) {
                    b.set(item);
                }
                frequentItemsets.add(b);
            }
        }
        
        AprioriResult result = new AprioriResult(
                frequentItemsets, //frequentItemsets
                candidatesPerLevel, //candidatesPerLevel
                frequentPerLevel, //frequentPerLevel
                System.nanoTime() - startTime //elapsedNanos
        );
        return result;
    }

    /**
     * aprioriGen: join of the frequent itemsets of size k-1 sharing their
     * first k-2 sorted items (requires a total order on items, e.g.
     * increasing identifier, to avoid generating duplicates).
     */
    private static List<int[]> aprioriGenJoin(List<int[]> sortedItemsets) {
        // TODO Milestone 2: for each pair (a, b) of sorted itemsets sharing
        // the same prefix of length len-1 with a[len-1] < b[len-1],
        // generate the candidate a + b[len-1].

        //Conversion
        Set<BitSet> previousLevel = new java.util.HashSet<>();
        for(int[] itemset : sortedItemsets) {
            previousLevel.add(toBitSet(itemset));
        }

        List<int[]> candidates = new java.util.ArrayList<>();
        //Since they're all sotred, we can apply algorithm in the slides to adjacents itemsets only
        //to the right only since b>a

        for (int i = 0; i < sortedItemsets.size(); i++) {
            int[] a = sortedItemsets.get(i);
            for (int j = i + 1; j < sortedItemsets.size(); j++) {
                int[] b = sortedItemsets.get(j);
                boolean samePrefix = true;
                for (int k = 0; k < a.length - 1; k++) {
                    if (a[k] != b[k]) {
                        samePrefix = false;
                        break;
                    }
                }
                if(!samePrefix) {
                    break;
                }

                if (a[a.length - 1] < b[b.length - 1]) {
                    int[] candidate = new int[a.length + 1];
                    System.arraycopy(a, 0, candidate, 0, a.length);
                    candidate[a.length] = b[b.length - 1];

                    if(allSubsetsFrequent(candidate, previousLevel)) {
                        candidates.add(candidate);
                    }
                }
            }
        }
        return candidates;

    }

    /** Checks that all subsets of size |cand|-1 of cand belong to the previous level. */
    private static boolean allSubsetsFrequent(int[] cand, Set<BitSet> previousLevel) {
        // TODO Milestone 2: Apriori property -- a candidate is kept only if
        // ALL of its subsets of size |cand|-1 were frequent at the
        // previous level (previousLevel).

        for (int i = 0; i < cand.length; i++) {
            int[] subset = new int[cand.length - 1];
            int index = 0;
            for (int j = 0; j < cand.length; j++) {
                if (j != i) {
                    subset[index++] = cand[j];
                }
            }
            BitSet subsetBitSet = toBitSet(subset);
            if (!previousLevel.contains(subsetBitSet)) {
                return false;
            }
        }
        return true;
    }

    private static BitSet toBitSet(int[] items) {
        BitSet b = new BitSet();
        for (int it : items) b.set(it);
        return b;
    }
}
