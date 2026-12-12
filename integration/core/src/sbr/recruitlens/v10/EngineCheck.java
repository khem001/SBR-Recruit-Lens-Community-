package sbr.recruitlens.v10;
import sbr.recruitlens.v06.ModelSession;
import java.util.Objects;
/** Optional, synthetic inference timing. Does not establish quality, real RAM or reset isolation. */
public final class EngineCheck {
 public static final class Result {
  public final long firstMillis,secondMillis,loads,reuses;public final boolean nonEmpty;
  Result(long a,long b,long l,long r,boolean n){firstMillis=a;secondMillis=b;loads=l;reuses=r;nonEmpty=n;}
 }
 public static Result probe(ModelSession session,String key)throws Exception{
  Objects.requireNonNull(session);
  synchronized(session){
   long l=session.loads(),r=session.reuses();long start=System.nanoTime();
   String a=session.run(key,"Synthetic engine diagnostic. Reply with the word READY.");long first=(System.nanoTime()-start)/1000000;
   start=System.nanoTime();String b=session.run(key,"Synthetic engine diagnostic. Reply with the word OK.");long second=(System.nanoTime()-start)/1000000;
   return new Result(first,second,session.loads()-l,session.reuses()-r,!a.trim().isEmpty()&&!b.trim().isEmpty());
  }
 }
}
