package fr.parissaclay.dkai.mining.spmf;

import fr.parissaclay.dkai.mining.apriori.*;
import fr.parissaclay.dkai.mining.core.*;
import fr.parissaclay.dkai.mining.lcm.*;
import fr.parissaclay.dkai.mining.huim.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;

/** Reference-only SPMF adapter. No compile-time dependency on SPMF. */
public final class SPMFComparisonHarness implements AutoCloseable {
    private final URLClassLoader loader;
    private final int repetitions;
    public record Comparison(String dataset, String algorithm, long threshold, int transactions,
                             int ours, int reference, boolean equal,
                             double ourMedianMs, double ourApiMedianMs, double referenceMedianMs, int repetitions) {
        public String csv() {
            return String.format(Locale.ROOT, "%s,%s,%d,%d,%d,%d,%s,%.6f,%.6f,%.6f,%d",
                    dataset, algorithm, threshold, transactions, ours, reference, equal,
                    ourMedianMs, ourApiMedianMs, referenceMedianMs, repetitions);
        }
    }
    private record OwnResult(Map<BitSet,Long> patterns, double coreMs, double apiMs) {}
    private interface OwnTask { OwnResult run() throws Exception; }
    private interface ReferenceTask { void run() throws Exception; }

    public SPMFComparisonHarness(Path jar, int repetitions) throws Exception {
        if (!Files.isRegularFile(jar)) throw new FileNotFoundException("Missing SPMF jar: " + jar);
        if (repetitions < 1) throw new IllegalArgumentException("Repetitions must be positive");
        this.repetitions = repetitions;
        loader = new URLClassLoader(new URL[]{jar.toUri().toURL()}, getClass().getClassLoader());
    }
    public static void integrationInstructions() {
        System.out.println("Run MainMilestone5 [lib/spmf-reference-java17.jar] [repetitions, default 5].");
    }
    @Override public void close() throws IOException { loader.close(); }

    public Comparison compareFrequent(String name, Dataset d, int alpha, boolean closed, Path dir) throws Exception {
        if (alpha < 1 || alpha > d.nbTransactions()) throw new IllegalArgumentException("Invalid absolute support");
        String algorithm = closed ? "LCM" : "Apriori";
        Path base = dir.resolve(name + "_" + algorithm + "_" + alpha);
        Path input = Path.of(base + ".input.dat"), output = Path.of(base + ".reference-raw.txt");
        exportTransactions(d, input);
        dictionary(d, Path.of(base + ".dict.tsv"));
        double relative = relativeSupport(alpha, d.nbTransactions());
        OwnTask own = () -> {
            long apiStart = System.nanoTime();
            Dataset working = readTransactions(input, d.itemLabels());
            Map<BitSet,Long> values = new HashMap<>(); double ms;
            Collection<BitSet> patterns;
            if (closed) {
                LCMResult result = LCMMiner.mineClosedFrequent(working, alpha);
                ms = result.elapsedMillis(); patterns = result.closedFrequentItemsets;
            } else {
                AprioriResult result = AprioriMiner.mine(working, alpha);
                ms = result.elapsedMillis(); patterns = result.frequentItemsets;
            }
            // Independent support annotation is deliberately outside the core timer.
            for (BitSet x : patterns) values.put(x, (long) NaiveMiner.freq(working, x));
            canonical(values, Path.of(base + ".ours.txt"), "#SUP:");
            return new OwnResult(values, ms, (System.nanoTime() - apiStart)/1e6);
        };
        Class<?> type = loader.loadClass("ca.pfv.spmf.algorithms.frequentpatterns."
                + (closed ? "lcm.AlgoLCM" : "apriori.AlgoApriori"));
        ReferenceTask reference;
        if (closed) {
            Class<?> dataset = loader.loadClass("ca.pfv.spmf.algorithms.frequentpatterns.lcm.Dataset");
            Method method = type.getMethod("runAlgorithm", double.class, dataset, String.class);
            reference = () -> invoke(method, type.getConstructor().newInstance(), relative,
                    dataset.getConstructor(String.class).newInstance(input.toString()), output.toString());
        } else {
            Method method = type.getMethod("runAlgorithm", double.class, String.class, String.class);
            reference = () -> invoke(method, type.getConstructor().newInstance(), relative, input.toString(), output.toString());
        }
        return compare(name, algorithm, alpha, d.nbTransactions(), base, output, "#SUP:", own, reference);
    }

