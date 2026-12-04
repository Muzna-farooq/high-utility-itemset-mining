package fr.parissaclay.dkai.mining;
import fr.parissaclay.dkai.mining.spmf.SPMFComparisonHarness;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;
import java.nio.file.*;
import java.util.*;
public final class SPMFHarnessValidation {
 public static void main(String[] args)throws Exception {
  int checks=0;
  for(int n=1;n<=300;n++)for(int alpha=1;alpha<=n;alpha++){
   if(Math.ceil(SPMFComparisonHarness.relativeSupport(alpha,n)*n)!=alpha)throw new AssertionError("Support boundary");checks++;
  }
  Path dir=Files.createTempDirectory("spmf-check-");
  try {
   Path file=dir.resolve("output.txt");
   Files.writeString(file,"@FILETYPE=patterns\n3 1 #SUP: 2\n2 #SUP: 1\n");
   Map<BitSet,Long> parsed=SPMFComparisonHarness.parseOutput(file,"#SUP:");
   BitSet x=new BitSet();x.set(0);x.set(2);
   if(parsed.size()!=2||parsed.get(x)!=2)throw new AssertionError("Unordered id normalization");checks++;
   Files.writeString(file,"1 #UTIL: 2\n1 #UTIL: 2\n");
   boolean rejected=false;try{SPMFComparisonHarness.parseOutput(file,"#UTIL:");}catch(java.io.IOException e){rejected=true;}
   if(!rejected)throw new AssertionError("Duplicate output accepted");checks++;
   BitSet t=new BitSet();t.set(0);t.set(1);
   UtilityDataset ud=new UtilityDataset(new Dataset(List.of(t),new String[]{"a","b"}),new int[][]{{2,3}},new int[]{5,7});
   Path utility=dir.resolve("input.utility");SPMFComparisonHarness.exportUtilities(ud,utility);
   if(!Files.readString(utility).trim().equals("1 2:31:10 21"))throw new AssertionError("Exporter wrote quantities instead of utilities");checks++;
  } finally {
   try(var files=Files.list(dir)){for(Path p:files.toList())Files.delete(p);}Files.delete(dir);
  }
  System.out.println("[OK] "+checks+" support-boundary, normalization, duplicate-output and utility-export checks");
 }
}
