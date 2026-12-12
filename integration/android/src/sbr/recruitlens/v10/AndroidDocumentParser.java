package sbr.recruitlens.v10;

import sbr.recruitlens.v06.OfflineOcr;
import sbr.recruitlens.v06.PdfPageOcr;
import java.io.File;
import java.nio.file.Path;
import java.util.Objects;

/** Worker-only adapter. The host provides its existing PDF text-layer reader. */
public final class AndroidDocumentParser implements LocalWorkflow.Parser {
 public interface TextLayer extends AutoCloseable { String read(int index)throws Exception; void close()throws Exception; }
 public interface TextFactory { TextLayer open(File pdf)throws Exception; }
 private final File languageRoot; private final TextFactory textFactory; private final boolean forceOcr, quality;
 public AndroidDocumentParser(File languageRoot,TextFactory textFactory){this.languageRoot=Objects.requireNonNull(languageRoot);this.textFactory=Objects.requireNonNull(textFactory);this.forceOcr=false;this.quality=false;}
 public AndroidDocumentParser(File languageRoot,boolean forceOcr,boolean quality){this.languageRoot=Objects.requireNonNull(languageRoot);this.textFactory=null;this.forceOcr=forceOcr;this.quality=quality;}
 public LocalWorkflow.Document open(Path pdf)throws Exception{
  final File file=pdf.toFile();final PdfPageOcr render=new PdfPageOcr(file);
  return new LocalWorkflow.Document(){
   private TextLayer text; private OfflineOcr ocr; private boolean closed;
   private void check(){if(closed)throw new IllegalStateException("Document closed");}
   public int pages(){check();return render.pages();}
   public boolean reviewQuality(){return true;}
   public String text(int page)throws Exception{check();if(forceOcr)return "";if(textFactory==null)return render.text(page);if(text==null)text=Objects.requireNonNull(textFactory.open(file));return text.read(page);}
   public String ocr(int page){check();if(ocr==null)ocr=new OfflineOcr(languageRoot);return render.read(page,ocr,quality);}
   public void close()throws Exception{if(closed)return;closed=true;try{if(text!=null)text.close();}finally{try{if(ocr!=null)ocr.close();}finally{render.close();}}}
  };
 }
}
