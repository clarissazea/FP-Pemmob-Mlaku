package com.tripmind.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.core.content.res.ResourcesCompat;

public final class Ui {
    public static final int BG=Color.parseColor("#F4F6F4"), INK=Color.parseColor("#1C2421"), MUTED=Color.parseColor("#6C7A74"), TEAL=Color.parseColor("#3C6255"), LIME=Color.parseColor("#AEF56F"), WHITE=Color.WHITE;
    private Ui(){}
    public static int dp(Context c,float v){return (int)(v*c.getResources().getDisplayMetrics().density+0.5f);}
    public static GradientDrawable shape(int color,float radius,Context c){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;}
    public static GradientDrawable stroke(int color,int border,float radius,Context c){GradientDrawable d=shape(color,radius,c);d.setStroke(dp(c,1),border);return d;}
    public static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    public static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    public static LinearLayout.LayoutParams lp(Context c,int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(c,w),h<0?h:dp(c,h));}

    public static Typeface getFont(Context c, boolean bold){
        try {
            return ResourcesCompat.getFont(c, bold ? R.font.poppins_bold : R.font.poppins_regular);
        } catch(Exception e){
            return Typeface.create(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        }
    }
    public static Typeface getMediumFont(Context c){
        try {
            return ResourcesCompat.getFont(c, R.font.poppins_medium);
        } catch(Exception e){
            return Typeface.DEFAULT;
        }
    }

    public static TextView text(Context c,String value,int sp,int color,boolean bold){
        TextView t=new TextView(c);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(getFont(c, bold));
        return t;
    }
    public static TextView title(Context c,String value){return text(c,value,24,INK,true);}
    public static TextView caption(Context c,String value){return text(c,value,13,MUTED,false);}
    public static View gap(Context c,int height){View v=new View(c);v.setLayoutParams(lp(c,1,height));return v;}
    public static ScrollView scroll(Context c,LinearLayout content){ScrollView s=new ScrollView(c);s.setFillViewport(true);s.setVerticalScrollBarEnabled(false);s.addView(content);return s;}
    public static LinearLayout page(Context c){LinearLayout l=column(c);l.setPadding(dp(c,20),dp(c,24),dp(c,20),dp(c,32));l.setBackgroundColor(BG);return l;}
    public static LinearLayout card(Context c){LinearLayout l=column(c);l.setPadding(dp(c,20),dp(c,20),dp(c,20),dp(c,20));l.setBackground(shape(WHITE,24,c));l.setElevation(dp(c,3));return l;}
    public static TextView chip(Context c,String label,boolean selected){TextView t=text(c,label,13,selected?WHITE:MUTED,selected);t.setGravity(Gravity.CENTER);t.setPadding(dp(c,18),0,dp(c,18),0);t.setBackground(selected?shape(TEAL,30,c):stroke(WHITE,0xD8E2DC,30,c));t.setTypeface(getMediumFont(c));return t;}
    public static Button button(Context c,String label,boolean primary){Button b=new Button(c);b.setText(label);b.setAllCaps(false);b.setTextSize(14);b.setTypeface(getFont(c,true));b.setTextColor(primary?WHITE:INK);b.setBackground(shape(primary?TEAL:LIME,20,c));b.setElevation(0);b.setPadding(dp(c,18),0,dp(c,18),0);return b;}
    public static EditText input(Context c,String hint,String value){EditText e=new EditText(c);e.setText(value);e.setHint(hint);e.setTextSize(14);e.setTypeface(getFont(c,false));e.setSingleLine(false);e.setTextColor(INK);e.setHintTextColor(MUTED);e.setPadding(dp(c,16),dp(c,14),dp(c,16),dp(c,14));e.setBackground(stroke(WHITE,0xD8E2DC,16,c));return e;}
    public static void addLabel(LinearLayout l,Context c,String label){TextView t=text(c,label,13,INK,true);l.addView(t);l.addView(gap(c,8));}
    public static void addText(LinearLayout l,TextView v,int top,Context c){LinearLayout.LayoutParams p=lp(c,-1,-2);p.topMargin=dp(c,top);l.addView(v,p);}
}
