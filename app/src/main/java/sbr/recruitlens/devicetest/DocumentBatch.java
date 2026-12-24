package sbr.recruitlens.devicetest;

import android.content.ContentResolver;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import sbr.recruitlens.v06.*;

/** Mixed-format private queue. Existing PDF/image jobs remain readable through their original paths. */
final class DocumentBatch {
 static final String JOB="document-batch-v1";
 private static final long MAX_TOTAL=2L*1024*1024*1024;
 private static final int MAX_FILES=200;
 interface Progress {void update(int done,int total);}
 static final class Item{
  final int index,pages;final String kind,name,sha;
  Item(int i,int p,String k,String n,String h){index=i;pages=p;kind=k;name=n;sha=h;}
 }
 static final class Location{
  final Item item;final int page;
  Location(Item i,int p){item=i;page=p;}
 }
 static final class RunResult{
  final int done,failed;final String message;
  RunResult(int d,int f,String m){done=d;failed=f;message=m;}
 }
 final Path dir;final List<Item> items;final int count;final String config;
 private DocumentBatch(Path d,List<Item> i,int c,String cfg){dir=d;items=i;count=c;config=cfg;}
 private static void check(BooleanSupplier stop)throws InterruptedIOException{if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");}
 private static Path path(Path dir,int i){return dir.resolve(String.format(Locale.ROOT,"%04d.data",i));}
 private static String name(ContentResolver r,Uri u,int i){
  String n=null;try(Cursor c=r.query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())n=c.getString(0);}catch(RuntimeException ignored){}
  if(n==null||n.trim().isEmpty())n="Document "+(i+1);
  n=n.replaceAll("[\\p{Cntrl}]"," ").trim();return n.substring(0,Math.min(180,n.length()));
 }
 private static String hash(MessageDigest d){StringBuilder s=new StringBuilder();for(byte v:d.digest())s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();}
 private static String classify(File f,String name,String mime)throws Exception{
  byte[] h=new byte[64];int n=0;try(InputStream in=new FileInputStream(f)){while(n<h.length){int k=in.read(h,n,h.length-n);if(k<0)break;n+=k;}}
  ImageImportPolicy.Kind k=ImageImportPolicy.detect(h,n);
  if(k==ImageImportPolicy.Kind.PDF)return "PDF";
  if(ImageImportPolicy.image(k)){if(Build.VERSION.SDK_INT<28)throw new IOException("Image import requires Android 9+");return "IMAGE";}
  String lower=name.toLowerCase(Locale.ROOT);
  if(n>=4&&h[0]=='P'&&h[1]=='K'&&((h[2]==3&&h[3]==4)||(h[2]==5&&h[3]==6))){
   try{return OfficeText.detectZip(f).name();}
   catch(IOException notOffice){if(lower.endsWith(".zip")||"application/zip".equals(mime)||"application/x-zip-compressed".equals(mime))return "ZIP";throw notOffice;}
  }
  if("text/html".equals(mime)||"application/xhtml+xml".equals(mime))return "HTML";
  if(lower.endsWith(".csv")||"text/csv".equals(mime))return "CSV";
  if(lower.endsWith(".txt")||"text/plain".equals(mime))return "TXT";
  throw new IOException("Unsupported file type: "+name);
 }
 private static boolean kindOK(String k){return Arrays.asList("PDF","IMAGE","DOCX","PPTX","XLSX","TXT","CSV","HTML").contains(k);}
 private static int pages(File f,String kind)throws IOException{
  if(!"PDF".equals(kind))return 1;
  try(PdfPageOcr pdf=new PdfPageOcr(f)){return pdf.pages();}
 }
 private static final class Stage{
  final Path dir;final BooleanSupplier stop;final List<String> manifest=new ArrayList<>();
  long total;int units,index,archives;
  Stage(Path d,String cfg,BooleanSupplier s){dir=d;stop=s;manifest.add(cfg);}
  static final class Copy{
   final long bytes;final String sha;Copy(long b,String h){bytes=b;sha=h;}
  }
  Copy copy(InputStream in,Path dest)throws Exception{
   byte[] b=new byte[65536];MessageDigest md=MessageDigest.getInstance("SHA-256");long bytes=0;
   try(FileOutputStream out=new FileOutputStream(dest.toFile())){
    int n;while((n=in.read(b))!=-1){check(stop);if(n>MAX_TOTAL-total)throw new IOException("Stored originals and expanded archive data exceed 2 GiB");if(dest.getParent().toFile().getUsableSpace()<512L*1024*1024+n)throw new IOException("Not enough free storage; reserve 512 MiB");total+=n;bytes+=n;out.write(b,0,n);md.update(b,0,n);}out.getFD().sync();
   }
   if(bytes==0)throw new IOException("Empty file");return new Copy(bytes,hash(md));
  }
  void add(Path file,Copy data,String name,String kind)throws Exception{
   if(index>=MAX_FILES)throw new IOException("Batch exceeds 200 files");
   if(!kindOK(kind))throw new IOException("Unsupported file: "+name);
   if(!"PDF".equals(kind)&&data.bytes>ImageImportPolicy.MAX_IMAGE_BYTES)throw new IOException("Non-PDF exceeds 256 MiB: "+name);
   if("HTML".equals(kind)&&data.bytes>LinkImport.MAX_HTML)throw new IOException("HTML exceeds 4 MiB");
   int p=pages(file.toFile(),kind);if(p<1||p>PageStore.MAX_PAGES-units)throw new IOException("Batch exceeds page budget");units+=p;
   String encoded=Base64.getEncoder().encodeToString(name.getBytes(StandardCharsets.UTF_8));
   manifest.add(kind+"\t"+p+"\t"+data.sha+"\t"+encoded);index++;
  }
  void archive(Path file,String archiveName)throws Exception{
   Path original=dir.resolve(String.format(Locale.ROOT,"archive-%04d.zip",archives++));
   Files.move(file,original,StandardCopyOption.ATOMIC_MOVE);
   int before=index;
   try(ZipFile zip=new ZipFile(original.toFile())){
    if(zip.size()>OfficeText.MAX_ENTRIES)throw new IOException("Too many ZIP entries");
    Set<String> names=new HashSet<>();Enumeration<? extends ZipEntry> entries=zip.entries();
    while(entries.hasMoreElements()){
     check(stop);ZipEntry e=entries.nextElement();String entry=e.getName();
     if(!names.add(entry))throw new IOException("Duplicate ZIP entry");
     if(entry.startsWith("/")||entry.contains("\\")||entry.contains(":")||Arrays.asList(entry.split("/")).contains(".."))throw new IOException("Unsafe ZIP path");
     if(e.isDirectory())continue;
     if(index>=MAX_FILES||e.getSize()>MAX_TOTAL-total)throw new IOException("ZIP exceeds import budget");
     // Entry names are display labels only: files are stored under private numbered names.
     String child=entry.substring(entry.lastIndexOf('/')+1).replaceAll("[\\p{Cntrl}]"," ");
     if(child.isEmpty())throw new IOException("Invalid ZIP entry");
     String label=archiveName+" / "+child;label=label.substring(0,Math.min(label.length(),240));
     Path target=path(dir,index);Copy data;try(InputStream in=zip.getInputStream(e)){data=copy(in,target);}
     String kind=classify(target.toFile(),child,null);
     if("ZIP".equals(kind))throw new IOException("Nested ZIP archives are not supported");
     add(target,data,label,kind);
    }
   }
   if(index==before)throw new IOException("ZIP has no supported files");
  }
 }
 static DocumentBatch install(File root,ContentResolver resolver,List<Uri> uris,String config,BooleanSupplier stop,Progress progress)throws Exception{
  if(uris.isEmpty()||uris.size()>MAX_FILES||!config.matches("[a-f0-9]{64}"))throw new IOException("Invalid file count or configuration");
  Files.createDirectories(root.toPath());Path dest=root.toPath().resolve("documents");
  erase(dest);try(DirectoryStream<Path> old=Files.newDirectoryStream(root.toPath(),"docs-stage-*")){for(Path p:old)erase(p);}
  Path stage=Files.createTempDirectory(root.toPath(),"docs-stage-");boolean published=false;
  try{
   Stage st=new Stage(stage,config,stop);int selected=0;
   for(Uri uri:uris){
    check(stop);if(st.index>=MAX_FILES)throw new IOException("Batch exceeds 200 files");
    String name=name(resolver,uri,selected);Path file=path(stage,st.index);Stage.Copy data;
    try(InputStream in=ImageBatch.open(resolver,uri)){data=st.copy(in,file);}
    String kind=classify(file.toFile(),name,resolver.getType(uri));
    if("ZIP".equals(kind))st.archive(file,name);else st.add(file,data,name,kind);
    progress.update(++selected,uris.size());
   }
   check(stop);Files.write(stage.resolve("manifest"),st.manifest,StandardCharsets.UTF_8);Files.move(stage,dest,StandardCopyOption.ATOMIC_MOVE);published=true;
   return load(root);
  }finally{if(!published)erase(stage);}
 }
 static DocumentBatch installStream(File root,InputStream in,String name,String mime,String config,BooleanSupplier stop)throws Exception{
  if(!config.matches("[a-f0-9]{64}"))throw new IOException("Invalid configuration");
  Files.createDirectories(root.toPath());Path dest=root.toPath().resolve("documents");
  erase(dest);try(DirectoryStream<Path> old=Files.newDirectoryStream(root.toPath(),"docs-stage-*")){for(Path p:old)erase(p);}
  Path stage=Files.createTempDirectory(root.toPath(),"docs-stage-");boolean published=false;
  try{
   Stage st=new Stage(stage,config,stop);Path file=path(stage,0);
   Stage.Copy data=st.copy(in,file);String kind=classify(file.toFile(),name,mime);
   if("ZIP".equals(kind))st.archive(file,name);else st.add(file,data,name,kind);
   check(stop);Files.write(stage.resolve("manifest"),st.manifest,StandardCharsets.UTF_8);Files.move(stage,dest,StandardCopyOption.ATOMIC_MOVE);published=true;return load(root);
  }finally{if(!published)erase(stage);}
 }
 static DocumentBatch load(File root)throws IOException{
  Path dir=root.toPath().resolve("documents"),manifest=dir.resolve("manifest");
  if(!Files.isRegularFile(manifest,LinkOption.NOFOLLOW_LINKS)||Files.size(manifest)>256*1024)throw new IOException("Invalid document manifest");
  List<String> lines=Files.readAllLines(manifest,StandardCharsets.UTF_8);
  if(lines.size()<2||lines.size()>MAX_FILES+1||!lines.get(0).matches("[a-f0-9]{64}"))throw new IOException("Invalid document manifest");
  List<Item> items=new ArrayList<>();int total=0;
  for(int i=1;i<lines.size();i++){
   String[] s=lines.get(i).split("\t",-1);if(s.length!=4||!kindOK(s[0])||!s[2].matches("[a-f0-9]{64}"))throw new IOException("Invalid document entry");
   int pages;String name;try{pages=Integer.parseInt(s[1]);name=new String(Base64.getDecoder().decode(s[3]),StandardCharsets.UTF_8);}catch(IllegalArgumentException e){throw new IOException("Invalid document entry",e);}
   if(pages<1||pages>PageStore.MAX_PAGES-total||(!"PDF".equals(s[0])&&pages!=1))throw new IOException("Invalid page count");
   items.add(new Item(i-1,pages,s[0],name,s[2]));total+=pages;
  }
  return new DocumentBatch(dir,Collections.unmodifiableList(items),total,lines.get(0));
 }
 private static void erase(Path path)throws IOException{
  if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))return;if(Files.isSymbolicLink(path))throw new IOException("Unexpected symbolic link");
  if(Files.isDirectory(path)){try(DirectoryStream<Path> entries=Files.newDirectoryStream(path)){for(Path c:entries)erase(c);}}Files.delete(path);
 }
 private PageStore store(Item item)throws IOException{
  String id=String.format(Locale.ROOT,"%064x",item.index+1);return new PageStore(dir.resolve("evidence"),id,item.pages);
 }
 int completed()throws IOException{int n=0;for(Item i:items)n+=store(i).completed();return n;}
 Location locate(int index)throws IOException{
  if(index<0||index>=count)throw new IOException("Page out of range");int n=index;
  for(Item i:items){if(n<i.pages)return new Location(i,n);n-=i.pages;}throw new IOException("Invalid page");
 }
 String read(int index)throws IOException{Location l=locate(index);return store(l.item).read(l.page);}
 String label(int index)throws IOException{Location l=locate(index);return l.item.name+" · "+l.item.kind+(l.item.pages>1?" · หน้า "+(l.page+1)+"/"+l.item.pages:"");}
 private File file(Item item)throws IOException{
  Path p=path(dir,item.index);if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>MAX_TOTAL)throw new IOException("Original missing");return p.toFile();
 }
 private File verified(Item i,BooleanSupplier stop)throws Exception{
  File file=file(i);MessageDigest md=MessageDigest.getInstance("SHA-256");byte[] b=new byte[65536];
  try(InputStream in=new FileInputStream(file)){int n;while((n=in.read(b))!=-1){check(stop);md.update(b,0,n);}}
  if(!hash(md).equals(i.sha))throw new IOException("Original integrity check failed");return file;
 }
 void verifyOriginals(BooleanSupplier stop)throws Exception{for(Item item:items)verified(item,stop);}
 /** Optional same-filesystem hard links preserve independent paths and deletion semantics. */
 void compactOriginals(File root,BooleanSupplier stop)throws Exception{
  try(WorkspaceStore db=new WorkspaceStore(root)){
   for(WorkspaceStore.Entry entry:db.unindexed()){check(stop);try{db.index(entry.id,load(WorkspaceStore.directory(root,entry.id)));}catch(IOException ignored){}}
   for(Item target:items){check(stop);boolean linked=false;
    for(WorkspaceStore.Entry entry:db.matching(identity(target))){check(stop);DocumentBatch other;try{other=load(WorkspaceStore.directory(root,entry.id));}catch(IOException ex){continue;}
     for(Item source:other.items){if(!identity(target).equals(other.identity(source)))continue;
      Path dest=path(dir,target.index),src=path(other.dir,source.index);if(dest.equals(src))continue;
      try{if(Files.isSameFile(dest,src)){linked=true;break;}other.verified(source,stop);verified(target,stop);check(stop);
       if(OriginalLink.replace(src,dest)){linked=true;break;}
      }catch(InterruptedIOException ex){throw ex;}catch(Exception ex){/* Keep independent original if linking is unavailable. */}
     }
     if(linked)break;
    }
   }
  }
 }
 String identity(Item item){return config+":"+item.kind+":"+item.sha+":"+item.pages;}
 /** Reuse only verified originals and identical OCR configuration. Each target page remains independently durable. */
 void reuseCompleted(File root,BooleanSupplier stop)throws Exception{
  if(completed()==count)return;
  Map<String,Item> pending=new HashMap<>();for(Item item:items)if(store(item).completed()!=item.pages)pending.put(item.kind+":"+item.sha+":"+item.pages,item);
  List<WorkspaceStore.Entry> rows;try(WorkspaceStore db=new WorkspaceStore(root)){for(WorkspaceStore.Entry entry:db.unindexed()){check(stop);try{db.index(entry.id,load(WorkspaceStore.directory(root,entry.id)));}catch(IOException ignored){}}Map<String,WorkspaceStore.Entry> matches=new LinkedHashMap<>();for(Item item:pending.values())for(WorkspaceStore.Entry entry:db.matching(identity(item)))matches.put(entry.id,entry);rows=new ArrayList<>(matches.values());}
  for(WorkspaceStore.Entry entry:rows){
   check(stop);if(pending.isEmpty())break;if(!JOB.equals(entry.job))continue;
   DocumentBatch other;try{other=load(WorkspaceStore.directory(root,entry.id));}catch(IOException ex){continue;}
   if(dir.equals(other.dir)||!config.equals(other.config))continue;
   for(Item source:other.items){
    check(stop);String key=source.kind+":"+source.sha+":"+source.pages;Item target=pending.get(key);if(target==null)continue;
    try{PageStore from=other.store(source),to=store(target);if(from.completed()!=source.pages)continue;other.verified(source,stop);verified(target,stop);
     for(int i=0;i<target.pages;i++){check(stop);if(!to.done(i))to.commit(i,from.read(i));}
     if(to.completed()==target.pages)pending.remove(key);
    }catch(InterruptedIOException ex){throw ex;}catch(Exception ex){/* Fall back to normal OCR; preserve committed pages. */}
   }
  }
 }
 RunResult run(File lang,boolean forceOcr,boolean quality,BooleanSupplier stop,Progress progress)throws Exception{
  int done=completed(),failed=0;String first="";Map<String,Item> completedByHash=new HashMap<>();
  for(Item item:items){
   if(stop.getAsBoolean())break;PageStore store=store(item);int before=store.completed();String identity=item.kind+":"+item.sha+":"+item.pages;if(before==item.pages){completedByHash.putIfAbsent(identity,item);continue;}
   try{
    File file=verified(item,stop);
    Item duplicate=completedByHash.get(identity);
    if(duplicate!=null){PageStore previous=store(duplicate);for(int i=0;i<item.pages;i++){check(stop);if(!store.done(i))store.commit(i,previous.read(i));}}
    else if(item.kind.equals("PDF")){
     try(PdfPageOcr pdf=new PdfPageOcr(file);OfflineOcr ocr=new OfflineOcr(lang)){
      if(pdf.pages()!=item.pages)throw new IOException("PDF page count changed");
      PagePipeline.run(item.pages,store,new PagePipeline.Reader(){
       public String text(int p){return forceOcr?"":pdf.text(p);}
       public String ocr(int p){return pdf.read(p,ocr,quality);}
       public boolean reviewQuality(){return true;}
       public boolean allowNoReadableText(){return true;}
      },stop);
     }
    }else{
     String record;
     if(item.kind.equals("IMAGE")){
      Bitmap bitmap=ImageBatch.decode28(file,quality);String raw;
      try(OfflineOcr ocr=new OfflineOcr(lang)){raw=ocr.read(bitmap);}finally{bitmap.recycle();}
      if(raw==null)raw="";
      record="OCR\n"+raw;
      if(!TextQuality.hasReadableContent(TextQuality.body(raw,"OCR")))record+="\n\n--- REVIEW ---\nไม่พบข้อความที่อ่านได้ — ใช้ Vision แยกในหน้าวิเคราะห์";
     }else{
      String text="HTML".equals(item.kind)?LinkImport.htmlText(file,stop):OfficeText.read(file,OfficeText.Kind.valueOf(item.kind),stop);
      record="TEXT\n"+text;
      if(text.trim().isEmpty())record+="\n\n--- REVIEW ---\nไม่พบข้อความในเอกสาร";
     }
     check(stop);store.commit(0,record);
    }
   }catch(Exception e){if(stop.getAsBoolean())break;failed++;if(first.isEmpty())first=item.name+" · "+e.getClass().getSimpleName()+": "+Objects.toString(e.getMessage(),"");}
   if(store.completed()==item.pages)completedByHash.putIfAbsent(identity,item);done+=store.completed()-before;progress.update(done,count);
  }
  return new RunResult(completed(),failed,first);
 }
 VisionSource visionSource(Item item,BooleanSupplier stop)throws Exception{
  File f=verified(item,stop);
  if(item.kind.equals("IMAGE"))return VisionSource.image(f);
  if(item.kind.equals("PDF"))return VisionSource.pdf(f);
  throw new IOException("Vision supports PDF and images only");
 }
 Bitmap preview(int index,BooleanSupplier stop)throws Exception{
  Location l=locate(index);File f=verified(l.item,stop);
  if(l.item.kind.equals("IMAGE"))return ImageBatch.decode28(f,true);
  if(!l.item.kind.equals("PDF"))return null;
  ParcelFileDescriptor fd=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
  PdfRenderer renderer;try{renderer=new PdfRenderer(fd);}catch(IOException|RuntimeException e){fd.close();throw e;}
  try(PdfRenderer r=renderer;PdfRenderer.Page page=r.openPage(l.page)){
   int[] size=RenderBudget.size(page.getWidth(),page.getHeight(),true);Bitmap image=Bitmap.createBitmap(size[0],size[1],Bitmap.Config.ARGB_8888);
   try{image.eraseColor(Color.WHITE);Matrix m=new Matrix();m.setScale(size[0]/(float)page.getWidth(),size[1]/(float)page.getHeight());page.render(image,null,m,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);return image;}catch(RuntimeException|Error e){image.recycle();throw e;}
  }
 }
}
