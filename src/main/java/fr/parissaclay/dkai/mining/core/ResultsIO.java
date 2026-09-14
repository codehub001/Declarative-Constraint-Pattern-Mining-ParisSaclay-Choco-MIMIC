package fr.parissaclay.dkai.mining.core;
import java.util.BitSet;
import java.util.Collection;
import java.util.Map;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ResultsIO {
    /**
     * Writes according to the C5 format constraint of the project sheet.
     * Asks for the data to be written (for ex: itemset/freq)
     * The keyword (#SUP or #UTIL) and the filename to write to.
     * Dataset to get items labels
     * 
     * Reminder of C5 format :
     * Each algorithm or model writes its solutions to a text file: one line per
     * pattern, the items (original codes or names, not internal identifiers)
     * sorted in lexicographic order (String.compareTo in Java) and separated by
     * a semicolon ; (medication names contain spaces), followed by #SUP: and the
     * frequency (or #UTIL: and the utility for HUIM); the lines themselves are
     * sorted lexicographically. Examples: 4019;42731 #SUP: 12 and
     * heparin;insulin #UTIL: 5230. Two correct outputs for the same dataset and
     * the same parameters are then byte-for-byte identical (an empty diff).
     *
     * Example of a full output file (illustrative values):
     *
     *   25000 #SUP: 30
     *   25000;4019 #SUP: 14
     *   4019 #SUP: 53
     *   4019;42731 #SUP: 12
     * 
     * @param data
     * @param keyword
     * @param dataset
     * @param filename
     */
    public static void writeResults(Map<BitSet, Long> data,  String keyword, Dataset dataset, String filename) {
        new java.io.File(filename).getAbsoluteFile().getParentFile().mkdirs();// To create the result dir

        try (BufferedWriter writer = Files.newBufferedWriter(Path.of(filename))) {
            String[] lines = new String[data.size()];
            int lineIndex = 0;
            for (Map.Entry<BitSet, Long> entry : data.entrySet()) {
                BitSet itemset = entry.getKey();
                long value = entry.getValue();
                StringBuilder sb = new StringBuilder();
                boolean first = true;

                //get labels in an array, sort them
                String[] items = new String[itemset.cardinality()];
                int index = 0;
                for (int i = 0; i < itemset.size(); i++) {
                    if (itemset.get(i)) {
                        items[index] = dataset.label(i);
                        index++;
                    }
                }
                java.util.Arrays.sort(items);
                if(items.length == 0) {
                    continue;
                }

                //Compute strings for each line
                for (String item : items) {
                    if (!first) sb.append(";");
                    sb.append(item);
                    first = false;
                }
                sb.append(" ").append(keyword).append(": ").append(value);
                lines[lineIndex++] = sb.toString();
            }

            //sort lines lexicographically
            java.util.Arrays.sort(lines);

            //write lines to file
            for (String line : lines) {
                writer.write(line);
                writer.newLine();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static Map<BitSet, Long> readSPMFResults(String filename, String keyword, Dataset dataset) throws IOException {
        Map<BitSet, Long> results = new java.util.HashMap<>();
        try (BufferedReader reader = Files.newBufferedReader(Path.of(filename))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if(line.length() == 0 || line.charAt(0) == '@') {
                    continue; //skip useless lines
                }

                String[] parts = line.split(keyword + ":"); //2 parts, first is itemset, second is value
                if (parts.length != 2) {
                    System.err.println("Invalid line format: " + line);
                    continue;
                }
                for (int i = 0; i < parts.length; i++) {
                    parts[i] = parts[i].trim();
                }

                String itemsetStr = parts[0];
                long value = Long.parseLong(parts[1]);

                BitSet itemset = new BitSet();
                for (String item : itemsetStr.split(" ")) {
                    item = item.trim();
                    //here, spmf output spits out an integer
                    Long itemId = Long.parseLong(item);
                    if (itemId < 1 || itemId > dataset.nbItems()) {
                        System.err.println("Invalid item id: " + itemId);
                        continue;
                    }
                    itemset.set(itemId.intValue()-1);
                }

                results.put(itemset, value);
            }
            return results;
        } catch (IOException e) {
            e.printStackTrace();
            throw e;
        }
    }
}
