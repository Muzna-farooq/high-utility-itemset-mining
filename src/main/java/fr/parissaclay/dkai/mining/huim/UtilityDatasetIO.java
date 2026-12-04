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
import java.util.Locale;

/**
 * Milestone 4 — builds a {@link UtilityDataset} from a PRESCRIPTIONS.csv-style
 * CSV (columns: stay identifier, medication; dose is ignored) and a per-medication unit
 * utility map supplied separately (the instructor table for the real-data
 * experiment, or DrugCostConvention for the synthetic fixture). Quantities
 * count prescription rows; these utilities are not actual clinical costs.
 */
public final class UtilityDatasetIO {

    private UtilityDatasetIO() {
    }

    public static UtilityDataset readPrescriptions(Path csvFile,
                                                     String idColumn,
                                                     String drugColumn,
                                                     String doseColumn,
                                                     Map<String, Integer> externalUtilityByDrug) throws IOException {
        // Assignment Section 6: quantities count rows; DOSE is deliberately ignored.
        // Keep doseColumn in the public signature for template compatibility.
        Map<String, Integer> costs = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : externalUtilityByDrug.entrySet()) {
            String name = entry.getKey().trim().toLowerCase(Locale.ROOT);
            Integer value = entry.getValue();
            if (value == null || value < 0) throw new IOException("Invalid utility for " + name);
            Integer previous = costs.putIfAbsent(name, value);
            if (previous != null && !previous.equals(value)) {
                throw new IOException("Conflicting utilities for " + name);
            }
        }
        Map<String, Integer> ids = new LinkedHashMap<>();
        Map<String, Map<Integer, Integer>> stays = new LinkedHashMap<>();
        try (BufferedReader br = Files.newBufferedReader(csvFile)) {
            String headerLine = br.readLine();
            if (headerLine == null) throw new IOException("Empty prescriptions CSV");
            List<String> header = splitCsvLine(headerLine.replace("\uFEFF", ""));
            for (int i = 0; i < header.size(); i++) {
                header.set(i, header.get(i).trim().toLowerCase(Locale.ROOT));
            }
            int idIndex = header.indexOf(idColumn.trim().toLowerCase(Locale.ROOT));
            int drugIndex = header.indexOf(drugColumn.trim().toLowerCase(Locale.ROOT));
            if (idIndex < 0 || drugIndex < 0) throw new IOException("Missing stay/drug column");
            String line;
            int row = 1;
            while ((line = br.readLine()) != null) {
                row++;
                if (line.isBlank()) continue;
                List<String> fields = splitCsvLine(line);
                if (fields.size() != header.size()) throw new IOException("Invalid CSV row " + row);
                String stay = fields.get(idIndex).trim();
                String drug = fields.get(drugIndex).trim().toLowerCase(Locale.ROOT);
                if (stay.isEmpty() || drug.isEmpty()) throw new IOException("Missing stay/drug at row " + row);
                if (!costs.containsKey(drug)) throw new IOException("Missing provided utility for " + drug);
                int id = ids.computeIfAbsent(drug, ignored -> ids.size());
                stays.computeIfAbsent(stay, ignored -> new LinkedHashMap<>())
                        .merge(id, 1, Math::addExact);
            }
        }
        String[] labels = ids.keySet().toArray(new String[0]);
        int[] external = new int[labels.length];
        for (int i = 0; i < labels.length; i++) external[i] = costs.get(labels[i]);
        List<BitSet> transactions = new ArrayList<>();
        int[][] quantities = new int[stays.size()][labels.length];
        int t = 0;
        for (Map<Integer, Integer> stay : stays.values()) {
            BitSet items = new BitSet(labels.length);
            for (Map.Entry<Integer, Integer> entry : stay.entrySet()) {
                items.set(entry.getKey());
                quantities[t][entry.getKey()] = entry.getValue();
            }
            transactions.add(items);
            t++;
        }
        return new UtilityDataset(new Dataset(transactions, labels), quantities, external);
    }

    /**
     * Milestone 4 — PERSISTS TO DISK an already-built {@link UtilityDataset}
     * (e.g. from {@link #readPrescriptions}), so that later milestones can
     * read it back without reconverting PRESCRIPTIONS.csv (and without
     * asking for the cost convention again) on every run.
     *
     * Format of the {@code datFile} file: internal quantity format
     * (NOT a direct SPMF utility export) (one line per transaction):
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
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else quoted = !quoted;
            } else if (c == ',' && !quoted) {
                out.add(field.toString().trim());
                field.setLength(0);
            } else field.append(c);
        }
        if (quoted) throw new IllegalArgumentException("Unclosed quoted CSV field");
        out.add(field.toString().trim());
        return out;
    }
}
