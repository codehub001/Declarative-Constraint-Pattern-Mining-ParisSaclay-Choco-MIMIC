package fr.parissaclay.dkai.mining.cp;

import fr.parissaclay.dkai.mining.apriori.AprioriMiner;
import fr.parissaclay.dkai.mining.core.Dataset;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Milestone 8 — classical approach ("generate-then-test"): first extract
 * all frequent itemsets (Apriori, Milestone 2), then filter in post-processing
 * those that satisfy all the additional user constraints chosen in Milestone 7.
 * This is the reference comparison point for the two declarative approaches
 * ({@code cp.choco.DeclarativeChocoModel}, Milestone 6, and
 * {@code cp.choco.ChocominerDeclarativeModel}, Milestone 7), which submit
 * all constraints in a single request to the solver.
 *
 * This class depends only on already-validated pure Java code (AprioriMiner):
 * it compiles and is tested with {@code ./build.sh}, without any CP library.
 */
public final class GenerateAndTestBaseline {

    private GenerateAndTestBaseline() {
    }

    public static final class Result {
        public final List<BitSet> solutions;
        /** Number of frequent itemsets generated then rejected during post-processing ("waste"). */
        public final int nbGeneratedThenRejected;
        public final long elapsedNanos;

        Result(List<BitSet> solutions, int nbGeneratedThenRejected, long elapsedNanos) {
            this.solutions = solutions;
            this.nbGeneratedThenRejected = nbGeneratedThenRejected;
            this.elapsedNanos = elapsedNanos;
        }

        public double elapsedMillis() {
            return elapsedNanos / 1_000_000.0;
        }
    }

    public static Result run(Dataset d, int minSupportAbs, List<ItemsetConstraint> constraints) {
        // The timer covers extraction AND filtering (statement, Milestone 8).
        // Pure post-filtering: nothing but the frequency threshold is pushed into Apriori.
        long start = System.nanoTime();
        List<BitSet> frequent = AprioriMiner.mine(d, minSupportAbs).frequentItemsets;

        List<BitSet> solutions = new ArrayList<>();
        int rejected = 0;
        for (BitSet itemset : frequent) {
            boolean keep = true;
            for (ItemsetConstraint c : constraints) {
                if (!c.test(itemset)) {
                    keep = false;
                    break;
                }
            }
            if (keep) {
                solutions.add(itemset);
            } else {
                rejected++;
            }
        }
        return new Result(solutions, rejected, System.nanoTime() - start);
    }
}
