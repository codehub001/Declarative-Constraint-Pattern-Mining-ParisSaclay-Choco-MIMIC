package fr.parissaclay.dkai.mining.mains;

import fr.parissaclay.dkai.mining.huim.DrugCostConvention;
import fr.parissaclay.dkai.mining.huim.HUIMMiner;
import fr.parissaclay.dkai.mining.huim.HUIMResult;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Milestone 4 — High-Utility Itemset Mining (HUIM).
 *
 * Run: {@code java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone4}
 *
 * The per-medication unit cost convention (external utility, see
 * {@link DrugCostConvention}) is an illustrative WORKING ASSUMPTION
 * (MIMIC does not contain real cost data): document and justify your own
 * in your report (Section 4 of the project statement).
 */
public final class MainMilestone4 {

    public static void main(String[] args) throws Exception {
        System.out.println("=== Milestone 4 --- High-Utility Itemset Mining (HUIM) ===");

        System.out.println();
        System.out.println("Unit cost convention used (documented assumption): "
                + DrugCostConvention.unitCosts());

        System.out.println("-- On prescriptions (dataset converted and persisted by Milestone 1, data/converted/) --");
        UtilityDataset ud = ConversionUtil.prescriptions();
        System.out.println(ud.structure.nbTransactions() + " stays, "
                + ud.structure.nbItems() + " distinct medications");


        long[] thresholds = {47732, 35799, 23866};

        for (long delta : thresholds) {
            System.out.println("Extracting high-utility itemsets for delta = " + delta);
            long startTime = System.currentTimeMillis();
            HUIMResult result = HUIMMiner.mine(ud, delta);
            long endTime = System.currentTimeMillis();

            int count = result.highUtilityItemsets.size();
            int maxSize = 0;
            for (BitSet x : result.highUtilityItemsets) {
                maxSize = Math.max(maxSize, x.cardinality());
            }

            System.out.println("Number of HUIs found : " + count);
            System.out.println("Maximum itemset size : " + maxSize);
            System.out.printf("Execution time      : %.2f ms%n", (endTime - startTime) / 1.0);
            System.out.println();
        }

        System.out.println("Testing naive utility mining VS HUIMMiner comparison");
        //for each transaction of the whole dataset
        //compute utility and keed only if utility > delta

        long startT = System.currentTimeMillis();
        long d = thresholds[0];
        int n = ud.structure.nbItems();
        int m = ud.structure.nbTransactions();
        Map<BitSet, Long> naive = new HashMap<>();
        for (long mask = 1; mask < (1L << n); mask++) { //for every existing itemset
            BitSet x = BitSet.valueOf(new long[]{mask}); 
            long u = 0;
            for (int t = 0; t < m; t++) {               //compute utility
                BitSet missing = (BitSet) x.clone();
                missing.andNot(ud.structure.transaction(t));
                if (!missing.isEmpty()) continue; // transaction t does not contain x

                for (int i = x.nextSetBit(0); i >= 0; i = x.nextSetBit(i + 1)) {
                    u += (long) ud.quantity(t, i) * ud.externalUtility(i);
                }
            }
            if (u >= d) naive.put(x, u);
        }

        long total_time = System.currentTimeMillis() - startT;
        System.out.println("Naive enumeration time : " + total_time + " ms");

        int false_positive = 0;
        int false_negative = 0;
        //normal
        HUIMResult r = HUIMMiner.mine(ud, d);
        //check false positive, false negative
        //for items in naive mining check all of them are in result.highUtilityItemsets
        //for each item in result.highUtilityItemsets check all of them in naive mining

        for (BitSet x : r.highUtilityItemsets) {
            if (!naive.containsKey(x)) {
                false_positive++;
            }
        }
        for (BitSet t : naive.keySet()) {
            if (!r.highUtilityItemsets.contains(t)) {
                false_negative++;
            }
        }

        System.out.println("False positives : " + false_positive);
        System.out.println("False negatives : " + false_negative);
        //if both 0 then equals
        
        //check if utility computaiton is fine

        int utility_mismatches = 0;
        for (BitSet x : r.highUtilityItemsets) {
            Long ut_naive = naive.get(x);
            if (ut_naive != null && !ut_naive.equals(r.utility.get(x))) {
                utility_mismatches++;
            }
        }
        System.out.println("Utility mismatches vs. naive recomputation : " + utility_mismatches);
        System.out.println();

        System.out.println("-- Now trying on the full prescription dataset from mimic --");
        // long[] thresholds_pdf = {47732, 35799, 23866};
        // UtilityDataset ud_full = ConversionUtil.full_prescriptions();

        // for (long delta : thresholds_pdf) {
        //     System.out.println("Extracting high-utility itemsets for delta = " + delta);
        //     long startTime = System.currentTimeMillis();
        //     HUIMResult result = HUIMMiner.mine(ud_full, delta);
        //     long endTime = System.currentTimeMillis();

        //     int count = result.highUtilityItemsets.size();
        //     int maxSize = 0;
        //     for (BitSet x : result.highUtilityItemsets) {
        //         maxSize = Math.max(maxSize, x.cardinality());
        //     }

        //     System.out.println("Number of HUIs found : " + count);
        //     System.out.println("Maximum itemset size : " + maxSize);
        //     System.out.printf("Execution time      : %.2f ms%n", (endTime - startTime) / 1.0);
        //     System.out.println();
        // }

        // too long to finish
        System.out.println("Skipping full-dataset run (too long to finish).");

        //writting results for milestone 5


    }
}
