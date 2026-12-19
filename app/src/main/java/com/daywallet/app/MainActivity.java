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
import java.util.*;
import java.util.regex.*;

public class MainActivity extends Activity {
    static final int BG=0xffF5F6F2, WHITE=0xffFFFFFF, INK=0xff172B26, MUTED=0xff687B73, GREEN=0xff163B34, LIME=0xffD8F497, LINE=0xffE5EAE3, ORANGE=0xffAF4A2C;
    static final String[] TABS={"홈","내역","주유","설정"};
    LinearLayout frame,screen,nav; ScrollView scroll;
    int tab=0, period=0, ledgerFilter=0; long lastRev=-1;
    final Handler h=new Handler(Looper.getMainLooper());
    final Runnable ticker=new Runnable(){public void run(){if(lastRev!=WalletStore.rev(MainActivity.this))render(true);h.postDelayed(this,1700);}};
    final NumberFormat won=NumberFormat.getIntegerInstance(Locale.KOREA);
    String money(long x){return won.format(x)+"원";}
    String num(double n){return String.format(Locale.KOREA,"%,.1f",n);}
    int dp(float n){return Math.round(getResources().getDisplayMetrics().density*n);}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(WHITE);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);render(false);}
    @Override public void onResume(){super.onResume();render(true);h.removeCallbacks(ticker);h.postDelayed(ticker,1700);}
    @Override public void onPause(){super.onPause();h.removeCallbacks(ticker);}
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
    void heading(String title,String action,Runnable r){LinearLayout h=row();weight(h,text(title,20,INK,true));if(action!=null){TextView a=text(action,13,GREEN,true);a.setPadding(dp(8),dp(8),0,dp(8));a.setOnClickListener(v->r.run());h.addView(a);}add(screen,h);gap(screen,12);}
    void sub(LinearLayout p,String s){add(p,text(s,13,MUTED,false));}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    String day(long t){return WalletStore.date(t).format(DateTimeFormatter.ofPattern("M월 d일 (E)",Locale.KOREAN));}
    String when(long t){return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M/d HH:mm",Locale.KOREAN));}
    boolean access(){String s=Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");if(s==null)return false;ComponentName mine=new ComponentName(this,PaymentListener.class);for(String x:s.split(":")){ComponentName n=ComponentName.unflattenFromString(x);if(mine.equals(n))return true;}return false;}
    void openAccess(){try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}catch(Exception ex){toast("설정에서 알림 접근 권한을 찾아주세요.");}}
    void selectTab(int i){tab=i;render(false);}
    void render(boolean keepScroll){
        int y=keepScroll&&scroll!=null?scroll.getScrollY():0;lastRev=WalletStore.rev(this);
        ArrayList<WalletStore.Entry> list=WalletStore.list(this);
        frame=col();frame.setBackgroundColor(BG);
        frame.setOnApplyWindowInsetsListener((v,insets)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets ie=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(ie.left,ie.top,ie.right,ie.bottom);}else v.setPadding(0,insets.getSystemWindowInsetTop(),0,insets.getSystemWindowInsetBottom());return insets;});
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        screen=col();screen.setPadding(dp(20),dp(18),dp(20),dp(28));
        scroll.addView(screen,new ScrollView.LayoutParams(-1,-2));frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(tab==0)home(list);if(tab==1)ledger(list);if(tab==2)fuel(list);if(tab==3)settings(list);
        nav=row();nav.setPadding(dp(10),dp(7),dp(10),dp(7));nav.setBackgroundColor(WHITE);
        String[] symbols={"⌂","≡","⛽","⚙"};
        for(int i=0;i<4;i++){final int j=i;LinearLayout cell=col();cell.setGravity(Gravity.CENTER);cell.setPadding(dp(3),dp(7),dp(3),dp(7));cell.setBackground(shape(tab==i?0xffE8F0DD:WHITE,14));TextView sym=text(symbols[i],20,tab==i?GREEN:MUTED,true);sym.setGravity(Gravity.CENTER);add(cell,sym);gap(cell,3);TextView name=text(TABS[i],12,tab==i?GREEN:MUTED,tab==i);name.setGravity(Gravity.CENTER);add(cell,name);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);nav.addView(cell,lp);cell.setOnClickListener(v->selectTab(j));}
        add(frame,nav);setContentView(frame);frame.requestApplyInsets();
        if(y>0)scroll.post(()->scroll.scrollTo(0,y));
    }
    void top(String name,String note){add(screen,text(name,29,INK,true));gap(screen,5);sub(screen,note);gap(screen,22);}
    void segments(LinearLayout target,String[] labels,int chosen,java.util.function.IntConsumer on){LinearLayout r=row();r.setBackground(shape(0xffE8ECE5,15));r.setPadding(dp(4),dp(4),dp(4),dp(4));for(int i=0;i<labels.length;i++){final int j=i;TextView t=button(labels[i],i==chosen?INK:MUTED,i==chosen?WHITE:0xffE8ECE5,()->on.accept(j));weight(r,t);}add(target,r);}
    void home(ArrayList<WalletStore.Entry> list){
        LinearLayout head=row();LinearLayout title=col();add(title,text("하루지갑",30,INK,true));gap(title,4);sub(title,LocalDate.now().format(DateTimeFormatter.ofPattern("M월 d일 EEEE",Locale.KOREAN)));weight(head,title);
        TextView plus=button("＋ 기록",WHITE,GREEN,()->edit(null,false));head.addView(plus);add(screen,head);gap(screen,20);
        if(!access()){LinearLayout alert=card(screen,0xffFFF0D9,16);add(alert,text("자동 기록을 켜주세요",16,INK,true));gap(alert,6);add(alert,text("결제 알림 접근 권한을 허용하면 카드 사용 내역이 자동으로 기록됩니다.",13,0xff755B36,false));gap(alert,12);buttonIn(alert,"알림 접근 권한 설정",WHITE,GREEN,this::openAccess);gap(screen,14);}
        segments(screen,WalletStore.PERIODS,period,i->{period=i;render(true);});gap(screen,12);
        LinearLayout hero=card(screen,GREEN,22);long cap=WalletStore.budget(this,period),spent=WalletStore.spend(list,period);
        add(hero,text(cap>0?WalletStore.PERIODS[period]+" 남은 용돈":WalletStore.PERIODS[period]+" 사용 금액",14,0xffBFD6C8,true));gap(hero,12);
        add(hero,text(money(cap>0?cap-spent:spent),36,cap>0&&spent>cap?0xffFFB99E:LIME,true));gap(hero,10);
        add(hero,text(cap>0?"사용 "+money(spent)+"  /  한도 "+money(cap):"용돈 한도를 설정하면 남은 금액이 표시됩니다.",13,WHITE,false));gap(hero,18);
        LinearLayout track=row();track.setBackground(shape(0xff406158,8));track.setClipToOutline(true);float p=cap>0?Math.max(0,Math.min(1,spent/(float)cap)):0;if(p>0){View fill=new View(this);fill.setBackground(shape(spent>=cap?0xffFFB99E:LIME,8));track.addView(fill,new LinearLayout.LayoutParams(0,dp(8),p));}if(p<1)track.addView(new View(this),new LinearLayout.LayoutParams(0,dp(8),1-p));add(hero,track);gap(hero,14);
        buttonIn(hero,cap>0?"용돈 한도 변경":"용돈 설정",INK,LIME,this::budgetDialog);
        gap(screen,16);
        LinearLayout budgets=card(screen,WHITE,17);
        for(int i=0;i<3;i++){long b=WalletStore.budget(this,i),used=WalletStore.spend(list,i);LinearLayout r=row();LinearLayout a=col();add(a,text(WalletStore.PERIODS[i],13,MUTED,true));gap(a,4);add(a,text(b==0?"한도 미설정":money(b-used)+" 남음",16,b>0&&used>b?ORANGE:INK,true));weight(r,a);r.addView(text(money(used),15,MUTED,false));add(budgets,r);if(i<2){gap(budgets,13);hline(budgets);gap(budgets,13);}}
        gap(screen,20);
        int review=0,fuel=0;for(WalletStore.Entry e:list){if(e.status.equals("review"))review++;if(e.counted()&&e.fuel&&!e.cancel&&(e.odo<=0||e.liters<=0))fuel++;}
        if(review>0||fuel>0){heading("확인이 필요해요",null,null);LinearLayout a=card(screen,WHITE,15);if(review>0){final int n=review;buttonIn(a,"중복·금액·취소 확인  "+n+"건  ›",ORANGE,0xffFFF0E8,()->{ledgerFilter=1;selectTab(1);});}if(fuel>0){gap(a,8);buttonIn(a,"주유 정보 입력  "+fuel+"건  ›",GREEN,0xffEAF2DF,()->selectTab(2));}gap(screen,20);}
        heading("최근 지출","전체 내역 ›",()->{ledgerFilter=0;selectTab(1);});int n=0;for(WalletStore.Entry e:list){if(e.counted()){entryCard(e);if(++n>=5)break;}}
        if(n==0){LinearLayout empty=card(screen,WHITE,20);add(empty,text("아직 기록된 지출이 없습니다.",16,INK,true));gap(empty,7);sub(empty,"결제하면 여기에 자동으로 표시됩니다.");}
    }
    void entryCard(WalletStore.Entry e){
        LinearLayout x=card(screen,WHITE,16);LinearLayout r=row();
        LinearLayout left=col();add(left,text(e.merchant,17,INK,true));gap(left,6);sub(left,e.category+" · "+when(e.time));gap(left,5);sub(left,e.sources()+(e.events.size()>1?" · 알림 "+e.events.size()+"개 통합":""));weight(r,left);
        LinearLayout right=col();right.setGravity(Gravity.RIGHT);TextView a=text(e.amount==0?"금액 확인":(e.cancel?"+":"−")+money(e.amount),17,e.cancel?0xff26734D:INK,true);a.setGravity(Gravity.RIGHT);add(right,a);gap(right,6);TextView st=text(e.status.equals("review")?"확인 대기":e.status.equals("ignored")?"집계 제외":e.cancel?"취소":"",12,e.status.equals("review")?ORANGE:MUTED,true);st.setGravity(Gravity.RIGHT);add(right,st);r.addView(right);add(x,r);
        if(!e.reason.isEmpty()&&e.status.equals("review")){gap(x,9);add(x,text(e.reason,12,ORANGE,false));}
        x.setOnClickListener(v->details(e));gap(screen,9);
    }
    void ledger(ArrayList<WalletStore.Entry> list){
        top("결제 내역","확정된 지출과 검토 대기 내역을 관리하세요.");segments(screen,new String[]{"확정 내역","확인 대기","집계 제외"},ledgerFilter,i->{ledgerFilter=i;render(false);});gap(screen,12);
        buttonIn(screen,"＋ 직접 기록",WHITE,GREEN,()->edit(null,false));gap(screen,14);
        int cnt=0;String last="";
        String filter=ledgerFilter==0?"ok":ledgerFilter==1?"review":"ignored";
        for(WalletStore.Entry e:list)if(e.status.equals(filter)){String d=day(e.time);if(!d.equals(last)){gap(screen,8);add(screen,text(d,14,MUTED,true));gap(screen,8);last=d;}entryCard(e);cnt++;}
        if(cnt==0){LinearLayout a=card(screen,WHITE,20);add(a,text(ledgerFilter==1?"검토할 내역이 없습니다.":ledgerFilter==2?"제외된 내역이 없습니다.":"아직 결제 내역이 없습니다.",16,INK,true));}
    }
    void fuel(ArrayList<WalletStore.Entry> list){
        top("주유·연비","RAV4 등 차량의 주유비와 실제 연비를 관리합니다.");
        ArrayList<WalletStore.FuelStat> stats=WalletStore.fuelStats(list);double km=0, liters=0;double latest=Double.NaN;long month=0;
        for(WalletStore.FuelStat f:stats){if(!Double.isNaN(f.km)){if(Double.isNaN(latest))latest=f.km;km+=f.km*f.liters;liters+=f.liters;}if(WalletStore.inPeriod(f.e,2))month+=f.e.amount;}
        LinearLayout hero=card(screen,GREEN,22);add(hero,text("최근 만탱크 기준 연비",14,0xffBFD6C8,true));gap(hero,12);add(hero,text(Double.isNaN(latest)?"— km/L":num(latest)+" km/L",35,LIME,true));gap(hero,12);add(hero,text("누적 평균  "+(liters>0?num(km/liters)+" km/L":"계산 전")+"     이번 달 주유비 "+money(month),13,WHITE,false));gap(hero,15);buttonIn(hero,"＋ 주유 기록",INK,LIME,()->edit(null,true));gap(screen,18);
        LinearLayout expl=card(screen,WHITE,16);add(expl,text("연비 계산 기준",16,INK,true));gap(expl,7);sub(expl,"가득 주유한 시점부터 다음 가득 주유까지의 계기판 누적 주행거리와 주유량을 사용합니다. 중간에 일부만 주유한 경우 그 양도 포함합니다.");gap(screen,18);
        heading("주유 기록",null,null);
        for(WalletStore.FuelStat f:stats){WalletStore.Entry e=f.e;LinearLayout card=card(screen,WHITE,16);LinearLayout r=row();LinearLayout a=col();add(a,text(e.merchant,17,INK,true));gap(a,6);sub(a,when(e.time)+" · "+money(e.amount));weight(r,a);TextView v=text(e.odo>0&&e.liters>0?num(e.liters)+" L":"입력 필요",15,e.odo>0&&e.liters>0?GREEN:ORANGE,true);r.addView(v);add(card,r);gap(card,11);sub(card,e.odo>0?"누적 "+won.format(Math.round(e.odo))+" km · "+(e.full?"가득 주유":"일부 주유"):"주행거리와 주유량을 입력해 주세요.");if(!Double.isNaN(f.km)){gap(card,8);add(card,text("구간 연비  "+num(f.km)+" km/L",18,GREEN,true));}gap(card,10);buttonIn(card,"주유 정보 "+(e.odo>0?"수정":"입력"),GREEN,0xffEAF2DF,()->fuelDialog(e));gap(screen,9);}
        if(stats.isEmpty()){LinearLayout a=card(screen,WHITE,20);add(a,text("아직 주유 기록이 없습니다.",16,INK,true));gap(a,6);sub(a,"주유소 결제 알림과 직접 기록이 이곳에 표시됩니다.");}
    }
    void settings(ArrayList<WalletStore.Entry> list){
        top("설정","사용하시는 결제 방식과 예산을 관리하세요.");
        LinearLayout a=card(screen,WHITE,18);add(a,text("결제 알림 자동 수집",18,INK,true));gap(a,8);add(a,text(access()?"● 알림 접근 권한 허용됨":"○ 알림 접근 권한 필요",14,access()?0xff26734D:ORANGE,true));gap(a,12);buttonIn(a,"알림 접근 권한 설정",WHITE,GREEN,this::openAccess);gap(a,12);sub(a,"카카오페이 · 삼성페이 · 네이버페이 · 현대카드 · 신한카드 · 하나카드 등 지원 앱의 결제 알림만 확인합니다.");gap(screen,14);
        LinearLayout b=card(screen,WHITE,18);add(b,text("용돈 한도",18,INK,true));gap(b,8);for(int i=0;i<3;i++){sub(b,WalletStore.PERIODS[i]+"   "+(WalletStore.budget(this,i)>0?money(WalletStore.budget(this,i)):"설정 안 함"));gap(b,7);}buttonIn(b,"일·주·월 용돈 설정",INK,LIME,this::budgetDialog);gap(b,8);buttonIn(b,"한도 도달 알림 허용",GREEN,0xffEAF2DF,()->{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},20);else toast("알림 권한이 이미 허용되어 있습니다.");});gap(screen,14);
        LinearLayout c=card(screen,WHITE,18);add(c,text("중복 검토 및 데이터",18,INK,true));gap(c,8);sub(c,"금액·시간·가맹점·승인 정보가 맞는 간편결제와 카드 알림은 병합합니다. 판단이 애매하면 사용 금액에 반영하지 않고 확인 대기로 보냅니다.");gap(c,12);buttonIn(c,"확인 대기 내역",GREEN,0xffEAF2DF,()->{ledgerFilter=1;selectTab(1);});gap(c,9);buttonIn(c,"집계 제외 내역",GREEN,0xffEAF2DF,()->{ledgerFilter=2;selectTab(1);});gap(c,12);buttonIn(c,"CSV로 내역 내보내기",GREEN,0xffEAF2DF,this::exportCsv);gap(c,12);sub(c,"결제 알림과 거래 기록은 휴대폰 내부에만 저장합니다. 인터넷 권한과 SMS 권한이 없습니다. 앱 삭제 시 내부 기록이 삭제됩니다.");gap(screen,14);sub(screen,"하루지갑 1.0");
    }
    LinearLayout fields(){LinearLayout l=col();l.setPadding(dp(22),dp(8),dp(22),dp(12));return l;}
    EditText field(LinearLayout l,String label,String value,int type){gap(l,8);add(l,text(label,13,MUTED,true));EditText e=new EditText(this);e.setTextSize(16);e.setSingleLine(true);e.setInputType(type);e.setText(value);e.setTextColor(INK);e.setSelectAllOnFocus(true);add(l,e);return e;}
    long integer(EditText e){String s=e.getText().toString().trim().replace(",","");return s.isEmpty()?0:Long.parseLong(s);}
    double decimal(EditText e){String s=e.getText().toString().trim().replace(",","");return s.isEmpty()?0:Double.parseDouble(s);}
    static int amountType=InputType.TYPE_CLASS_NUMBER, decimalType=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL;
    void budgetDialog(){
        LinearLayout l=fields();add(l,text("각 기간의 한도를 따로 설정합니다. 0원은 한도 미설정입니다. 주간 시작일은 월요일입니다.",13,MUTED,false));
        EditText[] e=new EditText[3];for(int i=0;i<3;i++){long b=WalletStore.budget(this,i);e[i]=field(l,new String[]{"하루 용돈 (원)","일주일 용돈 (원)","한 달 용돈 (원)"}[i],b==0?"":String.valueOf(b),amountType);}
        AlertDialog d=new AlertDialog.Builder(this).setTitle("용돈 설정").setView(l).setNegativeButton("취소",null).setPositiveButton("저장",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{long[] b={integer(e[0]),integer(e[1]),integer(e[2])};for(long x:b)if(x<0||x>1000000000L)throw new IllegalArgumentException();WalletStore.budgets(this,b);d.dismiss();render(true);PaymentListener.checkBudget(this);}catch(Exception ex){toast("0~10억원 사이의 금액을 입력하세요.");}}));d.show();
    }
    void details(WalletStore.Entry e){
        LinearLayout box=fields();add(box,text((e.cancel?"취소 ":"")+(e.amount>0?money(e.amount):"금액 확인 필요"),28,INK,true));gap(box,5);sub(box,e.merchant+" · "+when(e.time));gap(box,10);sub(box,e.sources());if(!e.reason.isEmpty()){gap(box,6);add(box,text(e.reason,13,ORANGE,false));}
        gap(box,12);if(e.status.equals("review")&&!e.linked.isEmpty()){WalletStore.Entry target=WalletStore.find(WalletStore.list(this),e.linked);if(target!=null)sub(box,"중복 후보: "+target.merchant+" · "+money(target.amount)+" · "+when(target.time));}
        if(!e.events.isEmpty()){gap(box,10);add(box,text("수집한 알림 원문",14,INK,true));for(PaymentRules.Event p:e.events){gap(box,8);add(box,text(p.source+" · "+when(p.time)+"\n"+p.raw,12,MUTED,false));}}
        ScrollView sv=new ScrollView(this);sv.addView(box);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("내역 상세").setView(sv).setPositiveButton("닫기",null).create();
        gap(box,15);buttonIn(box,e.status.equals("review")?"수정·정상 결제로 확정":"수정",WHITE,GREEN,()->{d.dismiss();edit(e,e.fuel);});gap(box,8);
        if(e.status.equals("review")&&!e.linked.isEmpty()){buttonIn(box,"같은 결제로 합치기 (중복 제거)",GREEN,0xffEAF2DF,()->{if(WalletStore.merge(this,e.id,e.linked)){d.dismiss();render(true);toast("하나의 결제로 합쳤습니다.");}else toast("병합할 수 없습니다. 각 내역을 확인하세요.");});gap(box,8);}
        if(e.fuel&&!e.cancel&&e.counted()){buttonIn(box,"주유 정보 입력",GREEN,0xffEAF2DF,()->{d.dismiss();fuelDialog(e);});gap(box,8);}
        if(e.status.equals("ignored")){buttonIn(box,"정상 결제로 복원",GREEN,0xffEAF2DF,()->{d.dismiss();edit(e,e.fuel);});}
        else{buttonIn(box,"집계에서 제외",ORANGE,0xffFFF0E8,()->{new AlertDialog.Builder(this).setTitle("집계에서 제외할까요?").setMessage("사용 금액에서 제외됩니다. 제외 내역에서 다시 확인할 수 있습니다.").setNegativeButton("취소",null).setPositiveButton("제외",(di,w)->{WalletStore.remove(this,e.id);d.dismiss();render(true);}).show();});}
        d.show();
    }
    void edit(WalletStore.Entry original,boolean fuelMode){
        WalletStore.Entry e=original==null?new WalletStore.Entry():original;
        LinearLayout l=fields();EditText merchant=field(l,"가맹점",original==null?(fuelMode?"주유소":""):e.merchant,InputType.TYPE_CLASS_TEXT);
        EditText amount=field(l,"결제금액 (원)",e.amount>0?String.valueOf(e.amount):"",amountType);
        final long[] time={e.time};gap(l,12);final TextView[] dateButton=new TextView[1];dateButton[0]=button(day(time[0])+" · 날짜 변경",GREEN,0xffEAF2DF,()->{LocalDate t=WalletStore.date(time[0]);new DatePickerDialog(this,(view,y,m,d)->{LocalDate dt=LocalDate.of(y,m+1,d);LocalTime lt=Instant.ofEpochMilli(time[0]).atZone(ZoneId.systemDefault()).toLocalTime();time[0]=dt.atTime(lt).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();dateButton[0].setText(day(time[0])+" · 날짜 변경");},t.getYear(),t.getMonthValue()-1,t.getDayOfMonth()).show();});add(l,dateButton[0]);
        gap(l,10);add(l,text("카테고리",13,MUTED,true));Spinner s=new Spinner(this);ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,WalletStore.CATEGORIES);s.setAdapter(ad);int idx=Arrays.asList(WalletStore.CATEGORIES).indexOf(fuelMode?"주유":e.category);s.setSelection(Math.max(0,idx));add(l,s);
        CheckBox refund=new CheckBox(this);refund.setText("결제 취소·환불");refund.setChecked(e.cancel);add(l,refund);
        if(e.status.equals("review")){gap(l,8);sub(l,"저장하면 검토 대기가 해제되어 용돈 사용 금액에 반영됩니다.");}
        ScrollView sv=new ScrollView(this);sv.addView(l);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(original==null?(fuelMode?"주유비 기록":"지출 직접 입력"):"결제 내역 수정").setView(sv).setNegativeButton("취소",null).setPositiveButton("저장",null).create();
        d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{long amt=integer(amount);String m=merchant.getText().toString().trim();if(amt<=0||amt>1000000000L||m.isEmpty())throw new IllegalArgumentException();
            e.merchant=m;e.amount=amt;e.time=time[0];e.category=WalletStore.CATEGORIES[s.getSelectedItemPosition()];e.cancel=refund.isChecked();e.fuel=!e.cancel&&e.category.equals("주유");e.status="ok";e.reason="";
            WalletStore.put(this,e);d.dismiss();render(true);PaymentListener.checkBudget(this);if(e.fuel&&original==null)fuelDialog(e);
        }catch(Exception ex){toast("가맹점과 올바른 결제금액을 입력하세요.");}}));d.show();
    }
    void fuelDialog(WalletStore.Entry e){
        LinearLayout l=fields();add(l,text(e.merchant+" · "+money(e.amount),16,INK,true));gap(l,7);sub(l,"차량 계기판의 누적 주행거리(ODO)와 영수증의 실제 주유량을 입력하세요.");
        double detected=e.liters;for(PaymentRules.Event event:e.events){if(detected<=0){Matcher m=Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*(?:L|ℓ|리터)(?![A-Za-z])",Pattern.CASE_INSENSITIVE).matcher(event.raw);if(m.find())try{detected=Double.parseDouble(m.group(1));}catch(Exception ignored){}}}
        EditText odo=field(l,"누적 주행거리 (km)",e.odo>0?String.valueOf(e.odo):"",decimalType);
        EditText liters=field(l,"실제 주유량 (L)",detected>0?String.valueOf(detected):"",decimalType);
        EditText unit=field(l,"리터당 가격 (원) · 주유량 모를 때",e.unit>0?String.valueOf(e.unit):"",decimalType);
        CheckBox full=new CheckBox(this);full.setText("가득 주유했습니다");full.setChecked(e.odo<=0||e.full);add(l,full);gap(l,6);sub(l,"주유량이 없으면 결제금액 ÷ 리터당 가격으로 추정합니다. 할인·쿠폰이 있었다면 실제 주유량을 입력하는 것이 정확합니다.");
        ScrollView sv=new ScrollView(this);sv.addView(l);AlertDialog d=new AlertDialog.Builder(this).setTitle("주유 정보").setView(sv).setNegativeButton("취소",null).setPositiveButton("저장",null).create();
        d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{double o=decimal(odo), li=decimal(liters), u=decimal(unit);if(li<=0&&u>0)li=e.amount/u;if(o<=0||o>2000000||li<=0||li>400||!Double.isFinite(o)||!Double.isFinite(li))throw new IllegalArgumentException();e.odo=o;e.liters=li;e.unit=u>0?u:e.amount/li;e.full=full.isChecked();e.fuel=true;e.category="주유";WalletStore.put(this,e);d.dismiss();render(true);toast("주유 기록을 저장했습니다.");}catch(Exception x){toast("주행거리와 주유량 또는 리터당 가격을 확인하세요.");}}));d.show();
    }
    void exportCsv(){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("text/csv");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"하루지갑_"+LocalDate.now()+".csv");startActivityForResult(i,80);}
    String csv(String s){return "\""+s.replace("\"","\"\"")+"\"";}
    @Override protected void onActivityResult(int r,int result,Intent data){super.onActivityResult(r,result,data);if(r!=80||result!=RESULT_OK||data==null||data.getData()==null)return;try(java.io.OutputStream o=getContentResolver().openOutputStream(data.getData())){StringBuilder s=new StringBuilder("\ufeff날짜,가맹점,금액,카테고리,출처,집계상태,누적주행거리,주유량,가득주유\n");for(WalletStore.Entry e:WalletStore.list(this)){s.append(csv(Instant.ofEpochMilli(e.time).atZone(ZoneId.systemDefault()).toString())).append(",").append(csv(e.merchant)).append(",").append(e.signedAmount()).append(",").append(csv(e.category)).append(",").append(csv(e.sources())).append(",").append(csv(e.status)).append(",").append(e.odo).append(",").append(e.liters).append(",").append(e.full).append("\n");}o.write(s.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));toast("CSV를 저장했습니다.");}catch(Exception ex){toast("CSV 저장에 실패했습니다.");}}
}
