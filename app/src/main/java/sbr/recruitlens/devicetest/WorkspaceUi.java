package sbr.recruitlens.devicetest;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
/** Shared SBR workspace design tokens. No business logic or persisted data. */
final class WorkspaceUi {
 static final int PURPLE=0xff7046d9, INK=0xff302444, MUTED=0xff6b6279, BG=0xfff7f5fb, SURFACE=0xffffffff, BORDER=0xffe7e0f0, SOFT=0xfff1edf8;
 private WorkspaceUi(){}
 static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
 static GradientDrawable shape(Context c,int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));if(stroke!=0)d.setStroke(dp(c,1),stroke);return d;}
 static void button(Button b,boolean primary){Context c=b.getContext();b.setAllCaps(false);b.setTextSize(14);b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));b.setSingleLine(false);b.setHorizontallyScrolling(false);b.setMaxLines(Integer.MAX_VALUE);b.setGravity(Gravity.CENTER);b.setLineSpacing(dp(c,2),1f);b.setPadding(dp(c,14),dp(c,10),dp(c,14),dp(c,10));StateListDrawable d=new StateListDrawable();d.addState(new int[]{-android.R.attr.state_enabled},shape(c,0xffe9e5ee,10,0));d.addState(new int[]{android.R.attr.state_pressed},shape(c,primary?0xff5937b1:0xffe3daf3,10,0));d.addState(new int[]{},shape(c,primary?PURPLE:SOFT,10,0));b.setBackground(d);b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xff8c8495,primary?SURFACE:0xff4f377c}));b.setStateListAnimator(null);}
 static void field(EditText e){Context c=e.getContext();e.setTextSize(14);e.setTextColor(INK);e.setHintTextColor(MUTED);e.setMinimumHeight(dp(c,48));StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_focused},shape(c,SURFACE,10,PURPLE));d.addState(new int[]{},shape(c,SURFACE,10,BORDER));e.setBackground(d);e.setPadding(dp(c,12),dp(c,10),dp(c,12),dp(c,10));}
 static void check(CheckBox b){b.setTextColor(INK);b.setTextSize(14);b.setMinimumHeight(dp(b.getContext(),48));b.setButtonTintList(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{android.R.attr.state_checked},new int[]{}},new int[]{0xffb4a9c5,PURPLE,MUTED}));}
 static void spinner(Spinner s){s.setMinimumHeight(dp(s.getContext(),48));s.setPadding(dp(s.getContext(),8),0,dp(s.getContext(),8),0);s.setBackgroundTintList(ColorStateList.valueOf(PURPLE));}
 static void status(TextView t){Context c=t.getContext();t.setTextSize(13);t.setTextColor(MUTED);t.setPadding(0,dp(c,6),0,dp(c,6));t.setLineSpacing(dp(c,2),1f);}
 static void add(LinearLayout parent,View v){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(parent.getContext(),6);parent.addView(v,lp);}
}
