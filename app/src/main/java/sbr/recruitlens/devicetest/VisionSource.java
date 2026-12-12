package sbr.recruitlens.devicetest;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import java.io.*;
import sbr.recruitlens.v06.ImageImportPolicy;

/** Render a verified source once per selected PDF; no repeated full-file hashing per page. */
final class VisionSource implements AutoCloseable{
 private final PdfRenderer renderer;private final File image;
 private VisionSource(PdfRenderer r,File i){renderer=r;image=i;}
 static VisionSource pdf(File file)throws IOException{
  ParcelFileDescriptor fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
  try{return new VisionSource(new PdfRenderer(fd),null);}catch(IOException|RuntimeException|Error e){fd.close();throw e;}
 }
 static VisionSource image(File file){return new VisionSource(null,file);}
 int count(){return renderer==null?1:renderer.getPageCount();}
 Bitmap render(int index)throws IOException{
  if(index<0||index>=count())throw new IOException("Vision page outside source");
  if(renderer==null)return ImageBatch.decode28(image,false);
  try(PdfRenderer.Page page=renderer.openPage(index)){
   // Vision input is bounded again before inference; render enough pixels to preserve layout.
   int w=page.getWidth(),h=page.getHeight();double ratio=Math.min(2.0,Math.min(2048.0/Math.max(w,h),Math.sqrt(1500000.0/((double)w*h))));
   int tw=Math.max(1,(int)Math.floor(w*ratio)),th=Math.max(1,(int)Math.floor(h*ratio));
   Bitmap b=Bitmap.createBitmap(tw,th,Bitmap.Config.ARGB_8888);
   try{b.eraseColor(Color.WHITE);Matrix m=new Matrix();m.setScale(tw/(float)w,th/(float)h);page.render(b,null,m,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);return b;}
   catch(RuntimeException|Error e){b.recycle();throw e;}
  }
 }
 @Override public void close(){if(renderer!=null)renderer.close();}
}
