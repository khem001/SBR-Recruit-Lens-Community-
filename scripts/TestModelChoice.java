package sbr.recruitlens.devicetest;
public class TestModelChoice {
 public static void main(String[] a){
  check(ModelChoice.allows("auto",ModelChoice.Q4,true));
  check(!ModelChoice.allows("auto",ModelChoice.GEMMA,false));
  check(ModelChoice.allows(ModelChoice.GEMMA,ModelChoice.GEMMA,false));
  check(!ModelChoice.allows(ModelChoice.GEMMA,ModelChoice.TEXT,false));
  check(!ModelChoice.allows(ModelChoice.OFF,ModelChoice.GLM,true));
  check(!ModelChoice.allows(ModelChoice.GEMMA,ModelChoice.GEMMA,true));
  check(!ModelChoice.allows("invalid",ModelChoice.Q4,false));
  check(!ModelChoice.allows(ModelChoice.GLM,ModelChoice.VISION,true));
  check(!ModelChoice.allows("auto","unknown",false));
  System.out.println("Model choice PASS");
 }
 static void check(boolean v){if(!v)throw new AssertionError();}
}
