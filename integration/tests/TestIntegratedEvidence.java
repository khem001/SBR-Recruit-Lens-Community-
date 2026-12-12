import sbr.recruitlens.v06.*;
public final class TestIntegratedEvidence {
 static int n;static void ok(boolean b){if(!b)throw new AssertionError("Integrated assertion "+n);n++;}
 public static void main(String[] args){
  JdEvidence jd=new JdEvidence("Java, SQL, Excel, ประสบการณ์, java");
  jd.scan("JavaScript, NoSQL\nJava and SQL\nEXCEL\nประสบการณ์ 3 ปี","TEXT","example.docx");
  jd.scan("OCR confidence: 83/100 (estimate; verify against source)\nExcel","OCR","example.png");
  String r=jd.report(3);
  ok(r.contains("ตรวจ 2/3"));ok(r.contains("Java: 1 บรรทัด"));ok(r.contains("SQL: 1 บรรทัด"));ok(r.contains("Excel: 2 บรรทัด"));ok(r.contains("ประสบการณ์: 1 บรรทัด"));ok(!r.contains("JavaScript, NoSQL"));ok(r.contains("example.docx · L2"));ok(r.contains("example.png · L1"));ok(r.contains("ไม่ใช่คะแนน"));
  try{new JdEvidence(" , ");throw new AssertionError("Empty terms accepted");}catch(IllegalArgumentException expected){n++;}
  JdEvidence bounded=new JdEvidence("Excel");for(int i=0;i<150;i++)bounded.scan("Excel","TEXT","sample");ok(bounded.report(150).contains("ไม่แสดงหลักฐานเพิ่มเติม 50"));
  EvidenceReview.Result evidence=EvidenceReview.collect("Education: University sample\nsample@example.com\nPortfolio https://example.com\nResponsibilities: event production","TEXT");
  ok(evidence.excerpts.contains("Education: University sample"));ok(evidence.excerpts.contains("sample@example.com"));ok(evidence.excerpts.contains("Responsibilities: event production"));
  System.out.println("PASS: "+n+" integrated evidence assertions");
 }
}
