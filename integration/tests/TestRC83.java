import sbr.recruitlens.v06.*;
public final class TestRC83 {
 static int n;static void ok(boolean b){if(!b)throw new AssertionError("RC8.3 assertion "+n);n++;}
 public static void main(String[] args){
  String block="หนังสือรับรองการปฏิบัติงานของนักศึกษาและสถานประกอบการ\nชื่อและรายละเอียดการปฏิบัติงานของนักศึกษาตามเอกสารต้นฉบับ\nข้อมูลโครงการและระยะเวลาฝึกงานที่ต้องตรวจสอบกับหลักฐานจริง";
  String raw=block+"\n"+block+"\n"+block+"\nหมายเหตุ";
  DuplicateText.Result a=DuplicateText.collapse(raw);ok(a.removedBlocks==2);ok(a.text.equals(block+"\nหมายเหตุ"));ok(raw.equals(block+"\n"+block+"\n"+block+"\nหมายเหตุ"));
  String distinct=block+"\n"+block.replace("ระยะเวลาฝึกงาน","ระยะเวลาทำงาน");ok(DuplicateText.collapse(distinct).text.equals(distinct));
  String shortRows="Excel\nExcel\nCanva\nCanva\n0811111111\n0811111111";ok(DuplicateText.collapse(shortRows).text.equals(shortRows));
  String separated=block+"\nข้อมูลใหม่\n"+block;ok(DuplicateText.collapse(separated).text.equals(separated));
  ok(DuplicateText.collapse(block).removedBlocks==0);ok(DuplicateText.collapse("").text.isEmpty());
  ok(DuplicateText.collapse("\n"+block+"\n"+block+"\n").text.equals("\n"+block+"\n"));
  ok(TextQuality.formDisplay("Online \uE001 Onsite \uFFFD Hybrid","TEXT").equals("Online [สัญลักษณ์ไม่ชัด] Onsite [สัญลักษณ์ไม่ชัด] Hybrid"));
  ok(TextQuality.formDisplay("☑ Online ☐ Onsite","TEXT").equals("☑ Online ☐ Onsite"));
  ok(TextQuality.formDisplay("0811111111 | user@example.com","TEXT").equals("0811111111 | user@example.com"));
  System.out.println("PASS: "+n+" RC8.3 assertions");
 }
}
