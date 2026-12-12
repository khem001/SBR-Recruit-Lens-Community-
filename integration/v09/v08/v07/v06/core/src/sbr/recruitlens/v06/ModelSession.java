package sbr.recruitlens.v06;
import java.util.Objects;
/** Own one engine on a background worker. Adapter must reset KV/session state per request. */
public final class ModelSession implements AutoCloseable {
 public interface Engine extends AutoCloseable { void reset() throws Exception; String generate(String prompt) throws Exception; void close() throws Exception; }
 public interface Factory { Engine load(String key) throws Exception; }
 private final Factory factory; private Engine engine; private String key; private long used; private boolean closed; private long loads,reuses;
 public ModelSession(Factory factory){this.factory=Objects.requireNonNull(factory);}
 public synchronized String run(String modelKey,String prompt) throws Exception {
  if(closed) throw new IllegalStateException("closed");
  if(modelKey==null||modelKey.trim().isEmpty()||prompt==null) throw new IllegalArgumentException("invalid request");
  try {
   if(engine==null||!modelKey.equals(key)){release(); engine=Objects.requireNonNull(factory.load(modelKey)); key=modelKey; loads++;} else reuses++;
   engine.reset(); String out=Objects.requireNonNull(engine.generate(prompt)); used=System.nanoTime(); return out;
  } catch(Exception e){try{release();}catch(Exception x){e.addSuppressed(x);} throw e;}
  catch(OutOfMemoryError e){try{release();}catch(Exception x){e.addSuppressed(x);} throw e;}
 }
 public synchronized boolean evictIdle(long millis) throws Exception {if(millis<0)throw new IllegalArgumentException(); if(engine!=null && (System.nanoTime()-used)/1000000>=millis){release();return true;}return false;}
 public synchronized void release() throws Exception {if(engine!=null){engine.close();engine=null;key=null;}}
 public synchronized long loads(){return loads;} public synchronized long reuses(){return reuses;}
 public synchronized void close() throws Exception {closed=true;release();}
}
