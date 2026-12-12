package sbr.recruitlens.v06;
import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.graphics.pdf.content.PdfPageTextContent;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.IOException;
/** Read local seekable PDFs; reuse one renderer and one page at a time. */
public final class PdfPageOcr implements AutoCloseable {
 private final PdfRenderer renderer;
 public PdfPageOcr(File file)throws IOException{PageStore.validateDocument(file.length());ParcelFileDescriptor fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);try{renderer=new PdfRenderer(fd);}catch(IOException|RuntimeException e){fd.close();throw e;}}
 public int pages(){return renderer.getPageCount();}
 public synchronized String text(int index){
  if(Build.VERSION.SDK_INT<35)return "";
  try(PdfRenderer.Page page=renderer.openPage(index)){return nativeText(page);}
  catch(UnsupportedOperationException e){return "";}
 }
 @TargetApi(35) private static String nativeText(PdfRenderer.Page page){
  StringBuilder out=new StringBuilder();
  for(PdfPageTextContent c:page.getTextContents()){
   String t=c.getText();if(t==null||t.trim().isEmpty())continue;
   if((long)out.length()+t.length()+1>PageStore.MAX_BYTES/3)throw new IllegalArgumentException("PDF text exceeds page budget");
   if(out.length()>0)out.append('\n');out.append(t);
  }return out.toString();
 }
 public synchronized String read(int index,OfflineOcr ocr){return read(index,ocr,false);}
 public synchronized String read(int index,OfflineOcr ocr,boolean quality){
  try(PdfRenderer.Page page=renderer.openPage(index)){
   int[] size=RenderBudget.size(page.getWidth(),page.getHeight(),quality);
   Bitmap b=Bitmap.createBitmap(size[0],size[1],Bitmap.Config.ARGB_8888);
   try{b.eraseColor(Color.WHITE);Matrix m=new Matrix();m.setScale(size[0]/(float)page.getWidth(),size[1]/(float)page.getHeight());page.render(b,null,m,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);return ocr.read(b);}finally{b.recycle();}
  }
 }
 public synchronized void close(){renderer.close();}
}
