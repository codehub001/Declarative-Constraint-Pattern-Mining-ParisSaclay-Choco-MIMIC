package fr.parissaclay.dkai.mining.huim;

import fr.parissaclay.dkai.mining.core.Dataset;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.BitSet;

/**
 * Milestone 4 — builds a {@link UtilityDataset} from a PRESCRIPTIONS.csv-style
 * CSV (columns: stay identifier, medication, dose) and a per-medication unit
 * cost convention supplied separately (see {@code externalUtilityByDrug}: to
 * be documented and justified in the report, it is not real data coming
 * from MIMIC).
 */
public final class UtilityDatasetIO {

    private UtilityDatasetIO() {
    }

    public static UtilityDataset readPrescriptions(Path csvFile,
                                                     String idColumn,
                                                     String drugColumn,
                                                     String doseColumn,
                                                     Map<String, Integer> externalUtilityByDrug) throws IOException {
        // TODO Milestone 4: same principle as DatasetIO.readTransactionalCsv
        // (Milestone 1) -- one stay (idColumn) = one transaction -- but also
        // keeping, for each (transaction, medication), the quantity
        // (doseColumn, rounded to the nearest integer; accumulated if the
        // same medication appears on several rows of the same stay), and
        // associating each medication with its external utility via
        // externalUtilityByDrug (1 by default if absent from the supplied
        // convention). Finish by building a "structure" Dataset (as in
        // Milestone 1) then a UtilityDataset around it.
        List<String> lines = Files.readAllLines(csvFile);
        if (lines.isEmpty()){
            throw new IOException("CSV file is empty");
        }
        List<String> headers = splitCsvLine(lines.get(0));
        int idIdx = headers.indexOf(idColumn);
        int drugIdx = headers.indexOf(drugColumn);
        int doseIdx = headers.indexOf(doseColumn);

        if (idIdx == -1 || drugIdx == -1){
            throw new IllegalArgumentException("Missing required columns in CSV header");
        }

        Map<String, Integer> normalizedCosts = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : externalUtilityByDrug.entrySet()){
            normalizedCosts.put(entry.getKey().toLowerCase(), entry.getValue());
        }

        Map<String, Map<String, Integer>> stays =  new LinkedHashMap<>();
        Map<String, String> originalDrugNames =  new LinkedHashMap<>();
        Map<String, Integer> itemToId = new LinkedHashMap<>();
        int currentItemId = 0;

        for (int i=1; i < lines.size(); i++){
            List<String> row = splitCsvLine(lines.get(i));
            if (row.size() <= Math.max(idIdx, drugIdx)) continue;

            String stayId = row.get(idIdx).trim();
            String rawDrug = row.get(drugIdx).trim();
            String drug = rawDrug.toLowerCase();

            if (stayId.isEmpty() || drug.isEmpty()) continue;
            originalDrugNames.putIfAbsent(drug,row.get(drugIdx).trim());
            
            if (!itemToId.containsKey(drug)){
                itemToId.put(drug, currentItemId++);
            }
            stays.putIfAbsent(stayId, new LinkedHashMap<>());
            Map<String, Integer> stayItems = stays.get(stayId);
            stayItems.put(drug, stayItems.getOrDefault(drug, 0) + 1);
        }
        int nbItems = itemToId.size();
        String[] labels = new String[nbItems];
        int[] externalUtility = new int[nbItems];

        for (Map.Entry<String, Integer> entry : itemToId.entrySet()){
            String drugKey = entry.getKey();
            int id = entry.getValue();
            labels[id] = originalDrugNames.get(drugKey).toLowerCase(); //lowercased, see Section 6 HUIM
            externalUtility[id] = normalizedCosts.getOrDefault(drugKey, 1);
        }
        List<BitSet> transactions = new ArrayList<>();
        List<int[]> quantityRows = new ArrayList<>();

        for (Map<String, Integer> stayItems : stays.values()){
            if (stayItems.isEmpty()) continue;
            BitSet tx = new BitSet(nbItems);
            int[] q = new int [nbItems];

            for (Map.Entry<String, Integer> entry : stayItems.entrySet()){
                int id = itemToId.get(entry.getKey());
                tx.set(id);
                q[id] = entry.getValue();
            }
             transactions.add(tx);
            quantityRows.add(q);
        }

