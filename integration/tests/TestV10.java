import sbr.recruitlens.v10.*;import sbr.recruitlens.v06.ModelSession;
import java.io.*;import java.nio.file.*;import java.util.*;import java.util.concurrent.atomic.*;

public class TestV10 {
 static int n;
 static void check(boolean b){if(!b)throw new AssertionError("assertion "+(n+1));n++;}
 interface Task {void run()throws Exception;}
 static void fails(Class<? extends Throwable> type,Task t)throws Exception{try{t.run();throw new AssertionError("expected failure");}catch(Exception e){check(type.isInstance(e));}}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("recruit10-");try{run(dir);}finally{try(java.util.stream.Stream<Path> s=Files.walk(dir)){for(Path p:(Iterable<Path>)s.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(p);}}
  System.out.println("V1.0 integration: "+n+" assertions passed");
 }
 static void run(Path dir)throws Exception{
  byte[] pdf="%PDF-1.7 synthetic fixture NOT a real PDF".getBytes("UTF-8");String config=String.join("",Collections.nCopies(64,"a"));String config2=config.replace('a','b');
  AtomicInteger read=new AtomicInteger(),ocr=new AtomicInteger(),closed=new AtomicInteger();AtomicBoolean stop=new AtomicBoolean(false),fail=new AtomicBoolean(false);AtomicInteger pages=new AtomicInteger(3);
  LocalWorkflow.Parser parser=p->new LocalWorkflow.Document(){public int pages(){return pages.get();}public String text(int i)throws Exception{read.incrementAndGet();if(i==1&&fail.get())throw new IOException("synthetic error");if(i==1)return "short";return "This is synthetic document text containing enough letters for the text reader.";}public String ocr(int i){ocr.incrementAndGet();return "OCR fixture";}public void close(){closed.incrementAndGet();}};
  LocalWorkflow w=new LocalWorkflow(dir,parser);
  LocalWorkflow.Job j=w.enqueue("candidate-A",config,new ByteArrayInputStream(pdf),pdf.length,()->false,(a,b)->{});
  check(j.id.length()==64);check(j.pages==3);check(closed.get()==1);check(w.status(j.scope,j.id).completed==0);check(!w.status(j.scope,j.id).complete);
  LocalWorkflow.Job duplicate=w.enqueue(j.scope,config,new ByteArrayInputStream(pdf),pdf.length,()->false,(a,b)->{});check(j.id.equals(duplicate.id));
  LocalWorkflow.Job other=w.enqueue("candidate-B",config,new ByteArrayInputStream(pdf),pdf.length,()->false,(a,b)->{});check(!j.id.equals(other.id));
  LocalWorkflow.Job changed=w.enqueue(j.scope,config2,new ByteArrayInputStream(pdf),pdf.length,()->false,(a,b)->{});check(!changed.id.equals(j.id));
  fails(IOException.class,()->w.load("candidate-B",j.id));fails(IllegalArgumentException.class,()->w.load(j.scope,"../bad"));fails(IllegalArgumentException.class,()->w.enqueue("../bad",config,new ByteArrayInputStream(pdf),pdf.length,()->false,(a,b)->{}));
  fails(IOException.class,()->w.readPage(j.scope,j.id,0));
  fail.set(true);fails(IOException.class,()->w.run(j.scope,j.id,()->false));check(w.status(j.scope,j.id).completed==1);check(w.readPage(j.scope,j.id,0).startsWith("TEXT\n"));check(read.get()==2);check(ocr.get()==0);
  fail.set(false);LocalWorkflow restart=new LocalWorkflow(dir,parser);check(restart.load(j.scope,j.id).hash.equals(j.hash));check(restart.status(j.scope,j.id).completed==1);
  check(restart.run(j.scope,j.id,()->true).completed==1);check(read.get()==2);
  LocalWorkflow.Status done=restart.run(j.scope,j.id,()->false);check(done.complete);check(done.completed==3);check(read.get()==4);check(ocr.get()==1);check(restart.readPage(j.scope,j.id,1).equals("OCR\nOCR fixture"));check(restart.readPage(j.scope,j.id,2).startsWith("TEXT\n"));
  check(restart.run(j.scope,j.id,()->false).complete);check(read.get()==4);check(restart.status(other.scope,other.id).completed==0);check(restart.status(changed.scope,changed.id).completed==0);
  fails(IllegalArgumentException.class,()->restart.readPage(j.scope,j.id,3));
  pages.set(2);fails(IOException.class,()->restart.run(other.scope,other.id,()->false));pages.set(3);
  Path cache=dir.resolve("pdf").resolve(j.hash+".pdf");Files.write(cache,"%PDF- corrupt".getBytes("UTF-8"));fails(IOException.class,()->restart.run(other.scope,other.id,()->false));Files.write(cache,pdf);
  Path tmp=dir.resolve("jobs/job-test.part");Files.write(tmp,new byte[]{1});check(restart.cleanupInterrupted()==1);check(!Files.exists(tmp));check(restart.cleanupInterrupted()==0);
  fails(InterruptedIOException.class,()->restart.enqueue(j.scope,config,new ByteArrayInputStream(pdf),pdf.length,()->true,(a,b)->{}));
  pages.set(2001);fails(IOException.class,()->restart.enqueue(j.scope,config,new ByteArrayInputStream(pdf),pdf.length,()->false,(a,b)->{}));pages.set(3);
  Path metadata=dir.resolve("jobs").resolve(other.id+".job");Files.write(metadata,"invalid".getBytes("UTF-8"));fails(IOException.class,()->restart.load(other.scope,other.id));
  AtomicInteger resets=new AtomicInteger(),loads=new AtomicInteger(),releases=new AtomicInteger();
  try(ModelSession session=new ModelSession(key->{loads.incrementAndGet();return new ModelSession.Engine(){public void reset(){resets.incrementAndGet();}public String generate(String prompt){return "READY";}public void close(){releases.incrementAndGet();}};})){
   EngineCheck.Result r=EngineCheck.probe(session,"test");check(r.loads==1);check(r.reuses==1);check(r.nonEmpty);check(r.firstMillis>=0);check(r.secondMillis>=0);check(resets.get()==2);check(loads.get()==1);
   EngineCheck.Result warm=EngineCheck.probe(session,"test");check(warm.loads==0);check(warm.reuses==2);check(resets.get()==4);
  }check(releases.get()==1);
 }
}
