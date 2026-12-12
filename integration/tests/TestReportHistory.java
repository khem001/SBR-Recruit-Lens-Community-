import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import sbr.recruitlens.v06.ReportHistory;
public class TestReportHistory {
 public static void main(String[] args)throws Exception{
  Path p=Files.createTempDirectory("history-test");
  try{ReportHistory.save(p,0,"first");ReportHistory.save(p,0,"first");if(!ReportHistory.versions(p,0).isEmpty())throw new AssertionError();
   ReportHistory.save(p,0,"second");List<Path> old=ReportHistory.versions(p,0);
   if(old.size()!=1||!new String(Files.readAllBytes(old.get(0)),StandardCharsets.UTF_8).equals("first"))throw new AssertionError();
   if(!new String(Files.readAllBytes(p.resolve("0.txt")),StandardCharsets.UTF_8).equals("second"))throw new AssertionError();
   ReportHistory.save(p,1,"other");if(!ReportHistory.versions(p,1).isEmpty())throw new AssertionError();
   try{ReportHistory.save(p,0,new String(new char[600000]));throw new AssertionError();}catch(java.io.IOException expected){}
   if(!new String(Files.readAllBytes(p.resolve("0.txt")),StandardCharsets.UTF_8).equals("second"))throw new AssertionError();
  }finally{try(java.util.stream.Stream<Path> paths=Files.walk(p)){for(Path f:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.delete(f);}}
  System.out.println("Report history PASS");
 }
}
