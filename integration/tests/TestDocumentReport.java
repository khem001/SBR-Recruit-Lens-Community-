import sbr.recruitlens.v06.*;
public final class TestDocumentReport{
 static int n;static void ok(boolean b){if(!b)throw new AssertionError("DocumentReport assertion "+n);n++;}
 public static void main(String[] args)throws Exception{
  DocumentReport report=new DocumentReport("sample.pdf",4);
  report.scan(0,"TEXT\nEducation: University sample\nSkills: Excel\n\n--- REVIEW ---\nSkills: invented");
  report.scan(1,"OCR\nOCR confidence: 83/100 (estimate; verify against source)\nPortfolio: Event design\nExperience: 3 years");
  report.scan(3,"OCR\n\n\n--- REVIEW ---\nNo text");
  String out=report.render();
  ok(out.contains("ตรวจแล้ว 3/4"));ok(out.contains("มีข้อความ 2"));ok(out.contains("ไม่พบข้อความ 1"));ok(out.contains("ต้องตรวจทาน 2"));
  ok(out.contains("Skills: Excel"));ok(out.contains("หน่วย 2 · L2 · OCR"));ok(out.contains("Experience: 3 years"));ok(!out.contains("invented"));ok(!out.contains("OCR confidence:"));
  try{report.scan(0,"TEXT\nRepeat");throw new AssertionError("Duplicate unit");}catch(IllegalArgumentException expected){n++;}
  DocumentReport other=new DocumentReport("other.pdf",1);other.scan(0,"TEXT\nSkills: Canva");ok(!other.render().contains("Excel"));
  EvidenceChunks chunks=new EvidenceChunks(3);
  chunks.scan(0,"TEXT\nEducation: University sample\nSkills: Excel\n\n--- REVIEW ---\nSkills: invented");
  chunks.scan(1,"OCR\nOCR confidence: 83/100 (estimate; verify against source)\nPortfolio: Event design");
  ok(chunks.scanned()==2);ok(chunks.chunks().size()==2);
  EvidenceChunks.Chunk first=chunks.chunks().get(0);
  ok(first.prompt().contains("P1L2S1: Skills: Excel"));ok(!first.prompt().contains("invented"));
  ok(first.resolve("P1L2S1, P1L2S1").size()==1);ok(first.resolve("P1L2S1").get(0).equals("P1L2S1: Skills: Excel"));ok(first.resolve("NONE").isEmpty());
  for(String bad:new String[]{"P2L1S1","P1L9S1","P1L2S1, invented","Candidate excellent",""}){try{first.resolve(bad);throw new AssertionError("Unsupported output accepted");}catch(IllegalArgumentException expected){n++;}}
  StringBuilder longText=new StringBuilder("TEXT\n");for(int i=0;i<200;i++){for(int j=0;j<500;j++)longText.append((char)('a'+(j%26)));longText.append('\n');}
  EvidenceChunks bounded=new EvidenceChunks(1);bounded.scan(0,longText.toString());ok(bounded.chunks().size()==EvidenceChunks.MAX_CHUNKS);ok(bounded.omitted()>0);
  for(EvidenceChunks.Chunk c:bounded.chunks())ok(c.prompt().length()<2000);
  java.nio.file.Path root=java.nio.file.Files.createTempDirectory("portfolio-empty-");
  try{
   String id=String.join("",java.util.Collections.nCopies(64,"d"));
   PageStore store=new PageStore(root,id,2);
   PagePipeline.run(2,store,new PagePipeline.Reader(){
    public String text(int p){return p==0?"":"Portfolio project experience and responsibilities on the second page.";}
    public String ocr(int p){return "";}
    public boolean reviewQuality(){return true;}
    public boolean allowNoReadableText(){return true;}
   },()->false);
   ok(store.completed()==2);ok(store.read(0).contains("No readable text on this page"));ok(store.read(1).startsWith("TEXT\n"));
   PageStore failure=new PageStore(root,String.join("",java.util.Collections.nCopies(64,"e")),1);
   try{
    PagePipeline.run(1,failure,new PagePipeline.Reader(){
     public String text(int p){return "";}
     public String ocr(int p)throws Exception{throw new java.io.IOException("OCR engine failed");}
     public boolean reviewQuality(){return true;}
     public boolean allowNoReadableText(){return true;}
    },()->false);
    throw new AssertionError("OCR failure marked complete");
   }catch(java.io.IOException expected){ok(failure.completed()==0);}
  }finally{try(java.util.stream.Stream<java.nio.file.Path> files=java.nio.file.Files.walk(root)){for(java.nio.file.Path f:(Iterable<java.nio.file.Path>)files.sorted(java.util.Comparator.reverseOrder())::iterator)java.nio.file.Files.deleteIfExists(f);}}
  System.out.println("PASS: "+n+" document report and AI evidence assertions");
 }
}
