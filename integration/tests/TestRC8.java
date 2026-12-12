import sbr.recruitlens.v06.*;
import java.nio.file.*;
import java.util.*;
import java.io.IOException;
public final class TestRC8 {
 static int n;static void ok(boolean b){if(!b)throw new AssertionError("RC8 assertion "+n);n++;}
 static final String NOISE="cecccecccsssecscecccecccsssecs", CONF="OCR confidence: 83/100 (estimate; verify against source)\n";
 static PageStore run(Path root,String id,String pdf,String ocr,int[] calls,boolean[] stop,boolean cancel)throws Exception{
  PageStore store=new PageStore(root,String.join("",Collections.nCopies(64,id)),1);
  PagePipeline.run(1,store,new PagePipeline.Reader(){public String text(int i){return pdf;}public String ocr(int i){calls[0]++;if(cancel)stop[0]=true;return ocr;}public boolean reviewQuality(){return true;}},()->stop[0]);return store;
 }
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("rc8-");try{
   int[] calls={0};boolean[] stop={false};String normal="Digital text must be preserved without optical character recognition. [ ] .........";
   PageStore good=run(root,"a",normal,CONF+NOISE,calls,stop,false);ok(calls[0]==0);ok(good.read(0).startsWith("TEXT\n"+normal));
   PageStore sparse=run(root,"b","0811111111",CONF+NOISE,calls,stop,false);ok(calls[0]==1);ok(sparse.read(0).startsWith("TEXT\n0811111111"));ok(sparse.read(0).contains(NOISE));ok(sparse.read(0).contains("--- REVIEW ---"));
   PageStore hybrid=run(root,"c","Portfolio",CONF+"Work history and illustration",calls,stop,false);ok(hybrid.read(0).startsWith("TEXT\nPortfolio"));ok(hybrid.read(0).contains("Work history and illustration"));
   PageStore scan=run(root,"d","",CONF+"ชื่อผู้สมัคร",calls,stop,false);ok(scan.read(0).startsWith("OCR\n"));ok(TextQuality.display(CONF+"ชื่อผู้สมัคร","OCR").equals("ชื่อผู้สมัคร"));
   for(String bad:new String[]{CONF,CONF+NOISE,"  "}){try{run(root,"e","",bad,calls,stop,false);throw new AssertionError("accepted unreadable OCR");}catch(IOException expected){n++;}}
   ok(new PageStore(root,String.join("",Collections.nCopies(64,"e")),1).completed()==0);
   PageStore cancelled=run(root,"f","",CONF+"Readable scan",calls,stop,true);ok(cancelled.completed()==0);stop[0]=false;
   ok(TextQuality.display(CONF+"\n\nName\n"+NOISE+"\n0811111111\n","OCR").equals("\n\nName\n[ข้อความ OCR ผิดปกติ — ตรวจภาพต้นฉบับ]\n0811111111\n"));
   ok(TextQuality.formDisplay("\uE001 รายการ\n☑ รายการ\n☐ รายการ\nชื่อ...............\n0811111111","TEXT").equals("[สัญลักษณ์ไม่ชัด]  รายการ\n☑ รายการ\n☐ รายการ\nชื่อ……\n0811111111"));ok(TextQuality.formDisplay("file_name_123.pdf","TEXT").equals("file_name_123.pdf"));ok(TextQuality.preview("ส าหรับการท างาน").equals("สำหรับการทำงาน"));ok(TextQuality.hasReadableContent("0811111111"));ok(!TextQuality.hasReadableContent(NOISE));ok(!TextQuality.hasReadableContent("... [ ]"));ok(TextQuality.display("123456789012345678901234","TEXT").equals("123456789012345678901234"));
  }finally{try(java.util.stream.Stream<Path> files=Files.walk(root)){for(Path f:(Iterable<Path>)files.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(f);}}
  System.out.println("PASS: "+n+" RC8 assertions");
 }
}
