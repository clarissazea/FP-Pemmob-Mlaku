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

public final class Ui {
    public static final int BG=Color.rgb(245,247,240), INK=Color.rgb(22,38,36), MUTED=Color.rgb(85,104,97), TEAL=Color.rgb(5,74,57), LIME=Color.rgb(188,250,85), WHITE=Color.WHITE;
    private Ui(){}
    public static int dp(Context c,float v){return (int)(v*c.getResources().getDisplayMetrics().density+0.5f);}
    public static GradientDrawable shape(int color,float radius,Context c){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;}
    public static GradientDrawable stroke(int color,int border,float radius,Context c){GradientDrawable d=shape(color,radius,c);d.setStroke(dp(c,1),border);return d;}
    public static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    public static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    public static LinearLayout.LayoutParams lp(Context c,int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(c,w),h<0?h:dp(c,h));}
    public static TextView text(Context c,String value,int sp,int color,boolean bold){TextView t=new TextView(c);t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setTypeface(Typeface.DEFAULT,bold?Typeface.BOLD:Typeface.NORMAL);t.setIncludeFontPadding(false);return t;}
    public static TextView title(Context c,String value){return text(c,value,25,INK,true);}
    public static TextView caption(Context c,String value){return text(c,value,13,MUTED,false);}
    public static View gap(Context c,int height){View v=new View(c);v.setLayoutParams(lp(c,1,height));return v;}
    public static ScrollView scroll(Context c,LinearLayout content){ScrollView s=new ScrollView(c);s.setFillViewport(true);s.setVerticalScrollBarEnabled(false);s.addView(content);return s;}
    public static LinearLayout page(Context c){LinearLayout l=column(c);l.setPadding(dp(c,16),dp(c,14),dp(c,16),dp(c,24));l.setBackgroundColor(BG);return l;}
    public static LinearLayout card(Context c){LinearLayout l=column(c);l.setPadding(dp(c,14),dp(c,14),dp(c,14),dp(c,14));l.setBackground(shape(WHITE,20,c));l.setElevation(dp(c,1));return l;}
    public static TextView chip(Context c,String label,boolean selected){TextView t=text(c,label,12,selected?WHITE:INK,selected);t.setGravity(Gravity.CENTER);t.setPadding(dp(c,15),0,dp(c,15),0);t.setBackground(selected?shape(TEAL,30,c):stroke(WHITE,0xFFE3E8E5,30,c));return t;}
    public static Button button(Context c,String label,boolean primary){Button b=new Button(c);b.setText(label);b.setAllCaps(false);b.setTextSize(14);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setTextColor(primary?WHITE:INK);b.setBackground(shape(primary?TEAL:LIME,16,c));b.setElevation(0);b.setPadding(dp(c,16),0,dp(c,16),0);return b;}
    public static EditText input(Context c,String hint,String value){EditText e=new EditText(c);e.setText(value);e.setHint(hint);e.setTextSize(14);e.setSingleLine(false);e.setTextColor(INK);e.setHintTextColor(MUTED);e.setPadding(dp(c,14),dp(c,12),dp(c,14),dp(c,12));e.setBackground(stroke(WHITE,0xFFE3E8E5,14,c));return e;}
    public static void addLabel(LinearLayout l,Context c,String label){TextView t=text(c,label,13,INK,true);l.addView(t);l.addView(gap(c,7));}
    public static void addText(LinearLayout l,TextView v,int top,Context c){LinearLayout.LayoutParams p=lp(c,-1,-2);p.topMargin=dp(c,top);l.addView(v,p);}
}
