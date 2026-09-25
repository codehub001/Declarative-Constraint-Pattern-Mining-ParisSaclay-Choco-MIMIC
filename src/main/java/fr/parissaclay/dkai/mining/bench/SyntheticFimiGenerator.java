package fr.parissaclay.dkai.mining.bench;

import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.core.Dataset;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Random;

/**
 * Generator of synthetic "FIMI Repository style" transactional datasets,
 * used by {@code mains.MainBenchmark} to stress-test the implementations on
 * datasets harder than D1 (5 items) or DIAGNOSES_ICD (20 stays, 10 items).
 *
 * IMPORTANT -- see data/fimi_benchmarks/README_benchmarks.md: the data
 * below is NOT the real FIMI data (fimi.uantwerpen.be); it is SYNTHETIC
 * datasets generated to reproduce the STATISTICAL PROFILE of well-known
 * repository families -- chess/mushroom (dense, highly correlated),
 * connect/pumsb (intermediate), retail/T10I4D100K (sparse and skewed). You
 * can replace each generated file with the actual corresponding .dat file
 * without changing a line of code (optional, see Section "Supplementary
 * datasets" of the assignment): {@link DatasetIO#readFimiDat} reads exactly
 * the standard FIMI Repository format.
 *
 * Generation via "base patterns" (classic for synthetic pattern-mining
 * datasets, cf. Agrawal &amp; Srikant's IBM Quest generator): a purely
 * uniform, independent draw of items per transaction produces almost no
 * frequent itemset of size &gt;= 2 (frequency decays geometrically with
 * size, for lack of correlation). So a small number of "patterns" (item
 * subsets, themselves built with a skewed item popularity) are drawn first,
 * then each transaction is the union of one or two patterns drawn with a
 * likewise skewed popularity (a few very frequent patterns, a long tail of
 * rare ones) plus a bit of noise -- which guarantees the existence of many
 * frequent itemsets of varying sizes, as in a real correlated transactional
 * dataset.
 */
public final class SyntheticFimiGenerator {

    private SyntheticFimiGenerator() {
    }

    public static final class Profile {
        public final String name;
        public final String inspiredBy;
        public final int nbItems;
        public final int nbTransactions;
        public final int nbPatterns;
        public final int minPatternSize;
        public final int maxPatternSize;
        public final double patternWeightSkew;
        public final int maxPatternsPerTransaction;
        public final int maxNoiseItems;
        /** Suggested minimum support threshold (fraction) for this profile in MainBenchmark. */
        public final double suggestedMinSupportFraction;
        public final long seed;

        public Profile(String name, String inspiredBy, int nbItems, int nbTransactions,
                        int nbPatterns, int minPatternSize, int maxPatternSize, double patternWeightSkew,
                        int maxPatternsPerTransaction, int maxNoiseItems,
                        double suggestedMinSupportFraction, long seed) {
            this.name = name;
            this.inspiredBy = inspiredBy;
            this.nbItems = nbItems;
            this.nbTransactions = nbTransactions;
            this.nbPatterns = nbPatterns;
            this.minPatternSize = minPatternSize;
            this.maxPatternSize = maxPatternSize;
            this.patternWeightSkew = patternWeightSkew;
            this.maxPatternsPerTransaction = maxPatternsPerTransaction;
            this.maxNoiseItems = maxNoiseItems;
            this.suggestedMinSupportFraction = suggestedMinSupportFraction;
            this.seed = seed;
        }
    }

    // Four profiles of increasing difficulty, designed to highlight different aspects
    // of the implementations (see MainBenchmark and
    // data/fimi_benchmarks/README_benchmarks.md for the expected reading in detail).
    public static final Profile DENSE = new Profile(
            "bench_dense", "dense, correlated profile in the style of chess/mushroom (FIMI)",
            40, 600, 6, 8, 14, 0.3, 2, 1, 0.50, 20260920L);
    public static final Profile MEDIUM = new Profile(
            "bench_medium", "intermediate profile in the style of connect/pumsb (FIMI)",
            80, 1200, 10, 5, 9, 0.5, 2, 2, 0.20, 20260921L);
    public static final Profile SPARSE = new Profile(
            "bench_sparse", "sparse, skewed profile in the style of retail/T10I4D100K (FIMI)",
            500, 3000, 25, 2, 5, 1.1, 2, 2, 0.03, 20260922L);

