package gr.loopchat.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;

/** Native presentation only. Never reads chat content, sends, or changes session state. */
final class WorkbenchUi {
 static final int SURFACE=Color.rgb(245,248,251), TEXT=Color.rgb(21,38,59), MUTED=Color.rgb(74,91,110);
 static final int ACCENT=Color.rgb(18,103,88), NEUTRAL=Color.rgb(226,234,242), DISABLED=Color.rgb(233,238,243);
 static final int WHITE=Color.WHITE;
 static final int[] OFF={-android.R.attr.state_enabled}, ON={android.R.attr.state_enabled};
 private static int dp(Context c,int n){return Math.round(c.getResources().getDisplayMetrics().density*n);}
 private static GradientDrawable background(Context c,int color,int radius){
  GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;
 }
 static void button(Button b,boolean primary){
  Context c=b.getContext();int fill=primary?ACCENT:NEUTRAL,ink=primary?WHITE:TEXT;
  StateListDrawable states=new StateListDrawable();states.addState(OFF,background(c,DISABLED,12));states.addState(ON,background(c,fill,12));
  b.setBackground(new RippleDrawable(ColorStateList.valueOf(primary?0x33ffffff:0x2215263b),states,background(c,WHITE,12)));
  b.setTextColor(new ColorStateList(new int[][]{OFF,ON},new int[]{MUTED,ink}));
  b.setTextSize(13);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setAllCaps(false);b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));
  b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(c,6),dp(c,6),dp(c,6),dp(c,6));b.setStateListAnimator(null);
 }
 static void check(CheckBox b){
  b.setTextColor(TEXT);b.setMinHeight(dp(b.getContext(),48));
  b.setButtonTintList(new ColorStateList(new int[][]{OFF,new int[]{android.R.attr.state_checked},ON},new int[]{MUTED,ACCENT,MUTED}));
 }
 static void status(TextView v){
  Context c=v.getContext();v.setTextColor(TEXT);v.setTextSize(13);v.setMaxLines(2);v.setEllipsize(android.text.TextUtils.TruncateAt.END);
  v.setMinHeight(dp(c,48));v.setGravity(android.view.Gravity.CENTER_VERTICAL);v.setPadding(dp(c,12),dp(c,6),dp(c,12),dp(c,6));
  v.setBackground(background(c,NEUTRAL,12));
 }
 private WorkbenchUi(){}
}
