package sbr.recruitlens.v06;
import java.util.regex.*;
/** Verify HTTP range semantics before appending private partial downloads. */
public final class DownloadRange {
 private DownloadRange(){}
 public static boolean canAppend(int status,String range,long offset,long size){
  if(status!=206||offset<=0||size<=offset||range==null)return false;
  Matcher m=Pattern.compile("bytes ([0-9]+)-([0-9]+)/([0-9]+)").matcher(range);
  if(!m.matches())return false;
  try{return Long.parseLong(m.group(1))==offset&&Long.parseLong(m.group(2))==size-1&&Long.parseLong(m.group(3))==size;}catch(NumberFormatException e){return false;}
 }
}
