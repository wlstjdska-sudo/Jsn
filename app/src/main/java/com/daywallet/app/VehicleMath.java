package com.daywallet.app;
import android.content.*;
import java.time.*;
import java.util.*;
final class VehicleMath {
    static long odometer(Context c,List<WalletStore.Entry> list){long o=WalletStore.prefs(c).getLong("currentOdo",0);for(WalletStore.Entry e:list)if(e.counted()&&e.fuel&&!e.cancel)o=Math.max(o,Math.round(e.odo));return o;}
    static String maintenanceNotice(Context c,List<WalletStore.Entry> l){SharedPreferences p=WalletStore.prefs(c);long odo=odometer(c,l);ArrayList<String> due=new ArrayList<>();
        for(String key:new String[]{"oil","tire","service"}){long base=p.getLong(key+"Odo",0),interval=p.getLong(key+"Interval",0);boolean imminent=base>0&&interval>0&&odo>=base+interval-500;
            String date=p.getString(key+"Date","");try{if(!date.isEmpty()&&!LocalDate.parse(date).isAfter(LocalDate.now().plusDays(14)))imminent=true;}catch(Exception ignored){}
            if(imminent)due.add(key.equals("oil")?"엔진오일":key.equals("tire")?"타이어":"정기점검");}
        return due.isEmpty()?"":String.join("·",due)+" 점검 예정";
    }
}
