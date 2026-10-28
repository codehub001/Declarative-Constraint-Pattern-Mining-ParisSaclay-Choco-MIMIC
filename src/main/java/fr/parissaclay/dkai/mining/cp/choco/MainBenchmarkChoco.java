package fr.parissaclay.dkai.mining.cp.choco;

// Requires the cp.choco sub-package compiled with Maven (mvn -q compile,
// see the README): no ./build.sh for this Main.

import fr.parissaclay.dkai.mining.bench.SyntheticFimiGenerator;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.mains.BenchmarkUtil;

import java.nio.file.Path;
import java.util.BitSet;
import java.util.List;

/**
 * CP counterpart (chocominer, Milestone 7) of {@code mains.MainBenchmark}: the same
 * "FIMI-style" datasets (data/fimi_benchmarks/, see {@link SyntheticFimiGenerator}), the same
 * additional constraint (|P| >= 3), to be run once {@link ChocominerDeclarativeModel}
 * is implemented and this sub-package is compiled with Maven. The NUMBER of solutions, for each profile, must
 * be identical to the one printed by {@code mains.MainBenchmark} (column
 * "generate-then-test, |P|>=3"): this is the cross-correctness test already used
 * for Milestones 6-8, extended to these harder datasets.
 *
 * <p>The point of this Main compared to {@code MainMilestone7Choco} is TIME: on
 * DIAGNOSES_ICD (20 admissions), the time difference between generate-then-test and
 * the declarative approach is too small to be significant. On these harder
 * datasets (tens to hundreds of itemsets rejected in post-processing, see
 * mains.MainBenchmark), this is where the advantage of pruning DURING the search --
 * chocominer's {@code coverSize} global constraint, not post-processing
 * filtering -- should become measurable.</p>
 *
 * <p><b>Possible extension for Milestone 9</b>: duplicate this Main to use
 * {@code cp.choco.DeclarativeChocoModel} (raw Choco Solver, Milestone 6) instead of
 * {@link ChocominerDeclarativeModel} on these same harder datasets -- this is the best
 * place to measure whether chocominer's global constraints bring a measurable
 * PERFORMANCE gain compared to the hand-recoded model, a question raised by the
 * Javadoc of {@link DeclarativeChocoModel}.</p>
 */
public final class MainBenchmarkChoco {

    public static void main(String[] args) throws Exception {
        for (SyntheticFimiGenerator.Profile profile : SyntheticFimiGenerator.ALL) {
            Path datFile = BenchmarkUtil.datFile(profile); // dataset generated and persisted by mains.MainBenchmark
            Dataset d = BenchmarkUtil.load(profile);
            int alpha = Math.max(2, (int) Math.round(profile.suggestedMinSupportFraction * d.nbTransactions()));

            ChocominerDeclarativeModel.Options opts = new ChocominerDeclarativeModel.Options();
            opts.sizeMin = 3;

            long start = System.nanoTime();
            List<BitSet> solutions = ChocominerDeclarativeModel.mine(datFile, alpha, opts);
            double ms = (System.nanoTime() - start) / 1_000_000.0;

            System.out.printf("-- %s (%s), alpha=%d, |P|>=3 -- %d solution(s) in %.2f ms%n",
                    profile.name, profile.inspiredBy, alpha, solutions.size(), ms);
        }

        // CP counterpart of mains.MainBenchmark#runHardProfileMultiConstraintDemo: the
        // same TWO constraints (size >= 10 AND closed) on bench_hard, where the classical
        // approach rejects 99.97% of the generated itemsets in a near-constant ~7 s (see
        // the Javadoc of SyntheticFimiGenerator.HARD). This is where, on this same query,
        // the time gap with the declarative approach should become dramatic.
        Path hardDatFile = BenchmarkUtil.datFile(SyntheticFimiGenerator.HARD);
        Dataset hard = BenchmarkUtil.load(SyntheticFimiGenerator.HARD);
        int hardAlpha = Math.max(2, (int) Math.round(
                SyntheticFimiGenerator.HARD.suggestedMinSupportFraction * hard.nbTransactions()));
        ChocominerDeclarativeModel.Options strongOpts = new ChocominerDeclarativeModel.Options();
        strongOpts.sizeMin = 10;
        strongOpts.closed = true;
        long startHard = System.nanoTime();
        List<BitSet> hardSolutions = ChocominerDeclarativeModel.mine(hardDatFile, hardAlpha, strongOpts);
        double hardMs = (System.nanoTime() - startHard) / 1_000_000.0;
        System.out.println();
        System.out.printf("-- bench_hard, |P|>=10 + closed (2 constraints) -- %d solution(s) in %.2f ms%n",
                hardSolutions.size(), hardMs);

        System.out.println();
        System.out.println("To be compared with mains.MainBenchmark (generate-then-test approach): the number of");
        System.out.println("solutions must be identical for each profile (cross-correctness test);");
        System.out.println("the time, on the other hand, should degrade much more slowly here as the dataset");
        System.out.println("grows/gets denser -- this is the expected 'specialized vs declarative' demonstration,");
        System.out.println("particularly on bench_hard (see mains.MainBenchmark#runHardProfileMultiConstraintDemo).");
    }
}
