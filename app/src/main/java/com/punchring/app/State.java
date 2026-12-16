package com.punchring.app;
import android.content.*; import android.os.*; import android.graphics.*; import java.util.Locale;
final class State {
 static final int MINT=0xff63e7b2;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("ring",0);}
 static void migrateFit(Context c){
 SharedPreferences s=prefs(c);
 if(s.getBoolean("fitRevision6",false))return;
 if(s.getBoolean("fitRevision5",false)){
  s.edit().putBoolean("fitRevision6",true).putBoolean("percent",true).apply();return;
 }
 SharedPreferences.Editor e=s.edit().putBoolean("fitRevision6",true).putBoolean("fitRevision5",true).putInt("width",1)
  .putBoolean("exactFit",true).putBoolean("dynamic",false).putBoolean("extra",false)
  .putBoolean("percent",true).putBoolean("status",false).putBoolean("signalDots",false)
  .putBoolean("animate",false).putBoolean("timerText",false).putInt("ornament",0)
  .putBoolean("ringTouch",false);
 for(String k:new String[]{"outer","outerLandscape","inner","innerLandscape"}){
  e.putBoolean(k+"dynamic",false).putInt(k+"mode",0).putInt(k+"pixelX",0).putInt(k+"pixelY",0)
   .putInt(k+"pixelRadius",0).putInt(k+"gapPx",1).putBoolean(k+"manual",false);
 }
 e.apply();
 }
 static Intent batteryIntent(Context c){return c.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));}
 static int battery(Context c){Intent i=batteryIntent(c);return i==null?100:Math.max(0,Math.min(100,100*i.getIntExtra("level",100)/Math.max(1,i.getIntExtra("scale",100))));}
 static boolean charging(Context c){Intent i=batteryIntent(c);return i!=null&&i.getIntExtra("plugged",0)!=0;}
 static int color(Context c,int b){SharedPreferences s=prefs(c);if(s.getBoolean("low",true)&&b<=s.getInt("lowLevel",20))return s.getInt("lowColor",0xffff626e);if(s.getBoolean("levels",false)&&b<=50)return s.getInt("midColor",0xffffbf60);return s.getInt("color",MINT);}
 static long remaining(Context c){SharedPreferences s=prefs(c);long paused=s.getLong("paused",0);return paused>0?paused:Math.max(0,s.getLong("end",0)-SystemClock.elapsedRealtime());}
 static String time(long ms){long s=(ms+999)/1000;return s>=3600?String.format(Locale.KOREA,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(Locale.KOREA,"%02d:%02d",s/60,s%60);}
 static boolean wide(Context c){return HoleGeometry.inner(c,c.getSystemService(android.view.WindowManager.class).getMaximumWindowMetrics().getBounds());}
 static void ring(Canvas c,Paint p,float x,float y,float r,float w,float fraction,int color,boolean charge,float phase){draw(c,p,x,y,r,w,fraction,color,color,false,0,0,0,0,true,charge?1:0,phase,0x554f5965);}
 static void styled(Context ctx,Canvas c,Paint p,float x,float y,float r,float w,float fraction,int color,boolean charge,float phase,boolean timer){style(ctx,c,p,x,y,r,w,fraction,color,charge,phase,timer,false);}
 static void styledFit(Context ctx,Canvas c,Paint p,float x,float y,float r,float w,float fraction,int color,boolean charge,float phase,boolean timer){style(ctx,c,p,x,y,r,w,fraction,color,charge,phase,timer,true);}
 static void style(Context ctx,Canvas c,Paint p,float x,float y,float r,float w,float fraction,int color,boolean charge,float phase,boolean timer,boolean overlay){SharedPreferences s=prefs(ctx);boolean grad=s.getBoolean("gradient",false)&&!timer&&color==s.getInt("color",MINT);draw(c,p,x,y,r,w,fraction,color,s.getInt("color2",0xff678cff),grad,(overlay&&s.getBoolean("exactFit",true))?0:s.getInt("shape",0),s.getInt("segments",0),s.getInt("angle",-90),s.getInt("direction",0),s.getBoolean("rounded",true),charge&&s.getBoolean("animate",true)?s.getInt("effect",1):0,phase,s.getBoolean("track",true)?(s.getInt("trackAlpha",30)*255/100<<24)|0x00707884:0);if(!timer)ornament(c,p,x,y,r,w,fraction,color,s.getInt("ornament",0));}
 static void ornament(Canvas c,Paint p,float x,float y,float r,float w,float f,int col,int type){if(type==0||f<=0)return;float a=(float)Math.toRadians(-90+360*f);float qx=x+(float)Math.cos(a)*r,qy=y+(float)Math.sin(a)*r;float z=Math.max(2,w*1.45f);p.setColor(col);p.setStyle(Paint.Style.FILL);Path path=new Path();switch(type){case 1:path.moveTo(qx,qy+z);path.cubicTo(qx-z*2,qy-z*.25f,qx-z,qy-z*1.65f,qx,qy-z*.65f);path.cubicTo(qx+z,qy-z*1.65f,qx+z*2,qy-z*.25f,qx,qy+z);path.close();c.drawPath(path,p);break;case 2:for(int i=0;i<10;i++){double t=i*Math.PI/5-Math.PI/2;float rr=i%2==0?z*1.6f:z*.65f;float xx=qx+rr*(float)Math.cos(t),yy=qy+rr*(float)Math.sin(t);if(i==0)path.moveTo(xx,yy);else path.lineTo(xx,yy);}path.close();c.drawPath(path,p);break;case 3:for(int i=0;i<5;i++){double t=i*2*Math.PI/5;c.drawCircle(qx+z*(float)Math.cos(t),qy+z*(float)Math.sin(t),z*.65f,p);}p.setColor(0xffffdd77);c.drawCircle(qx,qy,z*.5f,p);break;case 4:for(int i=0;i<Math.ceil(f*16);i++){double t=(i/16.0)*2*Math.PI-Math.PI/2;c.drawCircle(x+r*(float)Math.cos(t),y+r*(float)Math.sin(t),w*.7f,p);}break;case 5:p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w*2);p.setAlpha(80);c.drawArc(x-r,y-r,x+r,y+r,-90,360*f,false,p);p.setAlpha(255);break;case 6:for(int i=0;i<5;i++){double t=a-i*.11;c.drawCircle(x+r*(float)Math.cos(t),y+r*(float)Math.sin(t),z*(1-i*.16f),p);}break;case 7:p.setStrokeWidth(Math.max(1,w*.45f));for(int i=0;i<6;i++){double t=i*Math.PI/3;c.drawLine(qx,qy,qx+z*1.7f*(float)Math.cos(t),qy+z*1.7f*(float)Math.sin(t),p);}break;case 8:path.addCircle(qx,qy,z*1.4f,Path.Direction.CW);Path cut=new Path();cut.addCircle(qx+z*.65f,qy-z*.3f,z*1.2f,Path.Direction.CW);path.op(cut,Path.Op.DIFFERENCE);c.drawPath(path,p);break;}p.setStyle(Paint.Style.FILL);p.setAlpha(255);}

 static void draw(Canvas c,Paint p,float x,float y,float r,float w,float fraction,int color,int color2,boolean grad,int shape,int segments,int angle,int direction,boolean rounded,int effect,float phase,int track){
  p.reset();p.setAntiAlias(true);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);p.setStrokeCap(rounded?Paint.Cap.ROUND:Paint.Cap.BUTT);float f=Math.max(0,Math.min(1,fraction));RectF rect=new RectF(x-r,y-r,x+r,y+r);Path path=new Path();if(shape==1)path.addRoundRect(rect,r*.55f,r*.55f,Path.Direction.CW);else if(shape==2){rect.inset(0,r*.22f);path.addOval(rect,Path.Direction.CW);}else path.addCircle(x,y,r,Path.Direction.CW);PathMeasure pm=new PathMeasure(path,true);float len=pm.getLength();p.setColor(track);if(Color.alpha(track)>0)c.drawPath(path,p);p.setColor(color);if(grad)p.setShader(new SweepGradient(x,y,new int[]{color,color2,color},null));int n=segments==0?1:segments==1?4:segments==2?10:20;float slot=len/n;float gap=n==1?0:Math.min(slot*.25f,w*1.6f);float offset=(angle%360+360)%360/360f*len;float filled=f*len;for(int i=0;i<n;i++){float a=i*slot,b=Math.min(i*slot+slot-gap,filled);if(b>a){if(direction==1)piece(c,p,pm,len,offset-b,offset-a);else piece(c,p,pm,len,offset+a,offset+b);}}
  p.setShader(null);if(effect!=0){p.setColor(effect==2?((int)(80+150*(.5+.5*Math.sin(phase*Math.PI/180)))<<24)|0x00ffffff:0xddffffff);p.setStrokeWidth(effect==3?w:w*.65f);if(effect==2)c.drawPath(path,p);else {float at=phase/360f*len;piece(c,p,pm,len,at,at+len*(effect==3?.10f:.065f));}}p.setStyle(Paint.Style.FILL);p.setStrokeCap(Paint.Cap.BUTT);
 }
 static void piece(Canvas c,Paint p,PathMeasure pm,float len,float a,float b){float span=b-a;if(span<=0||len<=0)return;float start=(a%len+len)%len;Path part=new Path();pm.getSegment(start,Math.min(len,start+span),part,true);if(start+span>len)pm.getSegment(0,Math.min(len,start+span-len),part,true);c.drawPath(part,p);}
}