        Dataset structure = new Dataset(transactions, labels);
        return new UtilityDataset(structure, quantityRows.toArray(new int[0][]), externalUtility);
    }

    /**
     * Utilities parser for external file (ie: mimic full)
     * 
     * PDF :
     * External utility p(i): MIMIC does not contain a real cost per medication.
     * An integer external utility (a simulated unit cost) is therefore imposed for each
     * medication, in the template’s data/utilites.csv file (format medication,utility,
     * names already normalized according to the rule above). These values were gen-
     * erated automatically, reproducibly, from each medication’s name.
     * 
     * Since we don't have the real file yet, we're using simulated values in 
     * fake_utilities.csv
     */
    public static Map<String, Integer> readExternalUtilityByDrug(Path csvFile) throws IOException {
        List<String> lines = Files.readAllLines(csvFile);
        List<String> potential_headers = splitCsvLine(lines.get(0));
        boolean headers = false;
        if(potential_headers.get(0).equals("medication") && potential_headers.get(1).equals("utility")){
            headers = true;
        }

        lines = Files.readAllLines(csvFile);

        Map<String, Integer> utilities = new LinkedHashMap<>();
        for (int i = headers ? 1 : 0; i < lines.size(); i++) {
            List<String> row = splitCsvLine(lines.get(i));
            if (row.size() < 2) continue;
            String drug = row.get(0).trim().toLowerCase();
            if (drug.isEmpty()) continue;
            utilities.put(drug, Integer.parseInt(row.get(1).trim()));
        }
        return utilities;
    }

    /**
     * Milestone 4 — PERSISTS TO DISK an already-built {@link UtilityDataset}
     * (e.g. from {@link #readPrescriptions}), so that later milestones can
     * read it back without reconverting PRESCRIPTIONS.csv (and without
     * asking for the cost convention again) on every run.
     *
     * Format of the {@code datFile} file: compatible with SPMF's "utility
     * transaction database" format (one line per transaction):
     * {@code item1 item2 ... : TU : qty1 qty2 ...}, 1-indexed items, TU
     * = total utility of the transaction. The {@code dictFile} file maps
     * each dense id to its label and its external utility:
     * {@code id<TAB>label<TAB>externalUtility}.
     */
    public static void writeConverted(UtilityDataset ud, Path datFile, Path dictFile) throws IOException {
        Dataset d = ud.structure;
        try (BufferedWriter bw = Files.newBufferedWriter(datFile)) {
            for (int t = 0; t < d.nbTransactions(); t++) {
                BitSet items = d.transaction(t);
                StringBuilder itemsPart = new StringBuilder();
                StringBuilder qtyPart = new StringBuilder();
                boolean first = true;
                for (int i = items.nextSetBit(0); i >= 0; i = items.nextSetBit(i + 1)) {
                    if (!first) {
                        itemsPart.append(' ');
                        qtyPart.append(' ');
                    }
                    itemsPart.append(i + 1); // FIMI/SPMF convention: 1-indexed items
                    qtyPart.append(ud.quantity(t, i));
                    first = false;
                }
                bw.write(itemsPart + " : " + ud.transactionUtility(t) + " : " + qtyPart);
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

    /**
     * Milestone 4 — reads back a {@link UtilityDataset} previously persisted
     * by {@link #writeConverted}: reconstructs exactly the same dataset
     * (itemsets, quantities, external utilities) from the two files on
     * disk, without going through PRESCRIPTIONS.csv again.
     */
    public static UtilityDataset readConverted(Path datFile, Path dictFile) throws IOException {
        Map<Integer, String> labelsById = new LinkedHashMap<>();
        Map<Integer, Integer> utilityById = new LinkedHashMap<>();
        try (BufferedReader br = Files.newBufferedReader(dictFile)) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] parts = line.split("\t");
                int id = Integer.parseInt(parts[0].trim());
                labelsById.put(id, parts[1]);
                utilityById.put(id, Integer.parseInt(parts[2].trim()));
            }
        }
        int nbItems = labelsById.size();
        String[] labels = new String[nbItems];
        int[] externalUtility = new int[nbItems];
        for (int id : labelsById.keySet()) {
            labels[id] = labelsById.get(id);
            externalUtility[id] = utilityById.get(id);
        }

        List<BitSet> transactions = new ArrayList<>();
        List<int[]> quantityRows = new ArrayList<>();
        try (BufferedReader br = Files.newBufferedReader(datFile)) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] sections = line.split(":");
                String[] itemTokens = sections[0].trim().isEmpty() ? new String[0] : sections[0].trim().split("\\s+");
                String[] qtyTokens = sections[2].trim().isEmpty() ? new String[0] : sections[2].trim().split("\\s+");

                BitSet items = new BitSet(nbItems);
                int[] q = new int[nbItems];
                for (int k = 0; k < itemTokens.length; k++) {
                    int itemId = Integer.parseInt(itemTokens[k]) - 1; // 1-indexed -> 0-indexed
                    items.set(itemId);
                    q[itemId] = Integer.parseInt(qtyTokens[k]);
                }
                transactions.add(items);
                quantityRows.add(q);
            }
        }

        Dataset structure = new Dataset(transactions, labels);
        return new UtilityDataset(structure, quantityRows.toArray(new int[0][]), externalUtility);
    }

    private static List<String> splitCsvLine(String line) {
        List<String> out = new ArrayList<>();

        //in rare cases, you can have commas in the name
        //(quoted, like "albumin, human", which is an item name)
        //so as a patch we do this:
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quote = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                quote = !quote;
                current.append(c);
            } else if (c == ',' && !quote) {
                tokens.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        tokens.add(current.toString());

        //for (String tok : line.split(",", -1)) { - original
        for(String tok : tokens) {
            String v = tok.trim();
            if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) {
                v = v.substring(1, v.length() - 1);
            }
            out.add(v);
        }
        return out;
    }
}
