package sbr.recruitlens.v10;

import sbr.recruitlens.v06.PageStore;
import sbr.recruitlens.v06.PagePipeline;
import sbr.recruitlens.v07.PdfImportStore;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** One trusted background worker per private workspace. No network or hiring decisions. */
public final class LocalWorkflow {
 public interface Document extends PagePipeline.Reader, AutoCloseable { int pages() throws Exception; void close() throws Exception; }
 public interface Parser { Document open(Path pdf) throws Exception; }
 public static final class Job {
  public final String id, scope, hash, config; public final int pages;
  private Job(String id,String scope,String hash,String config,int pages){this.id=id;this.scope=scope;this.hash=hash;this.config=config;this.pages=pages;}
 }
 public static final class Status {
  public final int completed,total; public final boolean complete;
  Status(int c,int t){completed=c;total=t;complete=c==t;}
 }
 private final Path root,jobs,cache,evidence; private final PdfImportStore imports; private final Parser parser;
 public LocalWorkflow(Path privateRoot,Parser parser)throws IOException{
  this.root=Objects.requireNonNull(privateRoot).toAbsolutePath();this.parser=Objects.requireNonNull(parser);
  jobs=root.resolve("jobs");cache=root.resolve("pdf");evidence=root.resolve("evidence");
  Files.createDirectories(jobs);Files.createDirectories(evidence);imports=new PdfImportStore(cache);
 }
 /** Scope is an opaque identifier issued by the trusted candidate repository, not a name. Config is a digest of extraction settings. */
 public synchronized Job enqueue(String scope,String config,InputStream input,long length,BooleanSupplier stop,PdfImportStore.Progress progress)throws Exception{
  token(scope);hex(config);Objects.requireNonNull(stop);
  PdfImportStore.Result file=imports.copy(input,length,stop::getAsBoolean,progress);
  if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");
  int pages;try(Document doc=parser.open(file.path)){pages=doc.pages();}
  if(pages<1||pages>PageStore.MAX_PAGES)throw new IOException("Page count out of bounds");
  String id=digest(scope+"\n"+file.sha256+"\n"+config+"\n"+pages);
  if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");
  Job j=new Job(id,scope,file.sha256,config,pages);Path dest=jobs.resolve(id+".job");
  if(Files.exists(dest,LinkOption.NOFOLLOW_LINKS)){load(scope,id);return j;}
  Path tmp=Files.createTempFile(jobs,"job-",".part");
  try{try(FileOutputStream out=new FileOutputStream(tmp.toFile())){out.write((scope+"\n"+file.sha256+"\n"+config+"\n"+pages+"\n").getBytes(StandardCharsets.UTF_8));out.getFD().sync();}Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE);}finally{Files.deleteIfExists(tmp);}
  return j;
 }
 public synchronized Job load(String scope,String id)throws IOException{
  token(scope);hex(id);Path p=jobs.resolve(id+".job");
  if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>512)throw new IOException("Job unavailable");
  List<String> lines=Files.readAllLines(p,StandardCharsets.UTF_8);
  if(lines.size()!=4||!scope.equals(lines.get(0)))throw new IOException("Job unavailable");
  String hash=lines.get(1),config=lines.get(2);int pages;
  try{hex(hash);hex(config);pages=Integer.parseInt(lines.get(3));}catch(IllegalArgumentException e){throw new IOException("Invalid job metadata");}
  if(pages<1||pages>PageStore.MAX_PAGES||!id.equals(digest(scope+"\n"+hash+"\n"+config+"\n"+pages)))throw new IOException("Invalid job metadata");
  return new Job(id,scope,hash,config,pages);
 }
 public synchronized Status status(String scope,String id)throws IOException{Job j=load(scope,id);return status(j);}
 private Status status(Job j)throws IOException{return new Status(new PageStore(evidence,j.id,j.pages).completed(),j.pages);}
 /** Resume extraction; verify cached bytes before opening parser. Exceptions leave committed pages intact. */
 public synchronized Status run(String scope,String id,BooleanSupplier stop)throws Exception{
  Job j=load(scope,id);Objects.requireNonNull(stop);if(stop.getAsBoolean())return status(j);
  Path p=cache.resolve(j.hash+".pdf");
  if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>PdfImportStore.LIMIT||!j.hash.equals(fileDigest(p,stop)))throw new IOException("Cached PDF integrity failure");
  PageStore store=new PageStore(evidence,j.id,j.pages);
  if(store.completed()==j.pages||stop.getAsBoolean())return status(j);
  try(Document doc=parser.open(p)){if(doc.pages()!=j.pages)throw new IOException("PDF page count changed");PagePipeline.run(j.pages,store,doc,stop);}
  return status(j);
 }
 public synchronized Path verifiedPdf(String scope,String id,BooleanSupplier stop)throws IOException{Job j=load(scope,id);Path p=cache.resolve(j.hash+".pdf");if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>PdfImportStore.LIMIT||!j.hash.equals(fileDigest(p,stop)))throw new IOException("Cached PDF integrity failure");return p;}
 /** Read only one page; host must enforce operator permissions before calling. */
 public synchronized String readPage(String scope,String id,int page)throws IOException{Job j=load(scope,id);return new PageStore(evidence,j.id,j.pages).read(page);}
 /** Safe only on startup with no other process/worker writing to this workspace. */
 public synchronized int cleanupInterrupted()throws IOException{
  int n=imports.cleanupInterrupted();try(DirectoryStream<Path> paths=Files.newDirectoryStream(jobs,"job-*.part")){for(Path p:paths)if(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&Files.deleteIfExists(p))n++;}return n;
 }
 private static void token(String s){if(s==null||!s.matches("[A-Za-z0-9_-]{1,64}"))throw new IllegalArgumentException("Invalid scope");}
 private static void hex(String s){if(s==null||!s.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Invalid digest");}
 private static MessageDigest sha(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
 private static String digest(String s){return format(sha().digest(s.getBytes(StandardCharsets.UTF_8)));}
 private static String format(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(Character.forDigit((v>>>4)&15,16)).append(Character.forDigit(v&15,16));return s.toString();}
 private static String fileDigest(Path p,BooleanSupplier stop)throws IOException{MessageDigest d=sha();byte[] b=new byte[1024*1024];try(InputStream in=Files.newInputStream(p)){int n;while((n=in.read(b))!=-1){if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");d.update(b,0,n);}}return format(d.digest());}
}
