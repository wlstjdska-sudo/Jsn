package com.daywallet.app;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import java.text.NumberFormat;
import java.util.*;
public class WalletWidget extends AppWidgetProvider {
    static String money(long x){return NumberFormat.getIntegerInstance(Locale.KOREA).format(x)+"원";}
    static void refresh(Context c){
        try{AppWidgetManager m=AppWidgetManager.getInstance(c);int[] ids=m.getAppWidgetIds(new ComponentName(c,WalletWidget.class));if(ids!=null&&ids.length>0)update(c,m,ids);}catch(Exception ignored){}
    }
    static void update(Context c,AppWidgetManager m,int[] ids){
        List<WalletStore.Entry> entries=WalletStore.list(c);
        boolean hidden=WalletStore.prefs(c).getBoolean("widgetPrivate",false)||WalletStore.prefs(c).getBoolean("lock",false);
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.wallet_widget);
        v.setTextViewText(R.id.widget_amount,hidden?"금액 숨김":WalletStore.hasBudget(c)?money(WalletStore.todayRemaining(c,entries)):money(WalletStore.spend(c,entries,0)));
        v.setTextViewText(R.id.widget_detail,hidden?"앱을 열어 확인":WalletStore.hasBudget(c)?"오늘 사용 가능 · 지출 "+money(WalletStore.spend(c,entries,0)):"오늘 지출 · 용돈 설정 필요");
        v.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(c,401,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
        m.updateAppWidget(ids,v);
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){update(c,m,ids);}
}
