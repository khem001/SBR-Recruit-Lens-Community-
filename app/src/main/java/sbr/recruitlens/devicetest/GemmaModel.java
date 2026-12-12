package sbr.recruitlens.devicetest;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;

/** Single public pinned artifact; streamed to disk, no user data uploaded. */
final class GemmaModel {
 private static final String URL="https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/28299f30ee4d43294517a4ac93abd6163412f07f/gemma-4-E4B-it.litertlm?download=true";
 private static final long SIZE=3659530240L, RESERVE=1024L*1024*1024;
 private static final String SHA="0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0";
 static File file(File root){return new File(root,"gemma-4-E4B-it.litertlm");}
 static File partial(File root){return new File(root,"gemma-4-E4B-it.litertlm.part");}
 static void remove(File root)throws IOException{Files.deleteIfExists(partial(root).toPath());Files.deleteIfExists(file(root).toPath());}
 static void install(File root,AtomicBoolean stop,OfficialModelDownload.Progress progress)throws Exception{
  Files.createDirectories(root.toPath());File dest=file(root),tmp=partial(root);
  if(dest.exists()){
   if(!dest.isFile()||dest.length()!=SIZE)throw new IOException("Gemma file size mismatch; remove and reinstall");
   MessageDigest digest=MessageDigest.getInstance("SHA-256");long done=0;
   try(InputStream in=new FileInputStream(dest)){byte[] b=new byte[1024*1024];int n;while((n=in.read(b))!=-1){OfficialModelDownload.cancel(stop);digest.update(b,0,n);done+=n;progress.update("verify",done,SIZE);}}
   if(!SHA.equals(OfficialModelDownload.hex(digest.digest())))throw new IOException("Gemma SHA-256 mismatch; remove and reinstall");return;
  }
  Files.deleteIfExists(tmp.toPath());if(root.getUsableSpace()<SIZE+RESERVE)throw new IOException("Insufficient disk space for Gemma");
  OfficialModelDownload.cancel(stop);
  HttpsURLConnection c=OfficialModelDownload.connect(URL);
  MessageDigest digest=MessageDigest.getInstance("SHA-256");long done=0;
  try{
   try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
    byte[] b=new byte[1024*1024];int n;while((n=in.read(b))!=-1){OfficialModelDownload.cancel(stop);if(n>SIZE-done||root.getUsableSpace()<RESERVE+n)throw new IOException("Gemma size/storage limit");out.write(b,0,n);digest.update(b,0,n);done+=n;progress.update("download",done,SIZE);}out.getFD().sync();
   }
   if(done!=SIZE||!SHA.equals(OfficialModelDownload.hex(digest.digest())))throw new IOException("Gemma SHA-256 mismatch");
   OfficialModelDownload.cancel(stop);Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);
  }finally{c.disconnect();Files.deleteIfExists(tmp.toPath());}
 }
}