    public Comparison compareUtility(String name, UtilityDataset d, int delta, Path dir) throws Exception {
        Path base = dir.resolve(name + "_EFIM_" + delta);
        Path input = Path.of(base + ".input.utility"), output = Path.of(base + ".reference-raw.txt");
        exportUtilities(d, input);
        dictionary(d.structure, Path.of(base + ".dict.tsv"));
        OwnTask own = () -> {
            long apiStart = System.nanoTime();
            UtilityDataset working = readUtilities(input, d);
            HUIMResult result = HUIMMiner.mine(working, delta);
            canonical(result.utility, Path.of(base + ".ours.txt"), "#UTIL:");
            double apiMs = (System.nanoTime() - apiStart)/1e6;
            for (BitSet x : result.highUtilityItemsets) {
                long actual = HUIMMiner.exactUtility(d, x);
                if (actual != result.utility.get(x) || actual < delta) throw new AssertionError("Independent utility mismatch");
            }
            return new OwnResult(result.utility, result.elapsedMillis(), apiMs);
        };
        Class<?> type = loader.loadClass("ca.pfv.spmf.algorithms.frequentpatterns.efim.AlgoEFIM");
        Method method = type.getMethod("runAlgorithm", int.class, String.class, String.class, boolean.class, int.class, boolean.class);
        ReferenceTask reference = () -> invoke(method, type.getConstructor().newInstance(), delta,
                input.toString(), output.toString(), true, Integer.MAX_VALUE, true);
        return compare(name, "HUIM_vs_EFIM", delta, d.structure.nbTransactions(), base, output, "#UTIL:", own, reference);
    }

