package fr.parissaclay.dkai.mining.cp.choco;

// Requires the cp.choco sub-package compiled with Maven (mvn -q compile,
// see the README): no ./build.sh for this Main.

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.mains.ConversionUtil;

import java.nio.file.Path;

import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.D1_ALPHA;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.DIAGNOSES_ALPHAS;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.TIMEOUT_MILLIS;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.runFrequentThenClosed;

/**
 * Milestone 6 (CP part, with raw Choco Solver) — validation and experimentation
 * of {@link ClassicalChocoModel}, as required by the project statement: on D1 and on
 * the real DIAGNOSES_ICD (MIMIC-III Demo, 129 stays, alpha in {10, 5, 3}), the CP model
 * (frequency alone, then frequency + closure) must return EXACTLY the same itemsets
 * as Apriori (Milestone 2) and LCM (Milestone 3). The comparison is done in-process
 * on the same {@link Dataset} object (same item identifiers), and the solving times
 * of the three approaches are printed side by side.
 *
 * <p>The CP solutions are also written in the C5 format to
 * {@code results/m6_cp_{freq|closed}_<dataset>_alpha<a>.txt}; {@code mains.MainMilestone6}
 * writes the Apriori/LCM reference to {@code results/m6_ref_...} with the same names,
 * so the two can also be compared with {@code diff}.</p>
 */
public final class MainMilestone6Choco {

    public static void main(String[] args) throws Exception {
        System.out.println("=== Milestone 6 --- hand-built Choco Solver CP model vs Apriori / LCM ===");
        boolean ok = true;

        Dataset d1 = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
        ok &= runFrequentThenClosed(d1, "d1", D1_ALPHA, true, "m6_cp", null,
                (alpha, closed) -> ClassicalChocoModel.mine(d1, alpha, closed, TIMEOUT_MILLIS));

        Dataset diag = ConversionUtil.full_diagnoses(); // real MIMIC-III Demo DIAGNOSES_ICD
        for (int alpha : DIAGNOSES_ALPHAS) {
            ok &= runFrequentThenClosed(diag, "diagnoses", alpha, false, "m6_cp", null,
                    (a, closed) -> ClassicalChocoModel.mine(diag, a, closed, TIMEOUT_MILLIS));
        }

        System.out.println();
        System.out.println(ok ? "RESULT: every CP run returned exactly the Apriori/LCM itemsets."
                              : "RESULT: at least one CP run differs from (or did not finish against) Apriori/LCM.");
        System.out.println("Expected at this stage (Milestone 6): without additional constraints, CP is slower than");
        System.out.println("Apriori/LCM; its benefit appears once several constraints are combined (Milestones 7-9).");
        if (!ok) System.exit(1);
    }
}
