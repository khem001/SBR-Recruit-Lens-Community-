package sbr.recruitlens.v06;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.function.BooleanSupplier;
/** Extract one page per iteration. Never mark failed/cancelled work complete. */
public final class PagePipeline {
 public interface Reader {String text(int page)throws Exception; String ocr(int page)throws Exception; default boolean reviewQuality(){return false;} default boolean allowNoReadableText(){return false;}}
 public static boolean usable(String s){return s!=null&&s.codePoints().filter(Character::isLetterOrDigit).limit(40).count()>=40;}
 public static void run(int pages,PageStore store,Reader reader,BooleanSupplier stop)throws Exception{
  if(pages<1||pages>PageStore.MAX_PAGES)throw new IllegalArgumentException();
  for(int i=0;i<pages;i++){
   if(stop.getAsBoolean())return;if(store.done(i))continue;
   String pdf=reader.text(i),t=pdf,source="TEXT",note="",secondary="";
   boolean review=reader.reviewQuality(), noReadable=false;
   // Keep readable PDF text, including sparse title pages and contact fields.
   // A full-page OCR alternative is evidence, not a silent replacement.
   boolean keepPdf=review&&TextQuality.hasReadableContent(pdf);
   boolean attempt=!usable(pdf)||(review&&TextQuality.needsFallback(pdf));
   if(attempt){
    if(stop.getAsBoolean())return;
    try{
     String alt=reader.ocr(i);
     if(stop.getAsBoolean())return;
     if(review?!TextQuality.hasReadableContent(TextQuality.body(alt,"OCR")):TextQuality.body(alt,"OCR").trim().isEmpty()){
      if(!keepPdf){
       if(!reader.allowNoReadableText())throw new IOException("No readable OCR");
       t=alt==null?"":alt;source="OCR";noReadable=true;note="No readable text on this page — inspect original; OCR is not Vision AI.";
       if(pdf!=null&&!pdf.trim().isEmpty())secondary=pdf;
      }else{
       note="Secondary OCR unavailable or only noise; inspect original image.";
       if(alt!=null&&!alt.trim().isEmpty())secondary=alt;
      }
     }else if(keepPdf){secondary=alt;note="PDF text retained; inspect OCR alternative for missing image text.";}
     else{t=alt;source="OCR";if(pdf!=null&&!pdf.trim().isEmpty()){secondary=pdf;note="PDF text unavailable or unreliable; original PDF text retained for review.";}}
    }catch(Exception e){if(stop.getAsBoolean())return;if(!keepPdf)throw e;note="Secondary OCR unavailable; inspect original image.";}
   }
   if(stop.getAsBoolean())return;
   if(!noReadable&&(review?!TextQuality.hasReadableContent(TextQuality.body(t,source)):TextQuality.body(t,source).trim().isEmpty()))throw new IOException("No readable content on page "+(i+1)+"; review required");
   String record=source+"\n"+t;
   if(review&&(TextQuality.needsReview(TextQuality.body(t,source))||!note.isEmpty())){
    String preview=TextQuality.review(t,source);
    if(!note.isEmpty())preview+="\n\n"+note;
    if(!secondary.isEmpty())preview+="\n\n--- "+(source.equals("TEXT")?"SECONDARY OCR":"ORIGINAL PDF TEXT")+" (raw; verify visually) ---\n"+secondary;
    String combined=record+"\n\n--- REVIEW ---\n"+preview;
    if(combined.getBytes(StandardCharsets.UTF_8).length<=PageStore.MAX_BYTES)record=combined;
    else{String warning="\n\n--- REVIEW ---\nAuxiliary text exceeds page budget; inspect original image.";if((record+warning).getBytes(StandardCharsets.UTF_8).length<=PageStore.MAX_BYTES)record+=warning;}
   }
   if(stop.getAsBoolean())return;store.commit(i,record);
  }
 }
}
