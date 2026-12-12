package sbr.recruitlens.v06;

import java.util.*;
import java.util.regex.Pattern;

/** Explicit operator-supplied keyword search. No scoring, ranking or eligibility decisions. */
public final class JdEvidence {
 private static final int MAX_TERMS=30,MAX_HITS=100,MAX_REPORT=48000;
 private final List<String> terms;
 private final Map<String,Long> counts=new LinkedHashMap<>();
 private final Map<String,Pattern> ascii=new HashMap<>();
 private final StringBuilder hits=new StringBuilder();
 private int pages,shown,omitted;
 public JdEvidence(String input){
  LinkedHashMap<String,String> unique=new LinkedHashMap<>();
  if(input!=null)for(String value:input.split("[\\r\\n,;]+")){
   String term=value.trim();if(term.isEmpty())continue;
   if(term.length()>100)throw new IllegalArgumentException("Keyword too long");
   unique.putIfAbsent(term.toLowerCase(Locale.ROOT),term);
   if(unique.size()>MAX_TERMS)throw new IllegalArgumentException("Use at most 30 keywords");
  }
  if(unique.isEmpty())throw new IllegalArgumentException("Enter at least one keyword");
  terms=new ArrayList<>(unique.values());for(String term:terms){counts.put(term,0L);String k=term.toLowerCase(Locale.ROOT);if(k.matches("[a-z0-9][a-z0-9 .+#_/-]*"))ascii.put(term,Pattern.compile("(?<![a-z0-9_])"+Pattern.quote(k)+"(?![a-z0-9_])"));}
 }
 private boolean contains(String lower,String term){
  Pattern p=ascii.get(term);return p!=null?p.matcher(lower).find():lower.contains(term.toLowerCase(Locale.ROOT));
 }
 public void scan(String raw,String source,String label){
  pages++;String text=TextQuality.body(raw,source);
  String[] lines=text.split("\\r?\\n",-1);
  for(int i=0;i<lines.length;i++){
   String line=lines[i];if(TextQuality.noiseLine(line))continue;
   List<String> matched=new ArrayList<>();
   String lower=line.toLowerCase(Locale.ROOT);
   for(String term:terms)if(contains(lower,term)){counts.put(term,counts.get(term)+1);matched.add(term);}
   if(matched.isEmpty())continue;
   String excerpt=line.length()>1000?line.substring(0,1000)+"… [truncated]":line;
   String record=label+" · L"+(i+1)+" · "+String.join(", ",matched)+"\n"+excerpt+"\n\n";
   if(shown<MAX_HITS&&record.length()<=MAX_REPORT-hits.length()){hits.append(record);shown++;}else omitted++;
  }
 }
 public String report(int total){
  StringBuilder b=new StringBuilder("ค้นคำที่ระบุใน JD จากข้อความเอกสาร\n");
  b.append("ตรวจ ").append(pages).append("/").append(total).append(" หน่วย · จำนวนบรรทัดที่พบคำ ไม่ใช่คะแนนผู้สมัคร\n");
  b.append("คำที่ไม่พบอาจอยู่ในภาพหรือข้อความที่ยังไม่ได้อ่าน ไม่ใช่ข้อสรุปว่าขาดทักษะ\n\n");
  for(String t:terms)b.append(t).append(": ").append(counts.get(t)).append(" บรรทัด\n");
  b.append("\n--- หลักฐาน ---\n").append(hits);
  if(omitted>0)b.append("ไม่แสดงหลักฐานเพิ่มเติม ").append(omitted).append(" บรรทัด (จำกัดรายงาน)\n");
  return b.toString();
 }
}
