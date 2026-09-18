package fr.parissaclay.dkai.mining;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.huim.DrugCostConvention;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;

/** Datasets and conventions used by the validation tests. */
public final class Fixtures {

    private Fixtures() {
    }

    /**
     * D1 dataset from the course (cours2_fouille_motifs_DKAI.tex, Figure
     * "Example of a transactional dataset with five items and five
     * transactions"): items A,B,C,D,E (indices 0..4), 5 transactions:
     * t1={A,B,D,E}, t2={A,C}, t3={A,B,C,E}, t4={B,C,E}, t5={A,B,C,E}.
     */
    public static Dataset d1() {
        String[] labels = {"A", "B", "C", "D", "E"};
        // A=0, B=1, C=2, D=3, E=4
        List<BitSet> transactions = new ArrayList<>();
        transactions.add(bits(0, 1, 3, 4)); // t1 = A,B,D,E
        transactions.add(bits(0, 2));       // t2 = A,C
        transactions.add(bits(0, 1, 2, 4)); // t3 = A,B,C,E
        transactions.add(bits(1, 2, 4));    // t4 = B,C,E
        transactions.add(bits(0, 1, 2, 4)); // t5 = A,B,C,E
        return new Dataset(transactions, labels);
    }

    /**
     * Unit cost (external utility) convention per drug for the synthetic
     * dataset data/synthetic_mimic/PRESCRIPTIONS.csv.
     * Delegates to {@link DrugCostConvention} (single source of truth, also
     * used by mains.ConversionUtil and mains.MainMilestone4) to avoid any
     * divergence between the tests and the rest of the code.
     */
    public static Map<String, Integer> syntheticDrugUnitCost() {
        return DrugCostConvention.unitCosts();
    }

    private static BitSet bits(int... items) {
        BitSet b = new BitSet();
        for (int i : items) b.set(i);
        return b;
    }
}
