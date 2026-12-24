package sbr.recruitlens.devicetest;
import java.nio.file.*;
public class TestOriginalLink {
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("original-link-test");Path a=dir.resolve("a"),b=dir.resolve("b");
  try{Files.writeString(a,"same original");Files.writeString(b,"same original");
   if(!OriginalLink.replace(a,b)||!Files.isSameFile(a,b))throw new AssertionError("link");
   Files.delete(a);if(!Files.readString(b).equals("same original"))throw new AssertionError("independent deletion");
   if(OriginalLink.replace(a,b))throw new AssertionError("missing source");
  }finally{Files.deleteIfExists(a);Files.deleteIfExists(b);Files.delete(dir);}
 }
}
