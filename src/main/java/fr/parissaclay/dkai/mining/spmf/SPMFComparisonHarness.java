package fr.parissaclay.dkai.mining.spmf;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.Map;

// I tryed my best to make use of the JAR file, but it was too much of a hasle
// and the readme doesn't explain how we're supposed to use it without breaking
// build.sh. Besides, the readme hints towards "compiling" SPMF:
// This script compiles the core, apriori, lcm, huim, cp (excluding cp.choco), 
// **spmf** and mains

// For this reason, SPMF is imported as a direct source code in ca/pvf/spmf

import ca.pfv.spmf.algorithms.frequentpatterns.apriori_simple.AlgoApriori;
import ca.pfv.spmf.algorithms.frequentpatterns.lcm.AlgoLCM;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.core.ResultsIO;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;
import fr.parissaclay.dkai.mining.huim.UtilityDatasetIO;
import fr.parissaclay.dkai.mining.mains.ConversionUtil;
import ca.pfv.spmf.algorithms.frequentpatterns.efim.AlgoEFIM;

/**
 * Milestone 5 — comparison with the SPMF library.
 *
 * SPMF is not published on Maven Central: it is not a dependency you add to
 * a pom.xml, but a .jar to be downloaded manually from
 * https://www.philippe-fournier-viger.com/spmf/index.php?link=download.php
 * (see Resources in the assignment). This file is therefore deliberately
 * NOT an adapter compiled against SPMF's classes: it is a documented
 * skeleton showing where and how to integrate it, to be completed by you
 * once spmf.jar is added to the project's classpath (see the README for
 * the steps to follow).
 *
 * Reminder (Section "Supplementary datasets" of the assignment): up to and
 * including Milestone 5, the Apriori, LCM and HUIM algorithms must be YOUR
 * OWN; SPMF is only used for comparison (correctness + performance), never
 * as a source of implementation.
 */
public final class SPMFComparisonHarness {

    private SPMFComparisonHarness() {
    }

    /**
     * Expected integration skeleton, once spmf.jar is on the classpath:
     *
     * <pre>{@code
     * import ca.pfv.spmf.algorithms.frequentpatterns.apriori.AlgoApriori;
     * import ca.pfv.spmf.algorithms.frequentpatterns.LCM.AlgoLCM;
     * import ca.pfv.spmf.algorithms.frequentpatterns.hui_miner.AlgoHUIMiner; ???? not in the project sheet ??? keeping efim
     *
     * // Apriori (SPMF expects a file in FIMI .dat format as input and a
     * // RELATIVE frequency threshold, unlike AprioriMiner.mine which takes
     * // an ABSOLUTE threshold -- watch out for the conversion):
     * AlgoApriori spmfApriori = new AlgoApriori();
     * spmfApriori.runAlgorithm(minSupportRelative, datFilePath, outputPath);
     *
     * // LCM (closed frequent itemsets):
     * AlgoLCM spmfLcm = new AlgoLCM();
     * spmfLcm.runAlgorithm(minSupportRelative, datFilePath, outputPath, ...);
     *
     * // HUIM:
     * AlgoHUIMiner spmfHuim = new AlgoHUIMiner();
     * spmfHuim.runAlgorithm(utilityFilePath, delta, outputPath);
     * }</pre>
     *
     * For the CORRECTNESS comparison: read back the SPMF output file,
     * reconstruct the set of itemsets it contains (using the same
     * item->id dictionary as the one used to build the {@code Dataset} in
     * the previous milestones!), and compare by set equality with
     * {@code AprioriMiner}/{@code LCMMiner}/{@code HUIMMiner}.
     *
     * For the PERFORMANCE comparison: time spmfXxx.runAlgorithm(...) the
     * same way as {@code AprioriResult.elapsedMillis()} etc., on the same
     * datasets and the same thresholds.
     */
    public static void integrationInstructions() {
        // Intentionally empty: see the Javadoc above.
    }

    public static double Apriori(String datFilePath, double minSupportRelative, String outputPath) throws IOException {
        AlgoApriori spmfApriori = new AlgoApriori();
        long startTime = System.nanoTime();
        spmfApriori.runAlgorithm(minSupportRelative, datFilePath, outputPath);
        double total = (System.nanoTime() - startTime) / 1_000_000.0;

        //Dataset dataset = DatasetIO.readFimiDat(Path.of(datFilePath));
        //Map<BitSet, Long> spmfResults = ResultsIO.readSPMFResults(outputPath, "#SUP", dataset);
        //=> moved to mainMilestone5.java
        return total;
    }

    public static double LCM(String datFilePath, double minSupportRelative, String outputPath) throws IOException {
        AlgoLCM spmfLcm = new AlgoLCM();

        long startTime = System.nanoTime();
        ca.pfv.spmf.algorithms.frequentpatterns.lcm.Dataset spmfDataset = new ca.pfv.spmf.algorithms.frequentpatterns.lcm.Dataset(datFilePath);
        spmfLcm.runAlgorithm(minSupportRelative, spmfDataset, outputPath);
        double total = (System.nanoTime() - startTime) / 1_000_000.0;

        return total;
    }

    public static double HUIM(String datFilePath, String dictFilePath, int delta, String outputPath) throws IOException {
        AlgoEFIM spmfHuim = new AlgoEFIM();

        
        UtilityDataset ud = UtilityDatasetIO.readConverted(Path.of(datFilePath), Path.of(dictFilePath));
        String utilityFilePath = datFilePath.replace(".dat", "_SPMF_format.txt");
        
        writeSPFMConverted(ud, Path.of(utilityFilePath), Path.of(dictFilePath));
        // minUtil the minimum utility threshold (a positive integer)
        // inputPath the input file path
        // outputPath the output file path to save the result or null if to be kept in memory
        // activateTransactionMerging
        // activateSubtreeUtilityPruning
        // maximumTransactionCount

        long startTime = System.nanoTime();
        spmfHuim.runAlgorithm(delta, utilityFilePath, outputPath, true, Integer.MAX_VALUE, true);
		//	int maximumTransactionCount, boolean activateSubtreeUtilityPruning);
        double total = (System.nanoTime() - startTime) / 1_000_000.0;

        return total;
    }

    public static void writeSPFMConverted(UtilityDataset ud, Path datFile, Path dictFile) throws IOException {
        Dataset d = ud.structure;
        try (BufferedWriter bw = Files.newBufferedWriter(datFile)) {
            for (int t = 0; t < d.nbTransactions(); t++) {
                BitSet items = d.transaction(t);
                StringBuilder itemsPart = new StringBuilder();
                StringBuilder utilityPart = new StringBuilder();
                boolean first = true;
                for (int i = items.nextSetBit(0); i >= 0; i = items.nextSetBit(i + 1)) {
                    if (!first) {
                        itemsPart.append(' ');
                        utilityPart.append(' ');
                    }
                    itemsPart.append(i + 1); // FIMI/SPMF convention: 1-indexed items
                    //qtyPart.append(ud.quantity(t, i));
                    utilityPart.append((long) ud.quantity(t, i) * ud.externalUtility(i));
                    first = false;
                }
                bw.write(itemsPart + ":" + ud.transactionUtility(t) + ":" + utilityPart);
                bw.newLine();
            }
        }
        try (BufferedWriter bw = Files.newBufferedWriter(dictFile)) {
            for (int i = 0; i < d.nbItems(); i++) {
                bw.write(i + "\t" + d.label(i) + "\t" + ud.externalUtility(i));
                bw.newLine();
            }
        }
    }

    //Correctness will be checked in MainMilestone5.java
    //Perf for our implemetations will be checked in MainMilestone5.java as well

}
