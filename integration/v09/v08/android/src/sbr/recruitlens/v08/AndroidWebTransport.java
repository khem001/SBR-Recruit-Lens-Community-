package sbr.recruitlens.v08;
import okhttp3.*;import java.io.*;import java.net.*;import java.util.*;import java.util.concurrent.TimeUnit;
/** Requires OkHttp. The resolver returns only approved actual connection addresses; no redirects/proxy/cookies. */
public final class AndroidWebTransport implements WebReader.Transport {
 private final OkHttpClient client=new OkHttpClient.Builder().proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false).cookieJar(CookieJar.NO_COOKIES).authenticator(okhttp3.Authenticator.NONE).proxyAuthenticator(okhttp3.Authenticator.NONE).retryOnConnectionFailure(false).protocols(Collections.singletonList(Protocol.HTTP_1_1)).dns(host->{List<InetAddress> good=new ArrayList<>();for(InetAddress address:Dns.SYSTEM.lookup(host)){if(address instanceof Inet4Address){if(!PublicAddress.allowed(address))throw new UnknownHostException("Nonpublic IPv4 address");good.add(address);}}if(good.isEmpty())throw new UnknownHostException("No supported public IPv4 address");return good;}).connectTimeout(15,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).callTimeout(30,TimeUnit.MINUTES).build();
 public WebReader.Response get(URI uri)throws IOException {
  PortfolioLink link=PortfolioLink.parse(uri.toASCIIString());if(link.kind!=PortfolioLink.Kind.WEBSITE)throw new IOException("Use dedicated connector");
  Request request=new Request.Builder().url(link.uri.toASCIIString()).header("Accept","text/html,text/plain,application/pdf").header("Accept-Encoding","identity").header("User-Agent","SBR-Recruit-Lens/0.8").get().build();
  okhttp3.Response response=client.newCall(request).execute();ResponseBody body=response.body();if(body==null){response.close();throw new IOException("Missing response body");}
  String encoding=response.header("Content-Encoding");if(encoding!=null&&!encoding.equalsIgnoreCase("identity")){response.close();throw new IOException("Unsupported encoding");}
  return new WebReader.Response(){public int status(){return response.code();}public String header(String n){return response.header(n);}public long length(){return body.contentLength();}public InputStream body(){return body.byteStream();}public void close(){response.close();}};
 }
}
