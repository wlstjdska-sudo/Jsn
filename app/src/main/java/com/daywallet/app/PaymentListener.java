package com.daywallet.app;
import android.app.*;
import android.content.*;
import android.os.*;
import android.service.notification.*;
import java.util.*;
import java.util.concurrent.*;

public class PaymentListener extends NotificationListenerService {
    static volatile boolean connected=false;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    @Override public void onListenerConnected(){super.onListenerConnected();connected=true;WalletStore.prefs(this).edit().putLong("lastConnected",System.currentTimeMillis()).apply();WalletStore.changed(this);}
    @Override public void onListenerDisconnected(){connected=false;WalletStore.changed(this);if(WalletStore.prefs(this).getBoolean("connectionAlert",true))WalletAlerts.notify(this,103,"connection","수집 연결","자동 수집 연결이 끊겼습니다","알림 접근 권한을 확인하세요.");super.onListenerDisconnected();}
    @Override public void onDestroy(){connected=false;worker.shutdown();super.onDestroy();}
    @Override public void onNotificationPosted(StatusBarNotification sbn){
        if(sbn==null||PaymentRules.source(sbn.getPackageName())==null)return;
        Notification n=sbn.getNotification();if(n==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
        long now=System.currentTimeMillis();if(Math.abs(now-sbn.getPostTime())>600000L)return;
        Bundle b=n.extras;if(b==null)return;
        String title=string(b.getCharSequence(Notification.EXTRA_TITLE));
        LinkedHashSet<String> fields=new LinkedHashSet<>();String big=string(b.getCharSequence(Notification.EXTRA_BIG_TEXT)), small=string(b.getCharSequence(Notification.EXTRA_TEXT));
        if(!big.isEmpty())fields.add(big);else if(!small.isEmpty())fields.add(small);
        if(fields.isEmpty()){CharSequence[] lines=b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);if(lines!=null)for(CharSequence l:lines)if(l!=null)fields.add(l.toString());}
        if(fields.isEmpty())return;
        PaymentRules.Event e=PaymentRules.parse(sbn.getPackageName(),sbn.getKey(),title,String.join("\n",fields),sbn.getPostTime());
        if(e==null)return;
        try{worker.execute(()->{try{WalletStore.Entry entry=WalletStore.ingest(this,e);WalletStore.prefs(this).edit().putLong("lastPayment",System.currentTimeMillis()).apply();if(entry!=null&&entry.counted())WalletAlerts.check(this,entry,entry.events.size()==1);}catch(Exception ex){android.util.Log.e("DayWallet","Payment record failed",ex);}});}catch(RejectedExecutionException ignored){}
    }
    private String string(CharSequence x){return x==null?"":x.toString().trim();}
}
