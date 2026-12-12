package sbr.recruitlens.v07;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import javax.net.ssl.HttpsURLConnection;
/** Read-only transport. OAuth token supplied by Android authorization layer, never stored. */
public final class GoogleReadClient {
 public interface TokenProvider {String accessToken()throws IOException;}
 public interface Transport {Response get(URL endpoint,String token,String resourceHeader)throws IOException;}
 public interface Response extends Closeable {int status();long length();InputStream body()throws IOException;}
 public static final class HttpFailure extends IOException {public final int status;HttpFailure(int code){super("Google request failed (HTTP "+code+")");status=code;}}
 private final TokenProvider tokens;private final Transport transport;
 public GoogleReadClient(TokenProvider tokens){this(tokens,new HttpsTransport());}
 public GoogleReadClient(TokenProvider tokens,Transport transport){this.tokens=java.util.Objects.requireNonNull(tokens);this.transport=java.util.Objects.requireNonNull(transport);}
 public PdfImportStore.Result importPdf(GoogleLink link,PdfImportStore store,PdfImportStore.Cancel cancel,PdfImportStore.Progress progress)throws IOException{
  if(link.kind==GoogleLink.Kind.SHEET)throw new IllegalArgumentException("Use Sheets reader");
  if(cancel.cancelled())throw new InterruptedIOException("Import cancelled");
  String path="https://www.googleapis.com/drive/v3/files/"+link.id;
  // Google Docs/Slides explicitly selected for PDF export. File links use blob endpoint only.
  path+=link.kind==GoogleLink.Kind.FILE?"?alt=media&supportsAllDrives=true":"/export?mimeType=application%2Fpdf";
  try(Response r=request(path,link)){check(r);try(InputStream in=r.body()){return store.copy(in,r.length(),cancel,progress);}}
 }
 public String sheetJson(GoogleLink link,SheetRange range)throws IOException{
  if(link.kind!=GoogleLink.Kind.SHEET)throw new IllegalArgumentException("Spreadsheet link required");
  String path="https://sheets.googleapis.com/v4/spreadsheets/"+link.id+"/values/"+URLEncoder.encode(range.a1,"UTF-8").replace("+","%20")+"?majorDimension=ROWS&valueRenderOption=FORMATTED_VALUE";
  try(Response r=request(path,link)){check(r);int max=4*1024*1024;if(r.length()>max)throw new IOException("Sheet response exceeds 4 MiB; select smaller range");try(InputStream in=r.body();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(n>max-out.size())throw new IOException("Sheet response exceeds 4 MiB; select smaller range");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}}
 }
 private Response request(String endpoint,GoogleLink link)throws IOException{String t=tokens.accessToken();if(t==null||t.isEmpty()||t.length()>8192||t.chars().anyMatch(c->c<=32||c>=127))throw new IOException("Authorization required");return transport.get(new URL(endpoint),t,link.resourceKey==null?null:link.id+"/"+link.resourceKey);}
 private static void check(Response r)throws IOException{if(r.status()!=200)throw new HttpFailure(r.status());}
 public static final class HttpsTransport implements Transport {
  public Response get(URL url,String token,String resourceHeader)throws IOException{
   if(!"https".equals(url.getProtocol())||!("www.googleapis.com".equals(url.getHost())||"sheets.googleapis.com".equals(url.getHost()))||url.getPort()!=-1||url.getUserInfo()!=null)throw new IOException("Unexpected API host");
   HttpsURLConnection c=(HttpsURLConnection)url.openConnection();try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setUseCaches(false);c.setRequestMethod("GET");c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept-Encoding","identity");if(resourceHeader!=null)c.setRequestProperty("X-Goog-Drive-Resource-Keys",resourceHeader);int status=c.getResponseCode();
    return new Response(){public int status(){return status;}public long length(){return c.getContentLengthLong();}public InputStream body()throws IOException{return c.getInputStream();}public void close(){c.disconnect();}};
   }catch(IOException|RuntimeException e){c.disconnect();throw e;}
  }
 }
}
