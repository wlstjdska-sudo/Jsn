package com.punchring.app;
import android.app.*;import android.appwidget.*;import android.content.*;import android.widget.*;import java.text.*;import java.util.*;
public class ClockWidget extends AppWidgetProvider {
 @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids){RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_clock);v.setOnClickPendingIntent(R.id.clock_root,PendingIntent.getActivity(c,10,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE));m.updateAppWidget(id,v);}}
}
