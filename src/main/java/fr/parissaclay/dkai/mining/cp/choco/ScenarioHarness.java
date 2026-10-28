package fr.parissaclay.dkai.mining.cp.choco;

import fr.parissaclay.dkai.mining.apriori.AprioriMiner;
import fr.parissaclay.dkai.mining.apriori.AprioriResult;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.NaiveMiner;
import fr.parissaclay.dkai.mining.core.ResultsIO;
import fr.parissaclay.dkai.mining.cp.ClassicalScenarios;
import fr.parissaclay.dkai.mining.lcm.LCMMiner;
import fr.parissaclay.dkai.mining.lcm.LCMResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Shared experimental protocol of the CP mains (Milestones 6 and 7): imposed thresholds and
 * timeout, the common nested scenarios S0-S4, the set C of codes of interest, the
 * pure-Java reference each CP result is checked against, and C5 output.
 *
 * <p>Scenarios (project statement, "Common constraint scenarios"), all with the minimum
 * frequency alpha and never the empty itemset (C3):</p>
 * <ul>
 *   <li>S0: frequency only;</li>
 *   <li>S1: S0 + |P| &gt;= 2;</li>
 *   <li>S2: S1 + |P| &lt;= 4;</li>
 *   <li>S3: S2 + P closed (convention C4, closure with respect to ALL of D);</li>
 *   <li>S4: S3 + P contains at least one item of C.</li>
 * </ul>
 */
final class ScenarioHarness {

    /** Project statement: thresholds imposed on DIAGNOSES_ICD. */
    static final int[] DIAGNOSES_ALPHAS = {10, 5, 3};
    static final int D1_ALPHA = 3;
    /** Project statement: each run is interrupted after 10 minutes and reported as "> 10 min". */
    static final long TIMEOUT_MILLIS = 10 * 60 * 1000L;

    static final int SIZE_MIN = ClassicalScenarios.SIZE_MIN;
    static final int SIZE_MAX = ClassicalScenarios.SIZE_MAX;
    static final String[] SCENARIOS = {
            "S0: frequency only",
            "S1: S0 + |P| >= " + SIZE_MIN,
            "S2: S1 + |P| <= " + SIZE_MAX,
            "S3: S2 + P closed (C4)",
            "S4: S3 + P contains an item of C",
    };

    /** Solves scenario {@code scenario} (0..4) at threshold {@code alpha} with a given CP model. */
    @FunctionalInterface
    interface ScenarioSolver {
        ClassicalChocoModel.Outcome solve(int alpha, int scenario) throws Exception;
    }

    /** Solves the base model at threshold {@code alpha}: frequent itemsets, or frequent closed ones. */
    @FunctionalInterface
    interface BaseSolver {
        ClassicalChocoModel.Outcome solve(int alpha, boolean closed) throws Exception;
    }

    private record CrossCheck(boolean ok, String note) {
    }

    private ScenarioHarness() {
    }

    /**
     * Base model check (frequency alone, then frequency + closure): the CP solutions must be
     * exactly Apriori's frequent itemsets, then LCM's closed frequent itemsets. Writes
     * {@code results/<outputPrefix>_{freq|closed}_<name>_alpha<a>.txt} and, if
     * {@code crossCheckPrefix} is not null, compares them byte for byte with the files of
     * that prefix.
     *
     * @return true iff both CP results matched the reference (and the cross-check files, when present)
     */
    static boolean runFrequentThenClosed(Dataset d, String name, int alpha, boolean printItemsets,
                                         String outputPrefix, String crossCheckPrefix, BaseSolver solver)
            throws Exception {
        System.out.println();
        System.out.printf("-- %s (%d transactions, %d items), alpha=%d (%.1f%%) --%n",
                name, d.nbTransactions(), d.nbItems(), alpha, 100.0 * alpha / d.nbTransactions());
        String suffix = name + "_alpha" + alpha + ".txt";
        String crossFrequent = crossCheckPrefix == null ? null : crossCheckPrefix + "_freq";
        String crossClosed = crossCheckPrefix == null ? null : crossCheckPrefix + "_closed";

        AprioriResult apriori = AprioriMiner.mine(d, alpha);
        Set<BitSet> refFrequent = new HashSet<>(apriori.frequentItemsets);
        ClassicalChocoModel.Outcome cpFrequent = solver.solve(alpha, false);
        CrossCheck checkFrequent = writeAndCrossCheck(d, cpFrequent, outputPrefix + "_freq", crossFrequent, suffix);
        System.out.printf("  frequent        : CP %d itemsets (%s) | Apriori %d (%.1f ms) -> %s%s%n",
                cpFrequent.solutions.size(), formatTime(cpFrequent), refFrequent.size(), apriori.elapsedMillis(),
                verdict(cpFrequent, refFrequent), checkFrequent.note);

        LCMResult lcm = LCMMiner.mineClosedFrequent(d, alpha);
        Set<BitSet> refClosed = lcm.closedFrequentItemsets;
        ClassicalChocoModel.Outcome cpClosed = solver.solve(alpha, true);
        CrossCheck checkClosed = writeAndCrossCheck(d, cpClosed, outputPrefix + "_closed", crossClosed, suffix);
        System.out.printf("  frequent closed : CP %d itemsets (%s) | LCM %d (%.1f ms) -> %s%s%n",
                cpClosed.solutions.size(), formatTime(cpClosed), refClosed.size(), lcm.elapsedMillis(),
                verdict(cpClosed, refClosed), checkClosed.note);

        if (printItemsets) {
            System.out.println("  CP frequent itemsets:");
            printSolutions(d, cpFrequent.solutions, "    ");
            System.out.println("  CP frequent closed itemsets:");
            printSolutions(d, cpClosed.solutions, "    ");
        }
        return identical(cpFrequent, refFrequent) && identical(cpClosed, refClosed)
                && checkFrequent.ok && checkClosed.ok;
    }

