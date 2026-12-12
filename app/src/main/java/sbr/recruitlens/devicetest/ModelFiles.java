package sbr.recruitlens.devicetest;
import java.io.File;
import java.nio.file.Files;
/** Private model storage accounting, without following symbolic links. */
final class ModelFiles {
 private ModelFiles(){}
 static long bytes(File f){if(f==null||Files.isSymbolicLink(f.toPath()))return 0;if(f.isFile())return Math.max(0,f.length());File[] children=f.listFiles();long total=0;if(children!=null)for(File child:children){long n=bytes(child);if(Long.MAX_VALUE-total<n)return Long.MAX_VALUE;total+=n;}return total;}
}
