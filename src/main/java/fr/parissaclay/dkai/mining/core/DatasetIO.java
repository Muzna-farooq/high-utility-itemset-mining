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
        Map<String, Integer> dict = new LinkedHashMap<>();
        List<BitSet> raw = new ArrayList<>();

        try (BufferedReader br = Files.newBufferedReader(file)) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }

                BitSet transaction = new BitSet();
                for (String token : line.split("\\s+")) {
                    Integer id = dict.get(token);
                    if (id == null) {
                        id = dict.size();
                        dict.put(token, id);
                    }
                    transaction.set(id);
                }
                raw.add(transaction);
            }
        }

        return finalizeDataset(raw, dict);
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
        Map<String, Integer> dict = new LinkedHashMap<>();
        Map<String, BitSet> transactionsById = new LinkedHashMap<>();

        try (BufferedReader br = Files.newBufferedReader(csvFile)) {
            String header = br.readLine();
            if (header == null) {
                return new Dataset(new ArrayList<>(), new String[0]);
            }

            List<String> columns = splitCsvLine(stripBom(header));
            int idIndex = columnIndex(columns, idColumn);
            int itemIndex = columnIndex(columns, itemColumn);

            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                List<String> row = splitCsvLine(line);
                if (row.size() <= Math.max(idIndex, itemIndex)) {
                    continue;
                }

                String transactionId = row.get(idIndex).trim();
                String itemLabel = row.get(itemIndex).trim();
                if (transactionId.isEmpty() || itemLabel.isEmpty()) {
                    continue;
                }

                Integer itemId = dict.get(itemLabel);
                if (itemId == null) {
                    itemId = dict.size();
                    dict.put(itemLabel, itemId);
                }

                transactionsById
                        .computeIfAbsent(transactionId, ignored -> new BitSet())
                        .set(itemId);
            }
        }

        return finalizeDataset(new ArrayList<>(transactionsById.values()), dict);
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

    private static String stripBom(String value) {
        return value != null && !value.isEmpty() && value.charAt(0) == '\uFEFF'
                ? value.substring(1)
                : value;
    }

    private static int columnIndex(List<String> columns, String requested) {
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).equals(requested)) {
                return i;
            }
        }
        throw new IllegalArgumentException("Column not found: " + requested);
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
