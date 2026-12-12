package sbr.recruitlens.v06;
import java.util.*;
import java.util.regex.Pattern;
/** Extractive page evidence. No inferred values, checkbox decisions or hiring scores. */
public final class EvidenceReview {
 private EvidenceReview(){}
 private static final Pattern DATE=Pattern.compile("(?iu)(?:[0-9๐-๙]{1,2}\\s*(?:มกราคม|กุมภาพันธ์|มีนาคม|เมษายน|พฤษภาคม|มิถุนายน|กรกฎาคม|สิงหาคม|กันยายน|ตุลาคม|พฤศจิกายน|ธันวาคม)\\s*[0-9๐-๙]{4}|\\b[0-9]{1,2}[/-][0-9]{1,2}[/-][0-9]{2,4}\\b|\\b[0-9]{4}-[0-9]{2}-[0-9]{2}\\b)");
 private static final Pattern TIME=Pattern.compile("(?<![0-9])[0-2]?[0-9][:.][0-5][0-9](?![0-9])");
 private static final Pattern TOPIC=Pattern.compile("(?iu)(เรื่อง|สหกิจ|ฝึกงาน|ตำแหน่ง|สังกัด|ประสบการณ์|ทักษะ|สถานประกอบการ|ปฏิบัติงาน|เริ่มงาน|สัมภาษณ์|วันทำงาน|hybrid|onsite|online|portfolio|experience|skills|start date|internship|work hours|position|education|university|degree|employment|responsibilities|projects|certification|contact|email|phone|ประวัติการศึกษา|มหาวิทยาลัย|วุฒิการศึกษา|ผลงาน|โครงการ|หน้าที่รับผิดชอบ|ติดต่อ|อีเมล|โทรศัพท์)");
 private static final Pattern CONTACT=Pattern.compile("(?i)([a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}|https?://\\S+)");
 public static final class Result {
  public final String excerpts,aiInput;public final int matchingLines,omittedLines;
  Result(String e,String a,int m,int o){excerpts=e;aiInput=a;matchingLines=m;omittedLines=o;}
 }
 public static Result collect(String raw,String source){
  // Use original page, not folded UI preview. Preserve exact excerpts as evidence.
  String text=TextQuality.body(raw,source);String[] lines=text.split("\\r?\\n",-1);
  LinkedHashMap<String,Integer> matches=new LinkedHashMap<>();LinkedHashMap<String,Integer> priority=new LinkedHashMap<>();
  String first="";int firstLine=0;
  for(int i=0;i<lines.length;i++){
   String line=lines[i].trim();if(line.isEmpty()||TextQuality.noiseLine(line))continue;
   if(first.isEmpty()&&TextQuality.hasReadableContent(line)){first=line;firstLine=i+1;}
   boolean dates=DATE.matcher(line).find()||TIME.matcher(line).find();
   if(dates||TOPIC.matcher(line).find()||CONTACT.matcher(line).find()){matches.putIfAbsent(line,i+1);if(dates)priority.putIfAbsent(line,i+1);}
  }
  StringBuilder excerpts=new StringBuilder(),ai=new StringBuilder();int shown=0;
  for(Map.Entry<String,Integer> e:matches.entrySet()){
   String item="L"+e.getValue()+": "+e.getKey()+"\n";
   if(excerpts.length()+item.length()>12000)continue;
   excerpts.append(item);shown++;
  }
  LinkedHashMap<String,Integer> ranked=new LinkedHashMap<>(priority);
  if(!first.isEmpty())ranked.putIfAbsent(first,firstLine);
  for(Map.Entry<String,Integer> e:matches.entrySet())ranked.putIfAbsent(e.getKey(),e.getValue());
  for(Map.Entry<String,Integer> e:ranked.entrySet()){
   String item="L"+e.getValue()+": "+e.getKey()+"\n";
   if(ai.length()+item.length()<=1450)ai.append(item);
  }
  if(excerpts.length()==0&&!first.isEmpty()){
   int end=Math.min(first.length(),12000);if(end<first.length()&&Character.isHighSurrogate(first.charAt(end-1)))end--;
   excerpts.append("L").append(firstLine).append(": ").append(first,0,end);
  }
  if(ai.length()==0&&excerpts.length()>0){int end=Math.min(excerpts.length(),1450);if(end<excerpts.length()&&Character.isHighSurrogate(excerpts.charAt(end-1)))end--;ai.append(excerpts,0,end);}
  return new Result(excerpts.toString(),ai.toString(),matches.size(),matches.size()-shown);
 }
}
