package sbr.recruitlens.devicetest;
import java.io.IOException;
import java.nio.file.*;
/** Caller verifies both immutable originals before attempting atomic replacement. */
final class OriginalLink {
 static boolean replace(Path source,Path target)throws IOException{
  if(!Files.isRegularFile(source,LinkOption.NOFOLLOW_LINKS)||!Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS))return false;
  if(Files.isSameFile(source,target))return true;
  Path temp=target.resolveSibling(".link-"+java.util.UUID.randomUUID());
  try{Files.createLink(temp,source);Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);return true;}
  catch(UnsupportedOperationException|IOException ex){return false;}
  finally{Files.deleteIfExists(temp);}
 }
}
