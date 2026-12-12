package sbr.recruitlens.v08;
import java.io.*;import java.nio.charset.*;import java.util.Locale;import java.util.regex.*;import org.jsoup.Jsoup;import org.jsoup.nodes.Document;
/** Parses bytes only: no scripts, resources, cookies, embedded browsing or requests. */
public final class StaticTextExtractor implements WebReader.TextExtractor {
 public String extract(byte[] bytes,String contentType)throws IOException{
  Matcher m=Pattern.compile("(?i)(?:^|;)\\s*charset\\s*=\\s*[\"']?([A-Za-z0-9._-]+)").matcher(contentType);String charset=m.find()?m.group(1):null;
  if(charset!=null&&!Charset.isSupported(charset))throw new IOException("Unsupported charset");
  if(contentType.toLowerCase(Locale.ROOT).startsWith("text/plain"))return new String(bytes,charset==null?StandardCharsets.UTF_8:Charset.forName(charset));
  Document doc=Jsoup.parse(new ByteArrayInputStream(bytes),charset,"");doc.select("script,style,noscript,template,iframe,object,embed,svg,form,nav,header,footer,[hidden],[aria-hidden=true]").remove();
  return doc.body()==null?"":doc.body().wholeText().trim();
 }
}
