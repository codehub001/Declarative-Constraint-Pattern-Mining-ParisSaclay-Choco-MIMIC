package fr.parissaclay.dkai.mining.mains;

import fr.parissaclay.dkai.mining.apriori.AprioriMiner;
import fr.parissaclay.dkai.mining.apriori.AprioriResult;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.core.NaiveMiner;
import fr.parissaclay.dkai.mining.core.ResultsIO;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Milestone 2 — The Apriori algorithm.
 *
 * Run: {@code java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone2}
 */
public final class MainMilestone2 {

    public static void main(String[] args) throws Exception {
        System.out.println("=== Milestone 2 --- The Apriori algorithm ===");

        System.out.println();
        System.out.println("-- On D1 (course), alpha=3 (50%) --");
        Dataset d1 = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
        runAndPrint(d1, 3);

        System.out.println();
        System.out.println("-- On diagnoses (dataset converted and persisted by Milestone 1, data/converted/), alpha=5 (25%) --");
        Dataset diag = ConversionUtil.diagnoses();
        runAndPrint(diag, 5);

        // --- Validation against exhaustive enumeration on small datasets (<= 15 items) ---
        System.out.println();
        System.out.println("-- Apriori vs brute force (all non-empty subsets filtered by NaiveMiner.freq) --");
        validateAgainstBruteForce("D1", d1, new int[]{1, 2, 3, 4});
        validateAgainstBruteForce("synthetic DIAGNOSES", diag, new int[]{1, 2, 3, 5, 8});
        validateAgainstBruteForce("synthetic PROCEDURES", ConversionUtil.procedures(), new int[]{1, 2, 3, 5});
        validateAgainstBruteForce("random 12 items", randomDataset(12, 40, 0.35, 42), new int[]{2, 4, 6, 10});
        validateAgainstBruteForce("random 15 items", randomDataset(15, 60, 0.30, 7), new int[]{3, 5, 8, 12});
    }

    /** All non-empty itemsets with freq >= alpha, by exhaustive enumeration (2^n - 1 subsets, n <= 15). */
    private static Set<BitSet> bruteForce(Dataset d, int alpha) {
        Set<BitSet> out = new HashSet<>();
        for (long mask = 1; mask < (1L << d.nbItems()); mask++) {
            BitSet x = BitSet.valueOf(new long[]{mask});
            if (NaiveMiner.freq(d, x) >= alpha) out.add(x);
        }
        return out;
    }

    /** Random dataset: each item is present in each transaction with probability p (fixed seed, reproducible). */
    private static Dataset randomDataset(int nItems, int nTransactions, double p, long seed) {
        Random rnd = new Random(seed);
        List<BitSet> transactions = new ArrayList<>();
        for (int t = 0; t < nTransactions; t++) {
            BitSet tr = new BitSet();
            for (int i = 0; i < nItems; i++) {
                if (rnd.nextDouble() < p) tr.set(i);
            }
            transactions.add(tr);
        }
        String[] labels = new String[nItems];
        for (int i = 0; i < nItems; i++) labels[i] = "i" + i;
        return new Dataset(transactions, labels);
    }

    /** Compares Apriori's output with the brute-force set, for each alpha, and prints one line per case. */
    private static void validateAgainstBruteForce(String name, Dataset d, int[] alphas) {
        for (int alpha : alphas) {
            Set<BitSet> expected = bruteForce(d, alpha);
            AprioriResult r = AprioriMiner.mine(d, alpha);
            Set<BitSet> got = new HashSet<>(r.frequentItemsets);
            boolean same = got.equals(expected) && got.size() == r.frequentItemsets.size(); // also no duplicates
            System.out.printf("  %-22s %2d tx, %2d items, alpha=%2d : brute force %5d, Apriori %5d -> %s%n",
                    name, d.nbTransactions(), d.nbItems(), alpha, expected.size(), r.frequentItemsets.size(),
                    same ? "IDENTICAL" : "DIFFERENT");
        }
    }

    private static void runAndPrint(Dataset d, int alpha) {
        AprioriResult result = AprioriMiner.mine(d, alpha);
        ResultsIO.writeResults(
        result.frequentItemsets.stream().collect(
                java.util.stream.Collectors.toMap(x -> x, x -> (long) NaiveMiner.freq(d, x))),
        "#SUP", d, "results/apriori_" + d.nbTransactions() + "tx_" + d.nbItems() + "items_alpha" + alpha + ".txt");

        List<BitSet> sorted = new ArrayList<>(result.frequentItemsets);
        sorted.sort(Comparator.comparingInt(BitSet::cardinality).thenComparing(d::toString));

        System.out.println(result.frequentItemsets.size() + " frequent itemsets:");
        for (BitSet x : sorted) {
            System.out.println("  " + d.toString(x) + "  freq=" + NaiveMiner.freq(d, x));
        }
        System.out.println("Candidates per level: " + result.candidatesPerLevel);
        System.out.println("Frequent per level: " + result.frequentPerLevel);
        System.out.printf("Execution time: %.2f ms%n", result.elapsedMillis());
    }
}
