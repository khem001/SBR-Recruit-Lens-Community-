package sbr.recruitlens.devicetest;

import java.io.*;
import java.security.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import okhttp3.*;
import org.json.JSONObject;

/** Authorized binary Drive download. No redirects, cookies, or token persistence. */
final class AuthorizedDriveImport {
 static final class Unsupported extends IOException {Unsupported(){super("Unsupported Drive file");}}
 private static final long MAX=2L*1024*1024*1024;
 private static final OkHttpClient HTTP=new OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
   .retryOnConnectionFailure(false).connectTimeout(10,TimeUnit.SECONDS).readTimeout(45,TimeUnit.SECONDS).callTimeout(15,TimeUnit.MINUTES).build();
 private static HttpUrl.Builder url(String id)throws IOException{
  if(id==null||!id.matches("[A-Za-z0-9_-]{10,160}"))throw new IOException("Invalid file ID");
  return new HttpUrl.Builder().scheme("https").host("www.googleapis.com").addPathSegments("drive/v3/files").addPathSegment(id).addQueryParameter("supportsAllDrives","true");
 }
 private static Request request(HttpUrl url,String token){return new Request.Builder().url(url).header("Authorization","Bearer "+token).header("Accept-Encoding","identity").get().build();}
 private static void check(BooleanSupplier stop)throws IOException{if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");}
 static DocumentBatch download(File dir,File partial,String fileId,String token,String cfg,BooleanSupplier stop)throws Exception{
  check(stop);JSONObject meta;
  try(Response res=HTTP.newCall(request(url(fileId).addQueryParameter("fields","id,name,mimeType,size,md5Checksum,trashed,capabilities(canDownload),version").build(),token)).execute()){
   if(!res.isSuccessful())throw new GoogleResponseSync.HttpFailure(res.code());
   ResponseBody body=res.body();if(body==null)throw new IOException("Empty metadata");
   ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=body.byteStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){check(stop);if(b.size()+n>65536)throw new IOException("Metadata limit");b.write(buf,0,n);}}
   meta=new JSONObject(b.toString("UTF-8"));
  }
  if(meta.optBoolean("trashed"))throw new GoogleResponseSync.HttpFailure(404);
  if(!fileId.equals(meta.optString("id")))throw new IOException("File identity mismatch");
  JSONObject cap=meta.optJSONObject("capabilities");if(cap!=null&&!cap.optBoolean("canDownload",true))throw new GoogleResponseSync.HttpFailure(403);
  String name=meta.optString("name","Document").replaceAll("[\\p{Cntrl}]"," ");name=name.substring(0,Math.min(180,name.length()));
  String mime=meta.optString("mimeType","");
  long size=meta.optLong("size",-1);
  if(size<=0||size>MAX||mime.startsWith("application/vnd.google-apps.")||mime.equals("application/zip")||name.toLowerCase(Locale.ROOT).endsWith(".zip"))throw new Unsupported();
  String expected=meta.optString("md5Checksum","");if(!expected.matches("[a-fA-F0-9]{32}"))throw new Unsupported();
  check(stop);Files.createDirectories(partial.toPath());
  File payload=new File(partial,"payload.part"),identity=new File(partial,"identity.txt");
  String fingerprint=fileId+"\n"+size+"\n"+expected.toLowerCase(Locale.ROOT)+"\n"+meta.optString("version","");
  boolean same=identity.isFile()&&identity.length()<1024&&fingerprint.equals(new String(Files.readAllBytes(identity.toPath()),StandardCharsets.UTF_8));
  if(!same||payload.length()>size){Files.deleteIfExists(payload.toPath());Path tmp=Files.createTempFile(partial.toPath(),"identity-",".tmp");try{Files.write(tmp,fingerprint.getBytes(StandardCharsets.UTF_8));Files.move(tmp,identity.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}}
  long offset=payload.length();
  if(offset<size){
   Request.Builder req=request(url(fileId).addQueryParameter("alt","media").build(),token).newBuilder();
   if(offset>0)req.header("Range","bytes="+offset+"-");
   try(Response res=HTTP.newCall(req.build()).execute()){
    if(res.code()==416){Files.deleteIfExists(payload.toPath());throw new IOException("Invalid resume offset; restart next attempt");}
    if(!res.isSuccessful())throw new GoogleResponseSync.HttpFailure(res.code());
    boolean append=offset>0&&sbr.recruitlens.v06.DownloadRange.canAppend(res.code(),res.header("Content-Range"),offset,size);
    if(!append&&res.code()!=200){Files.deleteIfExists(payload.toPath());throw new IOException("Unexpected resumed range");}
    long written=append?offset:0;
    ResponseBody body=res.body();if(body==null||(body.contentLength()>=0&&body.contentLength()!=size-written))throw new IOException("Unexpected download size");
    try(InputStream in=body.byteStream();FileOutputStream out=new FileOutputStream(payload,append)){
     byte[] buffer=new byte[65536];int n;
     try{while((n=in.read(buffer))!=-1){check(stop);if(n>size-written||partial.getUsableSpace()<1024L*1024*1024+n)throw new IOException("Download size/storage limit");out.write(buffer,0,n);written+=n;}}finally{out.getFD().sync();}
    }
    if(written!=size)throw new IOException("Incomplete download; partial retained");
   }
  }
  check(stop);MessageDigest digest=MessageDigest.getInstance("MD5");
  try(InputStream in=new FileInputStream(payload)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){check(stop);digest.update(b,0,n);}}
  StringBuilder hash=new StringBuilder();for(byte b:digest.digest())hash.append(String.format(Locale.ROOT,"%02x",b&255));
  if(payload.length()!=size||!expected.equalsIgnoreCase(hash.toString())){Files.deleteIfExists(payload.toPath());throw new IOException("Download integrity verification failed");}
  if(partial.getUsableSpace()<size+1024L*1024*1024)throw new IOException("Insufficient storage to publish verified file");
  try(InputStream in=new FileInputStream(payload)){
   DocumentBatch batch=DocumentBatch.installStream(dir,in,name,mime,cfg,stop);
   if(batch.items.size()!=1)throw new IOException("Unexpected imported item count");check(stop);return batch;
  }
 }
}
