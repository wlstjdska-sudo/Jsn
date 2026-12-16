package com.punchring.app;

import android.content.SharedPreferences;
import android.graphics.*;
import android.text.TextPaint;
import android.text.TextUtils;

/** All measurements relative to the hardware cutout centre. */
final class InlineBadge {
    final TextPaint ink = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    final RectF bounds = new RectF();
    String text = "";
    float anchor;
    int background;

    InlineBadge(SharedPreferences s, String profile, String value, float density,
                float x, float y, float outer, int width, int height) {
        if (value.isEmpty()) return;
        float size = density * Math.min(16,Math.max(8,s.getInt("textSize",11)));
        ink.setTextSize(size);
        ink.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        ink.setColor(s.getInt("textColor", Color.WHITE));
        ink.setTextAlign(Paint.Align.CENTER);
        boolean pill = s.getBoolean("pill",true);
        float half = Math.max(outer+1.6f*density, (ink.descent()-ink.ascent())*.5f+2*density);
        if (half+1>Math.min(y,height-y)) return;
        float gap=outer+3.2f*density, tail=pill?7*density:2*density;
        float reserve=Math.min(width*.265f,108*density);
        float before=x-reserve, after=width-reserve-x;
        int side=s.getInt("labelSide",0);
        float need=gap+tail+Math.min(ink.measureText(value),45*density);
        boolean left=side==1 || (side==0 && after<need && before>after);
        float room=Math.min(85*density,(left?before:after)-gap-tail);
        if(room<=0)return;
        if(ink.measureText(value)>room){
            String first=value.split("  ",2)[0];
            if(ink.measureText(first)<=room)value=first;
            else if(first.endsWith("%")||first.contains(":"))return;
            else value=TextUtils.ellipsize(value,ink,room,TextUtils.TruncateAt.END).toString();
        }
        if(value.isEmpty()||value.equals("…"))return;
        text=value;
        float length=ink.measureText(text);
        anchor=(left?-1:1)*(gap+length/2);
        float end=gap+length+tail;
        bounds.set(left?-end:-half,-half,left?half:end,half);
        if(pill) background=s.getInt(profile+"barColor",0xff090c12);
        else ink.setShadowLayer(1.4f*density,0,.5f*density,0xcc000000);
    }
    void draw(Canvas c,float x,float y){
        if(text.isEmpty())return;
        c.save();
        c.translate(x,y);
        if(background!=0){
            Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setColor(background);
            c.drawRoundRect(bounds,bounds.bottom,bounds.bottom,fill);
        }
        c.drawText(text,anchor,-(ink.ascent()+ink.descent())*.5f,ink);
        c.restore();
    }
}
