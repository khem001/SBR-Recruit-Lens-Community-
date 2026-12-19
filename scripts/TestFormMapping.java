package sbr.recruitlens.devicetest;
import java.util.*;
public final class TestFormMapping {
 static int assertions;static void check(boolean v){assertions++;if(!v)throw new AssertionError("Assertion "+assertions);}
 public static void main(String[] args){
  List<String> h=Arrays.asList("ประทับเวลา","Score","ชื่อ-นามสกุล","ตำแหน่งที่สนใจ","กรุณาแนบประวัติการทำงาน","แนบ Portfoilo (ถ้ามี)","ประสบการณ์ทำงาน","ทำไมถึงสนใจตำแหน่งนี้","รหัส");
  FormMapping.Role[] r=FormMapping.suggest(h);check(FormMapping.valid(h,r));check(r[1]==FormMapping.Role.FORM_SCORE);check(r[2]==FormMapping.Role.NAME);check(r[3]==FormMapping.Role.POSITION);check(r[4]==FormMapping.Role.RESUME);check(r[5]==FormMapping.Role.PORTFOLIO);check(r[6]==FormMapping.Role.OTHER&&r[7]==FormMapping.Role.OTHER&&r[8]==FormMapping.Role.OTHER);
  r[1]=FormMapping.Role.RESUME;check(!FormMapping.valid(h,r));r[1]=FormMapping.Role.FORM_SCORE;r[8]=FormMapping.Role.RESUME;check(!FormMapping.valid(h,r));
  check(FormMapping.index(FormMapping.suggest(Arrays.asList("Resume","แนบ Resume")),FormMapping.Role.RESUME)==-1);
  r=FormMapping.withHints(h,"","","","รหัส");check(r[8]==FormMapping.Role.RESPONSE_ID);check(FormMapping.valid(h,r));
  check(FormMapping.suggest(Arrays.asList("Score","คะแนน"))[0]==FormMapping.Role.OTHER);
  check(FormMapping.hint("ตําแหน่งที่สนใจ")==FormMapping.Role.POSITION);
  check(FormMapping.hint("Ｓｃｏｒｅ")==FormMapping.Role.FORM_SCORE);
  check(FormMapping.hint("ทำไมถึงสนใจตำแหน่งนี้")==FormMapping.Role.OTHER);
  System.out.println("FormMapping tests passed: "+assertions+" assertions");
 }
}
