package fr.parissaclay.dkai.mining.cp.choco;

// Requires the cp.choco sub-package compiled with Maven (mvn -q compile,
// see the README): no ./build.sh for this Main.

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.mains.ConversionUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;

import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.D1_ALPHA;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.DIAGNOSES_ALPHAS;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.SIZE_MAX;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.SIZE_MIN;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.TIMEOUT_MILLIS;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.cardiovascularItems;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.d1Items;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.runFrequentThenClosed;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.runScenarios;

/**
 * Milestone 7 — declarative mining with chocominer ({@link ChocominerDeclarativeModel}),
 * on D1 (alpha = 3, C = {2}) and the real DIAGNOSES_ICD (alpha in {10, 5, 3}, C = the
 * cardiovascular codes 390-459):
 * <ol>
 *   <li>the Milestone 6 base model rebuilt with chocominer (frequency alone, then
 *       frequency + closure), checked against Apriori and LCM;</li>
 *   <li>Scenarios S0-S4 (see {@link ScenarioHarness}), each scenario's constraints all
 *       posted on the same chocominer model, checked against the pure-Java reference.</li>
 * </ol>
 * Validation criterion of the project statement: chocominer and the Milestone 6 hand-built
 * model return rigorously the same solutions. Each chocominer output
 * ({@code results/m7_chocominer_...}, C5 format) is therefore also compared byte for byte
 * with the corresponding {@code results/m6_cp_...} file written by
 * {@code MainMilestone6Choco} and {@code MainMilestone6MultiConstraintsChoco}: run those
 * first (a missing file is reported, not failed).
 */
public final class MainMilestone7Choco {

    /** D1 re-exported with {@code DatasetIO.writeFimiDat}, so that its .dat tokens follow the Dataset indices. */
    private static final Path D1_DENSE_DAT = ConversionUtil.CONVERTED_DIR.resolve("d1_cours.dat");

    public static void main(String[] args) throws Exception {
        System.out.println("=== Milestone 7 --- declarative mining with chocominer ===");
        boolean ok = true;

        Dataset d1 = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
        Files.createDirectories(D1_DENSE_DAT.getParent());
        DatasetIO.writeFimiDat(d1, D1_DENSE_DAT);
        Dataset diag = ConversionUtil.full_diagnoses(); // real MIMIC-III Demo DIAGNOSES_ICD
        Path diagDat = ConversionUtil.fullDiagnosesDatFile();

        System.out.println();
        System.out.println("===== Part 1: Milestone 6 model with chocominer (coverSize, then + coverClosure) =====");
        ok &= runFrequentThenClosed(d1, "d1", D1_ALPHA, true, "m7_chocominer", "m6_cp",
                (alpha, closed) -> ChocominerDeclarativeModel.mineWithOutcome(D1_DENSE_DAT, alpha, baseOptions(closed)));
        for (int alpha : DIAGNOSES_ALPHAS) {
            ok &= runFrequentThenClosed(diag, "diagnoses", alpha, false, "m7_chocominer", "m6_cp",
                    (a, closed) -> ChocominerDeclarativeModel.mineWithOutcome(diagDat, a, baseOptions(closed)));
        }

        System.out.println();
        System.out.println("===== Part 2: Scenarios S0-S4 with chocominer =====");
        BitSet cD1 = d1Items(d1);
        ok &= runScenarios(d1, "d1", new int[]{D1_ALPHA}, cD1, "C = {2} (illustrative)", true,
                "m7_chocominer", "m6_cp",
                (alpha, s) -> ChocominerDeclarativeModel.mineWithOutcome(D1_DENSE_DAT, alpha, options(s, cD1)));
        BitSet cardio = cardiovascularItems(diag);
        ok &= runScenarios(diag, "diagnoses", DIAGNOSES_ALPHAS, cardio,
                "C = cardiovascular codes 390-459 (" + cardio.cardinality() + " of the " + diag.nbItems() + " codes)",
                false, "m7_chocominer", "m6_cp",
                (alpha, s) -> ChocominerDeclarativeModel.mineWithOutcome(diagDat, alpha, options(s, cardio)));

        System.out.println();
        System.out.println(ok ? "RESULT: chocominer returned exactly the reference solutions (and the Milestone 6 ones)."
                              : "RESULT: at least one chocominer run differs from (or did not finish against) the reference.");
        System.out.println("To be compared also with mains.MainMilestone8 (generate-then-test):");
        System.out.println("the three-way test of Milestone 8.");
        if (!ok) System.exit(1);
    }

    private static ChocominerDeclarativeModel.Options baseOptions(boolean closed) {
        ChocominerDeclarativeModel.Options o = new ChocominerDeclarativeModel.Options();
        o.closed = closed;
        o.timeLimitMillis = TIMEOUT_MILLIS;
        return o;
    }

    /** Scenario k (nested): each one adds one constraint to the previous one. */
    private static ChocominerDeclarativeModel.Options options(int scenario, BitSet c) {
        ChocominerDeclarativeModel.Options o = baseOptions(scenario >= 3);
        if (scenario >= 1) o.sizeMin = SIZE_MIN;
        if (scenario >= 2) o.sizeMax = SIZE_MAX;
        if (scenario >= 4) o.mustContainAnyOf = c;
        return o;
    }
}
