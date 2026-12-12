import java.util.*;
import sbr.recruitlens.v06.JdTitleMatch;
public class TestJdTitleMatch {
 public static void main(String[] args){
  Map<String,String> t=new LinkedHashMap<>();t.put("a","Creative Event");t.put("b","Senior Creative Event");
  if(!"a".equals(JdTitleMatch.unique(" creative  event ",t))||JdTitleMatch.unique("Creative",t)!=null||JdTitleMatch.unique("",t)!=null)throw new AssertionError();
  t.put("c","CREATIVE EVENT");if(JdTitleMatch.unique("Creative Event",t)!=null)throw new AssertionError();
  System.out.println("JD title match PASS");
 }
}
