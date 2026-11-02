package fr.parissaclay.dkai.mining.mains;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.core.NaiveMiner;
import fr.parissaclay.dkai.mining.core.ResultsIO;
import fr.parissaclay.dkai.mining.cp.ClassicalScenarios;
import fr.parissaclay.dkai.mining.cp.GenerateAndTestBaseline;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Milestone 8 — classical (generate-then-test) component of the comparison, on the common
 * scenarios S0-S4 of the project statement: D1 (alpha = 3, C = {2}) and the real
 * DIAGNOSES_ICD (alpha in {10, 5, 3}, C = the cardiovascular codes 390-459).
 *
 * Run: {@code java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone8}
 *
 * For each scenario it prints the number of solutions, the number of frequent itemsets
 * generated then rejected in post-processing (the "waste"), and the time (extraction plus
 * filtering). The solutions are written in the C5 format to
 * {@code results/m8_classical_<dataset>_alpha<a>_S<k>.txt}; when the files written by
 * {@code cp.choco.MainMilestone6MultiConstraintsChoco} ({@code m6_cp_...}) and
 * {@code cp.choco.MainMilestone7Choco} ({@code m7_chocominer_...}) exist, they are compared
 * byte for byte with it. The automated three-way test is
 * {@code ThreeWayCrossValidationTest} (run with {@code mvn test}).
 */
public final class MainMilestone8 {

    private static final int D1_ALPHA = 3;
    private static final int[] DIAGNOSES_ALPHAS = {10, 5, 3};
    private static final String[] CP_PREFIXES = {"m6_cp", "m7_chocominer"};

    public static void main(String[] args) throws Exception {
        System.out.println("=== Milestone 8 --- Classical (generate-then-test) on scenarios S0-S4 ===");

        Dataset d1 = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
        BitSet cD1 = new BitSet();
        cD1.set(indexOf(d1, "2"));
        runDataset(d1, "d1", new int[]{D1_ALPHA}, cD1, "C = {2} (illustrative)");

        Dataset diag = ConversionUtil.full_diagnoses(); // real MIMIC-III Demo DIAGNOSES_ICD
        BitSet cardio = ClassicalScenarios.cardiovascularItems(diag);
        runDataset(diag, "diagnoses", DIAGNOSES_ALPHAS, cardio,
                "C = cardiovascular codes 390-459 (" + cardio.cardinality() + " of the " + diag.nbItems() + " codes)");
    }

    private static void runDataset(Dataset d, String name, int[] alphas, BitSet c, String cLabel) throws Exception {
        System.out.println();
        System.out.printf("##### %s (%d transactions, %d items), %s #####%n",
                name, d.nbTransactions(), d.nbItems(), cLabel);
        for (int alpha : alphas) {
            System.out.println();
            System.out.printf("-- %s, alpha=%d (%.1f%%) --%n", name, alpha, 100.0 * alpha / d.nbTransactions());
            System.out.printf("  %-4s %10s %10s %12s%n", "scen", "solutions", "rejected", "time (ms)");
            for (int s = 0; s < ClassicalScenarios.NB_SCENARIOS; s++) {
                GenerateAndTestBaseline.Result r =
                        GenerateAndTestBaseline.run(d, alpha, ClassicalScenarios.constraints(d, c, s));
                String suffix = name + "_alpha" + alpha + "_S" + s + ".txt";
                Path output = Path.of("results", "m8_classical_" + suffix);
                write(d, r, output);
                System.out.printf("  S%-3d %10d %10d %12.1f%s%n",
                        s, r.solutions.size(), r.nbGeneratedThenRejected, r.elapsedMillis(), crossCheck(output, suffix));
            }
        }
    }

    private static void write(Dataset d, GenerateAndTestBaseline.Result r, Path output) {
        Map<BitSet, Long> withSupport = new LinkedHashMap<>();
        for (BitSet p : r.solutions) {
            withSupport.put(p, (long) NaiveMiner.freq(d, p));
        }
        ResultsIO.writeResults(withSupport, "#SUP", d, output.toString());
    }

    /** Byte-for-byte comparison with the CP outputs of the same scenario, when those files exist. */
    private static String crossCheck(Path output, String suffix) throws Exception {
        StringBuilder note = new StringBuilder();
        for (String prefix : CP_PREFIXES) {
            Path other = Path.of("results", prefix + "_" + suffix);
            if (Files.exists(other)) {
                note.append("  | ").append(prefix).append(": ")
                        .append(Files.mismatch(output, other) == -1L ? "IDENTICAL" : "DIFFERENT");
            }
        }
        return note.toString();
    }

    private static int indexOf(Dataset d, String label) {
        for (int i = 0; i < d.nbItems(); i++) {
            if (d.label(i).equals(label)) return i;
        }
        throw new IllegalArgumentException("Unknown item: " + label);
    }
}
