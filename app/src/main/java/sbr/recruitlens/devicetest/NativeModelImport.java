package sbr.recruitlens.devicetest;
import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
/** Flat, explicitly selected trusted model folder. Import only known filenames, no network. */
final class NativeModelImport {
 private static final Set<String> ALLOWED=new HashSet<>(Arrays.asList("llm.mnn","llm.mnn.weight","llm_config.json","tokenizer.txt","tokenizer.mtok","embeddings_bf16.bin","embeddings_int4.bin","embeddings_int8.bin"));
 private static final long LIMIT=10L*1024*1024*1024,RESERVE=512L*1024*1024;
 static void install(ContentResolver resolver,Uri tree,File root,AtomicBoolean stop)throws Exception{install(resolver,tree,root,stop,false);}
 static void install(ContentResolver resolver,Uri tree,File root,AtomicBoolean stop,boolean vision)throws Exception{
  if(root.exists())throw new IOException("Model already installed; delete model first");File parent=root.getParentFile();Files.createDirectories(parent.toPath());Path tmp=Files.createTempDirectory(parent.toPath(),"mnn-stage-");Set<String> names=new HashSet<>();long total=0;
  try{Uri list=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
   try(Cursor c=resolver.query(list,cols,null,null,null)){if(c==null)throw new IOException("Cannot list selected folder");while(c.moveToNext()){String name=c.getString(1);if(!ALLOWED.contains(name)&&!(vision&&Arrays.asList("visual.mnn","visual.mnn.weight").contains(name)))continue;if(!names.add(name)||DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2)))throw new IOException("Invalid model entry");Uri f=DocumentsContract.buildDocumentUriUsingTree(tree,c.getString(0));try(InputStream in=resolver.openInputStream(f);FileOutputStream out=new FileOutputStream(tmp.resolve(name).toFile())){if(in==null)throw new IOException("Cannot open "+name);byte[] b=new byte[1024*1024];int n;long perFile=0;while((n=in.read(b))!=-1){if(stop.get())throw new InterruptedIOException("Cancelled");if(n>LIMIT-total||tmp.toFile().getUsableSpace()<RESERVE+n)throw new IOException("Model size/storage limit");out.write(b,0,n);total+=n;perFile+=n;if(name.endsWith(".json")&&perFile>1024*1024)throw new IOException("Invalid model config size");}if(perFile==0)throw new IOException("Empty model file");out.getFD().sync();}}}
   if(!names.containsAll(Arrays.asList("llm.mnn","llm.mnn.weight","llm_config.json"))||(!names.contains("tokenizer.txt")&&!names.contains("tokenizer.mtok")))throw new IOException("Incomplete Qwen3 text model folder");
   writeRuntimeConfig(tmp.toFile(),vision);
   if(stop.get())throw new InterruptedIOException("Cancelled");Files.move(tmp,root.toPath(),StandardCopyOption.ATOMIC_MOVE);
  }finally{if(Files.exists(tmp)){try(java.util.stream.Stream<Path> paths=Files.walk(tmp)){for(Path p:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(p);}}}
 }
 static void writeRuntimeConfig(File root)throws IOException{writeRuntimeConfig(root,false);}
 static void writeRuntimeConfig(File root,boolean vision)throws IOException{
  for(String name:new String[]{"llm.mnn","llm.mnn.weight","llm_config.json"}){File f=new File(root,name);if(!f.isFile()||f.length()==0)throw new IOException("Missing or empty model file: "+name);}
  validateKind(root,vision);
  File binary=new File(root,"tokenizer.mtok"),legacy=new File(root,"tokenizer.txt");
  String tokenizer=binary.isFile()&&binary.length()>0?"tokenizer.mtok":legacy.isFile()&&legacy.length()>0?"tokenizer.txt":null;
  if(tokenizer==null)throw new IOException("Missing tokenizer.mtok or tokenizer.txt");
  String config="{\"llm_config\":\"llm_config.json\",\"llm_model\":\"llm.mnn\",\"llm_weight\":\"llm.mnn.weight\",\"tokenizer_file\":\""+tokenizer+"\",\"backend_type\":\"cpu\",\"thread_num\":4,\"precision\":\"normal\",\"memory\":\"low\",\"max_new_tokens\":128,\"reuse_kv\":false,\"sampler_type\":\"greedy\"}";
  if(vision)config=config.substring(0,config.length()-1)+",\"visual_model\":\"visual.mnn\",\"mllm\":{\"backend_type\":\"cpu\",\"thread_num\":4,\"precision\":\"low\",\"memory\":\"low\"}}";
  Path temp=Files.createTempFile(root.toPath(),"runtime-",".part");
  try{Files.write(temp,config.getBytes(StandardCharsets.UTF_8));Files.move(temp,root.toPath().resolve("config.json"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}
 }
 private static void validateKind(File root,boolean vision)throws IOException{
  File spec=new File(root,"llm_config.json");if(spec.length()>1024*1024)throw new IOException("Model config too large");
  try{
   org.json.JSONObject j=new org.json.JSONObject(new String(Files.readAllBytes(spec.toPath()),StandardCharsets.UTF_8));
   if(j.optBoolean("is_visual",false)!=vision||j.optBoolean("is_audio",false))throw new IOException("Model type does not match selected slot");
   if(vision){
    for(String n:new String[]{"visual.mnn","visual.mnn.weight"}){File graph=new File(root,n);if(!graph.isFile()||graph.length()==0)throw new IOException("Missing "+n);}
    if(!"visual.mnn".equals(j.optString("visual_model","visual.mnn")))throw new IOException("Unsupported vision graph filename");
   }
  }catch(org.json.JSONException e){throw new IOException("Invalid model config",e);}
 }
}
