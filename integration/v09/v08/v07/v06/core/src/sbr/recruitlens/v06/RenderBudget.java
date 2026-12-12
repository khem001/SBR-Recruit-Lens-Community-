package sbr.recruitlens.v06;
/** Bounds pixel allocation for each page, including pathological page dimensions. */
public final class RenderBudget {
 public static final long MAX_PIXELS=8_000_000L;
 private RenderBudget(){}
 public static int[] size(int width,int height,boolean quality){
  if(width<1||height<1)throw new IllegalArgumentException("Invalid page dimensions");
  long budget=quality?MAX_PIXELS:3_500_000L;
  double scale=Math.min(quality?4.167:2.5,Math.min(4096.0/Math.max(width,height),Math.sqrt(budget/((double)width*height))));
  int w=Math.max(1,(int)Math.floor(width*scale)),h=Math.max(1,(int)Math.floor(height*scale));
  if((long)w*h>budget)throw new IllegalArgumentException("Page exceeds render budget");
  return new int[]{w,h};
 }
}
