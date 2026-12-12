import sbr.recruitlens.v06.DriveAttachmentLinks;
import java.util.*;
public class TestDriveAttachmentLinks {
 static void check(boolean yes){if(!yes)throw new AssertionError("Drive attachment policy");}
 public static void main(String[] args){
  String a="abcdefghijk12345",b="zyxwvutsrq98765";
  check(DriveAttachmentLinks.ids("https://drive.google.com/file/d/"+a+"/view, https://drive.google.com/open?id="+b).equals(Arrays.asList(a,b)));
  check(DriveAttachmentLinks.ids("https://drive.google.com/file/d/"+a+"/view https://drive.google.com/uc?id="+a).size()==1);
  check(DriveAttachmentLinks.ids("https://drive.google.com.evil.test/file/d/"+a+"/view https://drive.google.com@evil.test/open?id="+b+" https://drive.google.com:8443/open?id="+a).isEmpty());
  check(DriveAttachmentLinks.ids("https://drive.google.com/drive/folders/"+a+" https://drive.google.com/open?id="+a+"&id="+b).isEmpty());
  check(DriveAttachmentLinks.uniqueHeader(Arrays.asList("Name","Resume","Portfolio")," resume ")==1);
  check(DriveAttachmentLinks.uniqueHeader(Arrays.asList("Resume","resume"),"Resume")==-1);
  check(DriveAttachmentLinks.uniqueHeader(Arrays.asList("Name"),"")==-1);
  System.out.println("Drive attachment policy PASS");
 }
}
