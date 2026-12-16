package com.punchring.app;
import android.app.*;import android.content.*;import android.content.res.Configuration;import android.graphics.*;import android.hardware.display.DisplayManager;import android.net.*;import android.media.*;import android.os.*;import android.provider.Settings;import android.view.*;
public class RingService extends Service implements SharedPreferences.OnSharedPreferenceChangeListener {
 static final String STOP="stop",CHANNEL="ring_running";
 WindowManager wm; RingView view; Handler h=new Handler(Looper.getMainLooper()); DisplayManager dm; int battery=100; boolean charge,screen,registered; int lastAlert=-1; long widgetAt;
 final BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){String a=i.getAction();if(Intent.ACTION_SCREEN_OFF.equals(a))screen=false;else if(Intent.ACTION_SCREEN_ON.equals(a)||Intent.ACTION_USER_PRESENT.equals(a))screen=true;else if(Intent.ACTION_BATTERY_CHANGED.equals(a)){int before=battery;boolean was=charge;battery=Math.max(0,Math.min(100,100*i.getIntExtra("level",100)/Math.max(1,i.getIntExtra("scale",100))));charge=i.getIntExtra("plugged",0)!=0;int limit=State.prefs(c).getInt("chargeLimit",80);if(!charge||battery<limit)lastAlert=-1;if(charge&&battery>=limit&&(before<limit||!was)&&lastAlert!=limit&&State.prefs(c).getBoolean("chargeAlert",false)){lastAlert=limit;getSystemService(NotificationManager.class).notify(3,new Notification.Builder(c,"ring_alert").setSmallIcon(R.drawable.ic_ring).setContentTitle("충전 목표 도달").setContentText("배터리 "+battery+"%").setAutoCancel(true).build());}RingWidget.refresh(c);}update();}};
 final DisplayManager.DisplayListener displays=new DisplayManager.DisplayListener(){public void onDisplayAdded(int id){update();}public void onDisplayRemoved(int id){update();}public void onDisplayChanged(int id){update();}};
 final Runnable tick=new Runnable(){public void run(){TimerController.finish(RingService.this);update();boolean timer=State.remaining(RingService.this)>0;if(timer&&SystemClock.elapsedRealtime()-widgetAt>10000){RingWidget.refresh(RingService.this);widgetAt=SystemClock.elapsedRealtime();}h.postDelayed(this,screen&&charge&&State.prefs(RingService.this).getBoolean("animate",true)?100:screen?1000:5000);}};
 PendingIntent open(){return PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
 @Override public void onCreate(){super.onCreate();State.migrateFit(this);NotificationManager n=getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel(CHANNEL,"배터리 링 실행",NotificationManager.IMPORTANCE_LOW));n.createNotificationChannel(new NotificationChannel("ring_alert","충전 목표",NotificationManager.IMPORTANCE_DEFAULT));wm=getSystemService(WindowManager.class);dm=getSystemService(DisplayManager.class);dm.registerDisplayListener(displays,h);battery=State.battery(this);charge=State.charging(this);screen=getSystemService(PowerManager.class).isInteractive();IntentFilter f=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_USER_PRESENT);f.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(receiver,f);registered=true;State.prefs(this).registerOnSharedPreferenceChangeListener(this);}
 @Override public int onStartCommand(Intent i,int flags,int startId){if(i!=null&&STOP.equals(i.getAction())){State.prefs(this).edit().putBoolean("enabled",false).apply();stopSelf();return START_NOT_STICKY;}if(!Settings.canDrawOverlays(this)||!State.prefs(this).getBoolean("enabled",false)){stopSelf();return START_NOT_STICKY;}PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,RingService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);startForeground(1,new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_ring).setContentTitle("PunchRing 실행 중").setContentText("배터리 링 · 타이머").setOngoing(true).setContentIntent(open()).addAction(new Notification.Action.Builder(null,"끄기",stop).build()).build());h.removeCallbacks(tick);h.post(tick);return START_STICKY;}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);update();}
 @Override public void onSharedPreferenceChanged(SharedPreferences s,String key){h.post(()->{update();RingWidget.refresh(this);});}
 float ringStroke(){return Math.max(1f,dp(State.prefs(this).getInt("width",1)));}
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 void remove(){if(view!=null){try{wm.removeView(view);}catch(RuntimeException ignored){}view=null;}}
 void update(){if(!Settings.canDrawOverlays(this)){remove();return;}SharedPreferences s=State.prefs(this);boolean locked=getSystemService(KeyguardManager.class).isKeyguardLocked();if(!screen||!s.getBoolean("enabled",false)||(locked&&s.getBoolean("hideLock",true))||(s.getBoolean("hideLandscape",false)&&getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE)||(s.getBoolean("onlyCharge",false)&&!charge&&State.remaining(this)==0)){remove();return;}
  HoleGeometry g=HoleGeometry.detect(this,wm);Rect bounds=g.screen;String k=HoleGeometry.profile(g.inner,bounds);if(ForegroundTracker.hide(this)){remove();return;}
  boolean duo=s.getInt(k+"mode",0)==1;
  if(!s.getBoolean(k+"show",true)||(!duo&&g.hole==null)){remove();return;}
  boolean exact=s.getBoolean("exactFit",true);float stroke=ringStroke();
  float x=(duo?bounds.width()-dp(24):g.hole.centerX())+s.getInt(k+"pixelX",0),y=(duo?dp(16):g.hole.centerY())+s.getInt(k+"pixelY",0);
  float r=duo?Math.max(dp(5),dp(9)+s.getInt(k+"pixelRadius",0)):HoleGeometry.radius(g.hole,stroke,s.getInt(k+"gapPx",1),s.getInt(k+"pixelRadius",0));
  if(!exact){x+=dp(s.getInt(k+"x",0));y+=dp(s.getInt(k+"y",0));r=Math.max(dp(4),r+dp(s.getInt(k+"radius",0)));}
  // Never move the lens centre to fake a fit; shrink to stay inside the display.
  float edge=Math.min(Math.min(x,bounds.width()-x),Math.min(y,bounds.height()-y));
  float decoration=s.getInt("ornament",0)==0?stroke/2f:stroke*3f;
  r=Math.min(r,edge-decoration-1f);
  if(r<stroke/2f+1f){remove();return;}
  int pad=(int)Math.ceil(r+decoration+dp(3));
  String label=label(s);
  boolean interactive=s.getBoolean("ringTouch",false)&&!locked&&!ForegroundTracker.home(this)&&!getPackageName().equals(ForegroundTracker.current);
  boolean dyn=s.getBoolean(k+"dynamic",s.getBoolean("dynamic",false));
  // Extra labels are a separate compact chip BELOW the status bar, never over system icons.
  Paint measure=new Paint(3);measure.setTextSize(dp(Math.min(12,s.getInt("textSize",11))));
  measure.setTypeface(Typeface.create("sans-serif-medium",0));
  int maxLabel=Math.max(0,Math.min(dp(156),bounds.width()-dp(24)));
  label=android.text.TextUtils.ellipsize(label,new android.text.TextPaint(measure),maxLabel,android.text.TextUtils.TruncateAt.END).toString();
  int labelW=label.isEmpty()?0:(int)Math.ceil(measure.measureText(label))+dp(18);
  android.graphics.Insets safe=wm.getMaximumWindowMetrics().getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()|WindowInsets.Type.displayCutout());
  int chipTop=Math.max(safe.top+dp(4),(int)Math.ceil(y+r+decoration+dp(5)));
  int chipH=dp(28);
  float chipX=Math.max(dp(6)+labelW/2f,Math.min(bounds.width()-dp(6)-labelW/2f,x));
  if(chipTop+chipH>bounds.height()){label="";labelW=0;}
  int l=Math.max(0,(int)Math.floor(x-pad)),right=Math.min(bounds.width(),(int)Math.ceil(x+pad)),top=Math.max(0,(int)Math.floor(y-pad)),bottom=Math.min(bounds.height(),(int)Math.ceil(y+pad));
  if(labelW>0){l=Math.min(l,(int)Math.floor(chipX-labelW/2f));right=Math.max(right,(int)Math.ceil(chipX+labelW/2f));bottom=Math.max(bottom,chipTop+chipH);}
  if(right<=l||bottom<=top){remove();return;}
  WindowManager.LayoutParams p=new WindowManager.LayoutParams(right-l,bottom-top,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|(interactive?0:WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,PixelFormat.TRANSLUCENT);p.gravity=Gravity.TOP|Gravity.LEFT;p.x=l;p.y=top;p.alpha=Math.min(.79f,s.getInt("opacity",79)/100f);p.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;p.setFitInsetsTypes(0);if(view==null){view=new RingView();view.assign(x,y,r,label,interactive,dyn,chipX,chipTop,labelW,chipH);try{wm.addView(view,p);}catch(RuntimeException e){view=null;}}else{view.assign(x,y,r,label,interactive,dyn,chipX,chipTop,labelW,chipH);WindowManager.LayoutParams old=(WindowManager.LayoutParams)view.getLayoutParams();if(old.x!=p.x||old.y!=p.y||old.width!=p.width||old.height!=p.height||old.alpha!=p.alpha||old.flags!=p.flags)try{wm.updateViewLayout(view,p);}catch(RuntimeException e){remove();}}if(view!=null)view.invalidate();}
 String label(SharedPreferences s){StringBuilder out=new StringBuilder();long rem=State.remaining(this);if(rem>0&&s.getBoolean("timerText",true))out.append(s.getLong("paused",0)>0?"Ⅱ ":"").append(State.time(rem));else if(s.getBoolean("percent",false))out.append(battery).append('%');if(s.getBoolean("extra",false))add(out,Extras.label(this));if(s.getBoolean(HoleGeometry.current(this)+"dynamic",s.getBoolean("dynamic",false))){add(out,MediaNotice.label(this));}if(!s.getBoolean("status",false))return out.toString();if(charge&&s.getBoolean("iconCharge",true))add(out,"⚡");boolean air=Settings.Global.getInt(getContentResolver(),Settings.Global.AIRPLANE_MODE_ON,0)==1;if(air&&s.getBoolean("iconAir",true))add(out,"✈");if(s.getBoolean("iconNet",true)){ConnectivityManager cm=getSystemService(ConnectivityManager.class);NetworkCapabilities nc=cm.getNetworkCapabilities(cm.getActiveNetwork());if(nc!=null&&nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))add(out,"Wi-Fi");else if(nc!=null&&nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))add(out,"데이터");else if(!air)add(out,"×");}if(s.getBoolean("iconSound",true)){int m=getSystemService(AudioManager.class).getRingerMode();if(m==AudioManager.RINGER_MODE_SILENT)add(out,"무음");else if(m==AudioManager.RINGER_MODE_VIBRATE)add(out,"진동");}if(s.getBoolean("iconBluetooth",false)){try{android.bluetooth.BluetoothManager bm=getSystemService(android.bluetooth.BluetoothManager.class);if(bm!=null&&bm.getAdapter()!=null&&bm.getAdapter().isEnabled())add(out,"BT");}catch(SecurityException ignored){}}if(s.getBoolean("iconSaver",true)&&getSystemService(PowerManager.class).isPowerSaveMode())add(out,"절전");return out.toString();}
 void add(StringBuilder s,String a){if(a==null||a.isEmpty())return;if(s.length()>0)s.append("  ");s.append(a);}
 @Override public void onDestroy(){h.removeCallbacksAndMessages(null);State.prefs(this).unregisterOnSharedPreferenceChangeListener(this);if(registered)unregisterReceiver(receiver);if(dm!=null)dm.unregisterDisplayListener(displays);remove();super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
 class RingView extends View {Paint p=new Paint(3);float screenX,screenY,r,chipX;int chipTop,chipW,chipH;String label="";boolean interactive,dynamic;long down;float downX,downY,expansion=0;RingView(){super(RingService.this);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}void assign(float a,float b,float c,String d,boolean t,boolean dyn,float cx,int cy,int cw,int ch){screenX=a;screenY=b;r=c;label=d;interactive=t;dynamic=dyn;chipX=cx;chipTop=cy;chipW=cw;chipH=ch;}
 @Override public boolean onTouchEvent(MotionEvent e){if(!interactive)return false;if(e.getActionMasked()==MotionEvent.ACTION_DOWN){down=SystemClock.elapsedRealtime();downX=e.getX();downY=e.getY();return true;}if(e.getActionMasked()==MotionEvent.ACTION_UP){if(Math.abs(e.getX()-downX)<dp(24)&&Math.abs(e.getY()-downY)<dp(24)&&!ForegroundTracker.hide(RingService.this)&&!MediaNotice.locked(RingService.this)){Intent i=new Intent(RingService.this,DynamicPanel.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("notices",SystemClock.elapsedRealtime()-down>=500);try{startActivity(i);}catch(RuntimeException ignored){}}return true;}return true;}
 @Override protected void onDraw(Canvas c){int[] loc=new int[2];getLocationOnScreen(loc);float x=screenX-loc[0],y=screenY-loc[1];SharedPreferences s=State.prefs(RingService.this);long rem=State.remaining(RingService.this);boolean timer=rem>0;float f=timer?Math.min(1,rem/(float)Math.max(1,s.getLong("total",1))):battery/100f;int color=timer?s.getInt("timerColor",0xff7faaff):ForegroundTracker.color(RingService.this,State.color(RingService.this,battery));State.styledFit(RingService.this,c,p,x,y,r,ringStroke(),f,color,charge&&!timer,(SystemClock.elapsedRealtime()%1800)/5f,timer);
 if(s.getBoolean("signalDots",false)){
  int bars=Extras.wifiBars(RingService.this);
  if(bars>=0 && y+r+dp(4)<getHeight()-dp(1)){float d=dp(2.5f);p.setStyle(Paint.Style.FILL);for(int i=0;i<4;i++){p.setColor(i<bars?color:0x66707884);c.drawCircle(x+(i-1.5f)*d*1.5f,y+r+dp(4),dp(1),p);}}
 }
 if(!label.isEmpty()&&chipW>0){
  float target=1f;expansion+=(target-expansion)*.3f;if(expansion<.98f)postInvalidateOnAnimation();
  float cx=chipX-loc[0],cy=chipTop-loc[1];float half=chipW/2f;
  p.reset();p.setAntiAlias(true);p.setStyle(Paint.Style.FILL);p.setColor(s.getInt(HoleGeometry.current(RingService.this)+"barColor",0xff20232b));p.setAlpha((int)(230*expansion));
  c.drawRoundRect(cx-half,cy,cx+half,cy+chipH,dp(14),dp(14),p);
  p.setColor(s.getInt("textColor",Color.WHITE));p.setAlpha((int)(255*expansion));p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-medium",0));p.setTextSize(dp(Math.min(12,s.getInt("textSize",11))));
  c.drawText(label,cx,cy+chipH/2f-(p.ascent()+p.descent())/2,p);
 }else expansion=0;
 }
 }
}
