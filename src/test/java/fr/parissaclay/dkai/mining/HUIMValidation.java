package fr.parissaclay.dkai.mining;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.huim.*;
import java.nio.file.*;
import java.util.*;

/** Independent exhaustive oracle for the PDF's row-count convention. */
public final class HUIMValidation {
    private static int comparisons;
    public static void main(String[] args) throws Exception {
        Random random = new Random(20261103L);
        for (int example = 0; example < 100; example++) {
            int n = 1 + random.nextInt(8), m = random.nextInt(12);
            int[][] q = new int[m][n];
            int[] p = new int[n];
            String[] labels = new String[n];
            List<BitSet> ts = new ArrayList<>();
            for (int i = 0; i < n; i++) { p[i] = random.nextInt(10); labels[i] = "i" + i; }
            for (int t = 0; t < m; t++) {
                BitSet items = new BitSet();
                for (int i = 0; i < n; i++) {
                    q[t][i] = random.nextInt(4);
                    if (q[t][i] > 0) items.set(i);
                }
                ts.add(items);
            }
            UtilityDataset ud = new UtilityDataset(new Dataset(ts, labels), q, p);
            for (long delta : new long[]{1, 5, 20, 60, 200}) compare(ud, delta);
        }
        // Low-utility singletons can have a high-utility pair; never prune on real utility.
        UtilityDataset pair = new UtilityDataset(new Dataset(List.of(bits(0, 1)), new String[]{"a", "b"}),
                new int[][]{{1, 1}}, new int[]{6, 6});
        compare(pair, 10);
        if (!HUIMMiner.mine(pair, 10).highUtilityItemsets.contains(bits(0, 1))) fail("pair lost");
        Path dir = Files.createTempDirectory("huim-validation-");
        try {
            Path csv = dir.resolve("prescriptions.csv");
            Files.writeString(csv, "HADM_ID,DRUG,DOSE\n1, Aspirin ,5000\n1,ASPIRIN,1-2\n1,\"Drug, X\",n/a\n2,aspirin,\n");
            UtilityDataset ud = UtilityDatasetIO.readPrescriptions(csv, "HADM_ID", "DRUG", "DOSE",
                    Map.of("aspirin", 2, "drug, x", 7));
            if (ud.quantity(0, 0) != 2 || ud.quantity(1, 0) != 1 || ud.structure.nbItems() != 2
                    || !ud.structure.label(0).equals("aspirin") || ud.transactionUtility(0) != 11) fail("CSV semantics");
            compare(ud, 1); compare(ud, 10); compare(ud, 12);
            Path lowerCsv = dir.resolve("lowercase.csv");
            Files.writeString(lowerCsv, "hadm_id,drug,dose_val_rx\n1,aspirin,1-2\n");
            UtilityDataset lower = UtilityDatasetIO.readPrescriptions(lowerCsv, "HADM_ID", "DRUG", "DOSE",
                    Map.of("aspirin", 2));
            if (lower.structure.nbTransactions() != 1 || lower.quantity(0, 0) != 1) fail("lowercase headers");
            compare(lower, 1);
            Path dat = dir.resolve("utility.dat"), dict = dir.resolve("utility.dict");
            UtilityDatasetIO.writeConverted(ud, dat, dict);
            UtilityDataset copy = UtilityDatasetIO.readConverted(dat, dict);
            for (int t = 0; t < 2; t++) for (int i = 0; i < 2; i++) {
                if (ud.quantity(t, i) != copy.quantity(t, i) || ud.externalUtility(i) != copy.externalUtility(i)) fail("round trip");
            }
            compare(copy, 10);
            boolean rejected = false;
            try { UtilityDatasetIO.readPrescriptions(csv, "HADM_ID", "DRUG", "DOSE", Map.of("aspirin", 2)); }
            catch (java.io.IOException expected) { rejected = true; }
            if (!rejected) fail("missing utility must fail");
        } finally {
            try (var files = Files.list(dir)) { for (Path file : files.toList()) Files.delete(file); }
            Files.delete(dir);
        }
        UtilityDataset synthetic = UtilityDatasetIO.readPrescriptions(Path.of("data/synthetic_mimic/PRESCRIPTIONS.csv"),
                "HADM_ID", "DRUG", "DOSE", DrugCostConvention.unitCosts());
        for (long delta : new long[]{1, 20, 40, 60, 3000}) compare(synthetic, delta);
        boolean rejected = false;
        try { HUIMMiner.mine(synthetic, 0); } catch (IllegalArgumentException expected) { rejected = true; }
        if (!rejected) fail("nonpositive threshold");
        System.out.println("[OK] " + comparisons + " exhaustive comparisons; CSV normalization, row counts, missing utilities, persistence and threshold checks.");
    }
    private static void compare(UtilityDataset ud, long delta) {
        Map<BitSet, Long> expected = new HashMap<>();
        int n = ud.structure.nbItems();
        for (int mask = 1; mask < (1 << n); mask++) {
            BitSet x = BitSet.valueOf(new long[]{mask});
            long u = 0, twu = 0;
            for (int t = 0; t < ud.structure.nbTransactions(); t++) {
                boolean covered = true;
                for (int i = 0; i < n; i++) if (x.get(i) && !ud.structure.transaction(t).get(i)) covered = false;
                if (!covered) continue;
                long tu = 0;
                for (int i = 0; i < n; i++) {
                    long value = (long) ud.quantity(t, i) * ud.externalUtility(i);
                    if (ud.structure.transaction(t).get(i)) tu += value;
                    if (x.get(i)) u += value;
                }
                twu += tu;
            }
            if (u > twu || u != HUIMMiner.exactUtility(ud, x)) fail("utility/bound mismatch");
            long[] tus = new long[ud.structure.nbTransactions()];
            for (int t = 0; t < tus.length; t++) tus[t] = ud.transactionUtility(t);
            if (HUIMMiner.twu(ud.structure, x, tus) != twu) fail("TWU mismatch");
            if (u >= delta) expected.put(x, u);
        }
        HUIMResult actual = HUIMMiner.mine(ud, delta);
        if (!expected.equals(actual.utility) || !expected.keySet().equals(new HashSet<>(actual.highUtilityItemsets))
                || actual.highUtilityItemsets.size() != expected.size()) fail("exhaustive mismatch at " + delta);
        comparisons++;
    }
    private static BitSet bits(int... values) { BitSet b = new BitSet(); for (int i : values) b.set(i); return b; }
    private static void fail(String reason) { throw new AssertionError(reason); }
}
