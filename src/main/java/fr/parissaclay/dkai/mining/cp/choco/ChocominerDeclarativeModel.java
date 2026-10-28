package fr.parissaclay.dkai.mining.cp.choco;

// This sub-package (cp.choco) requires Choco Solver / chocominer (see
// pom.xml): it does not compile with ./build.sh, but with Maven
// (mvn -q compile). See the README.

import fr.parissaclay.dkai.mining.cp.GenerateAndTestBaseline;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;
import org.chocosolver.mining.patterns.constraints.factory.ConstraintFactory;
import org.chocosolver.mining.patterns.io.TransactionFiles;
import org.chocosolver.mining.patterns.io.TransactionalDatabase;
import org.chocosolver.mining.patterns.search.strategy.selectors.variables.MinCov;
import org.chocosolver.solver.Model;
import org.chocosolver.solver.Solver;
import org.chocosolver.solver.search.strategy.Search;
import org.chocosolver.solver.search.strategy.selectors.values.IntDomainMax;
import org.chocosolver.solver.variables.BoolVar;
import org.chocosolver.solver.variables.IntVar;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Milestone 7 — declarative mining under multiple user constraints, with
 * chocominer 3.0.0 (as opposed to Milestone 6, {@link DeclarativeChocoModel}, which
 * recodes the same constraints "by hand" with raw Choco Solver). The conjunction of the
 * frequency constraint AND the additional constraints (size, closure, presence,
 * absence) is submitted IN A SINGLE REQUEST to the solver, which exploits it to prune
 * the search space DURING the search -- as opposed to the post-processing filtering of
 * {@link GenerateAndTestBaseline} (Milestone 8).
 *
 * <p><b>Link with the Milestone 6 hand-built model</b> ({@link ClassicalChocoModel}):</p>
 * <ul>
 *   <li>{@code ConstraintFactory.coverSize(database, freq, x)} replaces the y_t
 *       variables, their reified cover constraints ({@code coverageVars}) and
 *       {@code sum(y_t) = freq}: a single global constraint that maintains the cover
 *       of x incrementally (vertical bitset representation) instead of one reified
 *       sum per transaction;</li>
 *   <li>{@code ConstraintFactory.coverClosure(database, x)} replaces
 *       {@code postClosureConstraint}: x_i = 1 iff item i is present in every
 *       transaction of the cover of x. The cover is computed on the whole database,
 *       so closure is taken with respect to D, as required by convention C4.</li>
 * </ul>
 * The size, presence and absence constraints are plain Choco constraints on x, exactly
 * as in Milestone 6.
 *
 * <p>The model reads a FIMI .dat file ({@code TransactionFiles.readItems}). Its items
 * are indexed internally by {@link TransactionalDatabase}; {@code getItems()} gives the
 * raw .dat token of each internal index, which maps to a {@link Dataset} index through
 * the {@code core.DatasetIO#writeFimiDat} convention (raw token = dense index + 1).
 * Options and returned BitSets therefore use {@code Dataset} indices, provided the .dat
 * file was written by {@code DatasetIO.writeFimiDat} from that {@code Dataset}.</p>
 *
 * <p><b>Utility</b>: chocominer 3.0.0 only offers a utility constraint over a
 * {@code UtilityDatabase} ({@code ConstraintFactory.peakUtility}), not a total-utility
 * bound over this transactional model; utility is not part of Scenarios S0-S4, so
 * {@link Options#minUtility} is rejected, as in {@link DeclarativeChocoModel}.</p>
 */
public final class ChocominerDeclarativeModel {

    private ChocominerDeclarativeModel() {
    }

    public static final class Options {
        public Integer sizeMin;              // |P| >= sizeMin, or null if absent
        public Integer sizeMax;              // |P| <= sizeMax, or null if absent
        public Boolean closed;               // if true, adds ConstraintFactory.coverClosure
        public Integer mustContainItem;      // id of the item (Dataset index) that must be present in P
        public BitSet mustContainAnyOf;      // P must contain at least one of these items (Dataset indices), or null
        public BitSet mustNotContainItems;   // forbidden items in P (Dataset indices), or null/empty
        public long timeLimitMillis;         // solving time limit, <= 0 for none (see mineWithOutcome)
        public UtilityDataset utilityDataset; // required only if minUtility != null
        public Long minUtility;              // total utility >= minUtility: not supported (see class Javadoc)
    }

    public static List<BitSet> mine(Path fimiDatFile, int minSupportAbs, Options opts) throws Exception {
        return mine(TransactionFiles.readItems(fimiDatFile.toString()), minSupportAbs, opts);
    }

    public static List<BitSet> mine(TransactionalDatabase database, int minSupportAbs, Options opts) {
        return mineWithOutcome(database, minSupportAbs, opts).solutions;
    }

    /** Same as {@link #mine(Path, int, Options)}, also reporting the solving time and whether opts.timeLimitMillis was hit. */
    public static ClassicalChocoModel.Outcome mineWithOutcome(Path fimiDatFile, int minSupportAbs, Options opts)
            throws Exception {
        return mineWithOutcome(TransactionFiles.readItems(fimiDatFile.toString()), minSupportAbs, opts);
    }

    /** Same as {@link #mine(TransactionalDatabase, int, Options)}, also reporting the solving time and timeout. */
    public static ClassicalChocoModel.Outcome mineWithOutcome(TransactionalDatabase database, int minSupportAbs,
                                                              Options opts) {
        if (opts.minUtility != null) {
            throw new UnsupportedOperationException("Utility constraint not supported by this model (see class Javadoc)");
        }
        int n = database.getNbItems();
        Model model = new Model("chocominer-itemsets");
        BoolVar[] x = model.boolVarArray("x", n);
        IntVar freq = model.intVar("freq", 0, database.getNbTransactions());

        model.arithm(freq, ">=", minSupportAbs).post();
        ConstraintFactory.coverSize(database, freq, x).post();
        model.sum(x, ">=", 1).post();                                   // C3: P is never empty
        if (Boolean.TRUE.equals(opts.closed)) {
            ConstraintFactory.coverClosure(database, x).post();
        }
        if (opts.sizeMin != null) model.sum(x, ">=", opts.sizeMin).post();
        if (opts.sizeMax != null) model.sum(x, "<=", opts.sizeMax).post();
        if (opts.mustContainItem != null) {
            int i = internalIndexOf(database, opts.mustContainItem);
            if (i < 0) {
                model.falseConstraint().post();                         // item absent from every transaction
            } else {
                model.arithm(x[i], "=", 1).post();
            }
        }
        if (opts.mustContainAnyOf != null) {
            BoolVar[] candidates = opts.mustContainAnyOf.stream()
                    .map(item -> internalIndexOf(database, item))
                    .filter(i -> i >= 0)
                    .mapToObj(i -> x[i])
                    .toArray(BoolVar[]::new);
            if (candidates.length == 0) {
                model.falseConstraint().post();
            } else {
                model.sum(candidates, ">=", 1).post();
            }
        }
        if (opts.mustNotContainItems != null) {
            opts.mustNotContainItems.stream()
                    .map(item -> internalIndexOf(database, item))
                    .filter(i -> i >= 0)
                    .forEach(i -> model.arithm(x[i], "=", 0).post());
        }

        Solver solver = model.getSolver();
        solver.setSearch(Search.intVarSearch(new MinCov(model, database), new IntDomainMax(), x));
        if (opts.timeLimitMillis > 0) {
            solver.limitTime(opts.timeLimitMillis);
        }

        long start = System.nanoTime();
        List<BitSet> solutions = new ArrayList<>();
        while (solver.solve()) {
            BitSet itemset = new BitSet(n);
            for (int i = 0; i < n; i++) {
                if (x[i].getValue() == 1) itemset.set(i);
            }
            solutions.add(itemset);
        }
        long elapsed = System.nanoTime() - start;
        return new ClassicalChocoModel.Outcome(remapToDatasetIndices(solutions, database, n),
                solver.isStopCriterionMet(), elapsed);
    }

    /**
     * Converts a Dataset index (dense, 0..nbItems()-1) to the TransactionalDatabase's internal
     * index, or -1 if the item occurs in no transaction of the database.
     */
    private static int internalIndexOf(TransactionalDatabase database, int datasetItemId) {
        int[] tokens = database.getItems();
        for (int i = 0; i < tokens.length; i++) {
            if (tokens[i] == datasetItemId + 1) return i;
        }
        return -1;
    }

    /** Remaps the solution BitSets (TransactionalDatabase internal indices) to Dataset indices. */
    private static List<BitSet> remapToDatasetIndices(List<BitSet> solutions, TransactionalDatabase database, int n) {
        int[] tokens = database.getItems();
        List<BitSet> remapped = new ArrayList<>(solutions.size());
        for (BitSet internal : solutions) {
            BitSet itemset = new BitSet(n);
            for (int i = internal.nextSetBit(0); i >= 0; i = internal.nextSetBit(i + 1)) {
                itemset.set(tokens[i] - 1);
            }
            remapped.add(itemset);
        }
        return remapped;
    }
}
