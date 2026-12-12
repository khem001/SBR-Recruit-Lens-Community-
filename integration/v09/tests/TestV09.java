import sbr.recruitlens.v09.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static sbr.recruitlens.v09.PluginGateway.*;
public class TestV09 {
 static int count;
 static void ok(boolean v){if(!v)throw new AssertionError("Assertion "+(count+1));count++;}
 static void reject(Runnable r){try{r.run();throw new AssertionError("Expected rejection at "+(count+1));}catch(RuntimeException expected){count++;}}
 static Map<String,Object> arg(String d){return Collections.singletonMap("document_id",d);}
 public static void main(String[] x)throws Exception{
  AtomicLong now=new AtomicLong(100);AtomicInteger calls=new AtomicInteger();
  PluginGateway g=new PluginGateway((t,d)->{calls.incrementAndGet();if(d.equals("fail"))throw new Exception("private data");if(d.equals("long"))return new String(new char[MAX_RESULT+1]);return "sample evidence";},now::get);
  Set<Tool> both=EnumSet.allOf(Tool.class);Set<String> docs=new HashSet<>(Arrays.asList("doc1","fail","long"));
  reject(()->g.submit("p",Tool.READ_EVIDENCE,"doc1"));reject(()->g.enable("p",true));
  reject(()->g.configure("p/../",both,docs));reject(()->g.configure("p",both,Collections.singleton("../x")));
  g.configure("p",both,docs);ok(g.available("p","doc1").isEmpty());reject(()->g.submit("p",Tool.READ_EVIDENCE,"doc1"));
  g.enable("p",true);ok(g.available("p","doc1").size()==2);ok(g.available("p","doc2").isEmpty());reject(()->g.submit("p",Tool.READ_EVIDENCE,"doc2"));
  docs.add("doc2");reject(()->g.submit("p",Tool.READ_EVIDENCE,"doc2"));
  Request a=McpDraft.stage(g,"p","doc1","read_evidence",arg("doc1"));ok(g.state(a.id)==State.PENDING);ok(calls.get()==0);
  reject(()->g.executeLocal(a.id));reject(()->McpDraft.stage(g,"p","doc1","read_evidence",arg("doc2")));reject(()->McpDraft.stage(g,"p","doc1","send_email",arg("doc1")));
  Map<String,Object> extra=new HashMap<>(arg("doc1"));extra.put("plugin","other");reject(()->McpDraft.stage(g,"p","doc1","read_evidence",extra));
  reject(()->McpDraft.stage(g,"p","doc1","read_evidence",null));reject(()->g.approve("notfound",true));
  g.approve(a.id,true);ok(g.state(a.id)==State.APPROVED);reject(()->g.approve(a.id,true));ok(g.executeLocal(a.id).equals("sample evidence"));ok(g.state(a.id)==State.COMPLETED);ok(calls.get()==1);reject(()->g.executeLocal(a.id));
  Request b=g.submit("p",Tool.DOCUMENT_STATUS,"doc1");g.approve(b.id,false);ok(g.state(b.id)==State.DENIED);reject(()->g.executeLocal(b.id));reject(()->g.approve(b.id,true));
  Request c=g.submit("p",Tool.DOCUMENT_STATUS,"doc1");now.addAndGet(TTL_MS);ok(g.state(c.id)==State.EXPIRED);reject(()->g.approve(c.id,true));
  Request d=g.submit("p",Tool.DOCUMENT_STATUS,"doc1");g.approve(d.id,true);now.addAndGet(TTL_MS);reject(()->g.executeLocal(d.id));ok(g.state(d.id)==State.EXPIRED);
  Request e=g.submit("p",Tool.DOCUMENT_STATUS,"doc1");g.approve(e.id,true);g.enable("p",false);ok(g.state(e.id)==State.REVOKED);g.enable("p",true);reject(()->g.executeLocal(e.id));
  Request f=g.submit("p",Tool.READ_EVIDENCE,"doc1");g.configure("p",EnumSet.of(Tool.DOCUMENT_STATUS),new HashSet<>(Arrays.asList("doc1","fail","long")));ok(g.state(f.id)==State.REVOKED);g.enable("p",true);reject(()->g.submit("p",Tool.READ_EVIDENCE,"doc1"));
  ok(((List<?>)McpDraft.list(g,"p","doc1").get("tools")).size()==1);ok(((List<?>)McpDraft.list(g,"p","doc2").get("tools")).isEmpty());
  Request h=g.submit("p",Tool.DOCUMENT_STATUS,"fail");g.approve(h.id,true);reject(()->g.executeLocal(h.id));ok(g.state(h.id)==State.FAILED);reject(()->g.executeLocal(h.id));
  Request l=g.submit("p",Tool.DOCUMENT_STATUS,"long");g.approve(l.id,true);reject(()->g.executeLocal(l.id));ok(g.state(l.id)==State.FAILED);
  Request q=g.submit("p",Tool.DOCUMENT_STATUS,"doc1");g.approve(q.id,true);AtomicInteger successes=new AtomicInteger();Runnable task=()->{try{g.executeLocal(q.id);successes.incrementAndGet();}catch(SecurityException expected){}};Thread t1=new Thread(task),t2=new Thread(task);t1.start();t2.start();t1.join();t2.join();ok(successes.get()==1);ok(g.state(q.id)==State.COMPLETED);ok(calls.get()==4);
  List<Event> audit=g.audit();ok(!audit.isEmpty());reject(()->audit.clear());ok(audit.get(0).state==State.PENDING);ok(audit.get(audit.size()-1).state==State.COMPLETED);
  PluginGateway cap=new PluginGateway((t,doc)->"ok",now::get);cap.configure("p",both,Collections.singleton("doc1"));cap.enable("p",true);Set<String> ids=new HashSet<>();for(int i=0;i<MAX_REQUESTS;i++)ok(ids.add(cap.submit("p",Tool.READ_EVIDENCE,"doc1").id));reject(()->cap.submit("p",Tool.READ_EVIDENCE,"doc1"));
  PluginGateway restart=new PluginGateway((t,doc)->"ok",now::get);reject(()->restart.executeLocal(a.id));ok(restart.audit().isEmpty());
  System.out.println("V0.9 PASS: "+count+" assertions (includes 256 unique-ID checks)");
 }
}
