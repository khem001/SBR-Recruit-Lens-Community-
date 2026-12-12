package sbr.recruitlens.devicetest;
public final class AiDiagnosticsTest {
 public static void main(String[] args){if(!AiDiagnostics.matches(" 5\n","5")||AiDiagnostics.matches("6","5")||!AiDiagnostics.repeated("111111111111")||AiDiagnostics.repeated("สำหรับการทำงาน")||AiDiagnostics.repeated("            "))throw new AssertionError("AI diagnostics");if(!AiDiagnostics.correctMath("2 + 3 = 5\n\nคำตอบคือ 5")||!AiDiagnostics.correctMath("5")||!AiDiagnostics.correctMath("คำตอบคือ 5")||AiDiagnostics.correctMath("2 + 3 = 6\nคำตอบคือ 5")||AiDiagnostics.correctMath("5 หรือ 6")||AiDiagnostics.correctMath("55")||!AiDiagnostics.displayText("\n\n5\n\n\n\nคำตอบ\n").equals("5\n\nคำตอบ"))throw new AssertionError("RC8.2 diagnostics");System.out.println("PASS: 12 AI diagnostic assertions");}
}
