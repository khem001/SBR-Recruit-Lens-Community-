package sbr.recruitlens.v06;
import java.util.*;
import java.text.Normalizer;
/** Exact normalized title matching only; never guess an ambiguous job description. */
public final class JdTitleMatch {
 private JdTitleMatch(){}
 public static String normalize(String title){return title==null?"":Normalizer.normalize(title,Normalizer.Form.NFC).trim().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);}
 public static String unique(String position,Map<String,String> approvedTitles){
  String wanted=normalize(position),id=null;if(wanted.isEmpty())return null;
  for(Map.Entry<String,String> e:approvedTitles.entrySet())if(wanted.equals(normalize(e.getValue()))){if(id!=null)return null;id=e.getKey();}
  return id;
 }
}
