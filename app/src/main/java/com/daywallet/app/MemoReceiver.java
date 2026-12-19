package com.daywallet.app;
import android.app.*;
import android.content.*;
import android.os.Bundle;

/** Explicit notification action: never exports a transaction or submits data externally. */
public class MemoReceiver extends BroadcastReceiver {
    static final String REPLY="memo_text", ENTRY="entry_id";
    @Override public void onReceive(Context context,Intent intent){
        if(!"com.daywallet.MEMO_REPLY".equals(intent.getAction()))return;
        final String id=intent.getStringExtra(ENTRY);
        final Bundle data=RemoteInput.getResultsFromIntent(intent);
        final CharSequence typed=data==null?null:data.getCharSequence(REPLY);
        if(id==null||id.length()>100||typed==null||typed.toString().trim().isEmpty())return;
        if(WalletStore.prefs(context).getBoolean("lock",false)){WalletAlerts.memoLocked(context,id);return;}
        final PendingResult pending=goAsync();
        new Thread(()->{try{
            WalletStore.Entry e=WalletStore.saveMemo(context,id,typed.toString(),true);
            if(e!=null)WalletAlerts.memoSaved(context,id,e);
        }catch(Exception ex){android.util.Log.e("DayWallet","Memo save failed",ex);WalletAlerts.memoFailed(context,id);}finally{pending.finish();}},"wallet-memo").start();
    }
}
