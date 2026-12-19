package sbr.recruitlens.devicetest;
import java.util.*;
import java.text.Normalizer;
/** Suggestions only. Exact indexed headers are reviewed before any attachment is queued. */
final class FormMapping {
 enum Role { OTHER, NAME, EMAIL, PHONE, POSITION, RESUME, PORTFOLIO, FORM_SCORE, TIMESTAMP, RESPONSE_ID }
 static final String[] LABELS={"คำตอบอื่น / เก็บต้นฉบับ","ชื่อผู้สมัคร","อีเมล","เบอร์โทรศัพท์","ตำแหน่งงาน","Resume","Portfolio","คะแนนจากฟอร์ม (ไม่ใช่คะแนน JD)","เวลาส่งฟอร์ม","รหัสใบสมัครถาวร"};
 static String normal(String s){return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFKC).replace("\u0e4d\u0e32","\u0e33").toLowerCase(Locale.ROOT).replaceAll("[\\p{P}\\p{Z}\\s]+"," ").trim();}
 static Role hint(String header){
  String s=normal(header);
  if(s.equals("score")||s.equals("คะแนน")||s.equals("คะแนนรวม")||s.equals("total score")||s.equals("quiz score")||s.equals("คะแนนแบบทดสอบ"))return Role.FORM_SCORE;
  if(s.contains("portfolio")||s.contains("portfoilo")||s.contains("พอร์ตโฟลิโอ")||s.contains("พอร์ตฟอลิโอ")||s.contains("ตัวอย่างผลงาน")||s.contains("แฟ้มสะสมผลงาน")||s.contains("แนบผลงาน"))return Role.PORTFOLIO;
  if(s.contains("resume")||s.matches(".*\\bcv\\b.*")||s.contains("เรซูเม่")||s.contains("เรซูเม")||s.contains("ประวัติย่อ")||(s.contains("แนบ")&&s.contains("ประวัติการทำงาน")))return Role.RESUME;
  if(!s.contains("ทำไม")&&!s.contains("เหตุผล")&&!s.contains("เพราะอะไร")&&!s.contains("อย่างไร")&&s.contains("ตำแหน่ง")&&(s.contains("สมัคร")||s.contains("สนใจ")||s.equals("ตำแหน่งงาน"))||s.equals("position")||s.contains("position applied")||s.contains("job applied"))return Role.POSITION;
  if(s.contains("ชื่อ นามสกุล")||s.contains("ชื่อและนามสกุล")||s.equals("ชื่อผู้สมัคร")||s.equals("full name")||s.equals("applicant name"))return Role.NAME;
  if(s.contains("อีเมล")||s.contains("อีเมล์")||s.equals("email")||s.equals("email address")||s.equals("e mail"))return Role.EMAIL;
  if(s.contains("เบอร์โทร")||s.contains("หมายเลขโทรศัพท์")||s.equals("phone")||s.equals("phone number"))return Role.PHONE;
  if(s.equals("timestamp")||s.contains("ประทับเวลา")||s.equals("เวลาที่ส่ง"))return Role.TIMESTAMP;
  return Role.OTHER;
 }
 static Role[] suggest(List<String> headers){
  Role[] out=new Role[headers.size()];EnumMap<Role,Integer> counts=new EnumMap<>(Role.class);
  for(int i=0;i<out.length;i++){out[i]=hint(headers.get(i));counts.merge(out[i],1,Integer::sum);}
  for(int i=0;i<out.length;i++)if(out[i]!=Role.OTHER&&counts.get(out[i])>1)out[i]=Role.OTHER;
  return out;
 }
 static int index(Role[] roles,Role r){for(int i=0;i<roles.length;i++)if(roles[i]==r)return i;return -1;}
 static boolean valid(List<String> headers,Role[] roles){
  if(roles==null||roles.length!=headers.size()||roles.length==0||roles.length>52)return false;
  EnumSet<Role> seen=EnumSet.noneOf(Role.class);
  for(int i=0;i<roles.length;i++){
   Role r=roles[i];if(r==null)return false;
   if(r!=Role.OTHER&&(headers.get(i).trim().isEmpty()||!seen.add(r)))return false;
   if(hint(headers.get(i))==Role.FORM_SCORE&&r!=Role.FORM_SCORE&&r!=Role.OTHER)return false;
  }
  return true;
 }
 static Role[] withHints(List<String> h, String resume,String portfolio,String position,String identity){
  Role[] r=suggest(h);String[] names={resume,portfolio,position,identity};Role[] roles={Role.RESUME,Role.PORTFOLIO,Role.POSITION,Role.RESPONSE_ID};
  for(int n=0;n<names.length;n++){String v=names[n];if(v==null||v.trim().isEmpty())continue;int at=-1;for(int i=0;i<h.size();i++)if(h.get(i).equals(v)){if(at!=-1){at=-2;break;}at=i;}if(at>=0&&hint(h.get(at))!=Role.FORM_SCORE){Role[] copy=r.clone();int prior=index(copy,roles[n]);if(prior>=0)copy[prior]=Role.OTHER;copy[at]=roles[n];if(valid(h,copy))r=copy;}}
  return r;
 }
}
