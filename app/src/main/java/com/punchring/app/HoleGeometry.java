package com.punchring.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Build;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.WindowManager;
import android.view.WindowMetrics;

/** Coordinates are in current logical display pixels, not a model-specific dp preset. */
final class HoleGeometry {
    final Rect screen;
    final RectF hole;
    final boolean inner, manual;
    final String source;
    HoleGeometry(Rect screen, RectF hole, boolean inner, boolean manual, String source) {
        this.screen=screen; this.hole=hole; this.inner=inner; this.manual=manual; this.source=source;
    }
    static boolean inner(Context c, Rect screen) {
        float density=c.getResources().getDisplayMetrics().density;
        return Math.min(screen.width(),screen.height())/density >= State.prefs(c).getInt("wideThreshold",550);
    }
    static String profile(boolean inner, Rect b) {return (inner?"inner":"outer")+(b.width()>b.height()?"Landscape":"");}
    static String current(Context c) {Rect b=c.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();return profile(inner(c,b),b);}
    static String name(String k) {return (k.startsWith("inner")?"내부":"외부")+" · "+(k.endsWith("Landscape")?"가로":"세로");}
    static HoleGeometry detect(Context c, WindowManager wm) {
        WindowMetrics m=wm.getMaximumWindowMetrics();
        Rect b=new Rect(m.getBounds());
        b.offsetTo(0,0);
        boolean inner=inner(c,b);
        DisplayCutout cut=null;
        Display display=wm.getDefaultDisplay();
        if(display!=null) cut=display.getCutout();
        if(cut==null || cut.getBoundingRects().isEmpty()) cut=m.getWindowInsets().getDisplayCutout();
        float density=c.getResources().getDisplayMetrics().density;
        RectF best=null; float score=Float.MAX_VALUE; String source="미감지";
        if(cut!=null) for(Rect r:cut.getBoundingRects()) {
            if(r.isEmpty()) continue;
            RectF box=new RectF(r); String kind="시스템 펀치홀 영역";
            if(Build.VERSION.SDK_INT>=31) {
                Path full=cut.getCutoutPath();
                if(full!=null) {
                    Path region=new Path(); region.addRect(box,Path.Direction.CW);
                    Path local=new Path(full);
                    if(local.op(region,Path.Op.INTERSECT) && !local.isEmpty()) {
                        RectF outline=new RectF(); local.computeBounds(outline,true);
                        if(!outline.isEmpty()) { box=outline; kind="시스템 펀치홀 윤곽"; }
                    }
                }
            }
            float w=box.width(), h=box.height();
            if(w<3*density || h<3*density || w>40*density || h>40*density) continue;
            if(Math.max(w,h)/Math.min(w,h)>1.55f) continue; // not a notch or edge bar
            if(box.left<0||box.top<0||box.right>b.width()||box.bottom>b.height()) continue;
            float s=Math.abs(w-h)/Math.max(w,h);
            if(s<score) { best=box; score=s; source=kind; }
        }
        SharedPreferences p=State.prefs(c); String k=profile(inner,b);
        if(p.getBoolean(k+"manual",false)) {
            float x=b.width()*p.getInt(k+"manualX",5000)/10000f;
            float y=b.height()*p.getInt(k+"manualY",150)/10000f;
            float r=Math.max(2,p.getInt(k+"manualDiameter",Math.round(10*density)))/2f;
            best=new RectF(x-r,y-r,x+r,y+r);
            return new HoleGeometry(b,best,inner,true,"수동 좌표");
        }
        // DisplayCutout is a safety region, not a guaranteed physical lens outline.
        // Keep its centre, but conservatively cap the default diameter.
        if(best!=null) {
            float cx=best.centerX(), cy=best.centerY();
            float diam=Math.min(Math.min(best.width(),best.height()),10f*density);
            best=new RectF(cx-diam/2,cy-diam/2,cx+diam/2,cy+diam/2);
            source+=" · 안전 크기";
        }
        return new HoleGeometry(b,best,inner,false,source);
    }
    static float radius(RectF hole,float stroke,float gap,float adjust) {
        return Math.max(stroke/2f+1, Math.max(hole.width(),hole.height())/2f+stroke/2f+gap+adjust);
    }
    String description() {
        String prefix=(inner?"펼친 화면":"접힌 화면")+" · "+screen.width()+" × "+screen.height()+" px · "+source;
        if(hole==null)return prefix+" (링 숨김)";
        return prefix+String.format(java.util.Locale.ROOT,"\n중심 %.1f, %.1f px · 홀 %.1f × %.1f px",hole.centerX(),hole.centerY(),hole.width(),hole.height());
    }
}
