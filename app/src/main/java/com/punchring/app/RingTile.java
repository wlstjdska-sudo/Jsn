package com.punchring.app;
import android.content.*;import android.app.*;import android.service.quicksettings.*;import android.provider.Settings;import android.os.*;
public class RingTile extends TileService {
 @Override public void onStartListening(){super.onStartListening();update();}
 void update(){Tile t=getQsTile();if(t!=null){t.setState(State.prefs(this).getBoolean("enabled",false)&&Settings.canDrawOverlays(this)?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);t.updateTile();}}
 @Override public void onClick(){super.onClick();if(!Settings.canDrawOverlays(this)){Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,44,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));else startActivityAndCollapse(i);return;}boolean on=!State.prefs(this).getBoolean("enabled",false);State.prefs(this).edit().putBoolean("enabled",on).apply();if(on){try{startForegroundService(new Intent(this,RingService.class));}catch(RuntimeException e){State.prefs(this).edit().putBoolean("enabled",false).apply();}}else stopService(new Intent(this,RingService.class));update();}
}
