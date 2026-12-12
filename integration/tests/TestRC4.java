import sbr.recruitlens.v06.*;
import java.nio.file.*;
import java.util.*;
public class TestRC4 {
 static int count;static void ok(boolean b){if(!b)throw new AssertionError("RC4 assertion "+count);count++;}
 public static void main(String[] args)throws Exception{
  for(int[] dims:new int[][]{{595,842},{842,595},{1,Integer.MAX_VALUE},{Integer.MAX_VALUE,1},{10000,10000},{1,1}})for(boolean high:new boolean[]{false,true}){int[] s=RenderBudget.size(dims[0],dims[1],high);ok(s[0]>0&&s[1]>0);ok((long)s[0]*s[1]<=(high?8_000_000L:3_500_000L));ok(Math.max(s[0],s[1])<=4096);}
  int[] normal=RenderBudget.size(595,842,false),high=RenderBudget.size(595,842,true);ok((long)high[0]*high[1]>(long)normal[0]*normal[1]);
  try{RenderBudget.size(0,1,false);throw new AssertionError();}catch(IllegalArgumentException expected){count++;}
  Path dir=Files.createTempDirectory("rc4-");try{
   PageStore store=new PageStore(dir,String.join("",Collections.nCopies(64,"a")),2);int[] calls={0};
   PagePipeline.run(2,store,new PagePipeline.Reader(){public String text(int page){return page==0?"Digital text must be preserved without unnecessary optical character recognition.":"";}public String ocr(int page){calls[0]++;return "OCR confidence: 60/100\nRaw output";}},()->false);
   ok(calls[0]==1);ok(store.read(0).startsWith("TEXT\n"));ok(store.read(1).startsWith("OCR\n"));ok(store.read(1).contains("Raw output"));ok(store.completed()==2);
  }finally{try(java.util.stream.Stream<Path> paths=Files.walk(dir)){for(Path f:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(f);}}
  System.out.println("PASS: "+count+" RC4 assertions");
 }
}
