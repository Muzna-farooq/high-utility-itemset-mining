package fr.parissaclay.dkai.mining.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Writes one line per itemset in the Milestone 1 C5 format. It sorts the
 * original codes or names with {@code String.compareTo}, joins them with
 * {@code ;}, and appends {@code #SUP: n} or {@code #UTIL: u} for HUIM.
 * Sorting the lines makes outputs for the same dataset and parameters
 * easy to compare with a diff.
 *
 * Example: {@code 4019;42731 #SUP: 12} and {@code heparin;insulin #UTIL: 5230}.
 */
public final class C5Writer {

    private C5Writer() {
    }

    /** Items of {@code itemset} as original labels, sorted with String.compareTo, joined by ';'. */
    public static String items(Dataset d, BitSet itemset) {
        List<String> labels = new ArrayList<>();
        for (int i = itemset.nextSetBit(0); i >= 0; i = itemset.nextSetBit(i + 1)) labels.add(d.label(i));
        labels.sort(String::compareTo);
        return String.join(";", labels);
    }

    /** Recounts support with a full scan of D when writing frequent or closed itemsets. */
    public static List<String> frequentLines(Dataset d, Collection<BitSet> itemsets) {
        List<String> lines = new ArrayList<>(itemsets.size());
        for (BitSet p : itemsets) lines.add(items(d, p) + " #SUP: " + NaiveMiner.freq(d, p));
        lines.sort(String::compareTo);
        return lines;
    }

    /** C5 lines for high-utility itemsets, with their utility. */
    public static List<String> utilityLines(Dataset structure, Map<BitSet, Long> utilities, Collection<BitSet> itemsets) {
        List<String> lines = new ArrayList<>(itemsets.size());
        for (BitSet p : itemsets) lines.add(items(structure, p) + " #UTIL: " + utilities.get(p));
        lines.sort(String::compareTo);
        return lines;
    }

    public static void writeFrequent(Dataset d, Collection<BitSet> itemsets, Path out) throws IOException {
        write(frequentLines(d, itemsets), out);
    }

    public static void writeUtility(Dataset structure, Map<BitSet, Long> utilities, Collection<BitSet> itemsets, Path out)
            throws IOException {
        write(utilityLines(structure, utilities, itemsets), out);
    }

    private static void write(List<String> lines, Path out) throws IOException {
        if (out.getParent() != null) Files.createDirectories(out.getParent());
        Files.write(out, lines);
    }
}
