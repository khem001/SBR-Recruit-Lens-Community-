package sbr.recruitlens.devicetest;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.*;

/** Private model files only. Runtime configuration and readiness flags are regenerated, not trusted. */
final class ModelArchive {
 static final String[] SLOTS={"mnn-model","mnn-model-analysis","mnn-model-vision","trial-glm","trial-qwen35","trial-qwen35_4b"};
 private static final Set<String> FILES=new HashSet<>(Arrays.asList("llm.mnn","llm.mnn.weight","llm_config.json","tokenizer.txt","tokenizer.mtok","embeddings_bf16.bin","embeddings_int4.bin","embeddings_int8.bin","visual.mnn","visual.mnn.weight","README.md"));
 private static final String INDEX="MODEL-SHA256-v1.txt";
 private static final long MAX_FILE=10L*1024*1024*1024,MAX_TOTAL=40L*1024*1024*1024,RESERVE=512L*1024*1024;
 private static boolean vision(String slot){return slot.equals("mnn-model-vision")||slot.equals("trial-glm")||slot.equals("trial-qwen35")||slot.equals("trial-qwen35_4b");}
 private static void check(BooleanSupplier stop)throws IOException{if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");}
 private static String hex(byte[] data){StringBuilder s=new StringBuilder();for(byte b:data)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
 private static String[] validPath(String path)throws IOException{
  String[] pair=path.split("/",-1);
  if(pair.length!=2||!Arrays.asList(SLOTS).contains(pair[0])||!FILES.contains(pair[1]))throw new IOException("Unexpected model archive entry");
  if(!vision(pair[0])&&pair[1].startsWith("visual."))throw new IOException("Unexpected vision file");
  return pair;
 }
 private static void requireComplete(Map<String,Set<String>> slots)throws IOException{
  if(slots.isEmpty())throw new IOException("No model files");
  for(Map.Entry<String,Set<String>> entry:slots.entrySet()){
   Set<String> names=entry.getValue();
   if(!names.containsAll(Arrays.asList("llm.mnn","llm.mnn.weight","llm_config.json"))||(!names.contains("tokenizer.txt")&&!names.contains("tokenizer.mtok"))||(vision(entry.getKey())&&!names.containsAll(Arrays.asList("visual.mnn","visual.mnn.weight"))))throw new IOException("Incomplete model: "+entry.getKey());
  }
 }
 private static long copy(InputStream in,OutputStream out,MessageDigest hash,BooleanSupplier stop,long remaining,File disk)throws Exception{
  long size=0;byte[] buffer=new byte[1024*1024];int n;
  while((n=in.read(buffer))!=-1){check(stop);if(n>MAX_FILE-size||n>remaining-size)throw new IOException("Model archive size limit");if(disk!=null&&disk.getUsableSpace()<RESERVE+n)throw new IOException("Insufficient storage");if(out!=null)out.write(buffer,0,n);hash.update(buffer,0,n);size+=n;}
  if(size==0)throw new IOException("Empty model file");return size;
 }
 static void write(File root,OutputStream stream,BooleanSupplier stop)throws Exception{
  Map<String,Set<String>> slots=new LinkedHashMap<>();List<File> files=new ArrayList<>();List<String> names=new ArrayList<>();
  for(String slot:SLOTS){File dir=new File(root,slot);if(!dir.isDirectory())continue;if(Files.isSymbolicLink(dir.toPath()))throw new IOException("Model link not supported");File[] list=dir.listFiles();if(list==null)throw new IOException("Cannot list model");Arrays.sort(list,Comparator.comparing(File::getName));
   for(File f:list){if(!FILES.contains(f.getName()))continue;if(!f.isFile()||Files.isSymbolicLink(f.toPath()))throw new IOException("Invalid model file");String name=slot+"/"+f.getName();validPath(name);slots.computeIfAbsent(slot,k->new HashSet<>()).add(f.getName());files.add(f);names.add(name);}
  }
  requireComplete(slots);StringBuilder index=new StringBuilder();long total=0;
  try(ZipOutputStream out=new ZipOutputStream(new BufferedOutputStream(stream))){out.setLevel(Deflater.NO_COMPRESSION);
   for(int i=0;i<files.size();i++){check(stop);File f=files.get(i);String name=names.get(i);MessageDigest hash=MessageDigest.getInstance("SHA-256");out.putNextEntry(new ZipEntry(name));long size;try(InputStream in=new FileInputStream(f)){size=copy(in,out,hash,stop,MAX_TOTAL-total,null);}out.closeEntry();total+=size;index.append(hex(hash.digest())).append(' ').append(size).append(' ').append(name).append('\n');}
   out.putNextEntry(new ZipEntry(INDEX));out.write(index.toString().getBytes(StandardCharsets.UTF_8));out.closeEntry();out.finish();
  }
 }
 static Set<String> verify(InputStream stream,File stage,BooleanSupplier stop)throws Exception{
  Map<String,Set<String>> slots=new LinkedHashMap<>();Set<String> paths=new HashSet<>();StringBuilder index=new StringBuilder();long total=0;boolean indexed=false;
  try(ZipInputStream in=new ZipInputStream(new BufferedInputStream(stream))){ZipEntry entry;while((entry=in.getNextEntry())!=null){check(stop);String name=entry.getName();if(indexed||entry.isDirectory()||!paths.add(name))throw new IOException("Duplicate or trailing archive entry");
   if(name.equals(INDEX)){ByteArrayOutputStream text=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(text.size()+n>65536)throw new IOException("Model index too large");text.write(buf,0,n);}if(!index.toString().equals(new String(text.toByteArray(),StandardCharsets.UTF_8)))throw new IOException("SHA-256 verification failed");indexed=true;in.closeEntry();continue;}
   String[] pair=validPath(name);slots.computeIfAbsent(pair[0],k->new HashSet<>()).add(pair[1]);MessageDigest hash=MessageDigest.getInstance("SHA-256");long size;
   if(stage!=null){File dir=new File(stage,pair[0]);Files.createDirectories(dir.toPath());File dest=new File(dir,pair[1]);try(FileOutputStream out=new FileOutputStream(dest)){size=copy(in,out,hash,stop,MAX_TOTAL-total,stage);out.getFD().sync();}}
   else size=copy(in,null,hash,stop,MAX_TOTAL-total,null);
   if(pair[1].endsWith(".json")&&size>1024*1024)throw new IOException("Model configuration too large");
   total+=size;index.append(hex(hash.digest())).append(' ').append(size).append(' ').append(name).append('\n');in.closeEntry();
  }}
  if(!indexed)throw new IOException("Missing SHA-256 index");requireComplete(slots);return new LinkedHashSet<>(slots.keySet());
 }
 static int restore(File root,InputStream stream,BooleanSupplier stop)throws Exception{
  Files.createDirectories(root.toPath());Path stage=Files.createTempDirectory(root.toPath(),"model-restore-");
  try{Set<String> slots=verify(stream,stage.toFile(),stop);
   for(String slot:slots){check(stop);if(new File(root,slot).exists())throw new IOException("Model already exists: "+slot+" — existing files were not changed");NativeModelImport.writeRuntimeConfig(new File(stage.toFile(),slot),vision(slot));}
   check(stop);int installed=0;
   // Each model is published atomically only after every archive entry was verified. Existing models are never replaced.
   for(String slot:slots){Files.move(stage.resolve(slot),root.toPath().resolve(slot),StandardCopyOption.ATOMIC_MOVE);installed++;}
   return installed;
  }finally{try(java.util.stream.Stream<Path> paths=Files.walk(stage)){for(Path p:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(p);}}
 }
}
