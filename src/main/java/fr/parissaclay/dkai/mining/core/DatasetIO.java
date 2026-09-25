package fr.parissaclay.dkai.mining.core;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Milestone 1 — dataset readers.
 *
 * <ul>
 *   <li>{@link #readFimiDat} reads the standard FIMI Repository format
 *       (one line = one transaction, integer item identifiers separated
 *       by spaces);</li>
 *   <li>{@link #readTransactionalCsv} builds a transactional dataset
 *       from a "flat" MIMIC-style CSV (DIAGNOSES_ICD.csv,
 *       PROCEDURES_ICD.csv): each line associates a stay identifier
 *       (HADM_ID) with a code; all the lines sharing the same stay
 *       identifier form a transaction, and the set of associated codes
 *       makes up its itemset.</li>
 * </ul>
 *
 * Both methods use a dictionary (raw code -&gt; dense id) so that the rest
 * of the code only ever handles compact item identifiers
 * {@code 0 .. n-1}, suited to a BitSet representation.
 */
public final class DatasetIO {

    private DatasetIO() {
    }

    /**
     * Reads a file in the standard FIMI .dat format.
     * Each line contains the (integer) item identifiers of a transaction,
     * separated by spaces.
     */
    public static Dataset readFimiDat(Path file) throws IOException {
        // TODO Milestone 1: read the file line by line (one line = one
        // transaction, integer item identifiers separated by spaces),
        // build a token -> dense id dictionary as you go (Map<String,
        // Integer>, see finalizeDataset below, which already knows how to
        // turn this dictionary into a label array), then call
        // finalizeDataset(raw, dict).

        try (BufferedReader br = Files.newBufferedReader(file)) {
            String line;
            ArrayList<BitSet> raw = new ArrayList<>();
            Map<String, Integer> dict = new LinkedHashMap<>(); //there may be holes into item_ids
            while((line = br.readLine()) != null) {
                if(line.isBlank()) {
                    continue; // skip empty
                }
                BitSet t = new BitSet();
                String[] tokens = line.trim().split("\\s+"); //Get numbers for each line
                for (String tok : tokens) {
                    if(tok.isBlank()) {
                        continue; // skip empty
                    }
                    dict.putIfAbsent(tok, dict.size());
                    t.set(dict.get(tok));
                }
                raw.add(t);
            }
            return finalizeDataset(raw, dict); 
        }catch (IOException e) {
            throw new IOException("Error reading DAT file: " + file, e);
        }
    }

    /**
     * Builds a transactional dataset from a flat CSV (one line = one
     * occurrence of a code for a given stay).
     *
     * @param csvFile      path to the CSV file (with a header)
     * @param idColumn     name of the column identifying the transaction (e.g. HADM_ID)
     * @param itemColumn   name of the column carrying the item code (e.g. ICD9_CODE)
     */
    public static Dataset readTransactionalCsv(Path csvFile, String idColumn, String itemColumn) throws IOException {
        // TODO Milestone 1: read the header to find the indices of the
        // idColumn/itemColumn columns (use splitCsvLine below), then group
        // all the lines sharing the same idColumn into a single transaction
        // (e.g. a Map<String, BitSet>) -- common pitfall: do NOT create one
        // transaction per line. Build the code -> dense id dictionary as
        // you go, then finish with finalizeDataset(...).*
        
        int idColumnIndex = -1;
        int itemColumnIndex = -1;


        ArrayList<String> itemNames = new ArrayList<>();
        Map<String, BitSet> trans_to_items = new LinkedHashMap<>();
        try (BufferedReader br = Files.newBufferedReader(csvFile)) {

            //--- Treating headers

            String headerLine = br.readLine();
            if (headerLine == null) {
                throw new IOException("CSV file is empty: " + csvFile);
            }
            List<String> headerTokens = splitCsvLine(headerLine);
            for (int i = 0; i < headerTokens.size(); i++) {
                String token = headerTokens.get(i);
                if (token.equals(idColumn)) {
                    idColumnIndex = i;
                } else if (token.equals(itemColumn)) {
                    itemColumnIndex = i;
                }
            }
            if (idColumnIndex == -1) {
                throw new IOException("ID column not found in CSV header: " + idColumn);
            }
            if (itemColumnIndex == -1) {
                throw new IOException("Item column not found in CSV header: " + itemColumn);
            }

            //--- Headers done, indexes defined, now building transactions set from this
            String line;
            while((line = br.readLine()) != null) {
                List<String> tokens = splitCsvLine(line);

                String id = tokens.get(idColumnIndex);
                String item = tokens.get(itemColumnIndex);

                if(id.isBlank() || item.isBlank()) {
                    continue; // skip empty
                }

                if (!itemNames.contains(item)) { // runs for each item but that that heavy for our usecase
                    itemNames.add(item);
                }

                //if exists, get the BitSet and set the index of the item, 
                //else create an empty BitSet and set the index of the item
                trans_to_items.computeIfAbsent(id, 
                    k -> new BitSet()
                ).set(itemNames.indexOf(item));

            }
        }catch (IOException e) {
            throw new IOException("Error reading CSV file: " + csvFile, e);
        }
        return new Dataset(new ArrayList<>(trans_to_items.values()), itemNames.toArray(String[]::new));
    }

    /**
     * Milestone 5 — writes a {@link Dataset} in the standard FIMI .dat format
     * (one integer item identifier, 1-indexed, per item; one line per
     * transaction). Useful for producing the input file expected by SPMF
     * from an already-loaded Dataset (e.g. from a MIMIC CSV), so that the
     * correctness comparison (Milestone 5) is run on exactly the same
     * transactions.
     */
    public static void writeFimiDat(Dataset d, Path outFile) throws IOException {
        try (BufferedWriter bw = Files.newBufferedWriter(outFile)) {
            for (BitSet t : d.transactions()) {
                StringBuilder sb = new StringBuilder();
                boolean first = true;
                for (int i = t.nextSetBit(0); i >= 0; i = t.nextSetBit(i + 1)) {
                    if (!first) sb.append(' ');
                    sb.append(i + 1); // FIMI: items are 1-indexed by convention
                    first = false;
                }
                bw.write(sb.toString());
                bw.newLine();
            }
        }
    }

    /**
     * Milestone 1 — writes the dictionary (dense id -&gt; original business
     * code) of a {@link Dataset}, one entry per line (format
     * {@code id<TAB>label}). Use together with {@link #writeFimiDat} to
     * PERSIST TO DISK a converted dataset (e.g. from a MIMIC CSV), so that
     * later milestones can read it back without reconverting the source CSV
     * on every run -- see {@link #readConverted}.
     */
    public static void writeDictionary(Dataset d, Path outFile) throws IOException {
        try (BufferedWriter bw = Files.newBufferedWriter(outFile)) {
            for (int i = 0; i < d.nbItems(); i++) {
                bw.write(i + "\t" + d.label(i));
                bw.newLine();
            }
        }
    }

    /**
     * Milestone 1 — persists an already-built {@link Dataset} (e.g. from
     * {@link #readTransactionalCsv}) as a pair of files on disk:
     * {@code datFile} (transactions, FIMI .dat format) and {@code dictFile}
     * (dictionary id -&gt; original business code). This is the output of the
     * Milestone 1 CONVERSION, to be consumed as-is by later milestones
     * (Apriori, LCM, HUIM, CP) instead of reconverting the source CSV every
     * time.
     */
    public static void writeConverted(Dataset d, Path datFile, Path dictFile) throws IOException {
        writeFimiDat(d, datFile);
        writeDictionary(d, dictFile);
    }

    /**
     * Milestone 1 — reads back a dataset previously persisted by
     * {@link #writeConverted}: reconstructs exactly the same
     * {@link Dataset} (same transactions, same item labels) from the two
     * files on disk, without going back through the source CSV.
     */
    public static Dataset readConverted(Path datFile, Path dictFile) throws IOException {
        Map<Integer, String> labelsById = new LinkedHashMap<>();
        try (BufferedReader br = Files.newBufferedReader(dictFile)) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] parts = line.split("\t", 2);
                labelsById.put(Integer.parseInt(parts[0].trim()), parts[1]);
            }
        }
        String[] labels = new String[labelsById.size()];
        for (Map.Entry<Integer, String> e : labelsById.entrySet()) {
            labels[e.getKey()] = e.getValue();
        }

        List<BitSet> transactions = new ArrayList<>();
        try (BufferedReader br = Files.newBufferedReader(datFile)) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                BitSet t = new BitSet(labels.length);
                if (!line.isEmpty()) {
                    for (String tok : line.split("\\s+")) {
                        t.set(Integer.parseInt(tok) - 1); // writeFimiDat convention: items are 1-indexed
                    }
                }
                transactions.add(t);
            }
        }
        return new Dataset(transactions, labels);
    }

    private static Dataset finalizeDataset(List<BitSet> raw, Map<String, Integer> dict) {
        String[] labels = new String[dict.size()];
        for (Map.Entry<String, Integer> e : dict.entrySet()) {
            labels[e.getValue()] = e.getKey();
        }
        return new Dataset(raw, labels);
    }

    /** Minimal CSV splitting (no nested quotes: sufficient for MIMIC exports). */
    private static List<String> splitCsvLine(String line) {
        List<String> out = new ArrayList<>();
        for (String tok : line.split(",", -1)) {
            String v = tok.trim();
            if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) {
                v = v.substring(1, v.length() - 1);
            }
            out.add(v);
        }
        return out;
    }
}
