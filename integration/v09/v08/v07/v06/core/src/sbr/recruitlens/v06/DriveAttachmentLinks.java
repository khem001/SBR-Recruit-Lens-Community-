package sbr.recruitlens.v06;

import java.net.URI;
import java.util.*;
import java.util.regex.*;

/** Accept only explicit Google Drive file links in user-mapped attachment columns. */
public final class DriveAttachmentLinks {
 private static final Pattern ID=Pattern.compile("[A-Za-z0-9_-]{10,160}");
 private static final Pattern LINK=Pattern.compile("https://[^\\s,;<>\"']+");
 private DriveAttachmentLinks(){}
 public static List<String> ids(String cell){
  LinkedHashSet<String> result=new LinkedHashSet<>();
  if(cell==null||cell.length()>32768)return new ArrayList<>();
  Matcher links=LINK.matcher(cell);
  while(links.find()&&result.size()<20){
   try{
    URI u=new URI(links.group());if(!"https".equals(u.getScheme())||!"drive.google.com".equalsIgnoreCase(u.getHost())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))continue;
    String path=u.getPath(),id=null;
    if(path!=null&&path.matches("/file/d/[A-Za-z0-9_-]{10,160}(?:/.*)?"))id=path.split("/")[3];
    else if("/open".equals(path)||"/uc".equals(path)){
     String query=u.getRawQuery();if(query!=null)for(String part:query.split("&"))if(part.startsWith("id=")){if(id!=null){id=null;break;}id=part.substring(3);}
    }
    if(id!=null&&ID.matcher(id).matches())result.add(id);
   }catch(Exception ignored){}
  }
  return new ArrayList<>(result);
 }
 public static int uniqueHeader(List<String> headers,String expected){
  if(expected==null||expected.trim().isEmpty())return -1;
  int index=-1;
  for(int i=0;i<headers.size();i++)if(expected.trim().equalsIgnoreCase(headers.get(i).trim())){if(index>=0)return -1;index=i;}
  return index;
 }
}
