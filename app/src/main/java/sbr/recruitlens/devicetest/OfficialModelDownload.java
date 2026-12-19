package sbr.recruitlens.devicetest;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
/** Downloads only the pinned public model, with per-file metadata/hash checks. No prompt upload. */
final class OfficialModelDownload {
 private static final String BASE="https://huggingface.co",REPO="taobao-mnn/Qwen3-1.7B-MNN",REV="23550bd";
 private static final long RESERVE=512L*1024*1024,MAX=6_000_000_000L;
 private static final String[] NAMES={"llm.mnn","llm.mnn.weight","llm_config.json","tokenizer.mtok","LICENSE"};
 interface Progress {void update(String name,long done,long total);}
 static File staging(File root){return staging(root,false);}
 static File staging(File root,boolean vision){return new File(root.getParentFile(),vision?"mnn-download-qwenvl2":"mnn-download-qwen17");}
 static String info(File root){File parent=root.getParentFile();long bytes=0;for(String n:NAMES){File f=new File(root,n);if(f.isFile())bytes+=f.length();}return "Qwen3-1.7B: "+(root.isDirectory()?"มีโฟลเดอร์โมเดล":"ยังไม่ติดตั้ง")+"\nไฟล์ที่พบ: "+bytes/1048576+" MiB\nพื้นที่ว่าง: "+parent.getUsableSpace()/1048576+" MiB\nAI ต้องผ่านการทดสอบก่อนใช้งาน";}
 static void cancel(AtomicBoolean stop)throws IOException{if(stop.get())throw new InterruptedIOException("Download cancelled; completed verified files retained");}
 static boolean allowed(URL u){String h=u.getHost().toLowerCase(Locale.ROOT);return "https".equals(u.getProtocol())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&(h.equals("huggingface.co")||h.endsWith(".huggingface.co")||h.equals("hf.co")||h.endsWith(".hf.co"));}
 static HttpsURLConnection connect(String raw)throws IOException{return connect(raw,0);}
 static HttpsURLConnection connect(String raw,long offset)throws IOException{URL u=new URL(raw);for(int i=0;i<8;i++){if(!allowed(u))throw new IOException("Unexpected download host");HttpsURLConnection c=(HttpsURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(20000);c.setReadTimeout(30000);c.setRequestProperty("Accept-Encoding","identity");if(offset>0)c.setRequestProperty("Range","bytes="+offset+"-");int code=c.getResponseCode();if(code==200||(offset>0&&code==206))return c;if(code==301||code==302||code==303||code==307||code==308){String next=c.getHeaderField("Location");c.disconnect();if(next==null)throw new IOException("Missing redirect");u=new URL(u,next);continue;}c.disconnect();throw new IOException("Hugging Face HTTP "+code);}throw new IOException("Too many redirects");}
 static String json(String url)throws IOException{HttpsURLConnection c=connect(url);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>1024*1024)throw new IOException("Metadata too large");out.write(b,0,n);}return out.toString("UTF-8");}finally{c.disconnect();}}
 static MessageDigest digest(JSONObject e)throws Exception{JSONObject l=e.optJSONObject("lfs");MessageDigest d=MessageDigest.getInstance(l!=null?"SHA-256":"SHA-1");if(l==null)d.update(("blob "+e.getLong("size")+(char)0).getBytes(StandardCharsets.UTF_8));return d;}
 static String expected(JSONObject e)throws Exception{JSONObject l=e.optJSONObject("lfs");String h=l!=null?l.getString("oid"):e.getString("oid");if(!h.matches(l!=null?"[a-f0-9]{64}":"[a-f0-9]{40}"))throw new IOException("Invalid hash");return h;}
 static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(Character.forDigit((b>>>4)&15,16)).append(Character.forDigit(b&15,16));return s.toString();}
 static boolean valid(File file,JSONObject e,AtomicBoolean stop)throws Exception{if(!file.isFile()||file.length()!=e.getLong("size"))return false;MessageDigest d=digest(e);try(InputStream in=new FileInputStream(file)){byte[] b=new byte[1024*1024];int n;while((n=in.read(b))!=-1){cancel(stop);d.update(b,0,n);}}return expected(e).equals(hex(d.digest()));}
 static void install(File root,AtomicBoolean stop,Progress progress)throws Exception{install(root,stop,progress,false);}
 static void install(File root,AtomicBoolean stop,Progress progress,boolean vision)throws Exception{
  String repo=vision?"taobao-mnn/Qwen3-VL-2B-Instruct-MNN":REPO, revision=vision?"9e49ec7":REV;
  String[] names=vision?new String[]{"llm.mnn","llm.mnn.weight","llm_config.json","tokenizer.txt","visual.mnn","visual.mnn.weight"}:NAMES;
  installPinned(root,staging(root,vision),repo,revision,names,vision,stop,progress);
 }
 enum Trial {
  GLM("GLM-OCR","taobao-mnn/GLM-OCR-MNN","d77c8eb",new String[]{"llm.mnn","llm.mnn.weight","llm_config.json","tokenizer.txt","visual.mnn","visual.mnn.weight","embeddings_bf16.bin","README.md"}),
  QWEN35("Qwen3.5-2B","taobao-mnn/Qwen3.5-2B-MNN","3578181",new String[]{"llm.mnn","llm.mnn.weight","llm_config.json","tokenizer.txt","visual.mnn","visual.mnn.weight","README.md"}),
  QWEN35_4B("Qwen3.5-4B","taobao-mnn/Qwen3.5-4B-MNN","e3d595d",new String[]{"llm.mnn","llm.mnn.weight","llm_config.json","tokenizer.txt","visual.mnn","visual.mnn.weight","README.md"});
  final String title,repo,revision;final String[] names;
  Trial(String t,String r,String v,String[] n){title=t;repo=r;revision=v;names=n;}
 }
 static File trialDir(File parent,Trial t){return new File(parent,"trial-"+t.name().toLowerCase(Locale.ROOT));}
 static File trialStage(File root){return new File(root.getParentFile(),root.getName()+"-download");}
 static void installTrial(File root,Trial trial,AtomicBoolean stop,Progress progress)throws Exception{
  installPinned(root,trialStage(root),trial.repo,trial.revision,trial.names,true,stop,progress);
 }
 static void installGguf(File root,File stage,String repo,String revision,String[] names,AtomicBoolean stop,Progress progress)throws Exception{installPinned(root,stage,repo,revision,names,false,false,stop,progress);}
 private static void installPinned(File root,File stage,String repo,String revision,String[] names,boolean vision,AtomicBoolean stop,Progress progress)throws Exception{installPinned(root,stage,repo,revision,names,vision,true,stop,progress);}
 private static void installPinned(File root,File stage,String repo,String revision,String[] names,boolean vision,boolean mnn,AtomicBoolean stop,Progress progress)throws Exception{
  if(root.exists())throw new IOException("Model already installed; reuse existing model or explicitly delete it first");
  Files.createDirectories(stage.toPath());cancel(stop);
  String rev=new JSONObject(json(BASE+"/api/models/"+repo+"/revision/"+revision)).getString("sha");if(!rev.matches("[a-f0-9]{40}")||!(revision.length()==40?rev.equals(revision):rev.startsWith(revision)))throw new IOException("Unexpected model revision");
  JSONArray tree=new JSONArray(json(BASE+"/api/models/"+repo+"/tree/"+rev));Map<String,JSONObject> map=new HashMap<>();
  for(int i=0;i<tree.length();i++){JSONObject e=tree.getJSONObject(i);if("file".equals(e.optString("type")))map.put(e.getString("path"),e);}
  long total=0;for(String name:names){JSONObject e=map.get(name);if(e==null)throw new IOException("Missing official file "+name);long size=e.getLong("size");if(size<=0||size>MAX-total)throw new IOException("Invalid model size");expected(e);total+=size;}
  long done=0;for(String name:names){cancel(stop);JSONObject e=map.get(name);long size=e.getLong("size");File dest=new File(stage,name);
   if(valid(dest,e,stop)){done+=size;progress.update(name,done,total);continue;}
   Files.deleteIfExists(dest.toPath());
   String hash=expected(e);File tmp=new File(stage,name+"."+hash+".part");File[] parts=stage.listFiles();
   if(parts==null)throw new IOException("Cannot list staging directory");
   for(File part:parts)if(part.getName().startsWith(name+".")&&part.getName().endsWith(".part")&&!part.equals(tmp))Files.deleteIfExists(part.toPath());
   if(Files.isSymbolicLink(tmp.toPath()))throw new IOException("Invalid partial file");
   if(tmp.exists()&&(!tmp.isFile()||tmp.length()>size))Files.delete(tmp.toPath());
   if(tmp.isFile()&&tmp.length()==size){if(valid(tmp,e,stop)){Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);done+=size;progress.update(name,done,total);continue;}Files.delete(tmp.toPath());}
   long offset=tmp.isFile()?tmp.length():0;
   if(stage.getUsableSpace()<size-offset+RESERVE)throw new IOException("Insufficient storage for "+name);
   HttpsURLConnection c=connect(BASE+"/"+repo+"/resolve/"+rev+"/"+name+"?download=true",offset);
   try{
    String encoding=c.getHeaderField("Content-Encoding");if(encoding!=null&&!encoding.equalsIgnoreCase("identity"))throw new IOException("Unexpected content encoding");
    int code=c.getResponseCode();if(code==200){offset=0;Files.deleteIfExists(tmp.toPath());}else if(!sbr.recruitlens.v06.DownloadRange.canAppend(code,c.getHeaderField("Content-Range"),offset,size)){Files.deleteIfExists(tmp.toPath());throw new IOException("Invalid download range; retry");}
    long length=c.getContentLengthLong();if(length>=0&&length!=size-offset)throw new IOException("Unexpected response length");
    if(stage.getUsableSpace()<size-offset+RESERVE)throw new IOException("Insufficient storage for "+name);
    long copied=offset;
    try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp,offset>0)){
     try{byte[] b=new byte[1024*1024];int n;while((n=in.read(b))!=-1){cancel(stop);if(n>size-copied||stage.getUsableSpace()<RESERVE+n)throw new IOException("Model size/storage limit");out.write(b,0,n);copied+=n;progress.update(name,done+copied,total);}}
     finally{out.getFD().sync();}
    }
    if(copied!=size)throw new IOException("Incomplete download; retry to continue");
    progress.update("verify",done+copied,total);if(!valid(tmp,e,stop)){Files.deleteIfExists(tmp.toPath());throw new IOException("Hash mismatch: "+name);}
    Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);
   }finally{c.disconnect();}done+=size;
  }
  cancel(stop);if(mnn)NativeModelImport.writeRuntimeConfig(stage,vision);Files.move(stage.toPath(),root.toPath(),StandardCopyOption.ATOMIC_MOVE);progress.update("เสร็จ",total,total);
 }
}
