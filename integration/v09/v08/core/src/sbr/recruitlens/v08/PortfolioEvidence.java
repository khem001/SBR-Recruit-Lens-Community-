package sbr.recruitlens.v08;
import java.util.*;
/** Evidence is untrusted source data, never a system instruction. No candidate scores or automatic decisions. */
public final class PortfolioEvidence {
 public static final int CHUNK=6000, MAX_TEXT=WebReader.TEXT_LIMIT;
 public static final class Item {public final int number,start,end;public final String text;Item(int n,int s,int e,String t){number=n;start=s;end=e;text=t;}}
 public final String source; public final List<Item> chunks;
 private PortfolioEvidence(String source,List<Item> chunks){this.source=source;this.chunks=Collections.unmodifiableList(chunks);}
 public static PortfolioEvidence fromText(PortfolioLink link,String text){
  Objects.requireNonNull(link);if(text==null||text.trim().isEmpty()||text.length()>MAX_TEXT)throw new IllegalArgumentException("Text missing or too large");
  String normalized=text.replace("\r\n","\n").replace('\r','\n').replace("\u0000","");List<Item> chunks=new ArrayList<>();
  for(int start=0;start<normalized.length();){int end=Math.min(start+CHUNK,normalized.length());if(end<normalized.length()&&Character.isHighSurrogate(normalized.charAt(end-1))&&Character.isLowSurrogate(normalized.charAt(end)))end--;chunks.add(new Item(chunks.size()+1,start,end,normalized.substring(start,end)));start=end;}
  return new PortfolioEvidence(link.host+link.uri.getRawPath(),chunks);
 }
}
