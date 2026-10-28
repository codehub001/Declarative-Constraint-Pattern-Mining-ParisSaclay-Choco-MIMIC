package fr.parissaclay.dkai.mining.mains;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.Map;

import fr.parissaclay.dkai.mining.apriori.AprioriMiner;
import fr.parissaclay.dkai.mining.apriori.AprioriResult;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.NaiveMiner;
import fr.parissaclay.dkai.mining.core.ResultsIO;
import fr.parissaclay.dkai.mining.huim.HUIMMiner;
import fr.parissaclay.dkai.mining.huim.HUIMResult;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;
import fr.parissaclay.dkai.mining.lcm.LCMMiner;
import fr.parissaclay.dkai.mining.lcm.LCMResult;
import fr.parissaclay.dkai.mining.spmf.SPMFComparisonHarness;

/**
 * Milestone 5 — Comparison with the SPMF library.
 *
 * Run: {@code java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone5}
 *
 * Since SPMF is not published on Maven Central, its .jar is not available
 * in this environment (see spmf/SPMFComparisonHarness.java for the detailed
 * integration skeleton). This Main therefore limits itself to what does NOT
 * depend on the SPMF jar and remains practically useful: (1) point to the
 * FIMI .dat file to feed SPMF as input (already persisted to disk by
 * Milestone 1, see ConversionUtil), and (2) recall, with a numeric example,
 * the absolute/relative frequency unit pitfall.
 */
public final class MainMilestone5 {

