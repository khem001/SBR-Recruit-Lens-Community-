package sbr.recruitlens.devicetest;
import android.graphics.*;
import android.graphics.drawable.Drawable;
/** Small original navigation icons; no third-party marks. */
final class UiGlyph extends Drawable {
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final int icon;
 UiGlyph(int icon,int color){this.icon=icon;p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
 @Override public void draw(Canvas c){c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/24f,getBounds().height()/24f);
  switch(icon){
   case 0:{Path a=new Path();a.moveTo(3,11);a.lineTo(12,3);a.lineTo(21,11);a.lineTo(19,11);a.lineTo(19,21);a.lineTo(14,21);a.lineTo(14,15);a.lineTo(10,15);a.lineTo(10,21);a.lineTo(5,21);a.lineTo(5,11);a.close();c.drawPath(a,p);break;}
   case 1:c.drawRoundRect(5,3,19,21,2,2,p);c.drawLine(8,9,16,9,p);c.drawLine(8,13,16,13,p);c.drawLine(8,17,14,17,p);break;
   case 2:c.drawRoundRect(3,8,21,20,2,2,p);c.drawRoundRect(8,4,16,8,1,1,p);c.drawLine(3,13,21,13,p);break;
   case 3:c.drawLine(4,20,20,20,p);c.drawLine(7,17,7,12,p);c.drawLine(12,17,12,8,p);c.drawLine(17,17,17,4,p);break;
   default:c.drawCircle(12,12,7,p);c.drawCircle(12,12,2.5f,p);for(int i=0;i<8;i++){c.save();c.rotate(i*45,12,12);c.drawLine(12,3,12,5,p);c.restore();}
  }c.restore();}
 @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
 @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
 @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
