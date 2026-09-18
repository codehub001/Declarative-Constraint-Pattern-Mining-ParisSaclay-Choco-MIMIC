package fr.parissaclay.dkai.mining;

import fr.parissaclay.dkai.mining.apriori.AprioriMiner;
import fr.parissaclay.dkai.mining.apriori.AprioriResult;
import fr.parissaclay.dkai.mining.bench.SyntheticFimiGenerator;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.core.DescriptiveStats;
import fr.parissaclay.dkai.mining.core.NaiveMiner;
import fr.parissaclay.dkai.mining.cp.GenerateAndTestBaseline;
import fr.parissaclay.dkai.mining.cp.ItemsetConstraint;
import fr.parissaclay.dkai.mining.huim.HUIMMiner;
import fr.parissaclay.dkai.mining.huim.HUIMResult;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;
import fr.parissaclay.dkai.mining.huim.UtilityDatasetIO;
import fr.parissaclay.dkai.mining.lcm.ClosureOperator;
import fr.parissaclay.dkai.mining.lcm.LCMMiner;
import fr.parissaclay.dkai.mining.lcm.LCMResult;
import fr.parissaclay.dkai.mining.mains.BenchmarkUtil;
import fr.parissaclay.dkai.mining.mains.ConversionUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Test / verification suite (no external dependency: neither JUnit nor
 * Maven is needed to compile/run it, see ./build.sh).
 *
 * This is your safety net, section by section: at the very start, ALL
 * the TODOs throw an {@link UnsupportedOperationException}, so ALL the
 * sections fail ("[NOT IMPLEMENTED]") -- that is expected. As you
 * complete the TODOs milestone after milestone, rerun this suite
 * (./build.sh): the corresponding sections turn green
 * ("[OK]") independently of the others, a section that still fails
 * not preventing the following ones from running. The final summary gives
 * the number of successful checks out of the total.
 *
 * Note: this suite covers ONLY the code compiled by ./build.sh (packages
 * core, apriori, lcm, huim, cp except cp.choco, bench, mains). The
 * cp.choco part (Milestones 6-7, Choco Solver / chocominer) is validated
 * separately, once compiled with Maven -- see the README, by comparing
 * its output against the reference Main classes (mains.MainMilestone6,
 * mains.MainMilestone8) as requested in the assignment.
 */
public final class AllTests {

    private static int checks = 0;
    private static int failures = 0;
    private static int sectionsOk = 0;
    private static int sectionsFailed = 0;

