package sbr.recruitlens.v06;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.*;

/** Portable, bounded library backup. No account tokens, cloud inbox or model weights. */
public final class LibraryArchive {
 private static final long MAX=32L*1024*1024*1024, RESERVE=512L*1024*1024;
 private static final int MAX_ENTRIES=100000, MAX_INDEX=24*1024*1024;
 private static final String INDEX="SBR-LIBRARY-INDEX-v1";
 private LibraryArchive(){}
 private static boolean allowed(String name){
  if(name.length()>1024||name.startsWith("/")||name.contains("\\")||name.indexOf(':')>=0||name.indexOf('\n')>=0||name.indexOf('\r')>=0||name.indexOf('\t')>=0)return false;
  String[] parts=name.split("/",-1);for(String p:parts)if(p.isEmpty()||p.equals(".")||p.equals(".."))return false;
  return name.equals("catalog.properties")||name.equals("selection.properties")||
   (parts.length>=3&&parts[0].equals("batches")&&parts[1].matches("[a-f0-9]{32}"))||
   (parts.length>=2&&parts[0].equals("workflow"))||
   (parts.length>=3&&parts[0].equals("jd-library")&&parts[1].matches("[a-f0-9]{64}"));
 }
 private static void check(BooleanSupplier stop)throws IOException{if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");}
 private static MessageDigest digest()throws IOException{try{return MessageDigest.getInstance("SHA-256");}catch(GeneralSecurityException e){throw new IOException(e);}}
 private static String hex(byte[] bytes){StringBuilder b=new StringBuilder();for(byte v:bytes){b.append(Character.forDigit((v>>>4)&15,16)).append(Character.forDigit(v&15,16));}return b.toString();}
 public static void write(Path root,Map<String,byte[]> metadata,OutputStream output,BooleanSupplier stop)throws IOException{
  TreeMap<String,String> index=new TreeMap<>();long[] total={0};
  try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(output,65536))){
   zip.setLevel(1);
   for(Map.Entry<String,byte[]> e:metadata.entrySet()){
    if(!e.getKey().equals("catalog.properties")&&!e.getKey().equals("selection.properties"))throw new IOException("Invalid metadata");
    add(zip,e.getKey(),new ByteArrayInputStream(e.getValue()),index,total,stop);
   }
   for(String folder:new String[]{"batches","workflow","jd-library"}){
    Path base=root.resolve(folder);if(!Files.exists(base,LinkOption.NOFOLLOW_LINKS))continue;
    if(!Files.isDirectory(base,LinkOption.NOFOLLOW_LINKS))throw new IOException("Invalid library folder");
    try(java.util.stream.Stream<Path> stream=Files.walk(base)){
     for(Path path:(Iterable<Path>)stream::iterator){
      check(stop);if(Files.isSymbolicLink(path))throw new IOException("Unexpected symbolic link");
      if(Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS))continue;
      String name=root.relativize(path).toString().replace(File.separatorChar,'/');
      if(!allowed(name))continue;
      if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Unexpected file");
      try(InputStream in=Files.newInputStream(path)){add(zip,name,in,index,total,stop);}
     }
    }
   }
   check(stop);byte[] manifest=manifest(index);
   zip.putNextEntry(new ZipEntry(INDEX));zip.write(manifest);zip.closeEntry();zip.finish();
  }
 }
 private static void add(ZipOutputStream zip,String name,InputStream in,Map<String,String> index,long[] total,BooleanSupplier stop)throws IOException{
  if(!allowed(name)||index.containsKey(name)||index.size()>=MAX_ENTRIES)throw new IOException("Invalid archive entry");
  zip.putNextEntry(new ZipEntry(name));MessageDigest hash=digest();long size=0;byte[] buf=new byte[65536];int n;
  while((n=in.read(buf))!=-1){check(stop);if(n>MAX-total[0])throw new IOException("Backup size limit");zip.write(buf,0,n);hash.update(buf,0,n);total[0]+=n;size+=n;}
  zip.closeEntry();index.put(name,hex(hash.digest())+"\t"+size);
 }
 private static byte[] manifest(Map<String,String> index)throws IOException{
  StringBuilder b=new StringBuilder(INDEX+"\n");for(Map.Entry<String,String> e:index.entrySet()){b.append(e.getValue()).append('\t').append(e.getKey()).append('\n');if(b.length()>MAX_INDEX)throw new IOException("Archive index limit");}
  byte[] data=b.toString().getBytes(StandardCharsets.UTF_8);if(data.length>MAX_INDEX)throw new IOException("Archive index limit");return data;
 }
 /** Read every byte; optionally extract into an empty private staging directory. */
 public static int verify(InputStream input,Path stage,BooleanSupplier stop)throws IOException{
  if(stage!=null){if(!Files.isDirectory(stage,LinkOption.NOFOLLOW_LINKS))throw new IOException("Invalid stage");try(DirectoryStream<Path> ds=Files.newDirectoryStream(stage)){if(ds.iterator().hasNext())throw new IOException("Stage must be empty");}}
  TreeMap<String,String> index=new TreeMap<>();long total=0;boolean finished=false;
  try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(input,65536))){
   ZipEntry entry;byte[] buf=new byte[65536];
   while((entry=zip.getNextEntry())!=null){
    check(stop);String name=entry.getName();if(finished||entry.isDirectory())throw new IOException("Unexpected entry");
    if(INDEX.equals(name)){
     ByteArrayOutputStream out=new ByteArrayOutputStream();int n;while((n=zip.read(buf))!=-1){check(stop);if(n>MAX_INDEX-out.size())throw new IOException("Index limit");out.write(buf,0,n);}
     if(!Arrays.equals(out.toByteArray(),manifest(index)))throw new IOException("Backup hash/index mismatch");finished=true;zip.closeEntry();continue;
    }
    if(!allowed(name)||index.containsKey(name)||index.size()>=MAX_ENTRIES)throw new IOException("Unsafe or duplicate archive entry");
    Path target=stage==null?null:stage.resolve(name).normalize();if(target!=null){if(!target.startsWith(stage))throw new IOException("Unsafe path");Files.createDirectories(target.getParent());}
    MessageDigest hash=digest();long size=0;
    try(OutputStream out=target==null?new OutputStream(){public void write(int b){}public void write(byte[] b,int off,int len){}}:Files.newOutputStream(target,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
     int n;while((n=zip.read(buf))!=-1){check(stop);if(n>MAX-total||(stage!=null&&stage.toFile().getUsableSpace()<RESERVE+n))throw new IOException("Archive size/storage limit");out.write(buf,0,n);hash.update(buf,0,n);total+=n;size+=n;}
    }
    zip.closeEntry();index.put(name,hex(hash.digest())+"\t"+size);
   }
  }
  if(!finished||!index.containsKey("catalog.properties")||!index.containsKey("selection.properties"))throw new IOException("Incomplete library backup");
  return index.size();
 }
}
