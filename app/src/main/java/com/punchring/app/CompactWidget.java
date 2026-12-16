package com.punchring.app;
import android.appwidget.*;import android.content.*;
public class CompactWidget extends AppWidgetProvider { @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){RingWidget.refresh(c);} }
