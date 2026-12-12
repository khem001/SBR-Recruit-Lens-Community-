package sbr.recruitlens.v06;
import android.graphics.Bitmap;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.File;
/** Use only from worker. root/tessdata/{tha,eng}.traineddata must be installed first. */
public final class OfflineOcr implements AutoCloseable {
 private TessBaseAPI api;
 public OfflineOcr(File root){for(String lang:new String[]{"tha","eng"}){File f=new File(new File(root,"tessdata"),lang+".traineddata");if(!f.isFile()||f.length()==0)throw new IllegalStateException("Missing OCR language: "+lang);} TessBaseAPI a=new TessBaseAPI();try{if(!a.init(root.getAbsolutePath(),"tha+eng"))throw new IllegalStateException("OCR init failed");api=a;}catch(RuntimeException|Error e){a.recycle();throw e;}}
 public synchronized String read(Bitmap page){if(api==null)throw new IllegalStateException("closed");if(page==null||page.isRecycled()||(long)page.getWidth()*page.getHeight()>RenderBudget.MAX_PIXELS)throw new IllegalArgumentException("invalid or oversized bitmap");try{api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO);api.setImage(page);String t=api.getUTF8Text();if(t==null||t.trim().isEmpty())return "";int confidence=api.meanConfidence();return "OCR confidence: "+confidence+"/100 (estimate; verify against source)\n"+t;}finally{api.clear();}}
 public synchronized void close(){if(api!=null){api.recycle();api=null;}}
}
