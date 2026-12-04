package fr.parissaclay.dkai.mining.mains;

import fr.parissaclay.dkai.mining.core.*;
import fr.parissaclay.dkai.mining.huim.*;
import fr.parissaclay.dkai.mining.spmf.SPMFComparisonHarness;
import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;

/** Reproducible in-process comparisons with the separate, reference-only SPMF jar. */
public final class MainMilestone5 {
    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args.length > 0 ? args[0] : "lib/spmf-reference-java17.jar");
        int repetitions = args.length > 1 ? Integer.parseInt(args[1]) : 5;
        Path results = Path.of("results/milestone5"); Files.createDirectories(results);
        List<SPMFComparisonHarness.Comparison> rows = new ArrayList<>();
        try (SPMFComparisonHarness harness = new SPMFComparisonHarness(jar, repetitions)) {
            Dataset course = DatasetIO.readFimiDat(Path.of("data/d1_cours.dat"));
            // Public demo: synthetic fixtures and a support-boundary case only.
            frequent(harness,rows,"d1",course,3,results);
            Dataset synthetic = DatasetIO.readTransactionalCsv(Path.of("data/synthetic_mimic/DIAGNOSES_ICD.csv"),"HADM_ID","ICD9_CODE");
            frequent(harness,rows,"synthetic_diagnoses",synthetic,5,results);
            UtilityDataset fixture=UtilityDatasetIO.readPrescriptions(Path.of("data/synthetic_mimic/PRESCRIPTIONS.csv"),"HADM_ID","DRUG","DOSE",DrugCostConvention.unitCosts());
            for (int delta : new int[]{20,40}) add(rows,harness.compareUtility("synthetic_prescriptions",fixture,delta,results));
            // Support boundary: a common item creates a nonempty closure of the empty set.
            Dataset boundary=new Dataset(List.of(bits(0,1),bits(0,1),bits(0,2)),new String[]{"common","at_threshold","rare"});
            frequent(harness,rows,"boundary",boundary,2,results);
        }
        List<String> csv=new ArrayList<>();
        csv.add("dataset,algorithm,threshold,transactions,own_count,spmf_count,equal,own_core_median_ms,own_api_median_ms,spmf_api_median_ms,repetitions");
        for (var row:rows) csv.add(row.csv());
        Files.write(results.resolve("comparison.csv"),csv);
        String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar)));
        Files.writeString(results.resolve("environment.txt"),"Java="+System.getProperty("java.version")+"\nVM="+System.getProperty("java.vm.name")+"\nOS="+System.getProperty("os.name")+" "+System.getProperty("os.arch")+"\nSPMF="+jar+"\nSHA256="+hash+"\nWarm-up=1 per scenario and implementation; measured repetitions="+repetitions+"; median; alternating order\nCore timer=own mining only (supplementary). Comparable API timers on BOTH sides include reading the same input + mining + support/utility output file writing. Class loading, input export, dictionaries, independent value checks and final diff excluded. Own API includes support annotation and canonical output ordering; SPMF writes native output.\n");
        System.out.println("[OK] "+rows.size()+" comparisons matched complete itemsets and values. Results: "+results);
    }
    private static void frequent(SPMFComparisonHarness h,List<SPMFComparisonHarness.Comparison> rows,String name,Dataset d,int alpha,Path dir)throws Exception {
        add(rows,h.compareFrequent(name,d,alpha,false,dir));
        add(rows,h.compareFrequent(name,d,alpha,true,dir));
    }
    private static void add(List<SPMFComparisonHarness.Comparison> rows,SPMFComparisonHarness.Comparison row){rows.add(row);System.out.println(row.csv());}
    private static java.util.BitSet bits(int... ids){java.util.BitSet b=new java.util.BitSet();for(int i:ids)b.set(i);return b;}
    private static Map<String,Integer> costs(Path file)throws Exception {
        Map<String,Integer> map=new LinkedHashMap<>();
        for(String line:Files.readAllLines(file)){
            if(line.isBlank()||line.replace("\uFEFF", "").startsWith("medication,"))continue;
            int split=line.lastIndexOf(',');String name=line.substring(0,split).trim();
            if(name.startsWith("\"")&&name.endsWith("\""))name=name.substring(1,name.length()-1).replace("\"\"","\"");
            Integer previous=map.put(name,Integer.parseInt(line.substring(split+1).trim()));
            if(previous!=null)throw new IllegalArgumentException("Duplicate cost: "+name);
        }
        return map;
    }
}
