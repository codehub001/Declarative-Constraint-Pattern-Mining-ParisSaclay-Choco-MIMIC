package fr.parissaclay.dkai.mining.cp.choco;

// This sub-package (cp.choco) requires Choco Solver / chocominer (see
// pom.xml): it does not compile with ./build.sh, but with Maven
// (mvn -q compile). See the README.

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.cp.GenerateAndTestBaseline;
import fr.parissaclay.dkai.mining.cp.ItemsetConstraint;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;
import org.chocosolver.solver.Model;
import org.chocosolver.solver.variables.BoolVar;
import org.chocosolver.solver.variables.IntVar;
import java.util.BitSet;
import java.util.List;

/**
 * Milestone 6, advanced part (optional but recommended) — mining under multiple
 * user constraints, with "raw" Choco Solver (see {@link ClassicalChocoModel} for
 * the frequency/coverage/closure model, to be reused as-is here via
 * {@code ClassicalChocoModel.coverageVars}/{@code postClosureConstraint}): the
 * conjunction of the frequency constraint AND the additional constraints (size,
 * presence, absence, utility) must be submitted IN A SINGLE REQUEST to the
 * solver, which exploits their combination to prune the search space DURING the
 * search -- as opposed to post-processing filtering (AFTER generating all
 * frequent itemsets) as in {@link GenerateAndTestBaseline} (Milestone
 * 8). This is a FIRST version of the project's central demonstration, obtained
 * "by hand" before discovering chocominer. See {@link ChocominerDeclarativeModel}
 * (Milestone 7) for the same demonstration with chocominer's dedicated global
 * constraints, potentially more efficient in propagation -- to compare and
 * discuss in Milestone 9.
 *
 * <p>Operates directly on {@link Dataset}, like {@link ClassicalChocoModel}: the
 * item identifiers manipulated (size bounds aside) are those of
 * {@code Dataset} (0..nbItems()-1). For the utility branch, assume that
 * {@code opts.utilityDataset.structure} shares exactly the same item identifier
 * space as {@code d} (same convention as
 * {@link ItemsetConstraint#utilityAtLeast}) -- in
 * practice, call this method with {@code d} and {@code opts.utilityDataset.structure}
 * built from the same source dataset.</p>
 */
public final class DeclarativeChocoModel {

    private DeclarativeChocoModel() {
    }

    public static final class Options {
        public Integer sizeMin;              // |P| >= sizeMin, or null if absent
        public Integer sizeMax;              // |P| <= sizeMax, or null if absent
        public Boolean closed;               // if true, adds the closure constraint (see Milestone 3)
        public Integer mustContainItem;      // id of the item that must be present in P, or null
        public BitSet mustContainAnyOf;      // P must contain at least one of these items (Scenario S4), or null
        public BitSet mustNotContainItems;   // forbidden items in P, or null/empty
        public long timeLimitMillis;         // solving time limit, <= 0 for none (see mineWithOutcome)
        public UtilityDataset utilityDataset; // required only if minUtility != null
        public Long minUtility;              // total utility >= minUtility, or null if absent
    }

    public static List<BitSet> mine(Dataset d, int minSupportAbs, Options opts) {
        return mineWithOutcome(d, minSupportAbs, opts).solutions;
    }

    /** Same as {@link #mine}, also reporting the solving time and whether opts.timeLimitMillis was hit. */
    public static ClassicalChocoModel.Outcome mineWithOutcome(Dataset d, int minSupportAbs, Options opts) {
        if (opts.minUtility != null) {
            // Utility constraint is not part of scenarios S0-S4, so it is not implemented here.
            throw new UnsupportedOperationException("Utility constraint not implemented");
        }
        int n = d.nbItems();
        Model model = new Model("declarative-itemsets");

        BoolVar[] x = model.boolVarArray("x", n);
        BoolVar[] y = ClassicalChocoModel.coverageVars(model, d, x);
        IntVar freq = ClassicalChocoModel.frequencyVar(model, y, minSupportAbs);
        model.sum(x, ">=", 1).post();

        if (Boolean.TRUE.equals(opts.closed)) {
            ClassicalChocoModel.postClosureConstraint(model, d, x, y, freq);
        }
        if (opts.sizeMin != null) model.sum(x, ">=", opts.sizeMin).post();
        if (opts.sizeMax != null) model.sum(x, "<=", opts.sizeMax).post();
        if (opts.mustContainItem != null) {
            model.arithm(x[opts.mustContainItem], "=", 1).post();
        }
        if (opts.mustContainAnyOf != null) {
            BoolVar[] xc = opts.mustContainAnyOf.stream().mapToObj(i -> x[i]).toArray(BoolVar[]::new);
            if (xc.length == 0) {
                model.falseConstraint().post();
            } else {
                model.sum(xc, ">=", 1).post();
            }
        }
        if (opts.mustNotContainItems != null) {
            for (int i = opts.mustNotContainItems.nextSetBit(0); i >= 0;
                 i = opts.mustNotContainItems.nextSetBit(i + 1)) {
                model.arithm(x[i], "=", 0).post();
            }
        }
        return ClassicalChocoModel.solveAll(model, x, n, opts.timeLimitMillis);
    }
}
