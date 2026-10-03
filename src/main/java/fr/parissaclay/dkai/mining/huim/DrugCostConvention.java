package fr.parissaclay.dkai.mining.huim;

import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Milestone 4 — unit cost convention per medication, used by default for the
 * test dataset {@code data/synthetic_mimic/PRESCRIPTIONS.csv}.
 *
 * This is an illustrative WORKING ASSUMPTION provided so that the template's
 * tests (AllTests) have a stable reference: it is NOT real data (MIMIC does
 * not contain a real per-medication cost). On your actual MIMIC-III Demo
 * data, you must critically examine this convention, adapt it to the
 * medications actually present in your extraction, and document/justify your
 * own choice in the report (Section 4 of the assignment) -- do not copy it
 * without thinking it through.
 *
 * Centralized here (rather than duplicated in each Main) so that a single
 * definition serves both the persisted conversion (Milestone 1,
 * {@code mains.ConversionUtil}), the Milestone 4 demo
 * ({@code mains.MainMilestone4}), and the tests ({@code Fixtures}, which
 * delegates here).
 */
public final class DrugCostConvention {

    private DrugCostConvention() {
    }

    public static Map<String, Integer> unitCosts() {
        Map<String, Integer> costs = new LinkedHashMap<>();
        try {
            List<String> lines = Files.readAllLines(Path.of("data/utilites.csv"));
            for (String line : lines){
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)");
                if (parts.length >=2){
                    String drug = parts[0].trim();
                    if (drug.startsWith("\"") && drug.endsWith("\"")){
                        drug = drug.substring(1, drug.length() -1).trim();
                    }
                    String valStr = parts[1].trim();
                    if(valStr.startsWith("\"") && valStr.endsWith("\"")){
                        valStr = valStr.substring(1, valStr.length() -1).trim();
                    }
                    try{
                        int drugCost = Integer.parseInt(valStr);
                        costs.put(drug, drugCost);
                    }
                    catch (NumberFormatException e){
                        continue;
                    }

                }
            }
        }
        catch (IOException e){
            throw new RuntimeException("Error reading utilites.csv. Make sure the file exists in the data/folder!", e);
        }
        return costs;
    }
}
