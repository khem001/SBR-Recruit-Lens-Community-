import sbr.recruitlens.v06.*;
import java.nio.file.*;
import java.util.*;
public class TestRC5 {
 static int n;static void ok(boolean b){if(!b)throw new AssertionError("RC5 assertion "+n);n++;}
 public static void main(String[] args)throws Exception{
  String raw="ส าหรับนักศึกษา การท างาน ต าแหน่ง น้ า";
  ok(TextQuality.preview(raw).equals("สำหรับนักศึกษา การทำงาน ตำแหน่ง น้ำ"));
  ok(TextQuality.preview("นํ้า").equals("น้ำ"));ok(TextQuality.preview("กำลังทำงาน").equals("กำลังทำงาน"));
  ok(TextQuality.preview("นาย ก า").equals("นาย กำ")); // preview only, raw retained
  ok(TextQuality.flags(raw).contains("THAI_SPACING"));ok(TextQuality.flags("[ ] ..............").contains("FORM_LAYOUT"));
  ok(TextQuality.flags("123456789012345678").contains("SUSPICIOUS_RUN"));ok(TextQuality.flags("11111111").contains("SUSPICIOUS_RUN"));
  ok(TextQuality.flags("\ufffd").contains("CHECK_GLYPHS"));ok(TextQuality.flags("\u2610").contains("CHECK_GLYPHS"));ok(TextQuality.flags("abc").isEmpty());ok(TextQuality.flags(null).contains("EMPTY"));
  ok(TextQuality.preview("12345 name@example.com").equals("12345 name@example.com"));
  Path dir=Files.createTempDirectory("rc5");try{
   String source=raw+" ข้อมูลทดสอบระบบอ่านข้อความเอกสารแบบฟอร์ม ..............";PageStore store=new PageStore(dir,String.join("",Collections.nCopies(64,"a")),2);int[] calls={0};
   PagePipeline.run(2,store,new PagePipeline.Reader(){public String text(int i){return i==0?source:"Digital text must be preserved without optical character recognition.";}public String ocr(int i){calls[0]++;return "OCR alternative 11111111";}public boolean reviewQuality(){return true;}},()->false);
   String saved=store.read(0);ok(saved.startsWith("TEXT\n"+source));ok(saved.contains("สำหรับนักศึกษา การทำงาน"));ok(!saved.contains("SECONDARY OCR"));ok(!saved.contains("OCR alternative 11111111"));ok(calls[0]==0);ok(store.completed()==2);ok(!store.read(1).contains("REVIEW"));
   PageStore fallback=new PageStore(dir,String.join("",Collections.nCopies(64,"b")),1);
   PagePipeline.run(1,fallback,new PagePipeline.Reader(){public String text(int i){return source+" \ufffd";}public String ocr(int i)throws Exception{throw new java.io.IOException("test");}public boolean reviewQuality(){return true;}},()->false);
   ok(fallback.read(0).startsWith("TEXT\n"+source));ok(fallback.read(0).contains("Secondary OCR unavailable"));
   ok(!TextQuality.needsFallback(raw+" .............. [ ] \u2610"));ok(TextQuality.needsFallback("abc \ufffd"));ok(TextQuality.noiseLine("cecccecccsssecscecccecccsssecs"));ok(TextQuality.noiseLine("6666656665565555555566666666"));ok(!TextQuality.noiseLine("0811111111"));ok(TextQuality.display("OCR confidence: 83/100 (estimate; verify against source)\ncecccecccsssecscecccecccsssecs\n0811111111","OCR").equals("[ข้อความ OCR ผิดปกติ — ตรวจภาพต้นฉบับ]\n0811111111"));ok(TextQuality.display("123456789012345678901234","TEXT").equals("123456789012345678901234"));
  }finally{try(java.util.stream.Stream<Path> files=Files.walk(dir)){for(Path f:(Iterable<Path>)files.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(f);}}
  System.out.println("PASS: "+n+" RC5 assertions");
 }
}
