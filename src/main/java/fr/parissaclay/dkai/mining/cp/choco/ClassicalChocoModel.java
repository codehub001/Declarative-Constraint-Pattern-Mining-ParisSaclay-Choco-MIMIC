package fr.parissaclay.dkai.mining.cp.choco;

// This sub-package (cp.choco) requires Choco Solver / chocominer (see
// pom.xml): it does not compile with ./build.sh, but with Maven
// (mvn -q compile), once network access to Maven Central is available.
// See the README (section "Constraint programming (cp.choco)").

import fr.parissaclay.dkai.mining.core.Dataset;

import org.chocosolver.solver.Model;
import org.chocosolver.solver.Solver;
import org.chocosolver.solver.search.strategy.Search;
import org.chocosolver.solver.variables.BoolVar;
import org.chocosolver.solver.variables.IntVar;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Milestone 6 — CSP modeling with "raw" Choco Solver (org.choco-solver:choco-solver
 * only, see pom.xml): getting familiar with the generic API of a constraint
 * programming solver, before discovering chocominer (Milestone 7).
 *
 * <p><b>The model to build</b> — the "canonical" CP model for pattern mining
 * (Guns, Nijssen &amp; De Raedt, "Itemset mining: a constraint programming perspective",
 * Artificial Intelligence Journal, 2011), which dedicated libraries such as chocominer
 * later wrap behind ready-to-use global constraints:</p>
 * <ul>
 *   <li>a boolean variable {@code x_i} per item (0 &lt;= i &lt; n): {@code x_i = 1}
 *       iff item i belongs to the pattern P being searched for;</li>
 *   <li>a boolean variable {@code y_t} per transaction (0 &lt;= t &lt; m), REIFIED
 *       by "P &sube; t", i.e. "no item of P is absent from t": {@code y_t = 1}
 *       iff transaction t is covered by P. <b>Common pitfall</b>: the reification
 *       does NOT require "for each item of the pattern, it must be in t" (which
 *       would encode inclusion in the other direction) but rather "no item ABSENT
 *       from t is selected in P", which is naturally expressed as a zero sum over
 *       the {@code x_i} corresponding to items absent from t;</li>
 *   <li>the minimum frequency constraint: {@code sum(y_t) = freq}, with
 *       {@code freq} bounded in {@code [minSupportAbs, m]};</li>
 *   <li>for CLOSED itemsets (see Milestone 3, {@link #mineClosedFrequentItemsets}):
 *       P is closed iff no item absent from P is present in ALL
 *       transactions covered by P, i.e. {@code x_i = 1} iff i is present in every
 *       covered transaction. Posted as {@code x_i <=> sum(y_t, t containing i) = freq}
 *       (equivalent to "no covered transaction lacks i", see
 *       {@link #postClosureConstraint}); on sparse data these sums only involve the
 *       few transactions containing i, which keeps propagation cheap.</li>
 * </ul>
 *
 * <p>Operate directly on {@link Dataset} (the same representation as the rest
 * of the project — Apriori, LCM, HUIM), without going through an intermediate
 * .dat file: the item identifiers to manipulate are exactly those of
 * {@code Dataset} (0..nbItems()-1), which lets you compare your results
 * directly to {@code mains.MainMilestone6} (Apriori reference) without index
 * remapping.</p>
 *
 * <p>Starting documentation: {@code https://choco-solver.org/docs/getting-started/}
 * (boolean/integer variables, arithmetic constraints, enumerating all
 * solutions -- see also {@link #solveAll} below, already provided).</p>
 */
public final class ClassicalChocoModel {

    private ClassicalChocoModel() {
    }

    /** Milestone 6: all frequent itemsets (sum(y_t) >= minSupportAbs). */
    public static List<BitSet> mineAllFrequentItemsets(Dataset d, int minSupportAbs) {
        return mine(d, minSupportAbs, false);
    }

    /** Milestone 3 variant: closed frequent itemsets (adds the closure constraint above). */
    public static List<BitSet> mineClosedFrequentItemsets(Dataset d, int minSupportAbs) {
        return mine(d, minSupportAbs, true);
    }

    /** Result of a (possibly time-limited) enumeration: the solutions found, whether the time limit was hit, and the solving time. */
    public static final class Outcome {
        public final List<BitSet> solutions;
        public final boolean timedOut;
        public final long elapsedNanos;

        Outcome(List<BitSet> solutions, boolean timedOut, long elapsedNanos) {
            this.solutions = solutions;
            this.timedOut = timedOut;
            this.elapsedNanos = elapsedNanos;
        }

        public double elapsedMillis() {
            return elapsedNanos / 1_000_000.0;
        }
    }

    /**
     * Frequent (or, if {@code closed}, frequent closed) itemsets with a solving time
     * limit: {@code timeLimitMillis <= 0} means no limit. The returned {@link Outcome}
     * tells whether the enumeration was interrupted, in which case its solutions are
     * incomplete and must not be compared with a reference.
     */
    public static Outcome mine(Dataset d, int minSupportAbs, boolean closed, long timeLimitMillis) {
        int n = d.nbItems();
        Model model = new Model("frequent-itemsets");

        BoolVar[] x = model.boolVarArray("x", n);          // x_i : item i belongs to P
        BoolVar[] y = coverageVars(model, d, x);           // y_t : P is covered by t

        IntVar freq = frequencyVar(model, y, minSupportAbs); // frequency >= alpha
        model.sum(x, ">=", 1).post();                      // C3: P is never empty

        if (closed) {
            postClosureConstraint(model, d, x, y, freq);
        }
        return solveAll(model, x, n, timeLimitMillis);
    }

    private static List<BitSet> mine(Dataset d, int minSupportAbs, boolean closed) {
        return mine(d, minSupportAbs, closed, 0).solutions;
    }

    /**
     * Builds the coverage variables y_t, reified by "P (represented by x)
     * is included in transaction t" -- see the class Javadoc for the detail.
     * Package-private: reused as-is by {@link DeclarativeChocoModel}.
     */
    static BoolVar[] coverageVars(Model model, Dataset d, BoolVar[] x) {
        int n = d.nbItems();
        int m = d.nbTransactions();
        BoolVar[] y = model.boolVarArray("y", m);

        for (int t = 0; t < m; t++) {
            BitSet trans = d.transaction(t);
            List<BoolVar> absent = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if (!trans.get(i)) absent.add(x[i]);       // items ABSENT from t
            }
            if (absent.isEmpty()) {
                model.arithm(y[t], "=", 1).post();         // t contains every item
            } else {
                // y_t = 1  <=>  no item absent from t is selected in P
                model.sum(absent.toArray(new BoolVar[0]), "=", 0).reifyWith(y[t]);
            }
        }
        return y;
    }

    /**
     * Closure constraint (see Milestone 3, convention C4): for each item i,
     * x_i = 1 iff i is present in every transaction covered by P. Posted as
     * x_i &lt;=&gt; (sum of y_t over the transactions CONTAINING i) = freq, with
     * freq = sum(y_t): since the two sums only differ by the y_t of the
     * transactions where i is absent, this is exactly
     * x_i &lt;=&gt; (no covered transaction lacks i). Package-private: reused
     * as-is by {@link DeclarativeChocoModel}.
     */
    static void postClosureConstraint(Model model, Dataset d, BoolVar[] x, BoolVar[] y) {
        postClosureConstraint(model, d, x, y, frequencyVar(model, y, 0));
    }

    /** freq = sum(y_t), with freq &gt;= minSupportAbs. */
    static IntVar frequencyVar(Model model, BoolVar[] y, int minSupportAbs) {
        IntVar freq = model.intVar("freq", 0, y.length);
        model.sum(y, "=", freq).post();
        model.arithm(freq, ">=", minSupportAbs).post();
        return freq;
    }

    /**
     * Same closure constraint, reusing the model's frequency variable: its lower
     * bound alpha lets the solver discard early the items covered by fewer than
     * alpha transactions.
     */
    static void postClosureConstraint(Model model, Dataset d, BoolVar[] x, BoolVar[] y, IntVar freq) {
        int n = d.nbItems();
        int m = d.nbTransactions();

        for (int i = 0; i < n; i++) {
            List<BoolVar> coveredWithI = new ArrayList<>();
            for (int t = 0; t < m; t++) {
                if (d.transaction(t).get(i)) coveredWithI.add(y[t]);
            }
            if (coveredWithI.size() == m) {
                model.arithm(x[i], "=", 1).post();         // i is in every transaction
            } else if (coveredWithI.isEmpty()) {
                model.arithm(freq, "=", 0).reifyWith(x[i]); // i is in no transaction
            } else {
                IntVar freqWithI = model.intVar("freqWith_" + i, 0, coveredWithI.size());
                model.sum(coveredWithI.toArray(new BoolVar[0]), "=", freqWithI).post();
                model.arithm(freqWithI, "=", freq).reifyWith(x[i]);
            }
        }
    }

    /** Enumerates all solutions of the model and converts them into item BitSets. */
    static List<BitSet> solveAll(Model model, BoolVar[] x, int nbItems) {
        return solveAll(model, x, nbItems, 0).solutions;
    }

    /** Same as above, stopping after {@code timeLimitMillis} ({@code <= 0}: no limit); see {@link Outcome#timedOut}. */
    static Outcome solveAll(Model model, BoolVar[] x, int nbItems, long timeLimitMillis) {
        Solver solver = model.getSolver();
        solver.setSearch(Search.inputOrderLBSearch(x));
        if (timeLimitMillis > 0) {
            solver.limitTime(timeLimitMillis);
        }

        long start = System.nanoTime();
        List<BitSet> results = new ArrayList<>();
        while (solver.solve()) {
            BitSet itemset = new BitSet(nbItems);
            for (int i = 0; i < x.length; i++) {
                if (x[i].getValue() == 1) itemset.set(i);
            }
            results.add(itemset);
        }
        return new Outcome(results, solver.isStopCriterionMet(), System.nanoTime() - start);
    }
}
