package fr.parissaclay.dkai.mining.mains;

import fr.parissaclay.dkai.mining.apriori.AprioriMiner;
import fr.parissaclay.dkai.mining.apriori.AprioriResult;
import fr.parissaclay.dkai.mining.bench.SyntheticFimiGenerator;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DescriptiveStats;
import fr.parissaclay.dkai.mining.cp.GenerateAndTestBaseline;
import fr.parissaclay.dkai.mining.cp.ItemsetConstraint;
import fr.parissaclay.dkai.mining.lcm.LCMMiner;
import fr.parissaclay.dkai.mining.lcm.LCMResult;

import java.util.List;

/**
 * "Bonus milestone" -- Benchmark: FIMI-Repository-style datasets, harder than
 * D1 (5 items) or DIAGNOSES_ICD (20 stays), used to:
 *
 * <ol>
 *   <li>pit the implementations against each other -- Apriori (Milestone 2,
 *       all frequent itemsets) vs LCM (Milestone 3, closed only) -- and
 *       observe how the compression factor and running time evolve as the
 *       dataset grows and gets denser;</li>
 *   <li>make the gap much more visible between the specialized
 *       "generate-and-test" approach (Milestone 8, {@code GenerateAndTestBaseline})
 *       and the declarative CP approach ({@code cp.choco.ChocominerDeclarativeModel},
 *       Milestone 7): on DIAGNOSES_ICD (20 stays) the number of "wasted"
 *       itemsets (generated then rejected) stays in the single digits; on
 *       these harder datasets it becomes massive -- exactly the argument in
 *       favor of CP, which prunes on the constraints DURING the search
 *       rather than after the fact.</li>
 * </ol>
 *
 * Run: {@code java -cp out/classes fr.parissaclay.dkai.mining.mains.MainBenchmark}
 *
 * IMPORTANT -- see data/fimi_benchmarks/README_benchmarks.md: these four
 * datasets ({@link SyntheticFimiGenerator}) are SYNTHETIC datasets generated
 * to reproduce the STATISTICAL PROFILE of known families from the real FIMI
 * Repository (fimi.uantwerpen.be) -- number of items, density, popularity
 * skew -- they are NOT the real data. If you want to use the real FIMI
 * datasets (optional, "Supplementary datasets" section of the project
 * statement), drop the real .dat files into data/fimi_benchmarks/ (see
 * {@link BenchmarkUtil}) without changing a single line of code: the FIMI
 * reader (Milestone 1) already reads the repository's standard format.
 */
public final class MainBenchmark {

    public static void main(String[] args) throws Exception {
        System.out.println("=== Benchmark -- FIMI-Repository-style datasets (SYNTHETIC, see "
                + "data/fimi_benchmarks/README_benchmarks.md) ===");
        System.out.println("[!] These datasets are generated synthetically (see SyntheticFimiGenerator);");
        System.out.println("    they reproduce the statistical profile of known FIMI datasets, not their actual content.");

        for (SyntheticFimiGenerator.Profile profile : SyntheticFimiGenerator.ALL) {
            runProfile(profile);
        }
        runHardProfileMultiConstraintDemo();

        System.out.println();
        System.out.println("Summary: as the dataset grows/gets denser (bench_dense ->");
        System.out.println("bench_medium -> bench_sparse -> bench_hard), the number of itemsets 'generated then");
        System.out.println("rejected' by the generate-and-test approach grows much faster than on");
        System.out.println("DIAGNOSES_ICD (Milestone 8/9): once cp/choco/ is compiled, comparing these same datasets with");
        System.out.println("cp.choco.MainBenchmarkChoco should show the declarative approach becoming increasingly");
        System.out.println("advantageous as difficulty increases -- this is the 'specialized vs declarative'");
        System.out.println("demonstration that this Main sets up, beyond the measurement table");
        System.out.println("already produced by MainMilestone9 on DIAGNOSES_ICD alone. The bench_hard profile,");
        System.out.println("above and below, is the one that makes this demonstration most striking:");
        System.out.println("see runHardProfileMultiConstraintDemo().");
    }

