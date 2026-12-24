package sbr.recruitlens.devicetest;
public class TestVisualPagePolicy {
 public static void main(String[] args){
  String dense="TEXT\n"+"ทดสอบข้อความ".repeat(100);
  if(VisualPagePolicy.needsImage(dense,false,false,false)||!VisualPagePolicy.needsImage(dense,true,false,false)||!VisualPagePolicy.needsImage(dense,false,true,false)||!VisualPagePolicy.needsImage("OCR\nabc",false,false,true)||!VisualPagePolicy.needsImage("TEXT\nshort",false,false,false)||!VisualPagePolicy.needsImage(dense+"\n\n--- REVIEW ---\n",false,false,false))throw new AssertionError("Visual routing");
  System.out.println("VisualPagePolicy PASS");
 }
}
