package sbr.recruitlens.v06;
import java.util.*;
import java.util.regex.Pattern;

/** Bounded, extractive report for ONE selected document. No inferred qualifications or ranking. */
public final class DocumentReport {
 private static final int MAX_PER_FIELD=18,MAX_LINE=700,MAX_REPORT=64000;
 private static final String[] HEAD={"ข้อมูลติดต่อ","ประสบการณ์ / หน้าที่","ทักษะ / เครื่องมือ","การศึกษา / ใบรับรอง","โครงการ / ผลงาน","ช่วงเวลา / วันที่"};
 private static final Pattern[] RULES={
  Pattern.compile("(?iu)([a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}|\\b(?:phone|mobile|email|contact|tel)\\b|โทรศัพท์|เบอร์โทร|อีเมล|ติดต่อ)"),
  Pattern.compile("(?iu)(\\b(?:experience|employment|responsibilit(?:y|ies)|worked|position|job title|work history|years?|producer|designer|developer)\\b|ประสบการณ์|ตำแหน่ง|หน้าที่|รับผิดชอบ|ทำงาน)"),
  Pattern.compile("(?iu)(\\b(?:skills?|tools?|software|excel|canva|photoshop|illustrator|figma|autocad|blender|powerpoint|python)\\b|ทักษะ|เครื่องมือ|โปรแกรม|ความสามารถ)"),
  Pattern.compile("(?iu)(\\b(?:education|university|degree|bachelor|master|certificate|certification|gpa)\\b|การศึกษา|มหาวิทยาลัย|วุฒิ|ปริญญา|ใบรับรอง|เกรด)"),
  Pattern.compile("(?iu)(\\b(?:portfolio|projects?|campaign|exhibition|event|showcase|case study|https?://)\\b|ผลงาน|โครงการ|นิทรรศการ|อีเวนต์)"),
  Pattern.compile("(?iu)(\\b(?:19|20)[0-9]{2}\\b|[0-9]{1,2}[/-][0-9]{1,2}[/-][0-9]{2,4}|[0-9๐-๙]{1,2}\\s*(?:มกราคม|กุมภาพันธ์|มีนาคม|เมษายน|พฤษภาคม|มิถุนายน|กรกฎาคม|สิงหาคม|กันยายน|ตุลาคม|พฤศจิกายน|ธันวาคม)|เริ่มงาน|ระยะเวลา|start date|availability)")
 };
 private final String name;private final int total;
 private final BitSet visited=new BitSet(),readable=new BitSet(),review=new BitSet();
 private final List<LinkedHashMap<String,String>> matches=new ArrayList<>();
 private final int[] omitted=new int[HEAD.length];
 public DocumentReport(String name,int total){if(total<1||total>PageStore.MAX_PAGES)throw new IllegalArgumentException("Invalid page count");this.name=Objects.toString(name,"Document");this.total=total;for(String ignored:HEAD)matches.add(new LinkedHashMap<>());}
 private static String clip(String s,int limit){if(s.length()<=limit)return s;int end=limit;if(Character.isHighSurrogate(s.charAt(end-1)))end--;return s.substring(0,end)+"… [ตัดข้อความ]";}
 public void scan(int unit,String record){
  if(unit<0||unit>=total||visited.get(unit)||record==null)throw new IllegalArgumentException("Invalid or duplicate page");
  int marker=record.indexOf("\n\n--- REVIEW ---\n");String primary=marker<0?record:record.substring(0,marker);
  int split=primary.indexOf('\n');if(split<0)throw new IllegalArgumentException("Invalid record");
  String source=primary.substring(0,split);if(!source.equals("TEXT")&&!source.equals("OCR"))throw new IllegalArgumentException("Invalid source");
  String text=TextQuality.body(primary.substring(split+1),source);
  visited.set(unit);if(marker>=0||TextQuality.needsReview(text))review.set(unit);
  if(!TextQuality.hasReadableContent(text))return;
  readable.set(unit);
  String[] lines=text.split("\\r?\\n",-1);
  for(int i=0;i<lines.length;i++){
   String line=lines[i].trim();if(line.isEmpty()||TextQuality.noiseLine(line))continue;
   for(int j=0;j<RULES.length;j++)if(RULES[j].matcher(line).find()){
    LinkedHashMap<String,String> m=matches.get(j);
    String key=clip(line,MAX_LINE);
    if(m.containsKey(key))continue;
    if(m.size()>=MAX_PER_FIELD){omitted[j]++;continue;}
    m.put(key,"หน่วย "+(unit+1)+" · L"+(i+1)+" · "+source);
   }
  }
 }
 public String render(){
  StringBuilder b=new StringBuilder("รายงานหลักฐานเอกสาร: "+clip(name,240)+"\n");
  b.append("ตรวจแล้ว ").append(visited.cardinality()).append("/").append(total).append(" หน่วย · มีข้อความ ").append(readable.cardinality()).append(" · ไม่พบข้อความ ").append(visited.cardinality()-readable.cardinality()).append(" · ต้องตรวจทาน ").append(review.cardinality()).append("\n");
  b.append("ข้อมูลจากข้อความที่อ่านได้เท่านั้น ไม่ได้วิเคราะห์ภาพหรือประเมินผู้สมัคร คำที่ไม่พบไม่ใช่หลักฐานว่าไม่มีทักษะ\n\n");
  for(int j=0;j<HEAD.length;j++){
   b.append("--- ").append(HEAD[j]).append(" ---\n");
   if(matches.get(j).isEmpty())b.append("ไม่พบหลักฐานด้วยกฎค้นหานี้\n");
   for(Map.Entry<String,String> e:matches.get(j).entrySet()){
    String row=e.getValue()+"\n"+e.getKey()+"\n\n";
    if(row.length()>MAX_REPORT-b.length()){b.append("[รายงานถึงขีดจำกัดการแสดงผล — ตรวจต้นฉบับเพิ่มเติม]\n");return b.toString();}
    b.append(row);
   }
   if(omitted[j]>0)b.append("มีรายการเพิ่มเติมที่ไม่แสดง ").append(omitted[j]).append(" รายการ\n");
   b.append('\n');
  }
  return b.toString();
 }
}
