package sbr.recruitlens.devicetest;
import android.os.Debug;
import android.os.SystemClock;
import java.io.File;
import java.nio.charset.StandardCharsets;
/** Serialized on the diagnostic worker. Retain one session; each prompt resets context in JNI. */
final class NativeMnn {
 private static final boolean READY;
 static {boolean loaded=false;try{System.loadLibrary("recruit_mnn");loaded=true;}catch(LinkageError ignored){}READY=loaded;}
 static boolean available(){return READY;}
 private static native long open(byte[] config);
 private static native byte[] generate(long handle,byte[] prompt);
 private static native void close(long handle);
 private static native byte[] generateImage(long handle,byte[] path,boolean textRecognition);
 private static long handle;
 private static String current;
 static synchronized void unload(){long h=handle;handle=0;current=null;if(h!=0)close(h);}
 static final class Result {
  final String text;final long load,gen,pssBefore,pssAfter;final boolean reused;
  Result(String t,long l,long g,long b,long a,boolean r){text=t;load=l;gen=g;pssBefore=b;pssAfter=a;reused=r;}
  String display(){return AiDiagnostics.displayText(text)+"\n\nโหลดโมเดล: "+load+" ms"+(reused?" (ใช้ซ้ำ)":"")+" · สร้างคำตอบ: "+gen+" ms\nProcess PSS ก่อน/หลัง: "+pssBefore/1024+" / "+pssAfter/1024+" MiB"+(AiDiagnostics.repeated(text)?"\nคำเตือน: พบอักขระซ้ำผิดปกติ ตรวจคำตอบดิบ":"");}
 }
 static synchronized Result run(File model,String prompt)throws Exception{
  if(!READY)throw new IllegalStateException("Native MNN not packaged");
  if(prompt==null||prompt.trim().isEmpty()||prompt.length()>2000)throw new IllegalArgumentException("Prompt must be 1–2000 characters");
  if(!model.isDirectory())throw new java.io.IOException("Import or download model first");
  String path=model.getCanonicalPath();long before=Debug.getPss();long load=0;boolean reused=handle!=0&&path.equals(current);
  if(!reused){unload();NativeModelImport.writeRuntimeConfig(model,new File(model,"visual.mnn").isFile());long start=SystemClock.elapsedRealtime();handle=open(new File(model,"config.json").getAbsolutePath().getBytes(StandardCharsets.UTF_8));load=SystemClock.elapsedRealtime()-start;if(handle==0)throw new IllegalStateException("Model load failed");current=path;}
  try{long start=SystemClock.elapsedRealtime();String text=new String(generate(handle,(prompt.trim()+"\n/no_think").getBytes(StandardCharsets.UTF_8)),StandardCharsets.UTF_8);return new Result(text,load,SystemClock.elapsedRealtime()-start,before,Debug.getPss(),reused);}catch(Exception|LinkageError e){unload();throw e;}
 }
 static synchronized Result runVision(File model,File image)throws Exception{return runVision(model,image,false);}
 static synchronized Result runVision(File model,File image,boolean textRecognition)throws Exception{
  if(!READY)throw new IllegalStateException("Native MNN not packaged");
  if(!model.isDirectory()||!image.isFile())throw new java.io.IOException("Import compatible vision model and image first");
  String path=model.getCanonicalPath();long before=Debug.getPss(),load=0;boolean reused=handle!=0&&path.equals(current);
  if(!reused){unload();NativeModelImport.writeRuntimeConfig(model,true);long start=SystemClock.elapsedRealtime();handle=open(new File(model,"config.json").getAbsolutePath().getBytes(StandardCharsets.UTF_8));load=SystemClock.elapsedRealtime()-start;if(handle==0)throw new IllegalStateException("Vision model load failed");current=path;}
  try{long start=SystemClock.elapsedRealtime();String text=new String(generateImage(handle,image.getCanonicalPath().getBytes(StandardCharsets.UTF_8),textRecognition),StandardCharsets.UTF_8);return new Result(text,load,SystemClock.elapsedRealtime()-start,before,Debug.getPss(),reused);}catch(Exception|LinkageError e){unload();throw e;}
 }
}
