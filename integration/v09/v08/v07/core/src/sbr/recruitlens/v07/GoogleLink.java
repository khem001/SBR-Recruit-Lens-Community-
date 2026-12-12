package sbr.recruitlens.v07;
import java.net.URI;
import java.util.regex.*;
/** Parse an ID only; never use arbitrary pasted URLs as network destinations. */
public final class GoogleLink {
 public enum Kind { FILE, DOC, SLIDES, SHEET }
 public final Kind kind; public final String id; public final String resourceKey;
 private GoogleLink(Kind k,String id,String rk){kind=k;this.id=id;resourceKey=rk;}
 private static final String ID="[A-Za-z0-9_-]{10,200}";
 private static final Pattern DRIVE=Pattern.compile("/file/d/("+ID+")(?:/view|/preview|/edit)?/?");
 private static final Pattern DOC=Pattern.compile("/(document|presentation|spreadsheets)/d/("+ID+")(?:/edit|/view|/preview)?/?");
 public static GoogleLink parse(String input){
  if(input==null||input.length()>4096)throw new IllegalArgumentException("Invalid link");
  URI u; try{u=URI.create(input.trim());}catch(IllegalArgumentException e){throw new IllegalArgumentException("Invalid link");}
  if(!"https".equalsIgnoreCase(u.getScheme())||u.getUserInfo()!=null||u.getPort()!=-1)throw new IllegalArgumentException("HTTPS Google link required");
  String host=u.getHost(), path=u.getRawPath(), query=u.getRawQuery();
  String rk=param(query,"resourcekey");
  if(rk!=null&&!rk.matches("[A-Za-z0-9_-]{1,200}"))throw new IllegalArgumentException("Invalid resource key");
  if("drive.google.com".equalsIgnoreCase(host)){
   Matcher m=DRIVE.matcher(path);if(m.matches())return new GoogleLink(Kind.FILE,m.group(1),rk);
   if("/open".equals(path)||"/uc".equals(path)){String id=param(query,"id");if(id!=null&&id.matches(ID))return new GoogleLink(Kind.FILE,id,rk);}
  }
  if("docs.google.com".equalsIgnoreCase(host)){
   Matcher m=DOC.matcher(path);if(m.matches()){Kind k=m.group(1).equals("document")?Kind.DOC:m.group(1).equals("presentation")?Kind.SLIDES:Kind.SHEET;return new GoogleLink(k,m.group(2),rk);}
  }
  throw new IllegalArgumentException("Unsupported Google link; use a file or spreadsheet link");
 }
 private static String param(String q,String key){String result=null;if(q!=null)for(String p:q.split("&")){int i=p.indexOf('=');if(i>=0&&p.substring(0,i).equalsIgnoreCase(key)){if(result!=null)throw new IllegalArgumentException("Duplicate parameter");result=p.substring(i+1);}}return result;}
}
