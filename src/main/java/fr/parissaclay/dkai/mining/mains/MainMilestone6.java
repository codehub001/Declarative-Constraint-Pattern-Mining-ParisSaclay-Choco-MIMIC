package fr.parissaclay.dkai.mining.mains;

import fr.parissaclay.dkai.mining.apriori.AprioriMiner;
import fr.parissaclay.dkai.mining.apriori.AprioriResult;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.core.NaiveMiner;
import fr.parissaclay.dkai.mining.core.ResultsIO;
import fr.parissaclay.dkai.mining.lcm.LCMMiner;
import fr.parissaclay.dkai.mining.lcm.LCMResult;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Milestone 6 — Constraint-programming modeling with Choco Solver.
 *
 * Run: {@code java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone6}
 *
 * The CP model itself (cp/choco/ClassicalChocoModel.java) is NOT compiled by
 * this Main nor by ./build.sh (this sub-package needs Maven, see the README).
 * This Main produces the reference that the CP model must exactly reproduce
 * (Apriori for the frequent itemsets, LCM for the closed frequent itemsets),
 * on the datasets and thresholds of the project statement: D1 (alpha=3) and
 * the real DIAGNOSES_ICD (alpha in {10, 5, 3}). The reference is written in the
 * C5 format to {@code results/m6_ref_{freq|closed}_<dataset>_alpha<a>.txt},
 * next to the {@code results/m6_cp_...} files written by
 * {@code cp.choco.MainMilestone6Choco} (which also compares both in-process).
 */
public final class MainMilestone6 {

    public static void main(String[] args) throws Exception {
        System.out.println("=== Milestone 6 --- Constraint-programming modeling with Choco Solver ===");
        System.out.println();
        System.out.println("[!] The CP model (cp/choco/ClassicalChocoModel.java) is not compiled by this Main.");
        System.out.println("    Run cp.choco.MainMilestone6Choco (Maven build) and compare: the sets must be identical.");

        Dataset d1 = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
        printReference(d1, "d1", 3, true);

        Dataset diag = ConversionUtil.full_diagnoses();
        for (int alpha : new int[]{10, 5, 3}) {
            printReference(diag, "diagnoses", alpha, false);
        }

        System.out.println();
        System.out.println("Reminder expected by the project statement (Milestone 6): without an additional constraint,");
        System.out.println("the CP model alone is normally still slower than Apriori/LCM -- this is expected at this");
        System.out.println("stage; its benefit only appears when combining several constraints (Milestones 7-9).");
    }

    private static void printReference(Dataset d, String name, int alpha, boolean printItemsets) {
        System.out.println();
        System.out.printf("-- Reference to reproduce, on %s (%d transactions, %d items), alpha=%d (%.1f%%) --%n",
                name, d.nbTransactions(), d.nbItems(), alpha, 100.0 * alpha / d.nbTransactions());
        AprioriResult apriori = AprioriMiner.mine(d, alpha);
        LCMResult lcm = LCMMiner.mineClosedFrequent(d, alpha);
        System.out.printf("  %d frequent itemsets (Apriori, %.1f ms), %d closed frequent itemsets (LCM, %.1f ms)%n",
                apriori.frequentItemsets.size(), apriori.elapsedMillis(),
                lcm.closedFrequentItemsets.size(), lcm.elapsedMillis());
        writeC5(d, apriori.frequentItemsets, "results/m6_ref_freq_" + name + "_alpha" + alpha + ".txt");
        writeC5(d, lcm.closedFrequentItemsets, "results/m6_ref_closed_" + name + "_alpha" + alpha + ".txt");

        if (printItemsets) {
            System.out.println("  frequent itemsets:");
            print(d, apriori.frequentItemsets);
            System.out.println("  closed frequent itemsets:");
            print(d, lcm.closedFrequentItemsets);
        }
    }

    private static void writeC5(Dataset d, Collection<BitSet> itemsets, String file) {
        Map<BitSet, Long> withSupport = new LinkedHashMap<>();
        for (BitSet p : itemsets) {
            withSupport.put(p, (long) NaiveMiner.freq(d, p));
        }
        ResultsIO.writeResults(withSupport, "#SUP", d, file);
    }

    private static void print(Dataset d, Collection<BitSet> itemsets) {
        List<BitSet> sorted = new ArrayList<>(itemsets);
        sorted.sort(Comparator.comparingInt(BitSet::cardinality).thenComparing(d::toString));
        for (BitSet x : sorted) {
            System.out.println("    " + d.toString(x));
        }
    }
}
