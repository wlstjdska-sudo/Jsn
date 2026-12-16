package com.punchring.app;
import android.content.*;import android.provider.Settings;
public class BootReceiver extends BroadcastReceiver {public void onReceive(Context c,Intent i){if(!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()))return;TimerController.cancel(c);if(State.prefs(c).getBoolean("boot",false)&&State.prefs(c).getBoolean("enabled",false)&&Settings.canDrawOverlays(c)){try{c.startForegroundService(new Intent(c,RingService.class));}catch(RuntimeException ignored){}}}}
