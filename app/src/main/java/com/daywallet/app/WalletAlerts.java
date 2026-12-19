package com.daywallet.app;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import android.net.Uri;
import android.graphics.drawable.Icon;
import java.time.*;
import java.text.NumberFormat;
import java.util.*;
final class WalletAlerts {
    static String money(long x){return NumberFormat.getIntegerInstance(Locale.KOREA).format(x)+"원";}
    static boolean permitted(Context c){NotificationManager nm=c.getSystemService(NotificationManager.class);return nm!=null&&nm.areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==PackageManager.PERMISSION_GRANTED);}
    static void notify(Context c,int id,String channel,String label,String title,String body){
        if(!permitted(c))return;NotificationManager n=c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel(channel,label,NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent pi=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        boolean privacy=WalletStore.prefs(c).getBoolean("lock",false)||WalletStore.prefs(c).getBoolean("widgetPrivate",false);
        if(privacy)body="하루지갑에서 확인하세요.";
        n.notify(id,new Notification.Builder(c,channel).setSmallIcon(R.drawable.ic_wallet).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());
    }
    static void check(Context c, WalletStore.Entry entry, boolean newlyRecorded){
        if(!permitted(c))return;
        SharedPreferences p=WalletStore.prefs(c);List<WalletStore.Entry> l=WalletStore.list(c);
        StringBuilder msg=new StringBuilder();
        if(p.getBoolean("thresholdAlerts",true))for(int i=0;i<3;i++){
            long cap=i==0?WalletStore.todayLimit(c,l):WalletStore.budget(c,i),used=WalletStore.spend(c,l,i);if(cap<=0)continue;
            int highest=0;
            for(int level:new int[]{50,80,100}){String key="alert_"+i+"_"+WalletStore.start(c,i)+"_"+level;if(used>=Math.ceil(cap*level/100.0)&&!p.getBoolean(key,false)){p.edit().putBoolean(key,true).apply();highest=level;}}
            if(highest>0){if(msg.length()>0)msg.append("\n");msg.append(WalletStore.PERIODS[i]).append(" ").append(highest).append("% · ").append(money(used)).append(" 사용");}
        }
        if(msg.length()>0)notify(c,101,"budget","용돈 한도","용돈 사용 알림",msg.toString());
        if(entry!=null&&newlyRecorded&&!entry.status.equals("ignored")&&!entry.cancel){
            if(p.getBoolean("memoAlert",true))paymentMemo(c,entry,l);
            else if(entry.counted()&&p.getBoolean("purchaseAlert",false)){
                String body=entry.merchant+" · "+money(entry.amount)+(entry.fixed?" · 용돈 제외":"");
                if(WalletStore.hasBudget(c))body+="\n오늘 사용 가능 "+money(WalletStore.todayRemaining(c,l));
                notify(c,entry.id.hashCode(),"payment","결제 기록","결제 기록 완료",body);
            }
        }
    }
    static final String MEMO_CHANNEL="payment_memo";
    static int memoId(String id){return id.hashCode()^0x37A19B20;}
    static PendingIntent openMemo(Context c,String id){
        Intent i=new Intent(c,MainActivity.class).setAction("com.daywallet.OPEN_MEMO").setData(new Uri.Builder().scheme("daywallet").authority("entry").appendPath(id).build()).putExtra(MemoReceiver.ENTRY,id).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c,memoId(id),i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static boolean hideDetails(Context c){return WalletStore.prefs(c).getBoolean("lock",false)||WalletStore.prefs(c).getBoolean("widgetPrivate",false);}
    static Notification.Builder memoBuilder(Context c,String id,String title,String body){
        NotificationManager m=c.getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel(MEMO_CHANNEL,"결제·메모 알림",NotificationManager.IMPORTANCE_DEFAULT));
        return new Notification.Builder(c,MEMO_CHANNEL).setSmallIcon(R.drawable.ic_wallet).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(openMemo(c,id)).setAutoCancel(true).setOnlyAlertOnce(true).setVisibility(hideDetails(c)?Notification.VISIBILITY_SECRET:Notification.VISIBILITY_PRIVATE);
    }
    static void paymentMemo(Context c,WalletStore.Entry e,List<WalletStore.Entry> l){
        if(!permitted(c))return;boolean hide=hideDetails(c);
        String body=hide?"앱을 열어 결제내역과 메모를 확인하세요.":e.merchant+" · "+(e.amount>0?money(e.amount):"금액 확인 필요");
        if(!hide&&e.status.equals("review"))body+="\n확인 대기 · 용돈 미반영";
        else if(!hide&&WalletStore.hasBudget(c))body+="\n오늘 남은 용돈 "+money(WalletStore.todayRemaining(c,l));
        Notification.Builder n=memoBuilder(c,e.id,e.status.equals("review")?"결제 확인 · 무엇에 쓰셨나요?":"무엇에 쓰셨나요?",body);
        if(!hide){
            Intent reply=new Intent(c,MemoReceiver.class).setAction("com.daywallet.MEMO_REPLY").setData(new Uri.Builder().scheme("daywallet").authority("memo").appendPath(e.id).build()).putExtra(MemoReceiver.ENTRY,e.id);
            int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
            PendingIntent pi=PendingIntent.getBroadcast(c,memoId(e.id),reply,flags);
            RemoteInput input=new RemoteInput.Builder(MemoReceiver.REPLY).setLabel("예: 점심, 커피, 장보기").build();
            Notification.Action.Builder action=new Notification.Action.Builder(Icon.createWithResource(c,R.drawable.ic_wallet),"메모 입력",pi).addRemoteInput(input).setAllowGeneratedReplies(false);
            if(Build.VERSION.SDK_INT>=28)action.setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY);
            if(Build.VERSION.SDK_INT>=31)action.setAuthenticationRequired(true);
            n.addAction(action.build());
        }else n.addAction(new Notification.Action.Builder(Icon.createWithResource(c,R.drawable.ic_wallet),"앱에서 메모",openMemo(c,e.id)).build());
        c.getSystemService(NotificationManager.class).notify(memoId(e.id),n.build());
    }
    static void memoSaved(Context c,String notificationEntry,WalletStore.Entry entry){
        if(!permitted(c))return;String body=hideDetails(c)?"앱에서 확인하세요.":"해당 결제에 메모를 저장했습니다.";
        c.getSystemService(NotificationManager.class).notify(memoId(notificationEntry),memoBuilder(c,entry.id,"메모 저장 완료",body).build());
    }
    static void memoLocked(Context c,String id){if(permitted(c))c.getSystemService(NotificationManager.class).notify(memoId(id),memoBuilder(c,id,"앱에서 메모 입력","보안을 위해 앱을 열고 잠금을 해제하세요.").build());}
    static void memoFailed(Context c,String id){if(permitted(c))c.getSystemService(NotificationManager.class).notify(memoId(id),memoBuilder(c,id,"메모 저장 미완료","앱을 열어 다시 입력하세요.").build());}
    static boolean access(Context c){String s=android.provider.Settings.Secure.getString(c.getContentResolver(),"enabled_notification_listeners");if(s==null)return false;ComponentName mine=new ComponentName(c,PaymentListener.class);for(String x:s.split(":"))if(mine.equals(ComponentName.unflattenFromString(x)))return true;return false;}
    static void schedule(Context c){
        SharedPreferences p=WalletStore.prefs(c);AlarmManager a=c.getSystemService(AlarmManager.class);if(a==null)return;
        PendingIntent intent=PendingIntent.getBroadcast(c,201,new Intent(c,DailyReceiver.class).setAction("com.daywallet.DAILY"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        a.cancel(intent);if(!p.getBoolean("dailyAlert",false))return;
        ZoneId z=ZoneId.systemDefault();LocalDateTime next=LocalDate.now().atTime(p.getInt("summaryHour",21),p.getInt("summaryMinute",0));if(!next.isAfter(LocalDateTime.now()))next=next.plusDays(1);
        a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.atZone(z).toInstant().toEpochMilli(),intent);
    }
    static void summary(Context c){
        SharedPreferences p=WalletStore.prefs(c);if(!p.getBoolean("dailyAlert",false))return;
        List<WalletStore.Entry> l=WalletStore.list(c);StringBuilder s=new StringBuilder("오늘 지출 "+money(WalletStore.spend(c,l,0)));
        if(WalletStore.hasBudget(c))s.append(" · 남은 금액 ").append(money(WalletStore.todayRemaining(c,l)));
        int review=0;for(WalletStore.Entry e:l)if(e.status.equals("review"))review++;if(review>0)s.append("\n확인 대기 ").append(review).append("건");
        if(!access(c)||!PaymentListener.connected)s.append("\n자동 수집 연결 상태를 확인하세요.");
        for(WalletStore.Repeat r:WalletStore.repeats(l))if(r.confirmed&&!r.next().isBefore(LocalDate.now())&&!r.next().isAfter(LocalDate.now().plusDays(2))){s.append("\n예상 반복 결제: ").append(r.latest.merchant);break;}
        String maintenance=VehicleMath.maintenanceNotice(c,l);if(!maintenance.isEmpty())s.append("\n").append(maintenance);
        notify(c,102,"daily","하루 결산","하루지갑 결산",s.toString());WalletWidget.refresh(c);
    }
}
