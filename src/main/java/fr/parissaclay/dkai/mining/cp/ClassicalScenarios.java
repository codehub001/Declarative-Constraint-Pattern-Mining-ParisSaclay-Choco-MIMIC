package fr.parissaclay.dkai.mining.cp;

import fr.parissaclay.dkai.mining.core.Dataset;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Common nested scenarios S0-S4 of the project statement ("Common constraint scenarios"),
 * expressed as {@link ItemsetConstraint}s for the classical generate-then-test approach
 * (Milestone 8). Every scenario also includes the minimum frequency alpha and never the
 * empty itemset (conventions C1 and C3, both already guaranteed by Apriori).
 *
 * <ul>
 *   <li>S0: frequency only;</li>
 *   <li>S1: S0 + |P| &gt;= {@value #SIZE_MIN};</li>
 *   <li>S2: S1 + |P| &lt;= {@value #SIZE_MAX};</li>
 *   <li>S3: S2 + P closed (convention C4, closure with respect to ALL of D);</li>
 *   <li>S4: S3 + P contains at least one item of C.</li>
 * </ul>
 *
 * The constraints are listed in the order above, and {@link GenerateAndTestBaseline} stops
 * testing an itemset at its first failing constraint, so the cheap size tests run before
 * the closure test (which needs a scan of D).
 */
public final class ClassicalScenarios {

    public static final int SIZE_MIN = 2;
    public static final int SIZE_MAX = 4;
    public static final int NB_SCENARIOS = 5;

    private ClassicalScenarios() {
    }

    /** Constraints of scenario {@code scenario} (0..4) on dataset {@code d}, with C = {@code c} for S4. */
    public static List<ItemsetConstraint> constraints(Dataset d, BitSet c, int scenario) {
        if (scenario < 0 || scenario >= NB_SCENARIOS) {
            throw new IllegalArgumentException("Scenario must be in 0.." + (NB_SCENARIOS - 1) + ": " + scenario);
        }
        List<ItemsetConstraint> list = new ArrayList<>();
        if (scenario >= 1) list.add(ItemsetConstraint.sizeAtLeast(SIZE_MIN));
        if (scenario >= 2) list.add(ItemsetConstraint.sizeAtMost(SIZE_MAX));
        if (scenario >= 3) list.add(ItemsetConstraint.closedIn(d));
        if (scenario >= 4) list.add(containsAnyOf(c));
        return list;
    }

    /**
     * "P contains at least one item of C". ItemsetConstraint.mustContain handles a single item
     * only, so this uses the public constructor with the matching predicate.
     */
    public static ItemsetConstraint containsAnyOf(BitSet c) {
        return new ItemsetConstraint("P contains an item of C", p -> p.intersects(c));
    }

    /** C for DIAGNOSES_ICD: numeric ICD-9 codes (no V/E code) whose first three digits are in [390, 459]. */
    public static BitSet cardiovascularItems(Dataset d) {
        BitSet c = new BitSet(d.nbItems());
        for (int i = 0; i < d.nbItems(); i++) {
            if (isCardiovascular(d.label(i))) c.set(i);
        }
        return c;
    }

    public static boolean isCardiovascular(String code) {
        if (code.length() < 3) return false;
        for (int k = 0; k < 3; k++) {
            if (!Character.isDigit(code.charAt(k))) return false;
        }
        int category = Integer.parseInt(code.substring(0, 3));
        return category >= 390 && category <= 459;
    }
}
