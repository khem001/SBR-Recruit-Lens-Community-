package sbr.recruitlens.devicetest;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.*;
/** Accessible text legend is separate; chart uses only published application counts. */
final class RecruitmentChart extends View{
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private int[] values=new int[4];private final int[] colors={0xff7046d9,0xff368c83,0xffa9a1b7,0xffd09a46};
 RecruitmentChart(Context c){super(c);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
 void setValues(int[] a){if(!Arrays.equals(values,a)){values=a.clone();invalidate();}}
 @Override protected void onDraw(Canvas c){super.onDraw(c);float size=Math.min(getWidth(),getHeight()),r=size*.37f,cx=getWidth()/2f,cy=getHeight()/2f;RectF box=new RectF(cx-r,cy-r,cx+r,cy+r);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(size*.13f);int total=0;for(int n:values)total+=n;if(total==0){paint.setColor(0xffe8e3ef);c.drawOval(box,paint);}else{float start=-90;for(int i=0;i<values.length;i++){float angle=360f*values[i]/total;if(angle>0){paint.setColor(colors[i]);c.drawArc(box,start,angle,false,paint);}start+=angle;}}paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(size*.17f);paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setColor(0xff302444);c.drawText(Integer.toString(total),cx,cy-(paint.ascent()+paint.descent())/2,paint);}
}