    public static void main(String[] args) throws Exception {
        runSection("Milestone 1 — NaiveMiner on D1", AllTests::testNaiveMinerOnD1);
        runSection("Milestone 1 — FIMI .dat reader on data/d1_cours.dat", AllTests::testFimiReaderMatchesD1);
        runSection("Milestone 2 — Apriori vs brute force on D1", AllTests::testAprioriMatchesBruteForceOnD1);
        runSection("Milestone 3 — LCM on D1", AllTests::testLcmOnD1);
        runSection("Milestones 1-3 — DIAGNOSES_ICD.csv (synthetic)", AllTests::testSyntheticDiagnoses);
        runSection("Milestones 1-3 — PROCEDURES_ICD.csv (synthetic)", AllTests::testSyntheticProcedures);
        runSection("Cross-validation Apriori/LCM on DIAGNOSES_ICD", AllTests::testCrossValidationClassicalVsLcmOnSynthetic);
        runSection("Milestone 4 — HUIM on PRESCRIPTIONS.csv (synthetic)", AllTests::testHuimOnSyntheticPrescriptions);
        runSection("Disk persistence of converted datasets (data/converted/)", AllTests::testConversionPersistenceRoundTrip);
        runSection("FIMI-style benchmark datasets (data/fimi_benchmarks/)", AllTests::testBenchmarkDatasetsGenerateAndPersist);
        runSection("Milestone 8 — GenerateAndTestBaseline on DIAGNOSES_ICD", AllTests::testGenerateAndTestBaselineOnDiagnoses);

        System.out.println();
        System.out.println("=========================================");
        System.out.println(sectionsOk + " section(s) passed, " + sectionsFailed + " section(s) failed/not implemented.");
        System.out.println(checks + " individual check(s) passed, " + failures + " failure(s).");
        System.out.println("=========================================");
        if (sectionsFailed > 0 || failures > 0) {
            System.exit(1);
        }
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    /**
     * Runs a test section in isolation from the others: if its code
     * throws an exception (typically UnsupportedOperationException while
     * a TODO has not been completed), the section is counted as failed and
     * execution moves on to the next section, instead of stopping entirely.
     */
    private static void runSection(String title, ThrowingRunnable body) {
        section(title);
        try {
            body.run();
            sectionsOk++;
        } catch (UnsupportedOperationException e) {
            sectionsFailed++;
            System.out.println("  [NOT IMPLEMENTED] " + e.getMessage());
        } catch (Exception | AssertionError e) {
            sectionsFailed++;
            System.out.println("  [ERROR] " + e);
        }
    }

    // ---------------------------------------------------------------
    // Milestone 1: naive reference implementation, cross-validated against the course example
    // ---------------------------------------------------------------
    private static void testNaiveMinerOnD1() {
        Dataset d1 = Fixtures.d1();

        BitSet ab = bits(d1, "A", "B");
        int freqAB = NaiveMiner.freq(d1, ab);
        check("freq(AB) = 3 (60%), as in the course", freqAB == 3);

        BitSet abd = bits(d1, "A", "B", "D");
        int freqABD = NaiveMiner.freq(d1, abd);
        check("freq(ABD) = 1 (20%), as in the course", freqABD == 1);

        System.out.println("  freq(AB)=" + freqAB + "/5, freq(ABD)=" + freqABD + "/5");
    }

    private static void testFimiReaderMatchesD1() throws Exception {
        Dataset viaFimi = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
        Dataset viaFixture = Fixtures.d1();

        check("same number of transactions (5)", viaFimi.nbTransactions() == 5);
        check("same number of items (5)", viaFimi.nbItems() == 5);

        // item "1"=A, "2"=B, "3"=C, "4"=D, "5"=E in the .dat file
        int idA = indexOf(viaFimi, "1");
        int idB = indexOf(viaFimi, "2");
        BitSet ab = new BitSet();
        ab.set(idA);
        ab.set(idB);
        check("freq(AB) via FIMI reader = 3", NaiveMiner.freq(viaFimi, ab) == 3);
    }

    // ---------------------------------------------------------------
    // Milestone 2: Apriori validated by exhaustive comparison (brute force)
    // ---------------------------------------------------------------
    private static void testAprioriMatchesBruteForceOnD1() {
        Dataset d1 = Fixtures.d1();
        int alpha = 3;

        Set<BitSet> bruteForce = new HashSet<>();
        int n = d1.nbItems();
        for (int mask = 1; mask < (1 << n); mask++) {
            BitSet itemset = new BitSet();
            for (int i = 0; i < n; i++) {
                if ((mask & (1 << i)) != 0) itemset.set(i);
            }
            if (NaiveMiner.freq(d1, itemset) >= alpha) {
                bruteForce.add(itemset);
            }
        }

        AprioriResult apriori = AprioriMiner.mine(d1, alpha);
        Set<BitSet> aprioriSet = new HashSet<>(apriori.frequentItemsets);

        check("Apriori finds exactly the " + bruteForce.size() + " frequent itemsets (brute force, 2^5-1=31 tested)",
                aprioriSet.equals(bruteForce));

        System.out.println("  Frequent itemsets (" + aprioriSet.size() + "): ");
        printSorted(d1, aprioriSet);
        System.out.println("  Candidates per level: " + apriori.candidatesPerLevel);
        System.out.println("  Frequent per level: " + apriori.frequentPerLevel);
    }

    // ---------------------------------------------------------------
    // Milestone 3: LCM (closed frequent itemsets), cross-validation
    // ---------------------------------------------------------------
    private static void testLcmOnD1() {
        Dataset d1 = Fixtures.d1();
        int alpha = 3;

        AprioriResult apriori = AprioriMiner.mine(d1, alpha);
        LCMResult lcm = LCMMiner.mineClosedFrequent(d1, alpha);

        check("number of closed itemsets (" + lcm.closedFrequentItemsets.size() + ") <= number of frequent itemsets ("
                        + apriori.frequentItemsets.size() + ")",
                lcm.closedFrequentItemsets.size() <= apriori.frequentItemsets.size());

        boolean allClosed = lcm.closedFrequentItemsets.stream().allMatch(x -> ClosureOperator.isClosed(d1, x));
        check("all returned itemsets are indeed closed (closure(X)=X)", allClosed);

        boolean allFrequent = lcm.closedFrequentItemsets.stream().allMatch(x -> NaiveMiner.freq(d1, x) >= alpha);
        check("all returned closed itemsets are frequent (freq >= alpha)", allFrequent);

        // Key property: for every frequent itemset, closure(itemset) is in the LCM result
        // and has the same frequency -> exact frequency reconstruction via closed itemsets.
        boolean reconstructs = apriori.frequentItemsets.stream().allMatch(x -> {
            BitSet cx = ClosureOperator.closure(d1, x);
            return lcm.closedFrequentItemsets.contains(cx) && NaiveMiner.freq(d1, cx) == NaiveMiner.freq(d1, x);
        });
        check("the closure of every frequent itemset is a closed itemset in the result, with the same frequency", reconstructs);

        System.out.println("  Closed frequent itemsets (" + lcm.closedFrequentItemsets.size() + "): ");
        printSorted(d1, lcm.closedFrequentItemsets);
        double compression = (double) lcm.closedFrequentItemsets.size() / apriori.frequentItemsets.size();
        System.out.printf("  Compression factor (closed/frequent) = %.2f%n", compression);
    }

    // ---------------------------------------------------------------
    // Milestone 1/2/3 on the synthetic DIAGNOSES_ICD dataset
    // ---------------------------------------------------------------
    private static void testSyntheticDiagnoses() throws Exception {
        Dataset diag = ConversionUtil.diagnoses(); // dataset converted then persisted to disk (data/converted/)

        DescriptiveStats stats = DescriptiveStats.of(diag);
        System.out.println("  Descriptive statistics: " + stats);
        check("20 admissions loaded", diag.nbTransactions() == 20);

        int alpha = 5;
        AprioriResult apriori = AprioriMiner.mine(diag, alpha);
        System.out.println("  Frequent itemsets (" + apriori.frequentItemsets.size() + ") at alpha=" + alpha + ":");
        printSorted(diag, new HashSet<>(apriori.frequentItemsets));
        System.out.println("  Candidates per level: " + apriori.candidatesPerLevel);
        System.out.println("  Frequent per level: " + apriori.frequentPerLevel);
        check("at least one itemset of size 2 is frequent (comorbidity)",
                apriori.frequentItemsets.stream().anyMatch(x -> x.cardinality() == 2));

        LCMResult lcm = LCMMiner.mineClosedFrequent(diag, alpha);
        System.out.println("  Closed frequent itemsets (" + lcm.closedFrequentItemsets.size() + "):");
        printSorted(diag, lcm.closedFrequentItemsets);
        check("LCM(diagnoses) <= Apriori(diagnoses)",
                lcm.closedFrequentItemsets.size() <= apriori.frequentItemsets.size());
    }

    private static void testSyntheticProcedures() throws Exception {
        Dataset proc = ConversionUtil.procedures(); // dataset converted then persisted to disk (data/converted/)

        DescriptiveStats stats = DescriptiveStats.of(proc);
        System.out.println("  Descriptive statistics: " + stats);

        int alpha = 5;
        AprioriResult apriori = AprioriMiner.mine(proc, alpha);
        System.out.println("  Frequent itemsets (" + apriori.frequentItemsets.size() + ") at alpha=" + alpha + ":");
        printSorted(proc, new HashSet<>(apriori.frequentItemsets));

        Dataset diag = ConversionUtil.diagnoses(); // already persisted (dataset shared with testSyntheticDiagnoses)
        DescriptiveStats diagStats = DescriptiveStats.of(diag);
        check("PROCEDURES_ICD is indeed 'denser' than DIAGNOSES_ICD (fewer distinct items)",
                stats.nbDistinctItems < diagStats.nbDistinctItems);
        System.out.println("  (reminder, DIAGNOSES_ICD: " + diagStats + ")");
    }

    private static void testCrossValidationClassicalVsLcmOnSynthetic() throws Exception {
        Dataset diag = ConversionUtil.diagnoses(); // dataset converted then persisted to disk (data/converted/)
        int alpha = 5;
        AprioriResult apriori = AprioriMiner.mine(diag, alpha);
        boolean reconstructs = apriori.frequentItemsets.stream().allMatch(x -> {
            BitSet cx = ClosureOperator.closure(diag, x);
            return NaiveMiner.freq(diag, cx) == NaiveMiner.freq(diag, x);
        });
        check("exact frequency reconstruction of every frequent itemset via its closure", reconstructs);
    }

    // ---------------------------------------------------------------
    // Milestone 4: HUIM on PRESCRIPTIONS.csv (synthetic)
    // ---------------------------------------------------------------
    private static void testHuimOnSyntheticPrescriptions() throws Exception {
        UtilityDataset ud = ConversionUtil.prescriptions(); // dataset converted then persisted to disk (data/converted/)

        check("7 distinct drugs loaded", ud.structure.nbItems() == 7);
        check("20 admissions (transactions) loaded", ud.structure.nbTransactions() == 20);

        long minUtil = 57; // delta threshold chosen to obtain a non-trivial result
        //utility changed because 3000 is wayyyyy too high for the synthetic provided
        //it appears to be an old threashold for when quantity was considered to be dose
        //I tested this hypothesis quickly with claude in a sandbox, and indeed, all the tests
        //pass. But since the PDF says quantity is, quote :

        // quantity : the number of prescription lines for medication
        // i in stay t. Do not use the dose column: its units are heterogeneous from
        // one line to the next (mg, units, mL, . . . ) and it sometimes contains ranges
        // (“1-2”).

        // this makes lines such as this one : F014,Heparin,5000
        // completely change the scale of utility

        HUIMResult huim = HUIMMiner.mine(ud, minUtil);

        System.out.println("  High-utility itemsets (delta=" + minUtil + "):");
        List<BitSet> sorted = new ArrayList<>(huim.highUtilityItemsets);
        sorted.sort(Comparator.comparingInt(BitSet::cardinality).thenComparing(Object::toString));
        for (BitSet x : sorted) {
            System.out.println("    " + ud.structure.toString(x) + "  utility=" + huim.utility.get(x));
        }

        check("at least one HUI contains Heparin (high unit cost, low frequency)",
                huim.highUtilityItemsets.stream().anyMatch(x -> ud.structure.toString(x).contains("Heparin")));

        // Cross-validation: actual utility of each HUI recomputed independently (direct definition)
        boolean utilOk = huim.highUtilityItemsets.stream().allMatch(x ->
                HUIMMiner.exactUtility(ud, x) == huim.utility.get(x) && huim.utility.get(x) >= minUtil);
        check("actual utility of each HUI, recomputed independently, is >= delta", utilOk);
    }

    // ---------------------------------------------------------------
    // Disk persistence of converted datasets (data/converted/), explicitly
    // requested so that subsequent milestones reuse the conversion result
    // instead of redoing it. Checks that writeConverted/readConverted
    // reconstruct exactly the same Dataset / UtilityDataset after a disk
    // round trip, for both file formats.
    // ---------------------------------------------------------------
    private static void testConversionPersistenceRoundTrip() throws Exception {

        Dataset diag = ConversionUtil.diagnoses(); // already persisted by an earlier call in this suite
        Path datFile = Path.of("data/converted/_test_roundtrip_dataset.dat");
        Path dictFile = Path.of("data/converted/_test_roundtrip_dataset.dict");
        DatasetIO.writeConverted(diag, datFile, dictFile);
        Dataset reloaded = DatasetIO.readConverted(datFile, dictFile);
        Files.deleteIfExists(datFile);
        Files.deleteIfExists(dictFile);

        check("round-trip Dataset: same number of transactions", reloaded.nbTransactions() == diag.nbTransactions());
        check("round-trip Dataset: same number of items", reloaded.nbItems() == diag.nbItems());
        boolean sameLabels = true;
        for (int i = 0; i < diag.nbItems(); i++) {
            if (!diag.label(i).equals(reloaded.label(i))) {
                sameLabels = false;
                break;
            }
        }
        check("round-trip Dataset: same item labels, in the same order", sameLabels);
        boolean sameTransactions = true;
        for (int t = 0; t < diag.nbTransactions(); t++) {
            if (!diag.transaction(t).equals(reloaded.transaction(t))) {
                sameTransactions = false;
                break;
            }
        }
        check("round-trip Dataset: identical transactions (same BitSets)", sameTransactions);

        UtilityDataset presc = ConversionUtil.prescriptions(); // already persisted by an earlier call
        Path uDatFile = Path.of("data/converted/_test_roundtrip_utility.dat");
        Path uDictFile = Path.of("data/converted/_test_roundtrip_utility.dict");
        UtilityDatasetIO.writeConverted(presc, uDatFile, uDictFile);
        UtilityDataset reloadedU = UtilityDatasetIO.readConverted(uDatFile, uDictFile);
        Files.deleteIfExists(uDatFile);
        Files.deleteIfExists(uDictFile);

        check("round-trip UtilityDataset: same number of transactions",
                reloadedU.structure.nbTransactions() == presc.structure.nbTransactions());
        check("round-trip UtilityDataset: same number of items",
                reloadedU.structure.nbItems() == presc.structure.nbItems());
        boolean sameUtilities = true;
        for (int i = 0; i < presc.structure.nbItems(); i++) {
            if (presc.externalUtility(i) != reloadedU.externalUtility(i)) {
                sameUtilities = false;
                break;
            }
        }
        check("round-trip UtilityDataset: same external utilities per item", sameUtilities);
        boolean sameQuantities = true;
        outer:
        for (int t = 0; t < presc.structure.nbTransactions(); t++) {
            for (int i = 0; i < presc.structure.nbItems(); i++) {
                if (presc.quantity(t, i) != reloadedU.quantity(t, i)) {
                    sameQuantities = false;
                    break outer;
                }
            }
        }
        check("round-trip UtilityDataset: same quantities per (transaction, item)", sameQuantities);

        System.out.println("  Persisted files reused in " + ConversionUtil.CONVERTED_DIR
                + ": diagnoses.dat/.dict, procedures.dat/.dict, prescriptions_utility.dat/.dict");
    }

    // ---------------------------------------------------------------
    // "FIMI-style" benchmark datasets (data/fimi_benchmarks/), requested to
    // pit the implementations against each other (Apriori vs LCM) and make
    // the gap between the specialized and declarative approaches more
    // visible on datasets harder than D1/DIAGNOSES_ICD -- see
    // mains.MainBenchmark for the complete comparison. These checks only
    // cover generation/persistence and a light cross-validation (the
    // detailed performance measurements are in MainBenchmark, not in this
    // suite).
    // ---------------------------------------------------------------
    private static void testBenchmarkDatasetsGenerateAndPersist() throws Exception {

        for (SyntheticFimiGenerator.Profile profile : SyntheticFimiGenerator.ALL) {
            Dataset d = BenchmarkUtil.load(profile);
            check("bench " + profile.name + ": number of items = profile (" + profile.nbItems + ")",
                    d.nbItems() == profile.nbItems);
            check("bench " + profile.name + ": number of transactions = profile (" + profile.nbTransactions + ")",
                    d.nbTransactions() == profile.nbTransactions);

            Dataset reloaded = BenchmarkUtil.load(profile); // 2nd call: must re-read the persisted file, not regenerate it
            boolean sameTransactions = true;
            for (int t = 0; t < d.nbTransactions(); t++) {
                if (!d.transaction(t).equals(reloaded.transaction(t))) {
                    sameTransactions = false;
                    break;
                }
            }
            check("bench " + profile.name + ": stable reload from data/fimi_benchmarks/ (same transactions)",
                    sameTransactions);
        }

        // Cross-validation of Apriori/LCM/generate-and-test on the fastest profile (bench_dense),
        // following the same principle as on D1/DIAGNOSES_ICD, to guarantee that these harder
        // datasets do not break any of the properties already checked elsewhere (just at a
        // different scale).
        Dataset dense = BenchmarkUtil.load(SyntheticFimiGenerator.DENSE);
        int alpha = Math.max(2, (int) Math.round(
                SyntheticFimiGenerator.DENSE.suggestedMinSupportFraction * dense.nbTransactions()));
        AprioriResult apriori = AprioriMiner.mine(dense, alpha);
        LCMResult lcm = LCMMiner.mineClosedFrequent(dense, alpha);
        check("bench_dense: LCM (" + lcm.closedFrequentItemsets.size() + ") <= Apriori ("
                        + apriori.frequentItemsets.size() + ")",
                lcm.closedFrequentItemsets.size() <= apriori.frequentItemsets.size());
        boolean allFrequent = apriori.frequentItemsets.stream().allMatch(x -> NaiveMiner.freq(dense, x) >= alpha);
        check("bench_dense: all Apriori itemsets are frequent (freq >= alpha), re-checked via NaiveMiner",
                allFrequent);

        GenerateAndTestBaseline.Result r = GenerateAndTestBaseline.run(dense, alpha, List.of(ItemsetConstraint.sizeAtLeast(3)));
        check("bench_dense: solutions + rejected = total Apriori (generate-and-test, |P|>=3)",
                r.solutions.size() + r.nbGeneratedThenRejected == apriori.frequentItemsets.size());

        System.out.println("  " + SyntheticFimiGenerator.ALL.size() + " profiles generated/reloaded from "
                + BenchmarkUtil.BENCHMARK_DIR + "; see mains.MainBenchmark for the complete "
                + "Apriori/LCM/generate-and-test comparison on these profiles (bench_dense, bench_medium, "
                + "bench_sparse, bench_hard).");
    }

    // ---------------------------------------------------------------
    // Milestone 8 (classical part only — see cp.choco for the corresponding
    // CP parts, Milestones 6-7, which compile with Maven, not with
    // ./build.sh): "generate-and-test" approach with an increasing number
    // of combined constraints, on DIAGNOSES_ICD.
    // ---------------------------------------------------------------
    private static void testGenerateAndTestBaselineOnDiagnoses() throws Exception {
        Dataset diag = ConversionUtil.diagnoses(); // dataset converted then persisted to disk (data/converted/)
        int alpha = 5;
        int idHtn = indexOf(diag, "4019"); // essential hypertension: "cardiovascular" diagnosis

        ItemsetConstraint cSize = ItemsetConstraint.sizeAtLeast(2);
        ItemsetConstraint cClosed = ItemsetConstraint.closedIn(diag);
        ItemsetConstraint cPresence = ItemsetConstraint.mustContain(idHtn, "4019 (HTN)");

        List<List<ItemsetConstraint>> scenarios = new ArrayList<>();
        scenarios.add(List.of());
        scenarios.add(List.of(cSize));
        scenarios.add(List.of(cSize, cClosed));
        scenarios.add(List.of(cSize, cClosed, cPresence));

        AprioriResult apriori = AprioriMiner.mine(diag, alpha);
        for (List<ItemsetConstraint> constraints : scenarios) {
            GenerateAndTestBaseline.Result r = GenerateAndTestBaseline.run(diag, alpha, constraints);
            check("solutions(" + constraints.size() + " constraint(s)) <= total frequent itemsets ("
                            + apriori.frequentItemsets.size() + ")",
                    r.solutions.size() <= apriori.frequentItemsets.size());
            check("solutions + rejected = total frequent (" + constraints.size() + " constraint(s))",
                    r.solutions.size() + r.nbGeneratedThenRejected == apriori.frequentItemsets.size());
            System.out.printf("  %d additional constraint(s): %d solution(s), %d rejected at post-processing%n",
                    constraints.size(), r.solutions.size(), r.nbGeneratedThenRejected);
        }
        System.out.println("  (the number of GENERATED frequent itemsets stays constant ("
                + apriori.frequentItemsets.size() + ") regardless of the number of constraints: "
                + "this is exactly the 'waste' of the classical approach that Milestone 8 must quantify "
                + "and contrast with the declarative CP approach.)");
    }

    // ---------------------------------------------------------------
    // Utilities
    // ---------------------------------------------------------------
    private static void section(String title) {
        System.out.println();
        System.out.println("--- " + title + " ---");
    }

    private static void check(String description, boolean condition) {
        checks++;
        if (condition) {
            System.out.println("  [OK] " + description);
        } else {
            failures++;
            System.out.println("  [FAILED] " + description);
        }
    }

    private static BitSet bits(Dataset d, String... labels) {
        BitSet b = new BitSet();
        for (String label : labels) {
            b.set(indexOf(d, label));
        }
        return b;
    }

    private static int indexOf(Dataset d, String label) {
        for (int i = 0; i < d.nbItems(); i++) {
            if (d.label(i).equals(label)) return i;
        }
        throw new IllegalArgumentException("Unknown item: " + label);
    }

    private static void printSorted(Dataset d, Set<BitSet> itemsets) {
        List<BitSet> sorted = new ArrayList<>(itemsets);
        sorted.sort(Comparator.comparingInt(BitSet::cardinality).thenComparing(bs -> d.toString(bs)));
        for (BitSet x : sorted) {
            System.out.println("    " + d.toString(x) + "  freq=" + NaiveMiner.freq(d, x));
        }
    }
}
