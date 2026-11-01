package fr.parissaclay.dkai.mining.cp;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.huim.HUIMMiner;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;
import fr.parissaclay.dkai.mining.lcm.ClosureOperator;

import java.util.BitSet;
import java.util.function.Predicate;

/**
 * Milestones 7-8 — medico-economic user constraints, combinable with
 * the minimum frequency constraint. Each constraint is a simple
 * predicate on an itemset; they are used both:
 *  (i) by {@link GenerateAndTestBaseline} (Milestone 8, classical approach:
 *      the already-extracted frequent itemsets are filtered in post-processing);
 *  (ii) as the reference specification for translating into CP constraints
 *      for the declarative models ({@code cp.choco.DeclarativeChocoModel},
 *      Milestone 6, and {@code cp.choco.ChocominerDeclarativeModel}, Milestone 7).
 *
 * This class does not depend on any external library: it compiles and is
 * tested with {@code ./build.sh}, unlike the {@code cp.choco} package,
 * which requires Maven (see the README).
 */
public final class ItemsetConstraint {

    public final String description;
    public final Predicate<BitSet> predicate;

    public ItemsetConstraint(String description, Predicate<BitSet> predicate) {
        this.description = description;
        this.predicate = predicate;
    }

    public boolean test(BitSet itemset) {
        return predicate.test(itemset);
    }

    // --- "Medico-economic" reading: size bound for interpretability ---
    public static ItemsetConstraint sizeAtLeast(int kMin) {
        return new ItemsetConstraint("|P| >= " + kMin, p -> p.cardinality() >= kMin);
    }

    public static ItemsetConstraint sizeAtMost(int kMax) {
        return new ItemsetConstraint("|P| <= " + kMax, p -> p.cardinality() <= kMax);
    }

    // --- Closure: non-redundant patterns (see Milestone 3) ---
    public static ItemsetConstraint closedIn(Dataset d) {
        // Closure is checked against ALL of D (convention C4), never only against
        // the itemsets that satisfy the other constraints.
        return new ItemsetConstraint("P closed in D", p -> ClosureOperator.isClosed(d, p));
    }

    // --- Minimum cost/utility (see Milestone 4): only surface costly combinations ---
    public static ItemsetConstraint utilityAtLeast(UtilityDataset ud, long minUtility) {
        return new ItemsetConstraint("utility(P) >= " + minUtility,
                p -> HUIMMiner.exactUtility(ud, p) >= minUtility);
    }

    // --- Presence of a given item, e.g. "the pattern must contain a cardiovascular diagnosis" ---
    public static ItemsetConstraint mustContain(int itemId, String label) {
        return new ItemsetConstraint("P contains " + label, p -> p.get(itemId));
    }

    // --- Absence, e.g. "excludes codes already covered by an existing care protocol" ---
    public static ItemsetConstraint mustNotContain(BitSet forbiddenItems, String label) {
        return new ItemsetConstraint("P contains none of " + label, p -> !p.intersects(forbiddenItems));
    }
}
