import sbr.recruitlens.v06.*;
public final class TestRC84 {
 static int n;static void ok(boolean b){if(!b)throw new AssertionError("RC8.4 assertion "+n);n++;}
 public static void main(String[] args){
  String block="หนังสือรับรองการปฏิบัติงานของนักศึกษาและสถานประกอบการ\nชื่อและรายละเอียดการปฏิบัติงานของนักศึกษาตามเอกสารต้นฉบับ\nข้อมูลโครงการและระยะเวลาฝึกงานที่ต้องตรวจสอบกับหลักฐานจริง";
  String raw=block+"\nข้อมูลที่กรอกไว้: 11 มกราคม 2570\n"+block+"\nหมายเหตุสำคัญ";
  DuplicateText.Result folded=DuplicateText.foldRepeated(raw);
  ok(folded.removedBlocks==1);ok(folded.text.contains(block));ok(folded.text.contains("ข้อมูลที่กรอกไว้: 11 มกราคม 2570"));ok(folded.text.contains("หมายเหตุสำคัญ"));ok(folded.text.contains("ดูผลดิบ"));
  String differing=block+"\n"+block.replace("ระยะเวลาฝึกงาน","ระยะเวลาทำงาน");ok(DuplicateText.foldRepeated(differing).text.equals(differing));
  String shortRows="Excel\nExcel\nCanva\nCanva\n0811111111\n0811111111";ok(DuplicateText.foldRepeated(shortRows).text.equals(shortRows));
  StringBuilder longPage=new StringBuilder("หนังสือแจ้งผลการฝึกงาน\n");
  for(int i=0;i<100;i++)longPage.append("ข้อความประกอบแบบฟอร์มทั่วไป ลำดับ ").append(i).append('\n');
  longPage.append("เริ่มงาน 11 มกราคม 2570 ถึง 30 เมษายน 2570\n").append("เวลาปฏิบัติงาน 10.00 ถึง 18.00 Hybrid Working\n").append("เริ่มงาน 11 มกราคม 2570 ถึง 30 เมษายน 2570\n");
  EvidenceReview.Result e=EvidenceReview.collect(longPage.toString(),"TEXT");
  ok(e.excerpts.contains("11 มกราคม 2570"));ok(e.excerpts.contains("30 เมษายน 2570"));ok(e.excerpts.contains("10.00 ถึง 18.00"));
  ok(e.aiInput.contains("11 มกราคม 2570"));ok(e.aiInput.length()<=1450);ok(e.matchingLines==3);ok(e.excerpts.indexOf("11 มกราคม 2570")==e.excerpts.lastIndexOf("11 มกราคม 2570"));
  EvidenceReview.Result empty=EvidenceReview.collect("OCR confidence: 83/100 (estimate; verify against source)\n","OCR");ok(empty.excerpts.isEmpty());
  EvidenceReview.Result options=EvidenceReview.collect("☐ Online ☑ Onsite\n[สัญลักษณ์ไม่ชัด] ยืนยันรับฝึกงาน","TEXT");ok(options.excerpts.contains("☐ Online ☑ Onsite"));ok(options.excerpts.contains("[สัญลักษณ์ไม่ชัด]"));
  ok(raw.contains(block+"\nหมายเหตุสำคัญ"));
  System.out.println("PASS: "+n+" RC8.4 assertions");
 }
}
