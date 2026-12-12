package sbr.recruitlens.v08;
import java.io.*;import java.net.URI;import java.util.*;import sbr.recruitlens.v07.PdfImportStore;
/** Transport contract: no redirects, credentials, cookies or proxy; validated DNS at actual connection. */
public final class WebReader {
 public static final int HTML_LIMIT=4*1024*1024, TEXT_LIMIT=200000, MAX_REDIRECTS=3;
 public interface Transport { Response get(URI uri)throws IOException; }
 public interface Response extends Closeable {int status();String header(String name);long length();InputStream body()throws IOException;}
 public interface TextExtractor {String extract(byte[] bytes,String contentType)throws IOException;}
 public static final class Result {public final String source,text;public final PdfImportStore.Result pdf;Result(String s,String t,PdfImportStore.Result p){source=s;text=t;pdf=p;}}
 private final Transport transport;private final TextExtractor extractor;private final PdfImportStore store;
 public WebReader(Transport t,TextExtractor e,PdfImportStore s){transport=Objects.requireNonNull(t);extractor=Objects.requireNonNull(e);store=Objects.requireNonNull(s);}
 /** Only call from worker after explicit approval of the source host. */
 public Result read(PortfolioLink link,PdfImportStore.Cancel cancel,PdfImportStore.Progress progress)throws IOException{
  if(link.kind==PortfolioLink.Kind.GOOGLE)throw new IOException("Use Google connector");
  if(link.kind==PortfolioLink.Kind.CANVA||link.kind==PortfolioLink.Kind.NOTION)throw new IOException("Use authorized export or manual import");
  for(int i=0;i<=MAX_REDIRECTS;i++){
   check(cancel);
   try(Response r=transport.get(link.uri)){
    int code=r.status();if(code==301||code==302||code==303||code==307||code==308){if(i==MAX_REDIRECTS)throw new IOException("Too many redirects");try{link=link.redirect(r.header("Location"));}catch(IllegalArgumentException e){throw new IOException("Redirect requires review");}continue;}
    if(code!=200)throw new IOException("HTTP "+code);
    String ct=r.header("Content-Type");String type=ct==null?"":ct.split(";",2)[0].trim().toLowerCase(Locale.ROOT);
    String src=link.host+link.uri.getRawPath(); // exclude query tokens
    if(type.equals("application/pdf"))return new Result(src,null,store.copy(r.body(),r.length(),cancel,progress));
    if(!type.equals("text/html")&&!type.equals("text/plain"))throw new IOException("Unsupported media type");
    if(r.length() < -1||r.length()>HTML_LIMIT)throw new IOException("Web document too large");
    ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[32768];InputStream in=r.body();int n;
    while(true){check(cancel);n=in.read(buf);if(n<0)break;if(n>HTML_LIMIT-out.size())throw new IOException("Web document too large");out.write(buf,0,n);}
    if(r.length()>=0&&r.length()!=out.size())throw new IOException("Incomplete response");check(cancel);
    String text=extractor.extract(out.toByteArray(),ct);if(text==null||text.trim().isEmpty())throw new IOException("No readable text; manual import required");if(text.length()>TEXT_LIMIT)throw new IOException("Extracted text exceeds limit");check(cancel);return new Result(src,text,null);
   }
  }throw new IOException("Redirect limit");
 }
 private static void check(PdfImportStore.Cancel c)throws InterruptedIOException{if(c.cancelled())throw new InterruptedIOException("Cancelled");}
}
