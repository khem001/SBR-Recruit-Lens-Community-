package sbr.recruitlens.v06;
import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;
/** Private, per-job page evidence. Job ID must include document hash and extraction configuration hash. Single writer. */
public final class PageStore {
 public static final int MAX_PAGES=2000, MAX_BYTES=2*1024*1024;
 public static final long MAX_DOCUMENT_BYTES=2L*1024*1024*1024;
 private final Path dir; private final int pages;
 public PageStore(Path root,String jobId,int pages) throws IOException {if(jobId==null||!jobId.matches("[a-f0-9]{64}")||pages<1||pages>MAX_PAGES)throw new IllegalArgumentException();this.pages=pages;dir=root.resolve(jobId);Files.createDirectories(dir);}
 private Path path(int page){if(page<0||page>=pages)throw new IllegalArgumentException();return dir.resolve(String.format(java.util.Locale.ROOT,"%04d.txt",page));}
 public boolean done(int page){return Files.isRegularFile(path(page));}
 public String read(int page)throws IOException{Path p=path(page);if(Files.size(p)>MAX_BYTES)throw new IOException("page too large");return new String(Files.readAllBytes(p),StandardCharsets.UTF_8);}
 public void commit(int page,String text)throws IOException{Path p=path(page);if(done(page))return;byte[] bytes=text.getBytes(StandardCharsets.UTF_8);if(bytes.length>MAX_BYTES)throw new IOException("page too large");Path tmp=Files.createTempFile(dir,"page-",".part");try{try(FileOutputStream out=new FileOutputStream(tmp.toFile())){out.write(bytes);out.getFD().sync();}Files.move(tmp,p,StandardCopyOption.ATOMIC_MOVE);}finally{Files.deleteIfExists(tmp);}}
 public int completed(){int n=0;for(int i=0;i<pages;i++)if(done(i))n++;return n;}
 public static void validateDocument(long bytes){if(bytes<1||bytes>MAX_DOCUMENT_BYTES)throw new IllegalArgumentException("invalid document size");}
}