    /**
     * Fourth profile, deliberately pushed beyond the previous three: a low
     * alpha on a dense dataset causes a combinatorial explosion in the
     * number of frequent itemsets (~140,000, several seconds with an
     * unoptimized reference Apriori -- see measurements below), which
     * makes the project's central demonstration (Milestones 8-9) VERY
     * concrete: the "generate-then-test" approach remains dominated by
     * this generation time regardless of how many constraints are combined
     * afterwards, whereas the declarative approach (CP, constraints posted
     * BEFORE the search) prunes during the search and never materializes
     * the rejected patterns. Measured on the reference implementation
     * (results may vary slightly depending on the machine): alpha=96 (12%
     * of 800 transactions) -&gt; 141,332 frequent itemsets in ~6.9 s
     * (Apriori); adding ONLY two constraints (|P| &gt;= 10 AND closed), 38
     * solutions survive out of 141,332 generated (99.97% "wasted"), in
     * almost the same time (~7.0 s) -- the number of combined constraints
     * changes almost nothing about the classic approach's runtime, exactly
     * the phenomenon to be demonstrated in Milestone 9.
     */
    public static final Profile HARD = new Profile(
            "bench_hard", "combinatorial profile (many frequent patterns), designed for Milestone 9",
            50, 800, 8, 8, 16, 0.3, 2, 1, 0.12, 20260923L);

    public static final List<Profile> ALL = List.of(DENSE, MEDIUM, SPARSE, HARD);

    /** Generates a deterministic synthetic dataset (same seed => same result, reproducible). */
    public static Dataset generate(Profile p) {
        Random rnd = new Random(p.seed);

        // Popularity of the items themselves (light Zipf law): used to build the patterns
        // and for the noise, so that some items are structurally more frequent than others,
        // as in a real transactional dataset.
        double[] itemCumulative = zipfCumulative(p.nbItems, 0.5);

        // Base patterns (item subsets) and their popularity (a few very frequent patterns,
        // a long tail of rare ones): this is what creates the correlation between items and
        // hence the existence of frequent itemsets of size > 1.
        int[][] patterns = new int[p.nbPatterns][];
        for (int i = 0; i < p.nbPatterns; i++) {
            int size = p.minPatternSize + rnd.nextInt(p.maxPatternSize - p.minPatternSize + 1);
            patterns[i] = distinctSample(itemCumulative, rnd, size);
        }
        double[] patternCumulative = zipfCumulative(p.nbPatterns, p.patternWeightSkew);

        List<BitSet> transactions = new ArrayList<>(p.nbTransactions);
        for (int t = 0; t < p.nbTransactions; t++) {
            BitSet transaction = new BitSet(p.nbItems);
            int nbPatternsUsed = 1 + rnd.nextInt(p.maxPatternsPerTransaction);
            for (int k = 0; k < nbPatternsUsed; k++) {
                int patternIdx = sampleIndex(patternCumulative, rnd);
                for (int item : patterns[patternIdx]) {
                    transaction.set(item);
                }
            }
            int nbNoise = p.maxNoiseItems == 0 ? 0 : rnd.nextInt(p.maxNoiseItems + 1);
            for (int k = 0; k < nbNoise; k++) {
                transaction.set(sampleIndex(itemCumulative, rnd));
            }
            transactions.add(transaction);
        }

        // FIMI convention: items numbered starting from 1 (no business label, unlike the
        // MIMIC CSV datasets -- this is the raw format of the repository's datasets).
        String[] labels = new String[p.nbItems];
        for (int i = 0; i < p.nbItems; i++) {
            labels[i] = String.valueOf(i + 1);
        }
        return new Dataset(transactions, labels);
    }

    private static double[] zipfCumulative(int n, double exponent) {
        double[] weight = new double[n];
        double total = 0.0;
        for (int i = 0; i < n; i++) {
            weight[i] = 1.0 / Math.pow(i + 1, exponent);
            total += weight[i];
        }
        double[] cumulative = new double[n];
        double running = 0.0;
        for (int i = 0; i < n; i++) {
            running += weight[i] / total;
            cumulative[i] = running;
        }
        return cumulative;
    }

    private static int sampleIndex(double[] cumulative, Random rnd) {
        double x = rnd.nextDouble();
        int lo = 0, hi = cumulative.length - 1;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (cumulative[mid] < x) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    /** Draws {@code size} distinct indices (without replacement) according to the given cumulative distribution. */
    private static int[] distinctSample(double[] cumulative, Random rnd, int size) {
        BitSet picked = new BitSet(cumulative.length);
        int target = Math.min(size, cumulative.length);
        int attempts = 0;
        while (picked.cardinality() < target && attempts < target * 50) {
            attempts++;
            picked.set(sampleIndex(cumulative, rnd));
        }
        int[] out = new int[picked.cardinality()];
        int idx = 0;
        for (int i = picked.nextSetBit(0); i >= 0; i = picked.nextSetBit(i + 1)) {
            out[idx++] = i;
        }
        return out;
    }
}