    private Comparison compare(String name, String algorithm, long threshold, int transactions, Path base,
                               Path raw, String marker, OwnTask own, ReferenceTask reference) throws Exception {
        // One warm-up on EACH implementation; every measured run is checked for equality.
        own.run(); reference.run();
        double[] ourApiTimes = new double[repetitions];
        double[] ourTimes = new double[repetitions], refTimes = new double[repetitions];
        Map<BitSet,Long> ours = Map.of(), theirs = Map.of();
        boolean equal = true;
        for (int r = 0; r < repetitions; r++) {
            // Alternate order to reduce a systematic first-run advantage.
            OwnResult value;
            if (r % 2 == 0) {
                value = own.run(); long start = System.nanoTime(); reference.run();
                refTimes[r] = (System.nanoTime() - start) / 1e6;
            } else {
                long start = System.nanoTime(); reference.run(); refTimes[r] = (System.nanoTime() - start) / 1e6;
                value = own.run();
            }
            ourTimes[r] = value.coreMs; ourApiTimes[r] = value.apiMs; ours = value.patterns; theirs = parseOutput(raw, marker);
            equal &= ours.equals(theirs);
            if (!ours.equals(theirs)) {
                writeDiff(ours, theirs, Path.of(base + ".diff.txt"), marker);
                throw new AssertionError("SPMF mismatch: " + base + ".diff.txt");
            }
        }
        canonical(ours, Path.of(base + ".ours.txt"), marker);
        canonical(theirs, Path.of(base + ".spmf.txt"), marker);
        writeDiff(ours, theirs, Path.of(base + ".diff.txt"), marker);
        return new Comparison(name, algorithm, threshold, transactions, ours.size(), theirs.size(), equal,
                median(ourTimes), median(ourApiTimes), median(refTimes), repetitions);
    }
    // Read the SAME serialized inputs used by SPMF for matched API timing.
    private static Dataset readTransactions(Path input, String[] labels) throws IOException {
        List<BitSet> rows=new ArrayList<>();
        for(String line:Files.readAllLines(input)) {
            BitSet row=new BitSet();
            if(!line.isBlank())for(String item:line.trim().split("\\s+"))row.set(Integer.parseInt(item)-1);
            rows.add(row);
        }
        return new Dataset(rows,labels);
    }
    private static UtilityDataset readUtilities(Path input, UtilityDataset original) throws IOException {
        List<BitSet> rows=new ArrayList<>();List<int[]> quantities=new ArrayList<>();
        int[] costs=new int[original.structure.nbItems()];
        for(int i=0;i<costs.length;i++)costs[i]=original.externalUtility(i);
        for(String line:Files.readAllLines(input)) {
            String[] parts=line.split(":");String[] ids=parts[0].trim().split("\\s+");
            String[] values=parts[2].trim().split("\\s+");
            if(ids.length!=values.length)throw new IOException("Utility input length mismatch");
            BitSet row=new BitSet();int[] q=new int[costs.length];long sum=0;
            for(int k=0;k<ids.length;k++) {
                int i=Integer.parseInt(ids[k])-1;int value=Integer.parseInt(values[k]);
                if(costs[i]<=0||value%costs[i]!=0)throw new IOException("Cannot recover quantities from positive unit cost");
                row.set(i);q[i]=value/costs[i];sum+=value;
            }
            if(sum!=Long.parseLong(parts[1].trim()))throw new IOException("Invalid transaction utility");
            rows.add(row);quantities.add(q);
        }
        return new UtilityDataset(new Dataset(rows,original.structure.itemLabels()),quantities.toArray(new int[0][]),costs);
    }
    private static Object invoke(Method m, Object target, Object... args) throws Exception {
        try { return m.invoke(target, args); }
        catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception exception) throw exception;
            throw new RuntimeException(e.getCause());
        }
    }
    public static double relativeSupport(int alpha, int size) {
        if (alpha < 1 || size < alpha) throw new IllegalArgumentException("Invalid support boundary");
        double value = (double) alpha / size;
        // Correct only a possible one-ULP overshoot of the exact rational alpha/size.
        if (Math.ceil(value * size) > alpha) value = Math.nextDown(value);
        if ((int) Math.ceil(value * size) != alpha) throw new AssertionError("Support conversion changed alpha");
        return value;
    }
    public static void exportTransactions(Dataset d, Path path) throws IOException {
        Files.createDirectories(path.toAbsolutePath().getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(path)) {
            for (BitSet t : d.transactions()) { writer.write(items(t)); writer.newLine(); }
        }
    }
    public static void exportUtilities(UtilityDataset d, Path path) throws IOException {
        Files.createDirectories(path.toAbsolutePath().getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(path)) {
            for (int t = 0; t < d.structure.nbTransactions(); t++) {
                BitSet transaction = d.structure.transaction(t);
                StringJoiner values = new StringJoiner(" "); long sum = 0;
                for (int i = transaction.nextSetBit(0); i >= 0; i = transaction.nextSetBit(i+1)) {
                    long value = (long) d.quantity(t,i) * d.externalUtility(i);
                    values.add(Integer.toString(Math.toIntExact(value))); sum = Math.addExact(sum,value);
                }
                if (sum != d.transactionUtility(t)) throw new AssertionError("Export TU mismatch");
                writer.write(items(transaction) + ":" + Math.toIntExact(sum) + ":" + values); writer.newLine();
            }
        }
    }
    public static Map<BitSet,Long> parseOutput(Path path, String marker) throws IOException {
        Map<BitSet,Long> values = new HashMap<>();
        for (String raw : Files.readAllLines(path)) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("@") || line.startsWith("%") || line.startsWith("//")) continue;
            int at = line.indexOf(marker);
            if (at < 0) throw new IOException("Missing " + marker + " in " + line);
            String itemText = line.substring(0,at).trim();
            if (itemText.isEmpty()) continue; // C3: nonempty patterns only.
            BitSet x = new BitSet();
            for (String token : itemText.split("\\s+")) {
                int id = Integer.parseInt(token); if (id < 1) throw new IOException("Invalid item id"); x.set(id-1);
            }
            long value = Long.parseLong(line.substring(at+marker.length()).trim().split("\\s+")[0]);
            if (values.put(x,value) != null) throw new IOException("Duplicate SPMF itemset " + x);
        }
        return values;
    }
    private static String items(BitSet set) {
        StringJoiner out = new StringJoiner(" ");
        for (int i = set.nextSetBit(0); i >= 0; i = set.nextSetBit(i+1)) out.add(Integer.toString(i+1));
        return out.toString();
    }
    private static void canonical(Map<BitSet,Long> values, Path path, String marker) throws IOException {
        List<String> lines = new ArrayList<>();
        values.forEach((x,v) -> lines.add(items(x) + " " + marker + " " + v));
        Collections.sort(lines); Files.write(path, lines);
    }
    private static void writeDiff(Map<BitSet,Long> ours, Map<BitSet,Long> reference, Path path, String marker) throws IOException {
        List<String> lines = new ArrayList<>(); Set<BitSet> union = new HashSet<>(ours.keySet()); union.addAll(reference.keySet());
        for (BitSet x : union) if (!Objects.equals(ours.get(x),reference.get(x))) {
            lines.add(items(x) + " ours=" + ours.get(x) + " reference=" + reference.get(x));
        }
        Collections.sort(lines); Files.write(path,lines);
    }
    private static void dictionary(Dataset d, Path path) throws IOException {
        List<String> lines = new ArrayList<>();
        for (int i=0;i<d.nbItems();i++) lines.add((i+1) + "\t" + d.label(i));
        Files.write(path,lines);
    }
    private static double median(double[] values) {
        double[] sorted=values.clone();Arrays.sort(sorted);int n=sorted.length;
        return n%2==1?sorted[n/2]:(sorted[n/2-1]+sorted[n/2])/2;
    }
}
