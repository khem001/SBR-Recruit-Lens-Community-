import sbr.recruitlens.v06.LibraryArchive;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
public class TestLibraryArchive {
 static void check(boolean v){if(!v)throw new AssertionError("library backup");}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("library-test"),stage=Files.createTempDirectory("library-restore");
  try{
   String id="0123456789abcdef0123456789abcdef",name="batches/"+id+"/reports/0.txt";
   Files.createDirectories(root.resolve(name).getParent());Files.write(root.resolve(name),new byte[]{1,2,3});
   Files.createDirectories(root.resolve("response-inbox"));Files.write(root.resolve("response-inbox/private"),new byte[]{4});
   Map<String,byte[]> meta=new LinkedHashMap<>();meta.put("catalog.properties",new byte[]{5});meta.put("selection.properties",new byte[]{6});
   ByteArrayOutputStream out=new ByteArrayOutputStream();LibraryArchive.write(root,meta,out,()->false);
   byte[] archive=out.toByteArray();check(LibraryArchive.verify(new ByteArrayInputStream(archive),stage,()->false)==3);
   check(Arrays.equals(Files.readAllBytes(stage.resolve(name)),new byte[]{1,2,3}));check(!Files.exists(stage.resolve("response-inbox")));
   ByteArrayOutputStream bad=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(bad)){zip.putNextEntry(new ZipEntry("batches/"+id+"/../../escape"));zip.write(1);zip.closeEntry();}
   try{LibraryArchive.verify(new ByteArrayInputStream(bad.toByteArray()),null,()->false);throw new AssertionError("unsafe path");}catch(IOException expected){}
   try{LibraryArchive.verify(new ByteArrayInputStream(Arrays.copyOf(archive,archive.length/2)),null,()->false);throw new AssertionError("truncated backup");}catch(IOException expected){}
  }finally{for(Path p:new Path[]{root,stage})try(java.util.stream.Stream<Path> paths=Files.walk(p)){for(Path f:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.delete(f);}}
  System.out.println("Library archive PASS");
 }
}
