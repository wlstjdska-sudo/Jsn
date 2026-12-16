package com.punchring.app;
import android.content.*;
public class TimerReceiver extends BroadcastReceiver {public void onReceive(Context c,Intent i){TimerController.finish(c);}}
