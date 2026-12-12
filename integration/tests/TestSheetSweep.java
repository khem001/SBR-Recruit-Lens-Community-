import sbr.recruitlens.v06.SheetSweep;
import java.util.*;
public class TestSheetSweep {
 static void check(boolean ok){if(!ok)throw new AssertionError("sweep");}
 public static void main(String[] a){SheetSweep s=new SheetSweep();check(s.start()==2&&s.end(1200)==501);Map<String,Integer> counts=s.copyCounts();counts.put("same",1);check(s.start()==2&&s.copyCounts().isEmpty());s.commit(501,1200,counts);check(s.start()==502&&s.copyCounts().get("same")==1);s.commit(1001,1200,s.copyCounts());check(s.end(1200)==1200&&!s.more(1200,1200));s.commit(1200,1200,s.copyCounts());check(s.start()==2&&s.copyCounts().isEmpty());check(s.capped(30000));check(s.end(1)==1);System.out.println("Sheet sweep PASS");}
}
