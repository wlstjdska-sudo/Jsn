package com.daywallet.app;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.service.notification.*;
import java.util.*;
import java.text.NumberFormat;

public class PaymentListener extends NotificationListenerService {
    @Override public void onListenerConnected(){super.onListenerConnected();WalletStore.prefs(this).edit().putLong("lastConnected",System.currentTimeMillis()).apply();}
    @Override public void onNotificationPosted(StatusBarNotification sbn){
        if(sbn==null||PaymentRules.source(sbn.getPackageName())==null)return;
        Notification n=sbn.getNotification();if(n==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
        // Old persistent notifications should not be imported again on reconnect.
        long now=System.currentTimeMillis();if(Math.abs(now-sbn.getPostTime())>600000L)return;
        Bundle b=n.extras;if(b==null)return;
        String title=string(b.getCharSequence(Notification.EXTRA_TITLE));
        LinkedHashSet<String> fields=new LinkedHashSet<>();
        String big=string(b.getCharSequence(Notification.EXTRA_BIG_TEXT)), small=string(b.getCharSequence(Notification.EXTRA_TEXT));
        if(!big.isEmpty())fields.add(big);else if(!small.isEmpty())fields.add(small);
        if(fields.isEmpty()){CharSequence[] lines=b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);if(lines!=null)for(CharSequence l:lines)if(l!=null)fields.add(l.toString());}
        if(fields.isEmpty()) return;
        PaymentRules.Event e=PaymentRules.parse(sbn.getPackageName(),sbn.getKey(),title,String.join("\n",fields),sbn.getPostTime());
        if(e==null)return;
        WalletStore.Entry entry=WalletStore.ingest(this,e);
        if(entry!=null&&entry.counted())checkBudget(this);
    }
    private String string(CharSequence x){return x==null?"":x.toString().trim();}
    static void checkBudget(Context c){
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED)return;
        ArrayList<WalletStore.Entry> l=WalletStore.list(c);NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(nm==null||!nm.areNotificationsEnabled())return;
        nm.createNotificationChannel(new NotificationChannel("wallet_budget","용돈 한도",NotificationManager.IMPORTANCE_DEFAULT));
        StringBuilder msg=new StringBuilder();
        SharedPreferences p=WalletStore.prefs(c);
        for(int i=0;i<3;i++){
            long cap=WalletStore.budget(c,i), used=WalletStore.spend(l,i);
            String key="alert"+i+"_"+WalletStore.start(i)+"_"+cap;
            if(cap>0&&used>=cap&&!p.getBoolean(key,false)){p.edit().putBoolean(key,true).apply();if(msg.length()>0)msg.append("\n");msg.append(WalletStore.PERIODS[i]).append(" 용돈 ").append(NumberFormat.getIntegerInstance(Locale.KOREA).format(used)).append("원 사용");}
        }
        if(msg.length()==0)return;
        PendingIntent pi=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(101,new Notification.Builder(c,"wallet_budget").setSmallIcon(R.drawable.ic_wallet).setContentTitle("용돈 한도에 도달했습니다").setContentText(msg.toString()).setStyle(new Notification.BigTextStyle().bigText(msg.toString())).setContentIntent(pi).setAutoCancel(true).build());
    }
}
