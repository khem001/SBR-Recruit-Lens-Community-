package sbr.recruitlens.v06;
import java.util.*;
/** Conservative page-local preview cleanup. Never modifies the evidence store. */
public final class DuplicateText {
 private DuplicateText(){}
 public static final class Result {
  public final String text; public final int removedBlocks;
  Result(String text,int removedBlocks){this.text=text;this.removedBlocks=removedBlocks;}
 }
 public static Result collapse(String input){
  if(input==null||input.isEmpty())return new Result(input==null?"":input,0);
  String[] lines=input.split("\n",-1);
  // Bound working memory and comparisons on pathological documents.
  if(lines.length>12000)return new Result(input,0);
  String[] keys=new String[lines.length];
  for(int i=0;i<lines.length;i++)keys[i]=lines[i].trim();
  StringJoiner out=new StringJoiner("\n");int removed=0;
  long budget=1000000;
  for(int i=0;i<lines.length;){
   int chosen=0;
   if(!keys[i].isEmpty()&&budget>0){
    int max=Math.min(256,(lines.length-i)/2);
    int chars=0,nonempty=0;
    for(int len=1;len<=max;len++){
     chars+=keys[i+len-1].length();if(!keys[i+len-1].isEmpty())nonempty++;
     if(len<3||chars<120||nonempty<3||!keys[i].equals(keys[i+len]))continue;
     boolean same=true;
     for(int j=0;j<len;j++){if(--budget<0||!keys[i+j].equals(keys[i+len+j])){same=false;break;}}
     if(same){chosen=len;break;}if(budget<=0)break;
    }
   }
   if(chosen==0){out.add(lines[i++]);continue;}
   for(int j=0;j<chosen;j++)out.add(lines[i+j]);
   int next=i+chosen;
   while(next+chosen<=lines.length&&budget>0){
    boolean same=true;for(int j=0;j<chosen;j++){if(--budget<0||!keys[i+j].equals(keys[next+j])){same=false;break;}}
    if(!same)break;removed++;next+=chosen;
   }
   // First verified match is already known, but budget exhaustion must not lose evidence.
   i=next;
  }
  return new Result(out.toString(),removed);
 }
 /** Fold repeated long exact line runs even if unique filled fields separate the runs.
  * Preview only: never fold short standalone entries or remove raw evidence. */
 public static Result foldRepeated(String input){
  Result adjacent=collapse(input);
  String[] lines=adjacent.text.split("\n",-1);
  if(lines.length>12000)return adjacent;
  String[] keys=new String[lines.length];
  for(int i=0;i<lines.length;i++)keys[i]=lines[i].trim();
  Map<String,List<Integer>> seen=new HashMap<>();
  StringJoiner out=new StringJoiner("\n");int hidden=adjacent.removedBlocks;long budget=1000000;
  for(int i=0;i<lines.length;){
   int best=0;
   List<Integer> starts=seen.get(keys[i]);
   if(!keys[i].isEmpty()&&starts!=null&&budget>0){
    for(int old:starts){
     int max=Math.min(256,Math.min(i-old,lines.length-i));
     int len=0,chars=0,nonempty=0;
     while(len<max&&budget-->0&&keys[old+len].equals(keys[i+len])){
      chars+=keys[i+len].length();if(!keys[i+len].isEmpty())nonempty++;len++;
     }
     if(nonempty>=3&&chars>=120&&len>best)best=len;
     if(budget<=0)break;
    }
   }
   if(best>0){out.add("[ยุบข้อความซ้ำ "+best+" บรรทัด — ดูผลดิบ]");hidden++;i+=best;continue;}
   if(!keys[i].isEmpty()){
    List<Integer> positions=seen.computeIfAbsent(keys[i],k->new ArrayList<>());
    if(positions.size()<32)positions.add(i);
   }
   out.add(lines[i++]);
  }
  return new Result(out.toString(),hidden);
 }

}