    public static void main(String[] args) throws Exception {
        System.out.println("=== Milestone 5 --- Comparison with the SPMF library ===");

        Dataset diag = ConversionUtil.full_diagnoses();
        Dataset proc = ConversionUtil.full_procedures();
        UtilityDataset presc = ConversionUtil.prescriptions();

        System.out.println("Datasets loaded: diagnoses=" + diag.nbTransactions()
                + ", procedures=" + proc.nbTransactions()
                + ", prescriptions=" + presc.structure.nbTransactions() + " transactions.");



        // System.out.println();
        // System.out.println("File to feed SPMF as input (FIMI .dat format, already on disk, produced by");
        // System.out.println("Milestone 1): " + ConversionUtil.CONVERTED_DIR.resolve("diagnoses.dat"));
        // System.out.println("Associated id -> ICD-9 code dictionary: "
        //         + ConversionUtil.CONVERTED_DIR.resolve("diagnoses.dict"));

        Dataset[] datasets = {diag, proc};
        String[] datasetNames = {"diag", "proc"};
        String[] datFiles = {ConversionUtil.fullDiagnosesDatFile().toString(), ConversionUtil.fullProceduresDatFile().toString()};

        for (int k = 0; k < datasets.length; k++) {
            Dataset dataset = datasets[k];
            String name = datasetNames[k];
            String datFile = datFiles[k];

            for(int alphaAbs : new int[]{5, 10, 20}){
                System.out.println("\n===== " + name + ", alpha = " + alphaAbs + " =====");
                double alphaRel = (double) alphaAbs / dataset.nbTransactions();
                AprioriResult ref = AprioriMiner.mine(dataset, alphaAbs);
                System.out.println();
                System.out.println("== APRIORI ==");
                System.out.println("-- Our Apriori --");
                System.out.println(ref.frequentItemsets.size() + " frequent itemsets at alpha=" + alphaAbs);
                ResultsIO.writeResults(ref.frequentItemsets.stream().collect(
                        java.util.stream.Collectors.toMap(x -> x, x -> (long) NaiveMiner.freq(dataset, x))), "#SUP",
                dataset, "results/apriori_perso_" + name + "_alpha" + alphaAbs + ".txt");
                System.out.println("(results of apriori written)");

                System.out.println("-- SPMF Apriori --");
                double spmf_time_apriori = SPMFComparisonHarness.Apriori(datFile, alphaRel,  "results/apriori_spmf_" + name + "_alpha" + alphaAbs + ".txt");
                Map<BitSet, Long> SPMFres = ResultsIO.readSPMFResults("results/apriori_spmf_" + name + "_alpha"+ alphaAbs + ".txt", "#SUP", dataset);
                ResultsIO.writeResults(SPMFres, "#SUP", dataset, "results/apriori_spmf_" + name + "_alpha" + alphaAbs + ".txt");

                System.out.println("  Our output: results/apriori_perso_" + name + "_alpha" + alphaAbs + ".txt");
                System.out.println("  SPMF output: results/apriori_spmf_" + name + "_alpha" + alphaAbs + ".txt");

                System.out.println("-- Diff between files (APRIORI) --");
                long fm = Files.mismatch(Path.of("results/apriori_perso_" + name + "_alpha" + alphaAbs + ".txt"), Path.of("results/apriori_spmf_" + name + "_alpha" + alphaAbs + ".txt"));
                System.out.println("  File mismatch :" + String.valueOf(fm));

                System.out.println("-- Time delta --");
                System.out.printf("  Our Apriori: %.2f ms%n", ref.elapsedMillis());
                System.out.printf("  SPMF Apriori: %.2f ms%n", spmf_time_apriori);
                System.out.println("  Apriori speedup (SPMF / ours): " + String.format("%.2fx", spmf_time_apriori / Math.max(1.0, ref.elapsedMillis())));

                System.out.println();
                System.out.println("== LCM ==");

                System.out.println("-- Our LCM --");
                LCMResult lcm = LCMMiner.mineClosedFrequent(dataset, alphaAbs);
                System.out.println(lcm.closedFrequentItemsets.size() + " closed frequent itemsets at alpha=" + alphaAbs);
                ResultsIO.writeResults(lcm.closedFrequentItemsets.stream().collect(
                        java.util.stream.Collectors.toMap(x -> x, x -> (long) NaiveMiner.freq(dataset, x))), "#SUP",
                dataset, "results/lcm_perso_" + name + "_alpha" + alphaAbs + ".txt");
                System.out.println("(results of LCM written)");

                 System.out.println("-- SPMF LCM --");
                double spmf_time_lcm = SPMFComparisonHarness.LCM(datFile, alphaRel, "results/lcm_spmf_" + name + "_alpha" + alphaAbs + ".txt");
                Map<BitSet, Long> SPMFlcm = ResultsIO.readSPMFResults("results/lcm_spmf_" + name + "_alpha" + alphaAbs + ".txt", "#SUP", dataset);
                ResultsIO.writeResults(SPMFlcm, "#SUP", dataset, "results/lcm_spmf_" + name + "_alpha" + alphaAbs + ".txt");

                System.out.println("  Our output: results/lcm_perso_" + name + "_alpha" + alphaAbs + ".txt");
                System.out.println("  SPMF output: results/lcm_spmf_" + name + "_alpha" + alphaAbs + ".txt");

                System.out.println("-- Diff between files (LCM) --");

                long fmLcm = Files.mismatch(Path.of("results/lcm_perso_" + name + "_alpha" + alphaAbs + ".txt"), Path.of("results/lcm_spmf_" + name + "_alpha" + alphaAbs + ".txt"));
                System.out.println("  File mismatch :" + String.valueOf(fmLcm));

                System.out.println("-- Time delta --");
                System.out.printf("  Our LCM: %.2f ms%n", lcm.elapsedMillis());
                System.out.printf("  SPMF LCM: %.2f ms%n", spmf_time_lcm);
                System.out.println("  LCM speedup (SPMF / ours): " + String.format("%.2fx", spmf_time_lcm / Math.max(1.0, lcm.elapsedMillis())));

            }
        }

        for(int delta : new int[]{57, 40, 30}){ //57-> max utility in the synthetic dataset
                System.out.println("\n===== delta = " + delta + " =====");
                System.out.println();
                System.out.println("== HUIM ==");
                System.out.println("note: this is not on the full prescriptions dataset because our algorithm can't finish in time");

                System.out.println("-- Our HUIM --");
                HUIMResult huim = HUIMMiner.mine(presc, delta); 
                System.out.println(huim.highUtilityItemsets.size() + " high-utility itemsets at delta=" + delta);
                ResultsIO.writeResults(huim.utility, "#UTIL",
                presc.structure, "results/huim_perso_presc_delta" + delta + ".txt");

                
                System.out.println("(results of HUIM written)");

                System.out.println("-- SPMF HUIM --");
                double spmf_time_huim = SPMFComparisonHarness.HUIM("data/converted/prescriptions_utility.dat", "data/converted/prescriptions_utility.dict", delta, "results/huim_spmf_presc_delta" + delta + ".txt");
                Map<BitSet, Long> SPMFhuim = ResultsIO.readSPMFResults("results/huim_spmf_presc_delta" + delta + ".txt", "#UTIL", presc.structure);
                ResultsIO.writeResults(SPMFhuim, "#UTIL", presc.structure, "results/huim_spmf_presc_delta" + delta + ".txt");
                
                System.out.println("  Our output: results/huim_perso_presc_delta" + delta + ".txt");
                System.out.println("  SPMF output: results/huim_spmf_presc_delta" + delta + ".txt");
                System.out.println("-- Diff between files (HUIM) --");
                long fmHuim = Files.mismatch(Path.of("results/huim_perso_presc_delta" + delta + ".txt"), Path.of("results/huim_spmf_presc_delta" + delta + ".txt"));
                System.out.println("  File mismatch :" + String.valueOf(fmHuim));

                System.out.println("-- Time delta --");
                System.out.printf("  Our HUIM: %.2f ms%n", huim.elapsedMillis());
                System.out.printf("  SPMF HUIM: %.2f ms%n", spmf_time_huim);
                System.out.println("  HUIM speedup (SPMF / ours): " + String.format("%.2fx", spmf_time_huim / Math.max(1.0, huim.elapsedMillis())));
                System.out.println();
        }

        System.out.println();

    }
}
