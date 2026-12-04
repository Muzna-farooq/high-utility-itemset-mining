package fr.parissaclay.dkai.mining.mains;

import fr.parissaclay.dkai.mining.huim.DrugCostConvention;
import fr.parissaclay.dkai.mining.huim.HUIMMiner;
import fr.parissaclay.dkai.mining.huim.HUIMResult;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;
import fr.parissaclay.dkai.mining.huim.UtilityDatasetIO;

import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Milestone 4. No arguments: provided synthetic data, with row-count quantities.
 * With arguments: PRESCRIPTIONS.csv utilites.csv [delta ...].
 * Real data defaults to the three thresholds specified by the project PDF.
 */
public final class MainMilestone4 {
    public static void main(String[] args) throws Exception {
        if (args.length == 1) {
            throw new IllegalArgumentException("Usage: MainMilestone4 [PRESCRIPTIONS.csv utilites.csv [delta ...]]");
        }
        boolean synthetic = args.length == 0;
        Path csv = synthetic ? Path.of("data/synthetic_mimic/PRESCRIPTIONS.csv") : Path.of(args[0]);
        Map<String, Integer> costs = synthetic ? DrugCostConvention.unitCosts() : readCosts(Path.of(args[1]));
        // Read fresh: historical converted files may use the obsolete dose convention.
        UtilityDataset ud = UtilityDatasetIO.readPrescriptions(csv, "HADM_ID", "DRUG", "DOSE", costs);
        long[] thresholds = synthetic ? new long[]{20, 40, 60} : new long[]{47732, 35799, 23866};
        if (args.length > 2) {
            thresholds = new long[args.length - 2];
            for (int i = 2; i < args.length; i++) thresholds[i - 2] = Long.parseLong(args[i]);
        }
        System.out.println(synthetic ? "SYNTHETIC demonstration only; not the real MIMIC reference results."
                : "Provided prescriptions and utility table: " + csv);
        System.out.println("Quantity = number of prescription rows, not dose; drug names normalized.");
        System.out.printf("%d stays, %d medications%n", ud.structure.nbTransactions(), ud.structure.nbItems());
        long total = 0;
        for (int t = 0; t < ud.structure.nbTransactions(); t++) total = Math.addExact(total, ud.transactionUtility(t));
        System.out.println("Total database utility = " + total);
        System.out.println("delta,HUI_count,max_size,elapsed_ms");
        for (long delta : thresholds) {
            HUIMResult result = HUIMMiner.mine(ud, delta);
            int max = result.highUtilityItemsets.stream().mapToInt(x -> x.cardinality()).max().orElse(0);
            System.out.printf(Locale.ROOT, "%d,%d,%d,%.3f%n", delta, result.highUtilityItemsets.size(), max, result.elapsedMillis());
            // Convention C5 output (items sorted, " #UTIL: u"), one file per threshold.
            fr.parissaclay.dkai.mining.core.C5Writer.writeUtility(ud.structure, result.utility, result.highUtilityItemsets,
                    Path.of("results/milestone4/c5", (synthetic ? "huim_synthetic_delta" : "huim_delta") + delta + ".txt"));
            if (synthetic) {
                for (var x : result.highUtilityItemsets) {
                    System.out.println("  " + ud.structure.toString(x) + " utility=" + result.utility.get(x));
                }
            }
        }
        System.out.println("Utilities are simulated costs; these results have no clinical interpretation.");
    }

    private static Map<String, Integer> readCosts(Path path) throws Exception {
        Map<String, Integer> costs = new LinkedHashMap<>();
        try (BufferedReader br = Files.newBufferedReader(path)) {
            String header = br.readLine();
            if (header == null || !header.replace("\uFEFF", "").trim().equals("medication,utility")) {
                throw new IllegalArgumentException("Expected utility CSV header medication,utility");
            }
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                // Split at the last comma; allow quoted medication names containing commas.
                int comma = line.lastIndexOf(',');
                if (comma < 0) throw new IllegalArgumentException("Invalid utility CSV row");
                String name = line.substring(0, comma).trim();
                if (name.startsWith("\"") && name.endsWith("\"")) {
                    name = name.substring(1, name.length() - 1).replace("\"\"", "\"");
                }
                name = name.trim().toLowerCase(Locale.ROOT);
                int value = Integer.parseInt(line.substring(comma + 1).trim());
                Integer previous = costs.putIfAbsent(name, value);
                if (name.isEmpty() || value < 0 || (previous != null && previous != value)) {
                    throw new IllegalArgumentException("Invalid or conflicting utility for " + name);
                }
            }
        }
        return costs;
    }
}
