import sbr.recruitlens.v06.*;
import java.util.*;
public class TestJdDraft {
 static void check(boolean ok){if(!ok)throw new AssertionError("JD draft");}
 static void reject(EvidenceChunks.Chunk c,String s){try{JdDraft.resolve(c,s);throw new AssertionError("Accepted bad references");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args){
  EvidenceChunks chunks=new EvidenceChunks(1);chunks.scan(0,"TEXT\nRequired: Excel\nPreferred: Canva");
  EvidenceChunks.Chunk c=chunks.chunks().get(0);String id=c.lines.keySet().iterator().next();
  check(JdDraft.resolve(c,id+"=R").get(0).endsWith(c.lines.get(id)));
  check(JdDraft.resolve(c,"NONE").isEmpty());
  reject(c,"P999L1S1=R");reject(c,id+"=R, "+id+"=P");reject(c,id+"=R, invented");
  check(JdDraft.prompt(c).length()<2000);
  System.out.println("JD draft PASS");
 }
}
