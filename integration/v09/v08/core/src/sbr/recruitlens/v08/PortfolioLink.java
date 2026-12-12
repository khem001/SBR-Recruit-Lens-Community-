package sbr.recruitlens.v08;
import java.net.*;import java.util.Locale;
/** Accept only conventional public HTTPS DNS names; never trust a URL as a file path. */
public final class PortfolioLink {
 public enum Kind { GOOGLE, CANVA, NOTION, WEBSITE }
 public final URI uri; public final String host; public final Kind kind;
 private PortfolioLink(URI u,String h,Kind k){uri=u;host=h;kind=k;}
 public static PortfolioLink parse(String raw){
  if(raw==null||raw.length()>4096||raw.indexOf('\\')>=0)throw new IllegalArgumentException("Invalid URL");
  URI u;try{u=new URI(raw.trim());}catch(URISyntaxException e){throw new IllegalArgumentException("Invalid URL");}
  String h=u.getHost();if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getRawUserInfo()!=null||u.getPort()!=-1&&u.getPort()!=443)throw new IllegalArgumentException("Public HTTPS only");
  h=h.toLowerCase(Locale.ROOT);
  if(h.length()>253||!h.matches("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?")||h.endsWith(".local")||h.endsWith(".internal")||h.endsWith(".localhost")||h.endsWith(".onion")||h.endsWith(".test")||h.endsWith(".invalid")||h.endsWith(".home")||h.endsWith(".lan"))throw new IllegalArgumentException("Public DNS name required");
  if(u.getRawAuthority()==null||!(u.getRawAuthority().equalsIgnoreCase(h)||u.getRawAuthority().equalsIgnoreCase(h+":443")))throw new IllegalArgumentException("Invalid authority");
  Kind k=domain(h,"canva.com")||domain(h,"canva.site")?Kind.CANVA:domain(h,"notion.so")||domain(h,"notion.site")?Kind.NOTION:h.equals("drive.google.com")||h.equals("docs.google.com")?Kind.GOOGLE:Kind.WEBSITE;
  String s=u.toASCIIString();int f=s.indexOf('#');if(f>=0)s=s.substring(0,f);
  return new PortfolioLink(URI.create(s),h,k);
 }
 static boolean domain(String h,String d){return h.equals(d)||h.endsWith("."+d);}
 public PortfolioLink redirect(String target){if(target==null||target.length()>4096)throw new IllegalArgumentException("Invalid redirect");PortfolioLink next=parse(uri.resolve(target).toASCIIString());if(!host.equals(next.host))throw new IllegalArgumentException("Cross-host redirect requires separate approval");return next;}
}
