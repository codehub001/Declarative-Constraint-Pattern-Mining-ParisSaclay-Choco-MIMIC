package fr.parissaclay.dkai.mining.cp;

import fr.parissaclay.dkai.mining.apriori.AprioriMiner;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.cp.choco.ChocominerDeclarativeModel;
import fr.parissaclay.dkai.mining.cp.choco.ClassicalChocoModel;
import fr.parissaclay.dkai.mining.cp.choco.DeclarativeChocoModel;
import fr.parissaclay.dkai.mining.mains.ConversionUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.file.Path;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Milestone 8 — three-way cross-validation: for each scenario S0-S4 of the project statement,
 * the classical approach (generate-then-test, {@link GenerateAndTestBaseline}), the hand-built
 * Choco Solver model ({@link DeclarativeChocoModel}) and chocominer
 * ({@link ChocominerDeclarativeModel}) must return strictly identical sets of itemsets.
 * Run with {@code mvn test} from the repository root (the data/ paths are relative to it).
 *
 * Datasets: D1 (alpha = 3, C = {2}, an illustrative choice) and the real DIAGNOSES_ICD
 * (alpha in {10, 5, 3}, C = cardiovascular codes 390-459).
 */
class ThreeWayCrossValidationTest {

    private static final long TIMEOUT_MILLIS = 10 * 60 * 1000L;
    private static final int[] DIAGNOSES_ALPHAS = {10, 5, 3};

    private static Dataset d1;
    private static BitSet cD1;
    private static Path d1DenseDat;
    private static Dataset diag;
    private static BitSet cDiag;
    private static Path diagDat;

    @BeforeAll
    static void loadDatasets(@TempDir Path tmp) throws Exception {
        d1 = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
        cD1 = new BitSet();
        cD1.set(indexOf(d1, "2"));
        // chocominer reads a .dat file whose tokens follow the Dataset indices (raw token = index + 1)
        d1DenseDat = tmp.resolve("d1_cours.dat");
        DatasetIO.writeFimiDat(d1, d1DenseDat);

        diag = ConversionUtil.full_diagnoses();
        cDiag = ClassicalScenarios.cardiovascularItems(diag);
        diagDat = ConversionUtil.fullDiagnosesDatFile();
    }

    /** (dataset name, alpha, scenario) for every combination to check. */
    static Stream<org.junit.jupiter.params.provider.Arguments> cases() {
        Stream<org.junit.jupiter.params.provider.Arguments> d1Cases = IntStream.range(0, ClassicalScenarios.NB_SCENARIOS)
                .mapToObj(s -> org.junit.jupiter.params.provider.Arguments.of("d1", 3, s));
        Stream<org.junit.jupiter.params.provider.Arguments> diagCases = IntStream.of(DIAGNOSES_ALPHAS).boxed()
                .flatMap(alpha -> IntStream.range(0, ClassicalScenarios.NB_SCENARIOS)
                        .mapToObj(s -> org.junit.jupiter.params.provider.Arguments.of("diagnoses", alpha, s)));
        return Stream.concat(d1Cases, diagCases);
    }

    @ParameterizedTest(name = "{0}, alpha={1}, S{2}")
    @MethodSource("cases")
    void classicalHandBuiltAndChocominerAgree(String name, int alpha, int scenario) throws Exception {
        boolean isD1 = name.equals("d1");
        Dataset d = isD1 ? d1 : diag;
        BitSet c = isD1 ? cD1 : cDiag;
        Path dat = isD1 ? d1DenseDat : diagDat;

        GenerateAndTestBaseline.Result classical =
                GenerateAndTestBaseline.run(d, alpha, ClassicalScenarios.constraints(d, c, scenario));
        // Number of frequent itemsets generated does not depend on the constraints (Milestone 8 hint).
        assertEquals(AprioriMiner.mine(d, alpha).frequentItemsets.size(),
                classical.solutions.size() + classical.nbGeneratedThenRejected,
                "kept + rejected must equal the number of frequent itemsets");

        DeclarativeChocoModel.Options hand = new DeclarativeChocoModel.Options();
        hand.timeLimitMillis = TIMEOUT_MILLIS;
        hand.closed = scenario >= 3;
        if (scenario >= 1) hand.sizeMin = ClassicalScenarios.SIZE_MIN;
        if (scenario >= 2) hand.sizeMax = ClassicalScenarios.SIZE_MAX;
        if (scenario >= 4) hand.mustContainAnyOf = c;
        ClassicalChocoModel.Outcome handOutcome = DeclarativeChocoModel.mineWithOutcome(d, alpha, hand);

        ChocominerDeclarativeModel.Options miner = new ChocominerDeclarativeModel.Options();
        miner.timeLimitMillis = TIMEOUT_MILLIS;
        miner.closed = scenario >= 3;
        if (scenario >= 1) miner.sizeMin = ClassicalScenarios.SIZE_MIN;
        if (scenario >= 2) miner.sizeMax = ClassicalScenarios.SIZE_MAX;
        if (scenario >= 4) miner.mustContainAnyOf = c;
        ClassicalChocoModel.Outcome minerOutcome = ChocominerDeclarativeModel.mineWithOutcome(dat, alpha, miner);

        assertFalse(handOutcome.timedOut, "hand-built Choco model hit the time limit");
        assertFalse(minerOutcome.timedOut, "chocominer model hit the time limit");

        Set<BitSet> classicalSet = new HashSet<>(classical.solutions);
        assertEquals(classical.solutions.size(), classicalSet.size(), "classical returned duplicates");
        assertSameSolutions("hand-built Choco", classicalSet, handOutcome.solutions);
        assertSameSolutions("chocominer", classicalSet, minerOutcome.solutions);
    }

    private static void assertSameSolutions(String approach, Set<BitSet> expected, List<BitSet> actual) {
        Set<BitSet> actualSet = new HashSet<>(actual);
        assertEquals(actual.size(), actualSet.size(), approach + " returned duplicates");
        assertEquals(expected, actualSet, approach + " differs from the classical approach");
    }

    private static int indexOf(Dataset d, String label) {
        for (int i = 0; i < d.nbItems(); i++) {
            if (d.label(i).equals(label)) return i;
        }
        throw new IllegalArgumentException("Unknown item: " + label);
    }
}
