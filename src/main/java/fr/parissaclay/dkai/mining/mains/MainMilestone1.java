package fr.parissaclay.dkai.mining.mains;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.core.DescriptiveStats;
import fr.parissaclay.dkai.mining.core.NaiveMiner;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;

/**
 * Milestone 1 — Set-based pattern mining: setup.
 *
 * Run: {@code java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone1}
 * (from the repository root, so that relative paths to data/ resolve correctly).
 *
 * Demonstrates: reading a FIMI .dat file, converting MIMIC-style CSV files
 * into transactional datasets, naive coverage/frequency computation
 * (correctness reference), descriptive statistics -- and PERSISTS the
 * converted datasets to disk (under {@code data/converted/}) so that
 * MainMilestone2 through MainMilestone9 can read them directly, without
 * reconverting the source CSV files on every run.
 */
public final class MainMilestone1 {

    public static void main(String[] args) throws Exception {
        System.out.println("=== Milestone 1 --- Set-based pattern mining: setup ===");

        // --- FIMI .dat reader, course dataset D1 ---
        System.out.println();
        System.out.println("-- Reading data/d1_cours.dat (course dataset D1, encoding 1=A,2=B,3=C,4=D,5=E) --");
        Dataset d1 = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
        System.out.println(d1.nbTransactions() + " transactions, " + d1.nbItems() + " distinct items");

        BitSet ab = new BitSet();
        ab.set(indexOf(d1, "1")); // "A"
        ab.set(indexOf(d1, "2")); // "B"
        System.out.println("freq({1,2}) = freq({A,B}) = " + NaiveMiner.freq(d1, ab)
                + "  (expected: 3, cf. cours2_fouille_motifs_DKAI.tex)");

        // --- Conversion of the MIMIC-like CSV files, PERSISTED TO DISK under data/converted/ ---
        System.out.println();
        System.out.println("-- Conversion + persistence to disk (data/converted/) --");
        ConversionUtil.convertAll();

        Dataset diag = ConversionUtil.full_diagnoses();
        System.out.println();
        System.out.println("DIAGNOSES_ICD.csv -> data/converted/diagnoses.{dat,dict}");
        System.out.println("Descriptive statistics: " + DescriptiveStats.of(diag));

        Dataset proc = ConversionUtil.full_procedures();
        System.out.println();
        System.out.println("PROCEDURES_ICD.csv -> data/converted/procedures.{dat,dict}");
        System.out.println("Descriptive statistics: " + DescriptiveStats.of(proc));
        System.out.println("(smaller vocabulary than DIAGNOSES_ICD => denser dataset, cf. Section 4 of the project statement)");

        Dataset mush = ConversionUtil.mushrooms();
        System.out.println();
        System.out.println("mushrooms.txt -> data/converted/mushrooms.{dat,dict}");
        System.out.println("Descriptive statistics: " + DescriptiveStats.of(mush));

        UtilityDataset presc = ConversionUtil.full_prescriptions();
        System.out.println();
        System.out.println("PRESCRIPTIONS.csv -> data/converted/prescriptions_utility.{dat,dict}");
        System.out.println(presc.structure.nbTransactions() + " stays, "
                + presc.structure.nbItems() + " distinct medications (external utilities included in the .dict)");

        System.out.println();
        System.out.println("The following milestones (MainMilestone2 through MainMilestone9) read these persisted");
        System.out.println("files directly via ConversionUtil -- they automatically reconvert from the source CSV");
        System.out.println("files if data/converted/ does not exist yet (e.g. if they are run without having");
        System.out.println("run MainMilestone1 beforehand), but reuse the files as soon as they exist.");

        System.out.println();
        System.out.println("Reminder: data/synthetic_mimic/ (and therefore data/converted/) is a FICTITIOUS dataset, see");
        System.out.println("data/synthetic_mimic/README_synthetic_data.md -- for your own submission, you");
        System.out.println("must use the real MIMIC-III Clinical Database Demo (PhysioNet, see the project statement).");

        ArrayList<Dataset> datasets = new ArrayList<>();
        datasets.add(diag);
        datasets.add(proc);
        datasets.add(mush);
        datasets.add(presc.structure);

        ArrayList<String> datasetNames = new ArrayList<>();
        datasetNames.add("DIAGNOSES_ICD");
        datasetNames.add("PROCEDURES_ICD");
        datasetNames.add("mushrooms");
        datasetNames.add("PRESCRIPTIONS_UTILITY");
        for(int i = 0; i < 4; i++) {
            report_figures(datasets.get(i), datasetNames.get(i));
        }
    }

    private static int indexOf(Dataset d, String label) {
        for (int i = 0; i < d.nbItems(); i++) {
            if (d.label(i).equals(label)) return i;
        }
        throw new IllegalArgumentException("Unknown item: " + label);
    }

    private static void report_figures(Dataset d, String name) {
        System.out.println("Histogram of transaction sizes for " + name + ":");
        Map<BitSet, Integer> freqs = new HashMap<>();
        for (int t = 0; t < d.nbItems(); t++) {
            BitSet i = new BitSet();
            i.set(t);
            freqs.put(i, NaiveMiner.freq(d, i));
        }

        //histogram
        Map<Integer, Integer> sizeFreqs = new HashMap<>();
        for (Map.Entry<BitSet, Integer> entry : freqs.entrySet()) {
            int size = entry.getValue();
            sizeFreqs.put(size, sizeFreqs.getOrDefault(size, 0) + 1);
        }
        for (Map.Entry<Integer, Integer> entry : sizeFreqs.entrySet()) {
            System.out.print("S" + entry.getKey() + ": #T" + entry.getValue() + " ;");
        }

        System.out.println();
        System.out.println("------------------");

        //itemsets horizontally (sorted by freq), freq vertically
        List<Map.Entry<BitSet, Integer>> sortedFreqs = new ArrayList<>(freqs.entrySet());
        sortedFreqs.sort((e1, e2) -> e2.getValue().compareTo(e1.getValue()));
        int i = 0;
        for(Map.Entry<BitSet, Integer> e : sortedFreqs) {
            i++;
            System.out.print("#" + i + ": " + e.getValue()+";");
        }
        System.out.println();

    }
}
