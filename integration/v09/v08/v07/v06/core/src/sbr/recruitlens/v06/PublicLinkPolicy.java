package sbr.recruitlens.v06;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Explicit public HTTPS GET only. No credentials, local networks, IP literals or nonstandard ports. */
public final class PublicLinkPolicy{
 private PublicLinkPolicy(){}
 public static URI validate(String value)throws Exception{
  if(value==null||value.length()>4096)throw new IllegalArgumentException("Invalid link length");
  URI u=new URI(value.trim());String host=u.getHost();
  if(!"https".equalsIgnoreCase(u.getScheme())||host==null||u.getRawUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443)||u.getFragment()!=null)throw new IllegalArgumentException("Use public HTTPS links without credentials or fragments");
  host=host.toLowerCase(Locale.ROOT);
  if(!host.matches("[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?\\.[a-z][a-z0-9-]*")||host.contains("..")||host.endsWith(".local")||host.endsWith(".localhost")||host.endsWith(".internal")||host.endsWith(".test")||host.endsWith(".invalid")||host.endsWith(".onion"))throw new IllegalArgumentException("Public hostname required");
  return u;
 }
 public static URI normalize(String value)throws Exception{
  URI u=validate(value);String h=u.getHost().toLowerCase(Locale.ROOT),path=u.getPath();
  if(h.equals("drive.google.com")){
   Matcher m=Pattern.compile("^/file/d/([A-Za-z0-9_-]{8,150})(?:/.*)?$").matcher(path);
   if(m.matches())return validate("https://drive.google.com/uc?export=download&id="+m.group(1));
   if(path.startsWith("/drive/")||path.startsWith("/folders/"))throw new IllegalArgumentException("Choose Drive folder files using Android file picker");
  }
  if(h.equals("docs.google.com")){
   Matcher m=Pattern.compile("^/(document|spreadsheets|presentation)/d/([A-Za-z0-9_-]{8,150})(?:/.*)?$").matcher(path);
   if(m.matches()){String type=m.group(1),format=type.equals("document")?"docx":type.equals("spreadsheets")?"xlsx":"pptx";return validate("https://docs.google.com/"+type+"/d/"+m.group(2)+"/export?format="+format);}
  }
  return u;
 }
 public static boolean publicAddress(InetAddress address){
  if(address.isAnyLocalAddress()||address.isLoopbackAddress()||address.isLinkLocalAddress()||address.isSiteLocalAddress()||address.isMulticastAddress())return false;
  byte[] b=address.getAddress();int a=b[0]&255,c=b[1]&255,d=b[2]&255;
  if(b.length==4)return !(a==0||a==10||a==127||a>=224||(a==100&&c>=64&&c<=127)||(a==169&&c==254)||(a==172&&c>=16&&c<=31)||(a==192&&(c==168||(c==0&&(d==0||d==2))||(c==88&&d==99)))||(a==198&&(c==18||c==19||(c==51&&d==100)))||(a==203&&c==0&&d==113));
  // Only global unicast IPv6, excluding special/documentation and tunnel prefixes.
  if(b.length==16)return (a&0xe0)==0x20&&!(a==0x20&&c==0x01&&((d==0)||(d==0x0d&&(b[3]&255)==0xb8)))&&!(a==0x20&&c==0x02);
  return false;
 }
 public static String displayName(URI u){return u.getHost()+"/"+(u.getPath()==null?"":u.getPath().replaceFirst("^/",""));}
}
