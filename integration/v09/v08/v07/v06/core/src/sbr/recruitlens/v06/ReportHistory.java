package sbr.recruitlens.v06;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
/** Preserve the previous complete report before an atomic replacement. */
public final class ReportHistory {
 private static final int LIMIT=512*1024;
 private ReportHistory(){}
 public static void save(Path folder,int start,String text)throws IOException{
  if(start<0||text==null)throw new IOException("Invalid report");
  byte[] data=text.getBytes(StandardCharsets.UTF_8);
  if(data.length>LIMIT)throw new IOException("Report exceeds storage limit");
  Files.createDirectories(folder);Path current=folder.resolve(start+".txt");
  if(Files.exists(current)){
   if(!Files.isRegularFile(current,LinkOption.NOFOLLOW_LINKS)||Files.size(current)>LIMIT)throw new IOException("Invalid existing report");
   byte[] prior=Files.readAllBytes(current);if(Arrays.equals(prior,data))return;
   Path versions=folder.resolve("history").resolve(Integer.toString(start));Files.createDirectories(versions);
   Path old=versions.resolve(hash(prior)+".txt");
   if(!Files.exists(old))atomic(old,prior);
  }
  atomic(current,data);
 }
 public static List<Path> versions(Path folder,int start)throws IOException{
  Path dir=folder.resolve("history").resolve(Integer.toString(start));List<Path> out=new ArrayList<>();
  if(!Files.isDirectory(dir))return out;
  try(DirectoryStream<Path> files=Files.newDirectoryStream(dir,"*.txt")){for(Path p:files)if(p.getFileName().toString().matches("[a-f0-9]{64}\\.txt")&&Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&Files.size(p)<=LIMIT)out.add(p);}
  out.sort(Comparator.comparingLong((Path p)->p.toFile().lastModified()).reversed());return out;
 }
 private static String hash(byte[] data)throws IOException{
  try{byte[] digest=MessageDigest.getInstance("SHA-256").digest(data);StringBuilder b=new StringBuilder();for(byte v:digest)b.append(String.format(Locale.ROOT,"%02x",v&255));return b.toString();}catch(Exception e){throw new IOException("Cannot hash report",e);}
 }
 private static void atomic(Path target,byte[] data)throws IOException{
  Path tmp=Files.createTempFile(target.getParent(),"report-",".part");
  try{try(FileOutputStream out=new FileOutputStream(tmp.toFile())){out.write(data);out.getFD().sync();}Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}
 }
}
