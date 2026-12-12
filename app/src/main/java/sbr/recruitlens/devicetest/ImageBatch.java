package sbr.recruitlens.devicetest;

import android.annotation.TargetApi;
import android.content.ContentResolver;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.Path;
import java.util.*;
import java.util.function.BooleanSupplier;
import sbr.recruitlens.v06.*;

/** One private image batch, immutable originals, atomic per-image OCR evidence. */
final class ImageBatch {
 static final String JOB="image-batch-v1";
 private static final String STORE_ID=String.join("",Collections.nCopies(64,"a"));
 interface Progress {void update(int done,int total);}
 final Path dir;final int count;final String config;
 private ImageBatch(Path dir,int count,String config){this.dir=dir;this.count=count;this.config=config;}
 static InputStream open(ContentResolver resolver,Uri uri)throws IOException{
  InputStream in=resolver.openInputStream(uri);if(in==null)throw new IOException("Cannot open selected file");return in;
 }
 static ImageImportPolicy.Kind sniff(BufferedInputStream in)throws IOException{
  byte[] b=new byte[ImageImportPolicy.HEADER_BYTES];in.mark(b.length);int n=0;
  while(n<b.length){int read=in.read(b,n,b.length-n);if(read<0)break;if(read==0)break;n+=read;}
  in.reset();return ImageImportPolicy.detect(b,n);
 }
 static ImageBatch load(File root)throws IOException{
  Path dir=root.toPath().resolve("images");
  Path manifest=dir.resolve("manifest");if(!Files.isRegularFile(manifest,LinkOption.NOFOLLOW_LINKS)||Files.size(manifest)>512)throw new IOException("Invalid image manifest");
  List<String> m=Files.readAllLines(manifest,StandardCharsets.UTF_8);
  if(m.size()!=2||!m.get(1).matches("[a-f0-9]{64}"))throw new IOException("Invalid image manifest");
  int n;try{n=Integer.parseInt(m.get(0));}catch(NumberFormatException e){throw new IOException("Invalid image count",e);}
  if(n<1||n>ImageImportPolicy.MAX_IMAGES)throw new IOException("Invalid image count");
  return new ImageBatch(dir,n,m.get(1));
 }
 private static String fileName(int index){return String.format(Locale.ROOT,"%04d.img",index);}
 static ImageBatch install(File root,ContentResolver resolver,List<Uri> uris,String config,BooleanSupplier stop,Progress progress)throws Exception{
  if(Build.VERSION.SDK_INT<28)throw new IOException("Image import requires Android 9 or newer");
  if(uris.isEmpty()||uris.size()>ImageImportPolicy.MAX_IMAGES)throw new IOException("Choose 1–200 images");
  if(!config.matches("[a-f0-9]{64}"))throw new IOException("Invalid image configuration");
  Files.createDirectories(root.toPath());Path dest=root.toPath().resolve("images");
  // Existing folder can only be an orphan: caller verifies there is no active job.
  erase(dest);
  try(DirectoryStream<Path> old=Files.newDirectoryStream(root.toPath(),"images-stage-*")){for(Path p:old)erase(p);}
  Path stage=Files.createTempDirectory(root.toPath(),"images-stage-");
  boolean published=false;long total=0;
  try{
   byte[] buf=new byte[65536];int index=0;
   for(Uri uri:uris){
    if(stop.getAsBoolean())throw new InterruptedIOException("Import cancelled");
    long fileBytes=0;
    try(BufferedInputStream in=new BufferedInputStream(open(resolver,uri));FileOutputStream out=new FileOutputStream(stage.resolve(fileName(index)).toFile())){
     if(!ImageImportPolicy.image(sniff(in)))throw new IOException("Unsupported image or mixed PDF/image selection at item "+(index+1));
     int n;while((n=in.read(buf))!=-1){if(stop.getAsBoolean())throw new InterruptedIOException("Import cancelled");total=ImageImportPolicy.addBytes(fileBytes,total,n);fileBytes+=n;out.write(buf,0,n);}
     out.getFD().sync();
    }
    if(fileBytes==0)throw new IOException("Empty image");
    progress.update(++index,uris.size());
   }
   if(stop.getAsBoolean())throw new InterruptedIOException("Import cancelled");
   Files.write(stage.resolve("manifest"),Arrays.asList(Integer.toString(uris.size()),config),StandardCharsets.UTF_8);
   Files.move(stage,dest,StandardCopyOption.ATOMIC_MOVE);published=true;
   return new ImageBatch(dest,uris.size(),config);
  }finally{if(!published)erase(stage);}
 }
 private static void erase(Path path)throws IOException{
  if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))return;
  if(Files.isSymbolicLink(path))throw new IOException("Unexpected symbolic link");
  if(Files.isDirectory(path)){try(DirectoryStream<Path> children=Files.newDirectoryStream(path)){for(Path c:children)erase(c);}}
  Files.delete(path);
 }
 private PageStore store()throws IOException{return new PageStore(dir.resolve("evidence"),STORE_ID,count);}
 int completed()throws IOException{return store().completed();}
 String read(int index)throws IOException{return store().read(index);}
 private File file(int index)throws IOException{
  if(index<0||index>=count)throw new IOException("Image index out of range");
  Path p=dir.resolve(fileName(index));if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>ImageImportPolicy.MAX_IMAGE_BYTES)throw new IOException("Image missing or invalid");
  return p.toFile();
 }
 @TargetApi(28) static Bitmap decode28(File file,boolean quality)throws IOException{
  Bitmap bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(file),(decoder,info,source)->{
   if(info.isAnimated())throw new IllegalArgumentException("Animated image is not supported");
   String mime=info.getMimeType();
   if(!Arrays.asList("image/png","image/jpeg","image/webp","image/heif","image/heic").contains(mime))throw new IllegalArgumentException("Unsupported image format: "+mime);
   int[] target=ImageImportPolicy.targetSize(info.getSize().getWidth(),info.getSize().getHeight(),quality);
   decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
   decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
   decoder.setTargetSize(target[0],target[1]);
  });
  if((long)bitmap.getWidth()*bitmap.getHeight()>RenderBudget.MAX_PIXELS){bitmap.recycle();throw new IOException("Decoded image exceeds budget");}
  if(bitmap.hasAlpha()||bitmap.getConfig()!=Bitmap.Config.ARGB_8888){
   Bitmap opaque=null;try{opaque=Bitmap.createBitmap(bitmap.getWidth(),bitmap.getHeight(),Bitmap.Config.ARGB_8888);opaque.eraseColor(Color.WHITE);new Canvas(opaque).drawBitmap(bitmap,0,0,null);return opaque;}catch(RuntimeException|Error e){if(opaque!=null)opaque.recycle();throw e;}finally{bitmap.recycle();}
  }
  return bitmap;
 }
 Bitmap preview(int index,boolean quality)throws IOException{
  if(Build.VERSION.SDK_INT<28)throw new IOException("Image import requires Android 9 or newer");
  return decode28(file(index),quality);
 }
 void verifyOriginals(BooleanSupplier stop)throws IOException{for(int i=0;i<count;i++){if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");try(BufferedInputStream in=new BufferedInputStream(new FileInputStream(file(i)))){if(!ImageImportPolicy.image(sniff(in)))throw new IOException("Invalid image original");}}}
 int run(File languages,boolean quality,BooleanSupplier stop,Progress progress)throws Exception{
  PageStore store=store();int done=store.completed();if(done==count)return done;
  try(OfflineOcr ocr=new OfflineOcr(languages)){
   for(int i=0;i<count;i++){
    if(stop.getAsBoolean())break;if(store.done(i))continue;
    Bitmap bitmap=preview(i,quality);String raw;try{raw=ocr.read(bitmap);}finally{bitmap.recycle();}
    if(stop.getAsBoolean())break;
    if(raw==null)raw="";
    String body=TextQuality.body(raw,"OCR");
    String record="OCR\n"+raw;
    if(!TextQuality.hasReadableContent(body))record+="\n\n--- REVIEW ---\nไม่พบข้อความที่อ่านได้ในภาพนี้ — OCR ไม่ใช่ Vision AI";
    else if(TextQuality.needsReview(body))record+="\n\n--- REVIEW ---\nตรวจเทียบข้อความ OCR กับภาพต้นฉบับ";
    store.commit(i,record);progress.update(++done,count);
   }
  }return done;
 }
}
