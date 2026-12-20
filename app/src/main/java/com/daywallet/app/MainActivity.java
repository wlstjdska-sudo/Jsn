package com.daywallet.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.text.NumberFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import android.appwidget.AppWidgetManager;
import android.hardware.biometrics.BiometricPrompt;
import android.hardware.biometrics.BiometricManager;
import java.util.*;
import java.util.regex.*;

public class MainActivity extends Activity {
    static final int WHITE=0xffFFFFFF, GREEN=0xff163B34, LIME=0xffD8F497, DEEP=0xff172B26;
    int BG=0xffF5F6F2,CARD=WHITE,INK=DEEP,MUTED=0xff687B73,LINE=0xffE5EAE3,ORANGE=0xffAF4A2C,ACCENT=GREEN,SOFT=0xffEAF2DF,SOFTWARN=0xffFFF0E8,SEGMENT=0xffE8ECE5;
    boolean dark=false,wide=false,locked=false,authenticating=false;long pausedAt=0;String pendingMemoId="";
    static final String[] TABS={"홈","내역","분석","차량","설정"};
    LinearLayout frame,screen,nav; ScrollView scroll;
    int tab=0, period=0, ledgerFilter=0; long lastRev=-1; String ledgerQuery="",ledgerCategory="전체";LocalDate ledgerDate=null;YearMonth calendar=YearMonth.now();
    final Handler h=new Handler(Looper.getMainLooper());
    final Runnable ticker=new Runnable(){public void run(){if(!locked&&lastRev!=WalletStore.rev(MainActivity.this))render(true);h.postDelayed(this,1700);}};
    final NumberFormat won=NumberFormat.getIntegerInstance(Locale.KOREA);
    String money(long x){return won.format(x)+"원";}
    String num(double n){return String.format(Locale.KOREA,"%,.1f",n);}
    int dp(float n){return Math.round(getResources().getDisplayMetrics().density*n);}
    @Override public void onCreate(Bundle b){dark=WalletStore.prefs(this).getBoolean("dark",false);setTheme(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);super.onCreate(b);if(dark){BG=0xff101713;CARD=0xff1E2A24;INK=0xffF0F5ED;MUTED=0xffA7BAB0;LINE=0xff324137;ORANGE=0xffFFBEA1;ACCENT=0xffCFEA9C;SOFT=0xff304335;SOFTWARN=0xff53382F;SEGMENT=0xff26362C;}
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(CARD);getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(b!=null){tab=b.getInt("tab",0);period=b.getInt("period",0);pendingMemoId=b.getString("pendingMemoId","");}receiveMemoIntent(getIntent());
        locked=WalletStore.prefs(this).getBoolean("lock",false);if(locked){getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);lockScreen();}else render(false);
        WalletAlerts.schedule(this);
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putInt("tab",tab);b.putInt("period",period);b.putString("pendingMemoId",pendingMemoId);super.onSaveInstanceState(b);}
    @Override public void onResume(){super.onResume();if(!authenticating&&pausedAt>0&&System.currentTimeMillis()-pausedAt>30000&&WalletStore.prefs(this).getBoolean("lock",false))locked=true;if(locked){lockScreen();if(!authenticating)unlock();}else {render(true);showPendingMemo();maybeRequestMemoPermission();}h.removeCallbacks(ticker);h.postDelayed(ticker,1700);}
    @Override public void onPause(){super.onPause();pausedAt=System.currentTimeMillis();h.removeCallbacks(ticker);}
    void lockScreen(){LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(dp(24),dp(24),dp(24),dp(24));l.setBackgroundColor(BG);TextView name=text("하루지갑+",30,INK,true);name.setGravity(Gravity.CENTER);add(l,name);gap(l,14);TextView info=text("개인정보 보호를 위해 잠겨 있습니다.",15,MUTED,false);info.setGravity(Gravity.CENTER);add(l,info);gap(l,22);buttonIn(l,"지문 또는 화면 잠금으로 열기",WHITE,GREEN,this::unlock);setContentView(l);}
    void unlock(){if(authenticating)return;KeyguardManager k=getSystemService(KeyguardManager.class);if(k==null||!k.isDeviceSecure()){locked=false;WalletStore.set(this,"lock",false);render(false);showPendingMemo();maybeRequestMemoPermission();return;}
        authenticating=true;
        if(Build.VERSION.SDK_INT>=30){try{new BiometricPrompt.Builder(this).setTitle("하루지갑+ 잠금 해제").setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK|BiometricManager.Authenticators.DEVICE_CREDENTIAL).build().authenticate(new CancellationSignal(),getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
          public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r){authenticating=false;locked=false;pausedAt=0;render(false);showPendingMemo();maybeRequestMemoPermission();}
          public void onAuthenticationError(int code,CharSequence msg){authenticating=false;toast(msg.toString());}
        });return;}catch(Exception ex){authenticating=false;}}
        Intent i=k.createConfirmDeviceCredentialIntent("하루지갑+","화면 잠금으로 본인 확인");if(i!=null){authenticating=true;startActivityForResult(i,91);}else authenticating=false;
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);receiveMemoIntent(i);if(!locked)showPendingMemo();}
    void receiveMemoIntent(Intent i){if(i!=null&&"com.daywallet.OPEN_MEMO".equals(i.getAction())){String id=i.getStringExtra(MemoReceiver.ENTRY);if(id!=null&&!id.isEmpty()&&id.length()<=100)pendingMemoId=id;i.removeExtra(MemoReceiver.ENTRY);}}
    void showPendingMemo(){if(locked||pendingMemoId.isEmpty())return;String id=pendingMemoId;pendingMemoId="";h.post(()->{if(locked){pendingMemoId=id;return;}WalletStore.Entry e=WalletStore.memoTarget(WalletStore.list(this),id);if(e==null)toast("결제 내역을 찾을 수 없습니다.");else memoDialog(e);});}
    void maybeRequestMemoPermission(){if(Build.VERSION.SDK_INT>=33&&WalletStore.prefs(this).getBoolean("memoAlert",true)&&!WalletStore.prefs(this).getBoolean("memoPermissionAsked",false)&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){WalletStore.prefs(this).edit().putBoolean("memoPermissionAsked",true).apply();requestNotify();}}
    GradientDrawable shape(int color,int r){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(r));return d;}
    GradientDrawable border(int color,int r,int stroke){GradientDrawable d=shape(color,r);d.setStroke(dp(1),stroke);return d;}
    TextView text(String s,float size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);t.setLineSpacing(dp(3),1);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    void gap(LinearLayout l,int n){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    void weight(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    TextView button(String label,int fg,int bg,Runnable action){TextView b=text(label,14,fg,true);b.setGravity(Gravity.CENTER);b.setBackground(shape(bg,13));b.setPadding(dp(12),dp(13),dp(12),dp(13));b.setMinHeight(dp(44));b.setOnClickListener(v->action.run());return b;}
    void buttonIn(LinearLayout l,String label,int fg,int bg,Runnable r){add(l,button(label,fg,bg,r));}
    LinearLayout card(LinearLayout l,int color,int padding){LinearLayout x=col();x.setPadding(dp(padding),dp(padding),dp(padding),dp(padding));x.setBackground(shape(color,20));add(l,x);return x;}
    void hline(LinearLayout l){View v=new View(this);v.setBackgroundColor(LINE);l.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    void heading(String title,String action,Runnable r){LinearLayout h=row();weight(h,text(title,20,INK,true));if(action!=null){TextView a=text(action,13,ACCENT,true);a.setPadding(dp(8),dp(8),0,dp(8));a.setOnClickListener(v->r.run());h.addView(a);}add(screen,h);gap(screen,12);}
    void sub(LinearLayout p,String s){add(p,text(s,13,MUTED,false));}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    String day(long t){return WalletStore.date(t).format(DateTimeFormatter.ofPattern("M월 d일 (E)",Locale.KOREAN));}
    String whenEntry(WalletStore.Entry e){return e.dateOnly?WalletStore.date(e.time).format(DateTimeFormatter.ofPattern("M/d",Locale.KOREAN))+" · 시각 미기록":when(e.time);}
    String when(long t){return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M/d HH:mm",Locale.KOREAN));}
    boolean access(){String s=Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");if(s==null)return false;ComponentName mine=new ComponentName(this,PaymentListener.class);for(String x:s.split(":")){ComponentName n=ComponentName.unflattenFromString(x);if(mine.equals(n))return true;}return false;}
    void openAccess(){try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}catch(Exception ex){toast("설정에서 알림 접근 권한을 찾아주세요.");}}
    void selectTab(int i){tab=i;render(false);}
    void render(boolean keepScroll){
        if(locked){lockScreen();return;}int y=keepScroll&&scroll!=null?scroll.getScrollY():0;lastRev=WalletStore.rev(this);
        ArrayList<WalletStore.Entry> list=WalletStore.list(this);wide=getResources().getConfiguration().screenWidthDp>=580;
        frame=wide?row():col();frame.setGravity(Gravity.TOP);frame.setBackgroundColor(BG);
        frame.setOnApplyWindowInsetsListener((v,insets)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets ie=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(ie.left,ie.top,ie.right,ie.bottom);}else v.setPadding(0,insets.getSystemWindowInsetTop(),0,insets.getSystemWindowInsetBottom());return insets;});
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        screen=col();screen.setPadding(dp(wide?26:19),dp(17),dp(wide?26:19),dp(28));scroll.addView(screen,new ScrollView.LayoutParams(-1,-2));
        nav=wide?col():row();nav.setPadding(dp(8),dp(8),dp(8),dp(8));nav.setBackgroundColor(CARD);
        String[] symbols={"⌂","≡","◫","⛽","⚙"};
        if(wide){TextView logo=text("하루\n지갑+",19,ACCENT,true);logo.setGravity(Gravity.CENTER);add(nav,logo);gap(nav,18);}
        for(int i=0;i<TABS.length;i++){final int j=i;LinearLayout cell=col();cell.setGravity(Gravity.CENTER);cell.setPadding(dp(3),dp(8),dp(3),dp(8));cell.setBackground(shape(tab==i?SOFT:CARD,14));TextView sym=text(symbols[i],20,tab==i?ACCENT:MUTED,true);sym.setGravity(Gravity.CENTER);add(cell,sym);gap(cell,3);TextView name=text(TABS[i],12,tab==i?ACCENT:MUTED,tab==i);name.setGravity(Gravity.CENTER);add(cell,name);LinearLayout.LayoutParams lp=wide?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));nav.addView(cell,lp);cell.setOnClickListener(v->selectTab(j));}
        if(wide){frame.addView(nav,new LinearLayout.LayoutParams(dp(84),-1));frame.addView(scroll,new LinearLayout.LayoutParams(0,-1,1));}else{frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));add(frame,nav);}
        if(tab==0)home(list);if(tab==1)ledger(list);if(tab==2)analytics(list);if(tab==3)fuel(list);if(tab==4)settings(list);
        setContentView(frame);frame.requestApplyInsets();if(y>0)scroll.post(()->scroll.scrollTo(0,y));
    }
    void top(String name,String note){add(screen,text(name,29,INK,true));gap(screen,5);sub(screen,note);gap(screen,22);}
    void segments(LinearLayout target,String[] labels,int chosen,java.util.function.IntConsumer on){LinearLayout r=row();r.setBackground(shape(SEGMENT,15));r.setPadding(dp(4),dp(4),dp(4),dp(4));for(int i=0;i<labels.length;i++){final int j=i;TextView t=button(labels[i],i==chosen?INK:MUTED,i==chosen?CARD:SEGMENT,()->on.accept(j));weight(r,t);}add(target,r);}
    void home(ArrayList<WalletStore.Entry> list){
        LinearLayout head=row();LinearLayout title=col();add(title,text("하루지갑+",30,INK,true));gap(title,4);sub(title,LocalDate.now().format(DateTimeFormatter.ofPattern("M월 d일 EEEE",Locale.KOREAN)));weight(head,title);
        head.addView(button("＋ 기록",WHITE,GREEN,()->edit(null,false)));add(screen,head);gap(screen,18);
        if(!access()){LinearLayout alert=card(screen,SOFTWARN,16);add(alert,text("자동 기록을 켜주세요",16,INK,true));gap(alert,6);sub(alert,"결제 알림 접근 권한을 허용하면 내역을 자동으로 기록합니다.");gap(alert,10);buttonIn(alert,"알림 접근 권한 설정",WHITE,GREEN,this::openAccess);gap(screen,14);}
        else{LinearLayout connectedRow=row();weight(connectedRow,text(PaymentListener.connected?"● 자동 기록 연결됨":"○ 자동 기록 연결 확인 필요",12,PaymentListener.connected?ACCENT:ORANGE,true));TextView check=text("설정 ›",12,MUTED,true);check.setOnClickListener(v->selectTab(4));connectedRow.addView(check);add(screen,connectedRow);gap(screen,14);}
        segments(screen,WalletStore.PERIODS,period,i->{period=i;render(true);});gap(screen,12);
        long cap=period==0?WalletStore.todayLimit(this,list):WalletStore.budget(this,period),spent=WalletStore.spend(this,list,period);
        boolean has=period==0?WalletStore.hasBudget(this):cap>0;
        LinearLayout hero=card(screen,GREEN,22);add(hero,text(has?(period==0?"오늘 사용 가능":WalletStore.PERIODS[period]+" 남은 용돈"):WalletStore.PERIODS[period]+" 용돈 지출",14,0xffBFD6C8,true));gap(hero,12);add(hero,text(money(has?cap-spent:spent),36,has&&cap-spent<0?0xffFFB99E:LIME,true));gap(hero,10);
        add(hero,text(has?"사용 "+money(spent)+"  /  한도 "+money(cap):"용돈 한도를 설정해 보세요.",13,WHITE,false));gap(hero,14);bar(hero,cap>0?spent/(double)cap:0,0xff406158,spent>=cap&&has?0xffFFB99E:LIME);gap(hero,12);
        if(period==0&&has){long carry=WalletStore.carry(this,list);add(hero,text("잔여 기간과 지출에 맞춰 매일 재계산"+(carry!=0?" · 이월 "+money(carry):""),12,0xffD4E7D8,false));gap(hero,10);}
        buttonIn(hero,"용돈·월급날 설정",DEEP,LIME,this::budgetDialog);gap(screen,14);
        LinearLayout summary=card(screen,CARD,17);
        for(int i=0;i<3;i++){long b=i==0?WalletStore.todayLimit(this,list):WalletStore.budget(this,i),used=WalletStore.spend(this,list,i);boolean enabled=i==0?WalletStore.hasBudget(this):b>0;LinearLayout r=row();LinearLayout a=col();add(a,text(WalletStore.PERIODS[i]+(i==0?" · 조정 한도":""),13,MUTED,true));gap(a,4);add(a,text(!enabled?"한도 미설정":money(b-used)+" 남음",16,enabled&&used>b?ORANGE:INK,true));weight(r,a);r.addView(text(money(used),15,MUTED,false));add(summary,r);if(i<2){gap(summary,12);hline(summary);gap(summary,12);}}
        gap(screen,14);
        Set<String> fullCancel=WalletStore.fullCancelled(list);int review=0,fuel=0;long owed=0;for(WalletStore.Entry e:list){if(e.status.equals("review"))review++;if(e.counted()&&e.fuel&&!e.cancel&&(e.odo<=0||e.liters<=0))fuel++;if(e.counted()&&!e.cancel&&!fullCancel.contains(e.id))owed+=Math.max(0,e.expected-e.received);}
        if(review>0||fuel>0||owed>0){heading("확인할 내역",null,null);LinearLayout a=card(screen,CARD,15);if(review>0){buttonIn(a,"중복·금액·취소 확인  "+review+"건  ›",ORANGE,SOFTWARN,()->{ledgerFilter=1;ledgerDate=null;selectTab(1);});}if(fuel>0){gap(a,8);buttonIn(a,"주유 정보 입력  "+fuel+"건  ›",ACCENT,SOFT,()->selectTab(3));}if(owed>0){gap(a,8);buttonIn(a,"받을 정산금  "+money(owed)+"  ›",ACCENT,SOFT,()->{ledgerFilter=3;ledgerDate=null;selectTab(1);});}gap(screen,18);}
        heading("최근 결제","전체 ›",()->{resetLedger();selectTab(1);});int n=0;for(WalletStore.Entry e:list)if(e.counted()){entryCard(e);if(++n>=5)break;}
        if(n==0){LinearLayout empty=card(screen,CARD,20);add(empty,text("아직 기록된 지출이 없습니다.",16,INK,true));gap(empty,7);sub(empty,"결제하면 이곳에 표시됩니다.");}
    }
    void resetLedger(){ledgerFilter=0;ledgerDate=null;ledgerQuery="";ledgerCategory="전체";}
    void bar(LinearLayout parent,double part,int bg,int fg){LinearLayout track=row();track.setBackground(shape(bg,8));float p=(float)Math.max(0,Math.min(1,part));if(p>0){View v=new View(this);v.setBackground(shape(fg,8));track.addView(v,new LinearLayout.LayoutParams(0,dp(8),p));}if(p<1)track.addView(new View(this),new LinearLayout.LayoutParams(0,dp(8),1-p));add(parent,track);}
    void entryCard(WalletStore.Entry e){
        LinearLayout x=card(screen,CARD,15);LinearLayout r=row();LinearLayout left=col();TextView merchantTitle=text(e.merchant,16,INK,true);merchantTitle.setMaxLines(2);merchantTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);add(left,merchantTitle);gap(left,5);sub(left,e.category+" · "+whenEntry(e));gap(left,4);String label=e.sources()+(e.events.size()>1?" · 알림 "+e.events.size()+"개 통합":"");if(e.fixed)label+=" · 용돈 제외";if(e.installments>1)label+=" · "+e.installments+"개월 할부";sub(left,label);weight(r,left);
        LinearLayout right=col();right.setGravity(Gravity.RIGHT);TextView a=text(e.amount==0?"금액 확인":(e.cancel?"+":"−")+money(e.amount),16,e.cancel?ACCENT:INK,true);a.setGravity(Gravity.RIGHT);a.setMaxLines(1);a.setAutoSizeTextTypeUniformWithConfiguration(10,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);right.addView(a,new LinearLayout.LayoutParams(-1,-2));gap(right,4);String status=e.status.equals("review")?"확인 대기":e.status.equals("ignored")?"집계 제외":e.cancel?"취소":e.received>0?"본인 "+money(e.personalAmount()):e.expected>0?"정산 대기":e.fixed?"고정·업무비":"";TextView st=text(status,11,e.status.equals("review")?ORANGE:MUTED,true);st.setGravity(Gravity.RIGHT);add(right,st);LinearLayout.LayoutParams amountBounds=new LinearLayout.LayoutParams(dp(wide?138:119),-2);amountBounds.setMargins(dp(8),0,0,0);r.addView(right,amountBounds);add(x,r);
        if(!e.reason.isEmpty()&&e.status.equals("review")){gap(x,8);add(x,text(e.reason,12,ORANGE,false));}if(!e.note.isEmpty()){gap(x,7);TextView memo=text("메모 · "+e.note,12,MUTED,false);memo.setMaxLines(2);memo.setEllipsize(android.text.TextUtils.TruncateAt.END);add(x,memo);}x.setOnClickListener(v->details(e));gap(screen,8);
    }
    void ledger(ArrayList<WalletStore.Entry> list){
        top("결제 내역","수집된 알림과 직접 기록");segments(screen,new String[]{"확정","검토","제외","정산"},ledgerFilter,i->{ledgerFilter=i;render(false);});gap(screen,10);
        LinearLayout actions=row();weight(actions,button(ledgerQuery.isEmpty()?"검색":"검색: "+ledgerQuery,ACCENT,SOFT,this::searchDialog));View spacer=new View(this);actions.addView(spacer,new LinearLayout.LayoutParams(dp(6),1));weight(actions,button(ledgerCategory,ACCENT,SOFT,this::categoryFilter));actions.addView(new View(this),new LinearLayout.LayoutParams(dp(6),1));weight(actions,button("＋ 기록",WHITE,GREEN,()->edit(null,false)));add(screen,actions);gap(screen,10);
        if(ledgerDate!=null||!ledgerQuery.isEmpty()||!ledgerCategory.equals("전체")){String filter=(ledgerDate!=null?ledgerDate.toString()+" · ":"")+ledgerQuery+" "+ledgerCategory;buttonIn(screen,filter+"  × 필터 해제",ACCENT,SOFT,()->{resetLedger();render(false);});gap(screen,10);}
        int cnt=0;String last="";Set<String> canceled=WalletStore.fullCancelled(list);for(WalletStore.Entry e:list){
            if(ledgerFilter==3){if(!e.counted()||e.cancel||e.expected<=e.received||canceled.contains(e.id))continue;}else if(!e.status.equals(ledgerFilter==0?"ok":ledgerFilter==1?"review":"ignored"))continue;
            if(ledgerDate!=null&&!WalletStore.date(e.time).equals(ledgerDate))continue;if(!ledgerCategory.equals("전체")&&!ledgerCategory.equals(e.category))continue;if(!ledgerQuery.isEmpty()&&!(e.merchant+" "+e.category+" "+e.note+" "+e.sources()+" "+e.amount).toLowerCase(Locale.ROOT).contains(ledgerQuery.toLowerCase(Locale.ROOT)))continue;
            String d=day(e.time);if(!d.equals(last)){gap(screen,7);add(screen,text(d,13,MUTED,true));gap(screen,8);last=d;}entryCard(e);cnt++;
        }
        if(cnt==0){LinearLayout a=card(screen,CARD,20);add(a,text("표시할 내역이 없습니다.",16,INK,true));}
    }
    void searchDialog(){LinearLayout l=fields();EditText q=field(l,"가맹점·메모·금액·결제수단",ledgerQuery,InputType.TYPE_CLASS_TEXT);new AlertDialog.Builder(this).setTitle("결제 내역 검색").setView(l).setNegativeButton("취소",null).setPositiveButton("검색",(d,w)->{ledgerQuery=q.getText().toString().trim();render(false);}).show();}
    void categoryFilter(){ArrayList<String> l=new ArrayList<>();l.add("전체");l.addAll(Arrays.asList(WalletStore.CATEGORIES));String[] a=l.toArray(new String[0]);new AlertDialog.Builder(this).setTitle("카테고리").setSingleChoiceItems(a,Math.max(0,l.indexOf(ledgerCategory)),(d,w)->{ledgerCategory=a[w];d.dismiss();render(false);}).show();}
    void analytics(ArrayList<WalletStore.Entry> list){
        top("소비 분석","월급날 기준 용돈 지출과 실제 결제");LocalDate now=LocalDate.now(),start=WalletStore.start(this,2),end=WalletStore.end(this,2),prev=start.minusMonths(1);
        long current=WalletStore.spend(this,list,2),previous=WalletStore.rangeSpend(list,prev,start,false),gross=WalletStore.gross(this,list,2),all=WalletStore.rangeSpend(list,start,now.plusDays(1),true),fixed=all-current;
        long forecast=BudgetMath.monthlyForecast(current,ChronoUnit.DAYS.between(start,now)+1,ChronoUnit.DAYS.between(start,end));
        LinearLayout hero=card(screen,GREEN,20);add(hero,text("이번 용돈 기간 · "+start+" ~ "+end.minusDays(1),12,0xffBFD6C8,true));gap(hero,8);add(hero,text(money(current),32,LIME,true));gap(hero,8);add(hero,text("예상 월말 지출 "+money(forecast)+" · 현재 평균 기준",13,WHITE,false));gap(hero,8);add(hero,text("실제 승인액 합계 "+money(gross)+" / 제외 지출 "+money(fixed),12,WHITE,false));gap(screen,16);
        heading("기간별 소비",null,null);LinearLayout comp=card(screen,CARD,16);long max=Math.max(1,Math.max(current,previous));twoLabel(comp,"직전 용돈 기간",money(previous));gap(comp,7);bar(comp,previous/(double)max,LINE,MUTED);gap(comp,13);twoLabel(comp,"이번 용돈 기간 (진행 중)",money(current));gap(comp,7);bar(comp,current/(double)max,LINE,ACCENT);gap(comp,10);sub(comp,"두 기간의 전체 길이는 같지만 이번 기간은 아직 진행 중입니다.");gap(screen,16);
        heading("카테고리별 용돈 지출",null,null);LinearLayout cats=card(screen,CARD,16);HashMap<String,Long> totals=new HashMap<>();Set<String> canceled=WalletStore.fullCancelled(list);for(WalletStore.Entry e:list){long a=WalletStore.effect(e,start,now.plusDays(1),canceled,false);if(a!=0)totals.put(e.category,totals.getOrDefault(e.category,0L)+a);}
        ArrayList<Map.Entry<String,Long>> ordered=new ArrayList<>(totals.entrySet());ordered.sort((a,b)->Long.compare(b.getValue(),a.getValue()));long peak=1;for(Map.Entry<String,Long> e:ordered)peak=Math.max(peak,e.getValue());if(ordered.isEmpty())sub(cats,"아직 분석할 지출이 없습니다.");for(Map.Entry<String,Long> e:ordered){twoLabel(cats,e.getKey(),money(e.getValue()));gap(cats,6);bar(cats,e.getValue()/(double)peak,LINE,ACCENT);gap(cats,13);};gap(screen,16);
        heading("소비 습관",null,null);LinearLayout habit=card(screen,CARD,16);int noSpend=0,streak=0;long totalDays=ChronoUnit.DAYS.between(start,now)+1;boolean tracked=!list.isEmpty();LocalDate first=now;if(tracked)for(WalletStore.Entry e:list)if(e.counted()&&WalletStore.date(e.time).isBefore(first))first=WalletStore.date(e.time);LocalDate begin=first.isAfter(start)?first:start;
        if(tracked){for(LocalDate d=begin;!d.isAfter(now);d=d.plusDays(1))if(WalletStore.rangeSpend(list,d,d.plusDays(1),false)<=0)noSpend++;for(LocalDate d=now;!d.isBefore(first)&&WalletStore.rangeSpend(list,d,d.plusDays(1),false)<=0;d=d.minusDays(1))streak++;}
        twoLabel(habit,"이번 기간 무지출",tracked?noSpend+"일":"기록 필요");gap(habit,8);twoLabel(habit,"연속 무지출",tracked?streak+"일":"기록 필요");gap(habit,8);
        long today=WalletStore.spend(this,list,0);long days=ChronoUnit.DAYS.between(begin,now);long avg=days>0?WalletStore.rangeSpend(list,begin,now,false)/days:0;twoLabel(habit,"이전 하루 평균",days>0?money(avg):"기록 필요");gap(habit,8);
        if(days>=3&&avg>0&&today>avg*1.5)add(habit,text("오늘 지출이 평소 하루 평균보다 50% 이상 큽니다.",13,ORANGE,true));else sub(habit,"무지출은 수집된 확정 용돈 내역만 기준으로 합니다.");gap(screen,16);
        heading("소비 달력",null,null);calendarPanel(list);
        gap(screen,16);heading("반복 결제·구독",null,null);LinearLayout repeats=card(screen,CARD,16);ArrayList<WalletStore.Repeat> rs=WalletStore.repeats(list);if(rs.isEmpty())sub(repeats,"주기적으로 결제된 금액이 나타나면 자동으로 후보를 표시합니다.");for(WalletStore.Repeat r:rs){LinearLayout rr=row();LinearLayout a=col();add(a,text(r.latest.merchant,15,INK,true));gap(a,4);sub(a,(r.confirmed?"등록 완료":"반복 결제 후보")+" · "+(r.interval==1?"매주":"매월")+" · 예상 "+r.next());weight(rr,a);rr.addView(text(money(r.latest.amount),14,ACCENT,true));add(repeats,rr);rr.setOnClickListener(v->details(r.latest));gap(repeats,10);}
        gap(screen,16);heading("저축 목표","설정 ›",this::goalDialog);LinearLayout savings=card(screen,CARD,17);long goal=WalletStore.prefs(this).getLong("goal",0),saved=WalletStore.prefs(this).getLong("saved",0);add(savings,text(goal>0?money(saved)+" / "+money(goal):"목표를 설정해 보세요",20,INK,true));gap(savings,10);bar(savings,goal>0?saved/(double)goal:0,LINE,ACCENT);gap(savings,8);sub(savings,"저축액은 직접 기록합니다. 남은 용돈을 자동으로 저축액으로 처리하지 않습니다.");gap(screen,10);buttonIn(savings,"목표·저축액 입력",ACCENT,SOFT,this::goalDialog);
    }
    void twoLabel(LinearLayout l,String left,String right){LinearLayout r=row();weight(r,text(left,14,MUTED,false));r.addView(text(right,15,INK,true));add(l,r);}
    void calendarPanel(List<WalletStore.Entry> list){
        LinearLayout c=card(screen,CARD,12);LinearLayout head=row();head.addView(button("‹",ACCENT,SOFT,()->{calendar=calendar.minusMonths(1);render(true);}));TextView header=text(calendar.getYear()+"년 "+calendar.getMonthValue()+"월",17,INK,true);header.setGravity(Gravity.CENTER);weight(head,header);head.addView(button("›",ACCENT,SOFT,()->{calendar=calendar.plusMonths(1);render(true);}));add(c,head);gap(c,10);
        LinearLayout weekdays=row();for(String n:new String[]{"월","화","수","목","금","토","일"}){TextView t=text(n,11,MUTED,true);t.setGravity(Gravity.CENTER);weight(weekdays,t);}add(c,weekdays);gap(c,8);
        LocalDate d=calendar.atDay(1).minusDays(calendar.atDay(1).getDayOfWeek().getValue()-1);
        for(int w=0;w<6;w++){LinearLayout week=row();for(int i=0;i<7;i++,d=d.plusDays(1)){final LocalDate date=d;LinearLayout cell=col();cell.setGravity(Gravity.CENTER);boolean in=YearMonth.from(date).equals(calendar);long used=WalletStore.rangeSpend(list,date,date.plusDays(1),false);cell.setPadding(dp(1),dp(7),dp(1),dp(7));cell.setBackground(shape(date.equals(LocalDate.now())?SOFT:CARD,10));TextView n=text(in?String.valueOf(date.getDayOfMonth()):"",13,INK,true);n.setGravity(Gravity.CENTER);add(cell,n);gap(cell,4);TextView mini=text(!in||used==0?"·":used>=10000?String.format(Locale.KOREA,"%.1f만",used/10000.0):won.format(used),10,used>0?ORANGE:MUTED,false);mini.setGravity(Gravity.CENTER);add(cell,mini);weight(week,cell);if(in)cell.setOnClickListener(v->{resetLedger();ledgerDate=date;selectTab(1);});}add(c,week);if(d.getMonth()!=calendar.getMonth()&&w>=3)break;}
        gap(c,6);sub(c,"날짜를 누르면 해당 날짜의 실제 결제 내역을 볼 수 있습니다. 할부액은 달력에 배분됩니다.");
    }
    void goalDialog(){LinearLayout l=fields();SharedPreferences p=WalletStore.prefs(this);EditText goal=field(l,"목표 저축액 (원)",String.valueOf(p.getLong("goal",0)),amountType),saved=field(l,"현재까지 저축액 (원)",String.valueOf(p.getLong("saved",0)),amountType);AlertDialog d=new AlertDialog.Builder(this).setTitle("저축 목표").setView(l).setNegativeButton("취소",null).setPositiveButton("저장",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{long g=integer(goal),s=integer(saved);if(g<0||s<0||g>100000000000L||s>100000000000L)throw new IllegalArgumentException();p.edit().putLong("goal",g).putLong("saved",s).apply();WalletStore.changed(this);d.dismiss();render(true);}catch(Exception e){toast("올바른 금액을 입력하세요.");}}));d.show();}
    void fuel(ArrayList<WalletStore.Entry> list){
        String name=WalletStore.prefs(this).getString("vehicleName","RAV4");top(name+" 차량 관리","주유·실연비·유지비·정비 일정");
        ArrayList<WalletStore.FuelStat> stats=WalletStore.fuelStats(list);double km=0, liters=0,cost=0,latest=Double.NaN;long month=0,year=0,monthFuel=0;
        for(WalletStore.FuelStat f:stats)if(!Double.isNaN(f.km)){if(Double.isNaN(latest))latest=f.km;km+=f.distance;liters+=f.liters;cost+=f.cost;}
        for(WalletStore.Entry e:list)if(e.counted()&&e.vehicleCost()){if(WalletStore.inPeriod(this,e,2)){month+=e.signedAmount();if(e.fuel||e.category.equals("주유"))monthFuel+=e.signedAmount();}if(WalletStore.date(e.time).getYear()==LocalDate.now().getYear())year+=e.signedAmount();}
        LinearLayout hero=card(screen,GREEN,21);add(hero,text("최근 만탱크 기준 연비",14,0xffBFD6C8,true));gap(hero,10);add(hero,text(Double.isNaN(latest)?"— km/L":num(latest)+" km/L",34,LIME,true));gap(hero,12);add(hero,text("누적 평균  "+(liters>0?num(km/liters)+" km/L":"계산 전")+"  ·  km당 유류비 "+(km>0?money(Math.round(cost/km)):"계산 전"),13,WHITE,false));gap(hero,12);buttonIn(hero,"＋ 주유 기록",DEEP,LIME,()->edit(null,true));gap(screen,15);
        LinearLayout totals=card(screen,CARD,17);twoLabel(totals,"이번 용돈 기간 주유비",money(monthFuel));gap(totals,10);twoLabel(totals,"이번 용돈 기간 차량 유지비",money(month));gap(totals,10);twoLabel(totals,"올해 차량 유지비",money(year));gap(totals,10);twoLabel(totals,"최근 누적 주행거리",won.format(VehicleMath.odometer(this,list))+" km");gap(totals,10);buttonIn(totals,"＋ 정비·주차·보험 등 기록",ACCENT,SOFT,()->{WalletStore.Entry e=new WalletStore.Entry();e.category="차량정비";e.vehicle=true;edit(e,false);});gap(screen,15);
        heading("정비 일정","설정 ›",()->vehicleDialog(list));LinearLayout maint=card(screen,CARD,17);String due=VehicleMath.maintenanceNotice(this,list);if(!due.isEmpty()){add(maint,text(due,16,ORANGE,true));gap(maint,10);}SharedPreferences p=WalletStore.prefs(this);long odo=VehicleMath.odometer(this,list);
        for(String k:new String[]{"oil","tire","service"}){long base=p.getLong(k+"Odo",0),interval=p.getLong(k+"Interval",0);String date=p.getString(k+"Date","");String label=k.equals("oil")?"엔진오일":k.equals("tire")?"타이어":"정기점검";twoLabel(maint,label,base>0&&interval>0?won.format(base+interval-odo)+" km 남음":"거리 미설정");if(!date.isEmpty()){gap(maint,4);sub(maint,"예정일 "+date);}gap(maint,10);}
        sub(maint,"거리 주기와 날짜를 직접 설정하며, 결산 알림에서 임박한 정비를 알려드립니다.");gap(screen,15);
        heading("연비 추이",null,null);LinearLayout chart=card(screen,CARD,16);ArrayList<WalletStore.FuelStat> valid=new ArrayList<>();double max=1;for(WalletStore.FuelStat f:stats)if(!Double.isNaN(f.km)){valid.add(f);max=Math.max(max,f.km);if(valid.size()==6)break;}if(valid.isEmpty())sub(chart,"가득 주유 기록 두 건이 필요합니다. 부분 주유량도 함께 계산합니다.");for(WalletStore.FuelStat f:valid){twoLabel(chart,day(f.e.time),num(f.km)+" km/L");gap(chart,6);bar(chart,f.km/max,LINE,ACCENT);gap(chart,11);}
        if(valid.size()>=2){long d=ChronoUnit.DAYS.between(WalletStore.date(valid.get(valid.size()-1).e.time),WalletStore.date(valid.get(0).e.time));if(d>0){long mean=Math.round(d/(double)(valid.size()-1));gap(chart,6);sub(chart,"과거 주유 간격 기준 다음 가득 주유 예상: "+WalletStore.date(valid.get(0).e.time).plusDays(mean)+" (참고용)");}}
        gap(screen,15);heading("주유소별 단가·연비",null,null);LinearLayout stations=card(screen,CARD,16);HashMap<String,double[]> grouped=new HashMap<>();for(WalletStore.FuelStat f:stats){WalletStore.Entry e=f.e;if(e.liters<=0||e.amount<=0)continue;double[] a=grouped.computeIfAbsent(e.merchant,k->new double[4]);a[0]+=e.amount;a[1]+=e.liters;if(!Double.isNaN(f.km)){a[2]+=f.distance;a[3]+=f.liters;}}ArrayList<Map.Entry<String,double[]>> stationList=new ArrayList<>(grouped.entrySet());stationList.sort(Comparator.comparingDouble(e->e.getValue()[0]/e.getValue()[1]));if(stationList.isEmpty())sub(stations,"가격과 주유량을 기록하면 실제 결제 기준 평균 단가를 비교합니다.");int stationN=0;for(Map.Entry<String,double[]> st:stationList){double[] v=st.getValue();twoLabel(stations,st.getKey(),money(Math.round(v[0]/v[1]))+"/L");gap(stations,4);sub(stations,"평균 연비 "+(v[3]>0?num(v[2]/v[3])+" km/L":"계산 전")+" · 기록된 주유 기준");gap(stations,10);if(++stationN>=8)break;}
        gap(screen,15);heading("주유 기록",null,null);for(WalletStore.FuelStat f:stats){WalletStore.Entry e=f.e;LinearLayout card=card(screen,CARD,16);LinearLayout r=row();LinearLayout a=col();add(a,text(e.merchant,16,INK,true));gap(a,6);sub(a,whenEntry(e)+" · "+money(e.amount));weight(r,a);r.addView(text(e.odo>0&&e.liters>0?num(e.liters)+" L"+(e.litersEstimated?" (추정)":""):"입력 필요",15,e.odo>0&&e.liters>0?ACCENT:ORANGE,true));add(card,r);gap(card,10);sub(card,e.odo>0?"누적 "+won.format(Math.round(e.odo))+" km · "+(e.full?"가득 주유":"일부 주유"):"주행거리와 주유량을 입력해 주세요.");if(!Double.isNaN(f.km)){gap(card,7);add(card,text("구간 연비  "+num(f.km)+" km/L",17,ACCENT,true));}gap(card,10);buttonIn(card,"주유 정보 "+(e.odo>0?"수정":"입력"),ACCENT,SOFT,()->fuelDialog(e));gap(screen,8);}
        if(stats.isEmpty()){LinearLayout a=card(screen,CARD,20);sub(a,"주유소 결제 알림과 직접 기록이 이곳에 표시됩니다.");}
    }
    void vehicleDialog(List<WalletStore.Entry> list){
        SharedPreferences p=WalletStore.prefs(this);LinearLayout l=fields();EditText name=field(l,"차량명",p.getString("vehicleName","RAV4"),InputType.TYPE_CLASS_TEXT);EditText odo=field(l,"현재 누적 주행거리 (km)",String.valueOf(VehicleMath.odometer(this,list)),amountType);
        String[] ks={"oil","tire","service"}, labels={"엔진오일","타이어","정기점검"};EditText[][] es=new EditText[3][3];
        for(int i=0;i<3;i++){gap(l,16);add(l,text(labels[i],16,INK,true));es[i][0]=field(l,"마지막 교체·점검 누적 km (0 = 미설정)",String.valueOf(p.getLong(ks[i]+"Odo",0)),amountType);es[i][1]=field(l,"거리 주기 km (0 = 미설정)",String.valueOf(p.getLong(ks[i]+"Interval",0)),amountType);es[i][2]=field(l,"다음 예정일 (YYYY-MM-DD, 선택)",p.getString(ks[i]+"Date",""),InputType.TYPE_CLASS_TEXT);}
        AlertDialog d=new AlertDialog.Builder(this).setTitle("차량 및 정비 설정").setView(wrapped(l)).setNegativeButton("취소",null).setPositiveButton("저장",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{long o=integer(odo);if(o<0||o>2000000L)throw new IllegalArgumentException();SharedPreferences.Editor ed=p.edit().putString("vehicleName",name.getText().toString().trim().isEmpty()?"RAV4":name.getText().toString().trim()).putLong("currentOdo",o);
             for(int i=0;i<3;i++){long base=integer(es[i][0]),interval=integer(es[i][1]);String date=es[i][2].getText().toString().trim();if(base<0||interval<0||base>2000000||interval>2000000)throw new IllegalArgumentException();if(!date.isEmpty())LocalDate.parse(date);ed.putLong(ks[i]+"Odo",base).putLong(ks[i]+"Interval",interval).putString(ks[i]+"Date",date);}ed.apply();WalletStore.changed(this);d.dismiss();render(true);
        }catch(Exception ex){toast("거리와 날짜 형식(YYYY-MM-DD)을 확인하세요.");}}));d.show();
    }
    void toggle(LinearLayout l,String label,String key,boolean def,Runnable after){Switch s=new Switch(this);s.setText(label);s.setTextColor(INK);s.setTextSize(14);s.setPadding(0,dp(7),0,dp(7));s.setChecked(WalletStore.prefs(this).getBoolean(key,def));s.setOnCheckedChangeListener((b,v)->{WalletStore.set(this,key,v);if(after!=null)after.run();});add(l,s);}
    void settings(ArrayList<WalletStore.Entry> list){
        top("설정","예산, 자동 수집, 알림, 개인정보");
        LinearLayout a=card(screen,CARD,17);add(a,text("결제 알림 자동 수집",17,INK,true));gap(a,9);add(a,text(access()?(PaymentListener.connected?"● 알림 접근 허용 · 연결됨":"○ 알림 접근 허용 · 연결 확인 필요"):"○ 알림 접근 권한 필요",14,access()&&PaymentListener.connected?ACCENT:ORANGE,true));long last=WalletStore.prefs(this).getLong("lastPayment",0);if(last>0){gap(a,5);sub(a,"마지막 감지: "+when(last));}gap(a,10);buttonIn(a,"알림 접근 권한 설정",WHITE,GREEN,this::openAccess);gap(a,10);sub(a,"지원: 카카오페이·삼성월렛·네이버페이·현대·신한·하나카드 등. 모르는 금액이나 중복 후보는 확인 대기로 보냅니다.");gap(a,8);buttonIn(a,"자동 분류 학습 초기화",ACCENT,SOFT,()->new AlertDialog.Builder(this).setTitle("학습 초기화").setMessage("가맹점에 저장한 자동 분류 규칙만 지웁니다. 거래 기록은 유지됩니다.").setNegativeButton("취소",null).setPositiveButton("초기화",(d,w)->{WalletStore.set(this,"learned","{}");toast("초기화했습니다.");}).show());gap(screen,13);
        LinearLayout b=card(screen,CARD,17);add(b,text("용돈 및 알림",17,INK,true));gap(b,9);for(int i=0;i<3;i++){sub(b,WalletStore.PERIODS[i]+" 한도 · "+(WalletStore.budget(this,i)>0?money(WalletStore.budget(this,i)):"설정 안 함"));gap(b,6);}sub(b,"월급날 기준 "+WalletStore.payday(this)+"일 · 이월 "+(WalletStore.prefs(this).getBoolean("carry",false)?"사용":"미사용"));gap(b,10);buttonIn(b,"일·주·월 용돈 설정",DEEP,LIME,this::budgetDialog);gap(b,8);
        toggle(b,"50%·80%·100% 한도 알림","thresholdAlerts",true,this::requestNotify);
        toggle(b,"결제 즉시 메모 알림 (알림에서 바로 입력)","memoAlert",true,this::requestNotify);
        toggle(b,"메모 알림을 끈 경우 결제 잔액 알림","purchaseAlert",false,this::requestNotify);
        toggle(b,"수집 연결 끊김 알림","connectionAlert",true,this::requestNotify);
        toggle(b,"매일 소비 결산·정비 예정 알림","dailyAlert",false,()->{requestNotify();WalletAlerts.schedule(this);});
        int hh=WalletStore.prefs(this).getInt("summaryHour",21),mm=WalletStore.prefs(this).getInt("summaryMinute",0);buttonIn(b,String.format(Locale.KOREA,"결산 시각 %02d:%02d 변경",hh,mm),ACCENT,SOFT,()->new TimePickerDialog(this,(v,h,m)->{WalletStore.prefs(this).edit().putInt("summaryHour",h).putInt("summaryMinute",m).apply();WalletStore.changed(this);WalletAlerts.schedule(this);render(true);},hh,mm,true).show());gap(b,8);buttonIn(b,"알림 발송 권한 허용",ACCENT,SOFT,this::requestNotify);gap(screen,13);
        LinearLayout ui=card(screen,CARD,17);add(ui,text("화면 및 보안",17,INK,true));gap(ui,8);toggle(ui,"다크 모드","dark",false,this::recreate);
        toggle(ui,"위젯·알림 금액 숨김","widgetPrivate",false,()->WalletWidget.refresh(this));gap(ui,6);
        boolean lock=WalletStore.prefs(this).getBoolean("lock",false);buttonIn(ui,lock?"지문·화면 잠금 해제":"지문·화면 잠금 사용",ACCENT,SOFT,()->{KeyguardManager k=getSystemService(KeyguardManager.class);if(!lock&&(k==null||!k.isDeviceSecure())){toast("휴대폰 화면 잠금을 먼저 설정해 주세요.");return;}WalletStore.set(this,"lock",!lock);if(lock){getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);render(true);}else{getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);locked=true;lockScreen();unlock();}});
        gap(ui,8);buttonIn(ui,"홈 화면 위젯 추가",ACCENT,SOFT,()->{AppWidgetManager m=AppWidgetManager.getInstance(this);if(m.isRequestPinAppWidgetSupported())m.requestPinAppWidget(new ComponentName(this,WalletWidget.class),null,null);else toast("홈 화면을 길게 눌러 하루지갑+ 위젯을 추가하세요.");});gap(ui,6);sub(ui,"폴드 펼침 화면에서는 왼쪽 탐색 메뉴를 자동 사용합니다.");gap(screen,13);
        LinearLayout c=card(screen,CARD,17);add(c,text("백업 및 복원",17,INK,true));gap(c,9);sub(c,"개인정보는 기기에만 저장합니다. 백업에는 결제 원문과 거래 기록이 들어 있으므로 안전한 위치에 보관하세요.");gap(c,10);buttonIn(c,"JSON 전체 백업",ACCENT,SOFT,()->exportFile(true));gap(c,8);buttonIn(c,"CSV 내역 내보내기",ACCENT,SOFT,()->exportFile(false));gap(c,8);buttonIn(c,"Pocket CSV / 하루지갑 JSON·CSV 가져오기",ACCENT,SOFT,this::importFile);gap(c,8);sub(c,"1.0을 사용 중이었다면 1.0에서 CSV를 내보낸 뒤 이 앱에서 가져올 수 있습니다. 두 앱의 자동 수집을 동시에 켜두지 마세요.");gap(screen,13);sub(screen,"하루지갑+ 2.2 · 기기 내 데이터 · 인터넷·SMS 권한 없음");
    }
    void requestNotify(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},20);}
    LinearLayout fields(){LinearLayout l=col();l.setPadding(dp(22),dp(8),dp(22),dp(12));return l;}
    ScrollView wrapped(LinearLayout l){ScrollView sv=new ScrollView(this);sv.addView(l);return sv;}
    EditText field(LinearLayout l,String label,String value,int type){gap(l,9);add(l,text(label,13,MUTED,true));EditText e=new EditText(this);e.setTextSize(16);e.setSingleLine(true);e.setInputType(type);e.setText(value);e.setTextColor(INK);e.setSelectAllOnFocus(true);add(l,e);return e;}
    CheckBox check(LinearLayout l,String label,boolean value){CheckBox c=new CheckBox(this);c.setText(label);c.setTextColor(INK);c.setChecked(value);add(l,c);return c;}
    Spinner spinner(LinearLayout l,String label,String[] options,int value){gap(l,10);add(l,text(label,13,MUTED,true));Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,options);s.setAdapter(a);s.setSelection(Math.max(0,Math.min(options.length-1,value)));add(l,s);return s;}
    long integer(EditText e){String s=e.getText().toString().trim().replace(",","");return s.isEmpty()?0:Long.parseLong(s);}
    double decimal(EditText e){String s=e.getText().toString().trim().replace(",","");return s.isEmpty()?0:Double.parseDouble(s);}
    static int amountType=InputType.TYPE_CLASS_NUMBER, decimalType=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL;
    void budgetDialog(){
        LinearLayout l=fields();sub(l,"일·주·월 한도를 각각 설정합니다. 하루 한도는 주간·월간 남은 예산과 기간에 맞춰 보수적으로 조정됩니다. 0은 한도 미설정입니다.");
        EditText[] e=new EditText[3];for(int i=0;i<3;i++){long b=WalletStore.budget(this,i);e[i]=field(l,new String[]{"하루 용돈 (원)","일주일 용돈 (원)","한 달 용돈 (원)"}[i],b==0?"":String.valueOf(b),amountType);}
        EditText payday=field(l,"월급날 / 월 용돈 시작일 (1~28일)",String.valueOf(WalletStore.payday(this)),amountType);
        CheckBox carry=check(l,"남은 하루 용돈 이월 · 초과분도 차감",WalletStore.prefs(this).getBoolean("carry",false));gap(l,6);sub(l,"주간은 월요일 시작. 일별 이월은 설정일 또는 현재 월 용돈 기간 시작일 중 늦은 날부터 계산됩니다.");
        AlertDialog d=new AlertDialog.Builder(this).setTitle("용돈 설정").setView(wrapped(l)).setNegativeButton("취소",null).setPositiveButton("저장",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{long[] b={integer(e[0]),integer(e[1]),integer(e[2])};for(long x:b)if(x<0||x>1000000000L)throw new IllegalArgumentException();long pay=integer(payday);if(pay<1||pay>28)throw new IllegalArgumentException();WalletStore.budgets(this,b,(int)pay,carry.isChecked());d.dismiss();render(true);WalletAlerts.check(this,null,false);}catch(Exception ex){toast("금액과 시작일을 확인하세요.");}}));d.show();
    }
    void details(WalletStore.Entry e){
        LinearLayout box=fields();add(box,text((e.cancel?"취소 ":"")+(e.amount>0?money(e.amount):"금액 확인 필요"),28,INK,true));gap(box,6);sub(box,e.merchant+" · "+whenEntry(e)+" · "+e.sources());gap(box,10);
        if(!e.cancel){twoLabel(box,"실제 본인 부담액",money(e.personalAmount()));if(e.expected>0){gap(box,8);twoLabel(box,"받을 정산금",money(Math.max(0,e.expected-e.received)));}if(e.received>0){gap(box,8);twoLabel(box,"받은 정산금",money(e.received));}if(e.installments>1){gap(box,7);sub(box,e.installments+"개월 할부 · 첫 달 "+money(BudgetMath.installmentPart(e.personalAmount(),e.installments,0))+" 예상 배분");}}
        if(e.fixed){gap(box,7);add(box,text("용돈 사용액에서 제외됩니다.",13,ACCENT,true));}
        if(!e.importOrigin.isEmpty()){gap(box,8);sub(box,e.importOrigin+" 이전 · 원금 "+money(e.importOriginal)+" · 취소 "+money(e.importCancelled)+" · 원본 집계 "+money(e.importNet));}
        if(!e.note.isEmpty()){gap(box,8);sub(box,"메모: "+e.note);}
        if(!e.reason.isEmpty()){gap(box,6);add(box,text(e.reason,13,ORANGE,false));}
        if(e.status.equals("review")&&!e.linked.isEmpty()){WalletStore.Entry target=WalletStore.find(WalletStore.list(this),e.linked);if(target!=null){gap(box,7);sub(box,"중복 후보: "+target.merchant+" · "+money(target.amount)+" · "+when(target.time));}}
        gap(box,12);AlertDialog d=new AlertDialog.Builder(this).setTitle("내역 상세").setView(wrapped(box)).setPositiveButton("닫기",null).create();
        buttonIn(box,"사용처 메모 "+(e.note.isEmpty()?"입력":"수정"),ACCENT,SOFT,()->{d.dismiss();memoDialog(e);});gap(box,8);
        buttonIn(box,e.status.equals("review")?"수정·정상 결제로 확정":e.status.equals("ignored")?"정상 결제로 복원":"수정",WHITE,GREEN,()->{d.dismiss();edit(e,e.fuel);});gap(box,8);
        if(e.status.equals("review")&&!e.linked.isEmpty()){buttonIn(box,"같은 결제로 합치기",ACCENT,SOFT,()->{if(WalletStore.merge(this,e.id,e.linked)){d.dismiss();render(true);toast("하나의 결제로 합쳤습니다.");}else toast("병합할 수 없습니다. 각 내역을 확인하세요.");});gap(box,8);}
        if(e.counted()&&!e.cancel){buttonIn(box,"더치페이 · 정산 기록",ACCENT,SOFT,()->{d.dismiss();settlement(e);});gap(box,8);}
        if(e.fuel&&!e.cancel&&e.counted()){buttonIn(box,"주유 정보 입력",ACCENT,SOFT,()->{d.dismiss();fuelDialog(e);});gap(box,8);}
        if(!e.status.equals("ignored")){buttonIn(box,"집계에서 제외",ORANGE,SOFTWARN,()->new AlertDialog.Builder(this).setTitle("집계에서 제외할까요?").setMessage("사용 금액에서 제외됩니다. 제외 내역에서 복원할 수 있습니다.").setNegativeButton("취소",null).setPositiveButton("제외",(di,w)->{WalletStore.remove(this,e.id);d.dismiss();render(true);}).show());gap(box,8);}
        if(!e.events.isEmpty()){gap(box,6);add(box,text("수집한 알림 원문",14,INK,true));for(PaymentRules.Event p:e.events){gap(box,8);add(box,text(p.source+" · "+when(p.time)+"\n"+p.raw,12,MUTED,false));}}
        d.show();
    }
    void memoDialog(WalletStore.Entry original){
        WalletStore.Entry e=WalletStore.memoTarget(WalletStore.list(this),original.id);if(e==null){toast("내역을 찾을 수 없습니다.");return;}
        LinearLayout l=fields();add(l,text(e.merchant,19,INK,true));gap(l,6);sub(l,(e.amount>0?money(e.amount):"금액 확인 필요")+" · "+whenEntry(e));if(e.status.equals("review")){gap(l,6);add(l,text("확인 대기 · 메모를 저장해도 용돈에는 반영되지 않습니다.",13,ORANGE,false));}
        gap(l,12);add(l,text("무엇에 쓰셨나요?",15,INK,true));EditText memo=new EditText(this);memo.setTextSize(16);memo.setTextColor(INK);memo.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);memo.setMinLines(3);memo.setMaxLines(6);memo.setGravity(Gravity.TOP);memo.setHint("예: 점심 식사, 커피 두 잔, 장보기");memo.setText(e.note);memo.setSelection(memo.length());add(l,memo);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("사용처 메모").setView(wrapped(l)).setNegativeButton("닫기",null).setNeutralButton("상세 내역",(di,w)->details(e)).setPositiveButton("저장",null).create();
        d.setOnShowListener(v->{d.getButton(-1).setOnClickListener(w->{try{WalletStore.Entry saved=WalletStore.saveMemo(this,e.id,memo.getText().toString(),false);if(saved==null){toast("내역을 찾을 수 없습니다.");return;}d.dismiss();android.app.NotificationManager nm=getSystemService(android.app.NotificationManager.class);if(nm!=null)nm.cancel(WalletAlerts.memoId(e.id));render(true);toast("메모를 저장했습니다.");}catch(Exception ex){toast("메모 저장에 실패했습니다.");}});memo.requestFocus();if(d.getWindow()!=null)d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);});d.show();
    }
    void edit(WalletStore.Entry original,boolean fuelMode){
        WalletStore.Entry e=original==null?new WalletStore.Entry():original;boolean isNew=WalletStore.find(WalletStore.list(this),e.id)==null;
        LinearLayout l=fields();EditText merchant=field(l,"가맹점",isNew?(fuelMode?"주유소":e.merchant.equals("가맹점 미확인")?"":e.merchant):e.merchant,InputType.TYPE_CLASS_TEXT);
        EditText amount=field(l,"결제금액 (원)",e.amount>0?String.valueOf(e.amount):"",amountType);
        final long[] time={e.time};gap(l,12);final TextView[] dateButton=new TextView[1];dateButton[0]=button(day(time[0])+" · 날짜 변경",ACCENT,SOFT,()->{LocalDate t=WalletStore.date(time[0]);new DatePickerDialog(this,(view,y,m,d)->{LocalDate dt=LocalDate.of(y,m+1,d);LocalTime lt=Instant.ofEpochMilli(time[0]).atZone(ZoneId.systemDefault()).toLocalTime();time[0]=dt.atTime(lt).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();dateButton[0].setText(day(time[0])+" · 날짜 변경");},t.getYear(),t.getMonthValue()-1,t.getDayOfMonth()).show();});add(l,dateButton[0]);
        int idx=Arrays.asList(WalletStore.CATEGORIES).indexOf(fuelMode?"주유":e.category);Spinner s=spinner(l,"카테고리",WalletStore.CATEGORIES,idx<0?WalletStore.CATEGORIES.length-1:idx);
        CheckBox refund=check(l,"결제 취소·환불",e.cancel),fixed=check(l,"고정비·업무비 등 용돈에서 제외",e.fixed),vehicle=check(l,"차량 유지비로 포함",e.vehicleCost()||fuelMode);
        EditText installment=field(l,"할부 개월 (일시불 = 1)",String.valueOf(e.installments),amountType);Spinner recurring=spinner(l,"반복 결제",new String[]{"반복 없음","매주","매월"},e.recurring);
        EditText note=field(l,"메모",e.note,InputType.TYPE_CLASS_TEXT);CheckBox learn=check(l,"다음 동일 가맹점에도 분류·용돈 제외 설정 기억",false);
        if(e.status.equals("review")){gap(l,8);sub(l,"저장하면 검토 대기가 해제되어 용돈에 반영됩니다.");}else if(e.status.equals("ignored")){gap(l,8);sub(l,"복원하면 다시 사용 금액에 포함됩니다. 이미 합친 중복인지 확인하세요.");}
        gap(l,7);sub(l,"할부금은 승인 금액을 균등 분할해 같은 일자의 월별 예산에 배분합니다. 실제 청구 금액과 청구일은 달라질 수 있습니다.");
        AlertDialog d=new AlertDialog.Builder(this).setTitle(isNew?(fuelMode?"주유비 기록":"지출 직접 입력"):"결제 내역 수정").setView(wrapped(l)).setNegativeButton("취소",null).setPositiveButton("저장",null).create();
        d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{long amt=integer(amount),inst=integer(installment);String m=merchant.getText().toString().trim();if(amt<=0||amt>1000000000L||m.isEmpty()||inst<1||inst>60)throw new IllegalArgumentException();
            if(!m.equals(e.merchant))e.merchantEdited=true;e.merchant=m;e.amount=amt;e.time=time[0];e.category=WalletStore.CATEGORIES[s.getSelectedItemPosition()];e.cancel=refund.isChecked();e.fuel=!e.cancel&&e.category.equals("주유");e.vehicle=vehicle.isChecked()||e.fuel;e.fixed=fixed.isChecked();e.installments=e.cancel?1:(int)inst;e.recurring=recurring.getSelectedItemPosition();e.note=note.getText().toString().trim();e.status="ok";e.reason="";e.received=Math.min(e.received,amt);e.expected=Math.min(e.expected,amt);
            if(e.cancel){e.received=0;e.expected=0;ArrayList<WalletStore.Entry> candidates=new ArrayList<>();for(WalletStore.Entry q:WalletStore.list(this))if(q.counted()&&!q.cancel&&!q.id.equals(e.id)&&q.amount==amt&&q.time<=e.time&&PaymentRules.merchantMatch(q.merchant,e.merchant))candidates.add(q);if(candidates.size()==1){e.linked=candidates.get(0).id;e.fixed=candidates.get(0).fixed;}else if(WalletStore.find(candidates,e.linked)==null)e.linked="";}
            WalletStore.put(this,e);if(learn.isChecked()&&!e.cancel)WalletStore.learn(this,e);d.dismiss();render(true);WalletAlerts.check(this,e,false);if(e.fuel&&isNew)fuelDialog(e);
        }catch(Exception ex){toast("가맹점, 결제금액, 할부 개월을 확인하세요.");}}));d.show();
    }
    void settlement(WalletStore.Entry e){
        LinearLayout l=fields();add(l,text("결제 "+money(e.amount),22,INK,true));gap(l,7);sub(l,"받을 예정인 금액은 아직 용돈에서 빼지 않습니다. 실제 받은 금액만 본인 부담액에서 차감합니다.");
        EditText people=field(l,"균등 분할 인원 (본인 포함)", "2",amountType);
        EditText expected=field(l,"받을 예정 총액 (원)",String.valueOf(e.expected),amountType);
        EditText received=field(l,"실제 받은 누적 금액 (원)",String.valueOf(e.received),amountType);
        gap(l,8);buttonIn(l,"인원수로 받을 금액 계산",ACCENT,SOFT,()->{try{long n=integer(people);if(n<1||n>1000)throw new IllegalArgumentException();expected.setText(String.valueOf(e.amount-e.amount/n-(e.amount%n>0?1:0)));}catch(Exception x){toast("인원수를 확인하세요.");}});
        gap(l,8);buttonIn(l,"예정 금액 전부 받음",ACCENT,SOFT,()->received.setText(expected.getText().toString()));
        AlertDialog d=new AlertDialog.Builder(this).setTitle("더치페이 · 환급").setView(wrapped(l)).setNegativeButton("취소",null).setPositiveButton("저장",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{long ex=integer(expected),re=integer(received);if(ex<0||re<0||ex>e.amount||re>e.amount)throw new IllegalArgumentException();e.expected=Math.max(ex,re);e.received=re;WalletStore.put(this,e);d.dismiss();render(true);toast("본인 부담 "+money(e.personalAmount()));}catch(Exception x){toast("정산액은 결제금액을 초과할 수 없습니다.");}}));d.show();
    }
    void fuelDialog(WalletStore.Entry e){
        LinearLayout l=fields();add(l,text(e.merchant+" · "+money(e.amount),16,INK,true));gap(l,7);sub(l,"계기판 누적 주행거리(ODO)와 영수증 실제 주유량을 입력하세요.");
        double detected=e.liters;for(PaymentRules.Event event:e.events){if(detected<=0){Matcher m=Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*(?:L|ℓ|리터)(?![A-Za-z])",Pattern.CASE_INSENSITIVE).matcher(event.raw);if(m.find())try{detected=Double.parseDouble(m.group(1));}catch(Exception ignored){}}}
        EditText odo=field(l,"누적 주행거리 (km)",e.odo>0?String.valueOf(e.odo):"",decimalType);
        EditText liters=field(l,"실제 주유량 (L)",detected>0&&!e.litersEstimated?String.valueOf(detected):"",decimalType);
        EditText unit=field(l,"리터당 가격 (원) · 주유량 모를 때",e.unit>0?String.valueOf(e.unit):"",decimalType);
        CheckBox full=check(l,"가득 주유했습니다",e.odo<=0||e.full);gap(l,6);sub(l,"주유량이 없으면 결제금액 ÷ 리터당 가격으로 추정합니다. 할인·쿠폰이 있었다면 실제 주유량을 입력하는 것이 정확합니다.");
        AlertDialog d=new AlertDialog.Builder(this).setTitle("주유 정보").setView(wrapped(l)).setNegativeButton("취소",null).setPositiveButton("저장",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{double o=decimal(odo),li=decimal(liters),u=decimal(unit);boolean estimated=li<=0;if(estimated&&u>0)li=e.amount/u;if(o<=0||o>2000000||li<=0||li>400||!Double.isFinite(o)||!Double.isFinite(li))throw new IllegalArgumentException();e.odo=o;e.liters=li;e.litersEstimated=estimated;e.unit=u>0?u:e.amount/li;e.full=full.isChecked();e.fuel=true;e.vehicle=true;e.category="주유";WalletStore.put(this,e);d.dismiss();render(true);toast("주유 기록을 저장했습니다.");}catch(Exception x){toast("주행거리와 주유량 또는 리터당 가격을 확인하세요.");}}));d.show();
    }
    void exportFile(boolean json){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType(json?"application/json":"text/csv");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"하루지갑_"+LocalDate.now()+(json?".json":".csv"));startActivityForResult(i,json?81:80);}
    void importFile(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/csv","text/comma-separated-values","text/plain","application/octet-stream"});startActivityForResult(i,82);}
    @Override public void onActivityResult(int r,int result,Intent data){
        super.onActivityResult(r,result,data);if(r==91){authenticating=false;if(result==RESULT_OK){locked=false;pausedAt=0;render(false);showPendingMemo();maybeRequestMemoPermission();}return;}if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(r==80||r==81){try(java.io.OutputStream o=getContentResolver().openOutputStream(data.getData())){if(o==null)throw new java.io.IOException();String s=r==81?WalletBackup.serialize(this):WalletBackup.csv(this);o.write(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));toast("파일을 저장했습니다.");}catch(Exception ex){toast("파일 저장에 실패했습니다.");}}
        if(r==82){try(java.io.InputStream in=getContentResolver().openInputStream(data.getData())){WalletBackup.Import backup=WalletBackup.parse(WalletBackup.read(in));LinearLayout l=fields();add(l,text("가져올 기록 "+backup.entries.size()+"건",16,INK,true));gap(l,8);long ok=0,review=0,net=0;for(WalletStore.Entry e:backup.entries){if(e.counted()){ok++;net+=e.signedAmount();}else if(e.status.equals("review"))review++;}sub(l,"확정 "+ok+"건 · "+money(net)+" · 확인 대기 "+review+"건");gap(l,8);sub(l,"기존 기록은 유지하고, 이미 같은 ID인 거래는 건너뜁니다.");boolean hasSettings=backup.isJson&&backup.settings!=null;CheckBox settings=check(l,"백업의 용돈·정비 등 설정도 복원",hasSettings&&WalletStore.list(this).isEmpty());settings.setEnabled(hasSettings);
             new AlertDialog.Builder(this).setTitle("기록 가져오기").setView(l).setNegativeButton("취소",null).setPositiveButton("가져오기",(di,w)->{try{int n=WalletBackup.restore(this,backup,settings.isChecked());toast(n+"건 가져왔습니다.");recreate();}catch(Exception ex){toast("기록 가져오기에 실패했습니다.");}}).show();
        }catch(Exception ex){toast("Pocket CSV 또는 하루지갑 JSON·CSV 형식을 확인하세요.");}}
    }
}