    /**
     * Runs S0-S4 for every threshold, checks each CP result against the pure-Java
     * reference, prints a summary table, and writes the CP solutions to
     * {@code results/<outputPrefix>_<name>_alpha<a>_S<k>.txt} and the reference to
     * {@code results/m6_ref_...} (C5 format). If {@code crossCheckPrefix} is not null,
     * the CP output file is also compared byte for byte with
     * {@code results/<crossCheckPrefix>_...}, written by an earlier run of another model.
     *
     * @return true iff every scenario matched the reference (and the cross-check file, when present)
     */
    static boolean runScenarios(Dataset d, String name, int[] alphas, BitSet c, String cLabel,
                                boolean printSolutions, String outputPrefix, String crossCheckPrefix,
                                ScenarioSolver solver) throws Exception {
        System.out.println();
        System.out.printf("##### %s (%d transactions, %d items), %s #####%n",
                name, d.nbTransactions(), d.nbItems(), cLabel);
        boolean ok = true;
        String[][] table = new String[SCENARIOS.length][alphas.length];

        for (int a = 0; a < alphas.length; a++) {
            int alpha = alphas[a];
            System.out.println();
            System.out.printf("-- %s, alpha=%d (%.1f%%) --%n", name, alpha, 100.0 * alpha / d.nbTransactions());
            List<BitSet> frequent = AprioriMiner.mine(d, alpha).frequentItemsets;
            Set<BitSet> closed = LCMMiner.mineClosedFrequent(d, alpha).closedFrequentItemsets;

            for (int s = 0; s < SCENARIOS.length; s++) {
                Set<BitSet> reference = reference(frequent, closed, c, s);
                ClassicalChocoModel.Outcome cp = solver.solve(alpha, s);
                ok &= identical(cp, reference);

                String suffix = name + "_alpha" + alpha + "_S" + s + ".txt";
                writeC5(d, reference, Path.of("results", "m6_ref_" + suffix).toString());
                CrossCheck check = writeAndCrossCheck(d, cp, outputPrefix, crossCheckPrefix, suffix);
                ok &= check.ok;
                System.out.printf("  %-34s CP %6d solution(s) in %-12s | reference %6d -> %s%s%n",
                        SCENARIOS[s], cp.solutions.size(), formatTime(cp), reference.size(),
                        verdict(cp, reference), check.note);
                table[s][a] = cp.timedOut ? "> 10 min" : cp.solutions.size() + " (" + formatTime(cp) + ")";
                if (printSolutions) {
                    printSolutions(d, cp.solutions, "      ");
                }
            }
        }
        printSummary(name, alphas, table);
        return ok;
    }

    /** Pure-Java reference for scenario k: Apriori's frequent itemsets filtered by the same constraints. */
    static Set<BitSet> reference(List<BitSet> frequent, Set<BitSet> closed, BitSet c, int scenario) {
        return frequent.stream()
                .filter(p -> scenario < 1 || p.cardinality() >= SIZE_MIN)
                .filter(p -> scenario < 2 || p.cardinality() <= SIZE_MAX)
                .filter(p -> scenario < 3 || closed.contains(p))
                .filter(p -> scenario < 4 || p.intersects(c))
                .collect(Collectors.toCollection(HashSet::new));
    }

