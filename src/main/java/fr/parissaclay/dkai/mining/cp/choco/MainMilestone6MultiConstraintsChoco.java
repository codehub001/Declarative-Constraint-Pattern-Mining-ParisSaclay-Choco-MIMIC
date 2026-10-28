package fr.parissaclay.dkai.mining.cp.choco;

// Requires the cp.choco sub-package compiled with Maven (mvn -q compile,
// see the README): no ./build.sh for this Main.

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.mains.ConversionUtil;

import java.nio.file.Path;
import java.util.BitSet;

import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.D1_ALPHA;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.DIAGNOSES_ALPHAS;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.SIZE_MAX;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.SIZE_MIN;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.TIMEOUT_MILLIS;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.cardiovascularItems;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.d1Items;
import static fr.parissaclay.dkai.mining.cp.choco.ScenarioHarness.runScenarios;

/**
 * Milestone 6, combining constraints (mandatory, reused in Milestones 7 to 9) — the
 * common nested scenarios S0-S4 (see {@link ScenarioHarness}), each posted IN FULL on the
 * same hand-built Choco Solver model ({@link DeclarativeChocoModel}) before the search.
 * On the real DIAGNOSES_ICD (alpha in {10, 5, 3}), C = the cardiovascular codes 390-459;
 * on D1 (alpha = 3), C = {2}.
 *
 * <p>Each CP result is checked in-process against an independent pure-Java reference
 * (Apriori's frequent itemsets filtered by the same constraints, closure taken from LCM,
 * i.e. with respect to D); both are written in the C5 format to
 * {@code results/m6_{cp|ref}_<dataset>_alpha<a>_S<k>.txt}. {@code MainMilestone7Choco}
 * (chocominer) checks its own output against the {@code m6_cp_...} files.</p>
 */
public final class MainMilestone6MultiConstraintsChoco {

    public static void main(String[] args) throws Exception {
        System.out.println("=== Milestone 6 --- Scenarios S0-S4 on the hand-built Choco Solver model ===");
        boolean ok = true;

        Dataset d1 = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
        BitSet cD1 = d1Items(d1);
        ok &= runScenarios(d1, "d1", new int[]{D1_ALPHA}, cD1, "C = {2} (illustrative)", true, "m6_cp", null,
                (alpha, s) -> DeclarativeChocoModel.mineWithOutcome(d1, alpha, options(s, cD1)));

        Dataset diag = ConversionUtil.full_diagnoses(); // real MIMIC-III Demo DIAGNOSES_ICD
        BitSet cardio = cardiovascularItems(diag);
        ok &= runScenarios(diag, "diagnoses", DIAGNOSES_ALPHAS, cardio,
                "C = cardiovascular codes 390-459 (" + cardio.cardinality() + " of the " + diag.nbItems() + " codes)",
                false, "m6_cp", null,
                (alpha, s) -> DeclarativeChocoModel.mineWithOutcome(diag, alpha, options(s, cardio)));

        System.out.println();
        System.out.println(ok ? "RESULT: every scenario returned exactly the reference solutions."
                              : "RESULT: at least one scenario differs from (or did not finish against) the reference.");
        System.out.println("To be compared also with mains.MainMilestone8 (generate-then-test) and MainMilestone7Choco");
        System.out.println("(chocominer): all three must return exactly the same solutions for each scenario.");
        if (!ok) System.exit(1);
    }

    /** Scenario k (nested): each one adds one constraint to the previous one. */
    private static DeclarativeChocoModel.Options options(int scenario, BitSet c) {
        DeclarativeChocoModel.Options o = new DeclarativeChocoModel.Options();
        if (scenario >= 1) o.sizeMin = SIZE_MIN;
        if (scenario >= 2) o.sizeMax = SIZE_MAX;
        if (scenario >= 3) o.closed = true;
        if (scenario >= 4) o.mustContainAnyOf = c;
        o.timeLimitMillis = TIMEOUT_MILLIS;
        return o;
    }
}
