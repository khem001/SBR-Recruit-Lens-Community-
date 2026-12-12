package sbr.recruitlens.v08;
import java.net.*;
/** Conservative IPv4-only policy: avoids IPv6 transition, scoped and private destinations. */
public final class PublicAddress {
 private PublicAddress(){}
 public static boolean allowed(InetAddress ip){
  if(!(ip instanceof Inet4Address)||ip.isAnyLocalAddress()||ip.isLoopbackAddress()||ip.isLinkLocalAddress()||ip.isSiteLocalAddress()||ip.isMulticastAddress())return false;
  byte[] x=ip.getAddress();int a=x[0]&255,b=x[1]&255,c=x[2]&255;
  return !(a==0||a==10||a==127||a>=224||a==100&&b>=64&&b<=127||a==169&&b==254||a==172&&b>=16&&b<=31||a==192&&(b==0||b==168||b==88&&c==99)||a==198&&(b==18||b==19||b==51&&c==100)||a==203&&b==0&&c==113);
 }
}
