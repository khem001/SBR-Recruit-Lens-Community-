package sbr.recruitlens.devicetest;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
/** Human-authored job criteria. Scores are entered by a reviewer, never by a model. */
final class ReviewRubric {
 static final String[] GROUPS={"ทักษะตรงกับงาน","ประสบการณ์ที่เกี่ยวข้อง","ความรู้และเครื่องมือ","หลักฐานผลงาน","คุณสมบัติเฉพาะตำแหน่ง"};
 static final String[] POLICIES={"Resume เท่านั้น","Resume + Portfolio (บังคับ)","Portfolio เสริม (ไม่บังคับ)"};
 final int policy;final int[] weights;final String[] criteria;final String version;
 static int[] defaults(int policy){if(policy<0||policy>2)throw new IllegalArgumentException();return policy==1?new int[]{25,20,15,30,10}:new int[]{35,30,25,0,10};}
 static String hash(String s){try{byte[] a=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte v:a)b.append(String.format(Locale.ROOT,"%02x",v&255));return b.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 ReviewRubric(String jd,String title,String terms,int policy,int[] weights,String[] criteria){
  if(policy<0||policy>2||weights.length!=5||criteria.length!=5)throw new IllegalArgumentException("Invalid rubric");
  this.policy=policy;this.weights=weights.clone();this.criteria=criteria.clone();int sum=0;
  StringBuilder data=new StringBuilder(jd).append('\n').append(title).append('\n').append(terms).append('\n').append(policy);
  for(int i=0;i<5;i++){int w=weights[i];String t=criteria[i]==null?"":criteria[i].trim();if(w<0||w>100||t.length()>2000||(w>0&&t.isEmpty()))throw new IllegalArgumentException("Specify each weighted job criterion");sum+=w;this.criteria[i]=t;data.append('\n').append(w).append(':').append(t.length()).append(':').append(t);}
  if(sum!=100||(policy!=1&&weights[3]!=0))throw new IllegalArgumentException("Total must be 100; optional portfolio cannot carry mandatory points");
  version=hash(data.toString());
 }
 void write(Properties p){p.setProperty("rubric.version",version);p.setProperty("rubric.policy",Integer.toString(policy));for(int i=0;i<5;i++){p.setProperty("rubric.weight."+i,Integer.toString(weights[i]));p.setProperty("rubric.criterion."+i,criteria[i]);}}
 static ReviewRubric read(String id,Properties p){try{int[] w=new int[5];String[] t=new String[5];for(int i=0;i<5;i++){w[i]=Integer.parseInt(p.getProperty("rubric.weight."+i,""));t[i]=p.getProperty("rubric.criterion."+i,"");}ReviewRubric r=new ReviewRubric(id,p.getProperty("title",""),p.getProperty("terms",""),Integer.parseInt(p.getProperty("rubric.policy","")),w,t);return r.version.equals(p.getProperty("rubric.version"))?r:null;}catch(RuntimeException e){return null;}}
 int total(int[] scores,String[] notes){if(scores.length!=5||notes.length!=5)throw new IllegalArgumentException();int sum=0;for(int i=0;i<5;i++){if(scores[i]<0||scores[i]>weights[i]||(weights[i]>0&&(notes[i]==null||notes[i].trim().isEmpty()))||(notes[i]!=null&&notes[i].length()>4000))throw new IllegalArgumentException("Review requires a score and evidence for every weighted criterion");sum+=scores[i];}return sum;}
 String describe(){StringBuilder b=new StringBuilder(POLICIES[policy]).append(" · เต็ม 100 · รุ่น ").append(version.substring(0,8)).append('\n');for(int i=0;i<5;i++)if(weights[i]>0)b.append(GROUPS[i]).append(" ").append(weights[i]).append(": ").append(criteria[i]).append('\n');return b.toString();}
}