    private static void runProfile(SyntheticFimiGenerator.Profile profile) throws Exception {
        Dataset d = BenchmarkUtil.load(profile);
        DescriptiveStats stats = DescriptiveStats.of(d);

        System.out.println();
        System.out.println("--- " + profile.name + " (" + profile.inspiredBy + ") ---");
        System.out.println("  " + stats);

        int alpha = Math.max(2, (int) Math.round(profile.suggestedMinSupportFraction * d.nbTransactions()));
        System.out.printf("  alpha (absolute minimum support) = %d (%.0f%% of %d transactions)%n",
                alpha, 100.0 * alpha / d.nbTransactions(), d.nbTransactions());

        // --- Milestone 2 vs Milestone 3: Apriori (all frequent itemsets) vs LCM (closed only) ---
        AprioriResult apriori = AprioriMiner.mine(d, alpha);
        LCMResult lcm = LCMMiner.mineClosedFrequent(d, alpha);
        double compression = apriori.frequentItemsets.isEmpty() ? 0.0
                : (double) lcm.closedFrequentItemsets.size() / apriori.frequentItemsets.size();
        System.out.printf("  Apriori (Milestone 2)  : %8d frequent itemsets in %9.2f ms%n",
                apriori.frequentItemsets.size(), apriori.elapsedMillis());
        System.out.printf("  LCM (Milestone 3)      : %8d closed itemsets    in %9.2f ms  (compression x%.2f)%n",
                lcm.closedFrequentItemsets.size(), lcm.elapsedMillis(), compression);

        // --- Milestone 8/9: generate-and-test (specialized), with and without additional constraint ---
        ItemsetConstraint cSize = ItemsetConstraint.sizeAtLeast(3);
        List<ItemsetConstraint> withSize = List.of(cSize);

        GenerateAndTestBaseline.Result r0 = GenerateAndTestBaseline.run(d, alpha, List.of());
        GenerateAndTestBaseline.Result r1 = GenerateAndTestBaseline.run(d, alpha, withSize);
        System.out.printf("  Generate-and-test, 0 constraint : %8d solution(s) in %9.2f ms%n",
                r0.solutions.size(), r0.elapsedMillis());
        System.out.printf("  Generate-and-test, |P|>=3       : %8d solution(s), %8d rejected in %9.2f ms%n",
                r1.solutions.size(), r1.nbGeneratedThenRejected, r1.elapsedMillis());
    }

    /**
     * Dedicated demonstration on {@link SyntheticFimiGenerator#HARD} (see its Javadoc for
     * the reference figures): with just two combined constraints (size >= 10
     * AND closed), the overwhelming majority of the itemsets generated by Apriori are
     * rejected in post-processing -- but the total time of the classical approach remains
     * dominated by the generation itself (nearly identical to 0 constraints), NOT by the
     * number of constraints or their selectivity. This is exactly the result that
     * cp.choco.MainBenchmarkChoco (Milestone 7, once compiled) should contradict: the same
     * query, posed to the solver in a single shot, should not pay the cost of generating
     * the 99% of patterns that will be rejected anyway.
     */
    private static void runHardProfileMultiConstraintDemo() throws Exception {
        Dataset d = BenchmarkUtil.load(SyntheticFimiGenerator.HARD);
        int alpha = Math.max(2, (int) Math.round(
                SyntheticFimiGenerator.HARD.suggestedMinSupportFraction * d.nbTransactions()));

        System.out.println();
        System.out.println("--- bench_hard, combined constraints (dedicated demonstration, Milestone 9) ---");
        List<ItemsetConstraint> strong = List.of(
                ItemsetConstraint.sizeAtLeast(10),
                ItemsetConstraint.closedIn(d));
        GenerateAndTestBaseline.Result r0 = GenerateAndTestBaseline.run(d, alpha, List.of());
        GenerateAndTestBaseline.Result r2 = GenerateAndTestBaseline.run(d, alpha, strong);
        System.out.printf("  Generate-and-test, 0 constraint        : %8d solution(s) in %9.2f ms%n",
                r0.solutions.size(), r0.elapsedMillis());
        System.out.printf("  Generate-and-test, |P|>=10 + closed (2) : %8d solution(s), %8d rejected in %9.2f ms%n",
                r2.solutions.size(), r2.nbGeneratedThenRejected, r2.elapsedMillis());
        double wasteRatio = r0.solutions.isEmpty() ? 0.0 : 100.0 * r2.nbGeneratedThenRejected / r0.solutions.size();
        System.out.printf("  -> %.2f%% of the generated itemsets are rejected, for an almost unchanged time:%n", wasteRatio);
        System.out.println("     the 'cost' of generate-and-test (almost) does not depend on the selectivity of the");
        System.out.println("     constraints -- exactly the central argument of Milestone 9 in favor of CP.");
    }
}
