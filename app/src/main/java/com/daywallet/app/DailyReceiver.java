package com.daywallet.app;
import android.content.*;
public class DailyReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){if("com.daywallet.DAILY".equals(i.getAction()))WalletAlerts.summary(c);WalletAlerts.schedule(c);WalletWidget.refresh(c);}
}
