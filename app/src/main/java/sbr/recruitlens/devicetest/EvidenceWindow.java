package sbr.recruitlens.devicetest;
import java.util.*;
/** Bounded Unicode-safe chunks, covering every character. */
final class EvidenceWindow {
 static final int LIMIT=2400,OVERLAP=160;
 static List<String> split(String text){List<String> out=new ArrayList<>();int start=0;while(start<text.length()){int end=Math.min(text.length(),start+LIMIT);if(end<text.length()&&Character.isHighSurrogate(text.charAt(end-1)))end--;out.add(text.substring(start,end));if(end==text.length())break;start=end-OVERLAP;if(Character.isLowSurrogate(text.charAt(start)))start--;}return out;}
 static boolean validQuote(String source,String quote){return quote!=null&&quote.length()>=8&&quote.length()<=500&&source.contains(quote);}
}
