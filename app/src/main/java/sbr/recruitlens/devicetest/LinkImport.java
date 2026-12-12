package sbr.recruitlens.devicetest;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import okhttp3.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import sbr.recruitlens.v06.PublicLinkPolicy;
import sbr.recruitlens.v06.OfficeText;

/** Opt-in public link retrieval only. No cookies, credentials, scripts or document upload. */
final class LinkImport{
 static final long MAX_HTML=4L*1024*1024,MAX_BYTES=2L*1024*1024*1024;
 interface Progress{void update(long bytes,long total);}
 private static List<InetAddress> dns(String host)throws UnknownHostException{
  List<InetAddress> result=Dns.SYSTEM.lookup(host);
  if(result.isEmpty())throw new UnknownHostException("No address");
  for(InetAddress ip:result)if(!PublicLinkPolicy.publicAddress(ip))throw new UnknownHostException("Non-public address blocked");
  return result;
 }
 private static OkHttpClient client(){
  return new OkHttpClient.Builder().dns(LinkImport::dns).proxy(Proxy.NO_PROXY).cookieJar(CookieJar.NO_COOKIES)
   .authenticator(okhttp3.Authenticator.NONE).proxyAuthenticator(okhttp3.Authenticator.NONE)
   .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
   .connectTimeout(20,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).callTimeout(15,TimeUnit.MINUTES).build();
 }
 private static boolean google(String host){
  return host.equals("drive.google.com")||host.equals("docs.google.com")||host.equals("drive.usercontent.google.com")||host.endsWith(".googleusercontent.com");
 }
 static DocumentBatch fetch(File root,String raw,String config,BooleanSupplier stop,Progress progress)throws Exception{
  URI uri=PublicLinkPolicy.normalize(raw);
  boolean drive=google(uri.getHost().toLowerCase(Locale.ROOT));OkHttpClient http=client();
  try{
   for(int i=0;i<7;i++){
    if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");
    if(drive&&!google(uri.getHost().toLowerCase(Locale.ROOT)))throw new IOException("Drive requires access — choose the file from Android's Drive picker");
    Request req=new Request.Builder().url(uri.toASCIIString()).get().header("Accept-Encoding","identity").header("User-Agent","SBR-Recruit-Lens/1.0").build();
    try(Response response=http.newCall(req).execute()){
     int code=response.code();
     if(code==301||code==302||code==303||code==307||code==308){
      String target=response.header("Location");if(target==null)throw new IOException("Missing redirect");
      uri=PublicLinkPolicy.validate(uri.resolve(target).toString());continue;
     }
     if(code!=200)throw new IOException("HTTP "+code+" — access or download unavailable");
     ResponseBody body=response.body();if(body==null)throw new IOException("Empty response");
     String type=response.header("Content-Type","application/octet-stream").split(";",2)[0].trim().toLowerCase(Locale.ROOT);
     boolean html=type.equals("text/html")||type.equals("application/xhtml+xml");
     if(drive&&html)throw new IOException("Drive returned a webpage instead of a file — choose it using the Drive picker");
     long limit=html?MAX_HTML:MAX_BYTES,expected=body.contentLength();
     if(expected>limit)throw new IOException("Link exceeds import limit");
     String label=PublicLinkPolicy.displayName(uri);
     if(label.length()>240)label=label.substring(0,240);
     // Stream directly into atomic private batch import, not a duplicate download file.
     InputStream in=new FilterInputStream(body.byteStream()){
      long copied;
      private void count(int n)throws IOException{
       if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");
       if(n>0){if(n>limit-copied)throw new IOException("Link exceeds import limit");copied+=n;progress.update(copied,expected);}
       if(n<0&&expected>=0&&copied!=expected)throw new IOException("Incomplete download");
      }
      @Override public int read(byte[] b,int off,int len)throws IOException{int n=super.read(b,off,len);count(n);return n;}
      @Override public int read()throws IOException{int n=super.read();count(n<0?-1:1);return n;}
     };
     return DocumentBatch.installStream(root,in,label,type,config,stop);
    }
   }
   throw new IOException("Too many redirects");
  }finally{http.connectionPool().evictAll();http.dispatcher().executorService().shutdown();}
 }
 static String htmlText(File original,BooleanSupplier stop)throws Exception{
  if(original.length()>MAX_HTML)throw new IOException("HTML exceeds 4 MiB");
  if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");
  // Parse local bytes only; jsoup does not execute JavaScript or retrieve referenced resources.
  Document d=Jsoup.parse(original,null,"");
  d.select("script,style,noscript,template,iframe,svg,canvas,form,nav,footer,header,[hidden],[aria-hidden=true]").remove();
  String title=d.title(),body=d.body()==null?"":d.body().wholeText();
  String text=(title.isEmpty()?"":title+"\n\n")+body.trim();
  if(text.length()>OfficeText.MAX_CHARS)throw new IOException("Website text exceeds extraction budget");
  if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");
  return text;
 }
}