    /** C for DIAGNOSES_ICD: numeric ICD-9 codes (no V/E code) whose first three digits are in [390, 459]. */
    static BitSet cardiovascularItems(Dataset d) {
        return ClassicalScenarios.cardiovascularItems(d);
    }

    static boolean isCardiovascular(String code) {
        return ClassicalScenarios.isCardiovascular(code);
    }

    /** C for D1, whose items are not ICD-9 codes: {2}, an illustrative choice (the statement imposes none). */
    static BitSet d1Items(Dataset d1) {
        BitSet c = new BitSet();
        c.set(indexOf(d1, "2"));
        return c;
    }

    /** Writes the solutions in the C5 format (codes sorted, ';' separator, "#SUP: freq", lines sorted). */
    static void writeC5(Dataset d, Collection<BitSet> solutions, String file) {
        Map<BitSet, Long> withSupport = new LinkedHashMap<>();
        for (BitSet p : solutions) {
            withSupport.put(p, (long) NaiveMiner.freq(d, p));
        }
        ResultsIO.writeResults(withSupport, "#SUP", d, file);
    }

    /** Compares a CP outcome with the pure-Java reference; true iff the two sets are strictly identical. */
    static boolean identical(ClassicalChocoModel.Outcome cp, Set<BitSet> reference) {
        return !cp.timedOut && cp.solutions.size() == reference.size() && new HashSet<>(cp.solutions).equals(reference);
    }

    static String verdict(ClassicalChocoModel.Outcome cp, Set<BitSet> reference) {
        if (cp.timedOut) return "> 10 min (interrupted, not compared)";
        if (identical(cp, reference)) return "IDENTICAL";
        Set<BitSet> cpSet = new HashSet<>(cp.solutions);
        Set<BitSet> onlyCp = new HashSet<>(cpSet);
        onlyCp.removeAll(reference);
        Set<BitSet> onlyRef = new HashSet<>(reference);
        onlyRef.removeAll(cpSet);
        return "MISMATCH (" + onlyCp.size() + " only in CP, " + onlyRef.size() + " only in reference"
                + (cpSet.size() != cp.solutions.size() ? ", CP returned duplicates" : "") + ")";
    }

    static String formatTime(ClassicalChocoModel.Outcome cp) {
        return cp.timedOut ? "> 10 min" : String.format("%.1f ms", cp.elapsedMillis());
    }

    static void printSolutions(Dataset d, Collection<BitSet> solutions, String indent) {
        List<BitSet> sorted = new ArrayList<>(solutions);
        sorted.sort(Comparator.comparingInt(BitSet::cardinality).thenComparing(d::toString));
        for (BitSet x : sorted) {
            System.out.println(indent + d.toString(x));
        }
    }

    static int indexOf(Dataset d, String label) {
        for (int i = 0; i < d.nbItems(); i++) {
            if (d.label(i).equals(label)) return i;
        }
        throw new IllegalArgumentException("Unknown item: " + label);
    }

    /**
     * Writes {@code results/<outputPrefix>_<suffix>} and, unless the run timed out or
     * {@code crossCheckPrefix} is null, compares it byte for byte with
     * {@code results/<crossCheckPrefix>_<suffix>}. A missing cross-check file is reported, not failed.
     */
    private static CrossCheck writeAndCrossCheck(Dataset d, ClassicalChocoModel.Outcome cp, String outputPrefix,
                                                 String crossCheckPrefix, String suffix) throws IOException {
        Path output = Path.of("results", outputPrefix + "_" + suffix);
        writeC5(d, cp.solutions, output.toString());
        if (crossCheckPrefix == null || cp.timedOut) {
            return new CrossCheck(true, "");
        }
        Path other = Path.of("results", crossCheckPrefix + "_" + suffix);
        if (!Files.exists(other)) {
            return new CrossCheck(true, " | " + other.getFileName() + ": not found");
        }
        boolean same = Files.mismatch(output, other) == -1L;
        return new CrossCheck(same, " | " + crossCheckPrefix + " file: " + (same ? "IDENTICAL" : "DIFFERENT"));
    }

    private static void printSummary(String name, int[] alphas, String[][] table) {
        System.out.println();
        System.out.println("Summary for " + name + " (CP solutions and solving time):");
        StringBuilder header = new StringBuilder(String.format("  %-34s", "scenario"));
        for (int alpha : alphas) header.append(String.format(" | %-22s", "alpha=" + alpha));
        System.out.println(header);
        for (int s = 0; s < SCENARIOS.length; s++) {
            StringBuilder row = new StringBuilder(String.format("  %-34s", SCENARIOS[s]));
            for (String cell : table[s]) row.append(String.format(" | %-22s", cell));
            System.out.println(row);
        }
    }
}
