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
 static File partial(File root){return new File(root,"gemma-4-E4B-it.litertlm."+SHA+".part");}
 static void remove(File root)throws IOException{Files.deleteIfExists(partial(root).toPath());Files.deleteIfExists(new File(root,"gemma-4-E4B-it.litertlm.part").toPath());Files.deleteIfExists(file(root).toPath());}
 private static boolean verify(File f,AtomicBoolean stop,OfficialModelDownload.Progress progress)throws Exception{
  if(Files.isSymbolicLink(f.toPath())||!f.isFile()||f.length()!=SIZE)return false;
  MessageDigest digest=MessageDigest.getInstance("SHA-256");long done=0;
  try(InputStream in=new FileInputStream(f)){byte[] b=new byte[1024*1024];int n;while((n=in.read(b))!=-1){OfficialModelDownload.cancel(stop);digest.update(b,0,n);done+=n;progress.update("verify",done,SIZE);}}
  return SHA.equals(OfficialModelDownload.hex(digest.digest()));
 }
 static void install(File root,AtomicBoolean stop,OfficialModelDownload.Progress progress)throws Exception{
  Files.createDirectories(root.toPath());File dest=file(root),tmp=partial(root);
  if(dest.exists()){if(!verify(dest,stop,progress))throw new IOException("Gemma file verification failed; remove and reinstall");return;}
  if(Files.isSymbolicLink(tmp.toPath()))throw new IOException("Invalid partial");
  if(tmp.exists()&&(!tmp.isFile()||tmp.length()>SIZE))Files.delete(tmp.toPath());
  if(tmp.isFile()&&tmp.length()==SIZE){
   if(verify(tmp,stop,progress)){OfficialModelDownload.cancel(stop);Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);return;}
   Files.delete(tmp.toPath());
  }
  long offset=tmp.isFile()?tmp.length():0;
  if(root.getUsableSpace()<SIZE-offset+RESERVE)throw new IOException("Insufficient disk space for Gemma");
  OfficialModelDownload.cancel(stop);
  HttpsURLConnection c=OfficialModelDownload.connect(URL,offset);
  try{
   String encoding=c.getHeaderField("Content-Encoding");
   if(encoding!=null&&!encoding.equalsIgnoreCase("identity"))throw new IOException("Unexpected encoding");
   int code=c.getResponseCode();if(code==200){offset=0;Files.deleteIfExists(tmp.toPath());}
   else if(!sbr.recruitlens.v06.DownloadRange.canAppend(code,c.getHeaderField("Content-Range"),offset,SIZE)){Files.deleteIfExists(tmp.toPath());throw new IOException("Invalid range; retry");}
   long len=c.getContentLengthLong();if(len>=0&&len!=SIZE-offset)throw new IOException("Unexpected response length");
   if(root.getUsableSpace()<SIZE-offset+RESERVE)throw new IOException("Insufficient disk space");
   long done=offset;
   try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp,offset>0)){
    try{byte[] b=new byte[1024*1024];int n;while((n=in.read(b))!=-1){OfficialModelDownload.cancel(stop);if(n>SIZE-done||root.getUsableSpace()<RESERVE+n)throw new IOException("Gemma size/storage limit");out.write(b,0,n);done+=n;progress.update("download",done,SIZE);}}
    finally{out.getFD().sync();}
   }
   if(done!=SIZE)throw new IOException("Incomplete download; retry to continue");
   if(!verify(tmp,stop,progress)){Files.deleteIfExists(tmp.toPath());throw new IOException("Gemma SHA-256 mismatch");}
   OfficialModelDownload.cancel(stop);Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);
  }finally{c.disconnect();}
 }
}
