package sbr.recruitlens.devicetest;
import java.util.*;
public final class TestReviewRubric {
 static int assertions;static void ok(boolean v){assertions++;if(!v)throw new AssertionError("assertion "+assertions);}
 static void rejects(Runnable r){try{r.run();}catch(IllegalArgumentException expected){assertions++;return;}throw new AssertionError("Expected rejection");}
 public static void main(String[] args){String[] t={"Skills","Experience","Tools","Samples","Requirements"};int[] w=ReviewRubric.defaults(0);ReviewRubric r=new ReviewRubric("id","title","terms",0,w,t);Properties p=new Properties();p.setProperty("title","title");p.setProperty("terms","terms");r.write(p);ok(ReviewRubric.read("id",p).version.equals(r.version));p.setProperty("terms","changed");ok(ReviewRubric.read("id",p)==null);ok(r.total(new int[]{30,25,20,0,8},new String[]{"a","b","c","","d"})==83);rejects(()->r.total(new int[]{36,25,20,0,8},t));rejects(()->r.total(new int[]{30,25,20,0,8},new String[]{"","b","c","","d"}));rejects(()->new ReviewRubric("id","title","terms",2,ReviewRubric.defaults(1),t));ok(new ReviewRubric("id","title","terms",1,ReviewRubric.defaults(1),t).weights[3]==30);ok(new ReviewRubric("id","title","terms",2,ReviewRubric.defaults(2),t).weights[3]==0);System.out.println("Rubric PASS "+assertions);}
}
