package fr.parissaclay.dkai.mining.mains;

import fr.parissaclay.dkai.mining.apriori.AprioriMiner;
import fr.parissaclay.dkai.mining.apriori.AprioriResult;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.core.NaiveMiner;
import fr.parissaclay.dkai.mining.lcm.LCMMiner;
import fr.parissaclay.dkai.mining.lcm.LCMResult;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;

/**
 * Milestone 3 — LCM: closed frequent itemsets.
 *
 * Run: {@code java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone3}
 */
public final class MainMilestone3 {

    public static void main(String[] args) throws Exception {
        System.out.println("=== Milestone 3 --- LCM: closed frequent itemsets ===");

        System.out.println();
        Dataset d1 = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
        runAndPrint(d1, 3);

        System.out.println();
        Dataset diag = ConversionUtil.full_diagnoses();
        for (int a : new int[]{10, 5, 3}) runAndPrint(diag, a);

        System.out.println();
        Dataset proc = ConversionUtil.full_procedures();
        for (int a : new int[]{10, 5, 3}) runAndPrint(proc, a);
    }

    private static void runAndPrint(Dataset d, int alpha) {
        System.out.printf("%n-- %d transactions, alpha=%d (%.1f%%) --%n", d.nbTransactions(), alpha, 100.0 * alpha / d.nbTransactions());
        AprioriResult apriori = AprioriMiner.mine(d, alpha);
        LCMResult lcm = LCMMiner.mineClosedFrequent(d, alpha);

        List<BitSet> sorted = new ArrayList<>(lcm.closedFrequentItemsets);
        sorted.sort(Comparator.comparingInt(BitSet::cardinality).thenComparing(d::toString));

        System.out.println(lcm.closedFrequentItemsets.size() + " closed frequent itemsets (out of "
                + apriori.frequentItemsets.size() + " frequent itemsets in total):");
        if (d.nbItems() <= 10) for (BitSet x : sorted) {
            System.out.println("  " + d.toString(x) + "  freq=" + NaiveMiner.freq(d, x));
        }
        double compression = (double) lcm.closedFrequentItemsets.size() / apriori.frequentItemsets.size();
        System.out.printf("Compression factor (closed/frequent) = %.2f%n", compression);
        System.out.printf("Execution time: %.2f ms%n", lcm.elapsedMillis());
        System.out.printf("Apriori time: %.2f ms%n", apriori.elapsedMillis());

        java.util.Map<BitSet, Integer> freq = new java.util.HashMap<>();
        for (BitSet p : apriori.frequentItemsets) freq.put(p, NaiveMiner.freq(d, p));
        java.util.Map<BitSet, Integer> closedFreq = new java.util.HashMap<>();
        for (BitSet c : lcm.closedFrequentItemsets) closedFreq.put(c, NaiveMiner.freq(d, c));
        int[] single = new int[d.nbItems()];
        for (int i = 0; i < d.nbItems(); i++) {
            BitSet s = new BitSet();
            s.set(i);
            single[i] = NaiveMiner.freq(d, s);
        }

        java.util.Set<BitSet> naiveClosed = new java.util.HashSet<>();
        for (BitSet p : apriori.frequentItemsets) {
            int fp = freq.get(p);
            boolean closed = true;
            for (int i = 0; i < d.nbItems() && closed; i++) {
                if (p.get(i) || single[i] < fp) continue;
                BitSet q = (BitSet) p.clone();
                q.set(i);
                if (NaiveMiner.freq(d, q) == fp) closed = false;
            }
            if (closed) naiveClosed.add(p);
        }
        System.out.println("closed itemsets found with the naive frequency == LCM result: " + naiveClosed.equals(lcm.closedFrequentItemsets));
        boolean recovered = true;
        for (BitSet p : apriori.frequentItemsets) {
            int best = -1;
            for (BitSet c : lcm.closedFrequentItemsets) {
                BitSet missing = (BitSet) p.clone();
                missing.andNot(c);
                if (missing.isEmpty()) best = Math.max(best, closedFreq.get(c));
            }
            if (best != freq.get(p)){
                recovered = false;
                break;
            }
        }
        System.out.println("freq(P) = max frequency of the closed itemsets containing P, for every frequent P:" + recovered);

        java.util.Map<BitSet, Long> exportData = new java.util.HashMap<>();
        for (BitSet x: lcm.closedFrequentItemsets){
            exportData.put(x,(long) NaiveMiner.freq(d,x));
        }
        String filename= "results/m3_" + d.nbTransactions() + "tx_alpha" + alpha + ".txt";
        fr.parissaclay.dkai.mining.core.ResultsIO.writeResults(exportData, "#SUP", d, filename);
        System.out.println("Saved formatted output to: " + filename);
    }
}
