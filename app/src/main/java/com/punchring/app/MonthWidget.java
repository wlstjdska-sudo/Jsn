package com.punchring.app;
import android.appwidget.*;import android.content.*;
public class MonthWidget extends AppWidgetProvider {@Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){WeekWidget.render(c,m,ids,true);}}
