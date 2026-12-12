package sbr.recruitlens.devicetest;
import android.graphics.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;
/** Synthetic-only Typhoon OCR lab. No external process, server or upload. */
final class TyphoonLocal {
 static final String REPO="typhoon-ai/typhoon-ocr2-0.8b-GGUF", REV="14d8f9906dec869f21ad3f6a0a31f2a0d8c33566";
 static final String TEXT="typhoon-ocr2-0.8b-Q8_0.gguf", PROJ="mmproj-typhoon-ocr2-0.8b-f16.gguf";
 private static final String PROMPT="- Extract layout information from the provided PDF image.\n- For each layout element, output its bbox, category, and the text content within the bbox.\n- Bbox format: [x1, y1, x2, y2].\n- Allowed layout categories: ['header', 'title', 'text', 'figure', 'table', 'formula', 'figure_caption', 'table_caption', 'formula_caption', 'figure_footnote', 'table_footnote', 'page_footnote', 'footer'].\n- Text extraction and formatting:\n  1) For 'figure', the text field must be an empty string.\n  2) For 'formula', format text as LaTeX.\n  3) For 'table', format text as HTML.\n  4) For all other categories (e.g., text, title), format text as Markdown.\n- The output text must be exactly the original text from the image, with no translation or rewriting.\n- Sort all layout elements in human reading order.\n- Final output must be a single JSON object.";
 private static final boolean READY;
 static{boolean loaded=false;try{System.loadLibrary("recruit_typhoon");loaded=true;}catch(LinkageError ignored){}READY=loaded;}
 static boolean available(){return READY;}
 static File folder(File root){return new File(root,"typhoon-ocr2-q8");}
 static File stage(File root){return new File(root,"typhoon-ocr2-q8-download");}
 static boolean installed(File root){File d=folder(root);return new File(d,TEXT).length()==811842464L&&new File(d,PROJ).length()==204986688L;}
 static void install(File root,AtomicBoolean stop,OfficialModelDownload.Progress progress)throws Exception{if(!READY)throw new IOException("Typhoon runtime unavailable");if(!installed(root))OfficialModelDownload.installGguf(folder(root),stage(root),REPO,REV,new String[]{TEXT,PROJ},stop,progress);}
 private static native byte[] infer(byte[] model,byte[] projector,byte[] image,byte[] prompt,AtomicBoolean stop);
 static String probe(File root,File cache,AtomicBoolean stop)throws Exception{
  if(!READY||!installed(root))throw new IOException("Typhoon model not installed");
  File sample=File.createTempFile("typhoon-synthetic-",".png",cache);Bitmap image=Bitmap.createBitmap(1200,1600,Bitmap.Config.ARGB_8888);
  try{
   Canvas c=new Canvas(image);c.drawColor(Color.WHITE);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.BLACK);p.setTextSize(70);c.drawText("SBR TEST 123",80,180,p);c.drawText("ทดสอบ OCR ภาษาไทย",80,300,p);
   try(FileOutputStream out=new FileOutputStream(sample)){if(!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Cannot create sample");}
   File dir=folder(root);long t=android.os.SystemClock.elapsedRealtime();
   String raw=new String(infer(new File(dir,TEXT).getAbsolutePath().getBytes(StandardCharsets.UTF_8),new File(dir,PROJ).getAbsolutePath().getBytes(StandardCharsets.UTF_8),sample.getAbsolutePath().getBytes(StandardCharsets.UTF_8),PROMPT.getBytes(StandardCharsets.UTF_8),stop),StandardCharsets.UTF_8);
   OfficialModelDownload.cancel(stop);String clean=layout(raw);boolean pass=clean.contains("SBR TEST 123")&&clean.contains("ทดสอบ OCR ภาษาไทย")&&!AiDiagnostics.repeated(clean);
   return (pass?"PASS":"REVIEW")+" · "+(android.os.SystemClock.elapsedRealtime()-t)+" ms\n"+clean;
  }finally{image.recycle();sample.delete();}
 }
 static String layout(String raw)throws Exception{
  String s=raw.trim();if(s.startsWith("```json")&&s.endsWith("```"))s=s.substring(7,s.length()-3).trim();
  JSONArray rows=new JSONArray(s);if(rows.length()==0||rows.length()>1000)throw new IOException("Invalid layout count");
  StringBuilder text=new StringBuilder();
  for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);JSONArray box=row.getJSONArray("bbox");if(box.length()!=4)throw new IOException("Invalid box");
   int[] b=new int[4];for(int j=0;j<4;j++){b[j]=box.getInt(j);if(b[j]<0||b[j]>1000)throw new IOException("Invalid box coordinate");}
   if(b[0]>b[2]||b[1]>b[3])throw new IOException("Invalid box order");
   String category=row.getString("category"),value=row.getString("text");
   if(!java.util.Arrays.asList("header","title","text","figure","table","formula","figure_caption","table_caption","formula_caption","figure_footnote","table_footnote","page_footnote","footer").contains(category))throw new IOException("Unknown layout category");
   if(category.equals("figure")&&!value.isEmpty())throw new IOException("Unexpected figure text");
   if(text.length()+value.length()>60000)throw new IOException("Output too large");if(!value.isEmpty())text.append(value).append('\n');
  }return text.toString();
 }
}
