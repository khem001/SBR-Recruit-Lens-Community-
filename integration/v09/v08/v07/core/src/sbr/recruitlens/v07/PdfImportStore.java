package sbr.recruitlens.v07;
import java.io.*;import java.nio.file.*;import java.security.*;import java.util.Objects;
/** Single writer per private directory. Stream to a temporary file, then publish verified complete bytes. */
public final class PdfImportStore {
 public static final long LIMIT=2L*1024*1024*1024, RESERVE=512L*1024*1024;
 public interface Cancel {boolean cancelled();}
 public interface Progress {void bytes(long copied,long expected);}
 public static final class Result {public final Path path;public final String sha256;public final long bytes;public final boolean duplicate;Result(Path p,String h,long b,boolean d){path=p;sha256=h;bytes=b;duplicate=d;}}
 private final Path dir;private final long limit,reserve;
 public PdfImportStore(Path dir)throws IOException{this(dir,LIMIT,RESERVE);}
 public PdfImportStore(Path dir,long limit,long reserve)throws IOException{if(limit<5||limit>LIMIT||reserve<0)throw new IllegalArgumentException();this.dir=dir.toAbsolutePath();this.limit=limit;this.reserve=reserve;Files.createDirectories(this.dir);}
 /** Caller owns and closes input. expected=-1 if length unknown. */
 public synchronized Result copy(InputStream in,long expected,Cancel cancel,Progress progress)throws IOException{
  Objects.requireNonNull(in);Objects.requireNonNull(cancel);Objects.requireNonNull(progress);
  if(expected < -1||expected>limit)throw new IOException("File exceeds limit or invalid length");
  if(cancel.cancelled())throw new InterruptedIOException("Import cancelled");
  space(Math.max(0,expected));
  Path tmp=Files.createTempFile(dir,"import-",".part");long total=0;MessageDigest md=sha();byte[] buf=new byte[1024*1024];byte[] head=new byte[5];int h=0;
  try{
   try(FileOutputStream out=new FileOutputStream(tmp.toFile())){
    int n;while(true){if(cancel.cancelled())throw new InterruptedIOException("Import cancelled");n=in.read(buf);if(n<0)break;if(n==0)continue;
     if(n>limit-total||(expected>=0&&n>expected-total))throw new IOException("File exceeds declared or allowed size");space(n);
     int take=Math.min(n,5-h);System.arraycopy(buf,0,head,h,take);h+=take;if(h==5&&!java.util.Arrays.equals(head,new byte[]{37,80,68,70,45}))throw new IOException("Expected PDF header");
     out.write(buf,0,n);md.update(buf,0,n);total+=n;progress.bytes(total,expected);
    }
    if(h<5||expected>=0&&expected!=total)throw new IOException("Incomplete PDF");if(cancel.cancelled())throw new InterruptedIOException("Import cancelled");out.getFD().sync();
   }
   String hash=hex(md.digest());Path dest=dir.resolve(hash+".pdf");
   if(Files.exists(dest,LinkOption.NOFOLLOW_LINKS)){if(!Files.isRegularFile(dest,LinkOption.NOFOLLOW_LINKS)||Files.size(dest)!=total||!hash.equals(hashFile(dest,cancel)))throw new IOException("Existing cache entry invalid");return new Result(dest,hash,total,true);}
   if(cancel.cancelled())throw new InterruptedIOException("Import cancelled");Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE);return new Result(dest,hash,total,false);
  }finally{Files.deleteIfExists(tmp);}
 }
 public synchronized int cleanupInterrupted()throws IOException{int n=0;try(DirectoryStream<Path> ds=Files.newDirectoryStream(dir,"import-*.part")){for(Path p:ds){if(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&Files.deleteIfExists(p))n++;}}return n;}
 private void space(long need)throws IOException{long free;try{free=dir.toFile().getUsableSpace();}catch(SecurityException e){throw new IOException("Cannot measure private storage",e);}if(free<=0||free<reserve||need>free-reserve)throw new IOException("Insufficient storage");}
 private static MessageDigest sha(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
 private static String hashFile(Path p,Cancel c)throws IOException{MessageDigest d=sha();byte[] b=new byte[1024*1024];try(InputStream in=Files.newInputStream(p)){int n;while((n=in.read(b))!=-1){if(c.cancelled())throw new InterruptedIOException("Import cancelled");d.update(b,0,n);}}return hex(d.digest());}
 private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(Character.forDigit((v>>>4)&15,16)).append(Character.forDigit(v&15,16));return s.toString();}
}
