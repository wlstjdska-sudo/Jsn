package com.daywallet.app;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Date boundaries and integer allocation, independent of Android. */
final class BudgetMath {
    static LocalDate start(LocalDate now,int p,int payday){
        if(p==0)return now;
        if(p==1)return now.minusDays(now.getDayOfWeek().getValue()-1);
        LocalDate s=now.withDayOfMonth(Math.max(1,Math.min(28,payday)));
        return now.isBefore(s)?s.minusMonths(1):s;
    }
    static LocalDate endExclusive(LocalDate now,int p,int payday){
        LocalDate s=start(now,p,payday);return p==0?s.plusDays(1):p==1?s.plusWeeks(1):s.plusMonths(1);
    }
    static long daysLeft(LocalDate now,int p,int payday){return ChronoUnit.DAYS.between(now,endExclusive(now,p,payday));}
    static long installmentPart(long amount,int count,int i){
        int n=Math.max(1,count);if(i<0||i>=n)return 0;
        return amount/n+(i<amount%n?1:0);
    }
    static long todayLimit(long day,long week,long month,long yesterdayCarry,long weekPast,long monthPast,long weekDays,long monthDays){
        long cap=Long.MAX_VALUE;
        if(day>0)cap=Math.min(cap,day+yesterdayCarry);
        if(week>0)cap=Math.min(cap,Math.floorDiv(week-weekPast,Math.max(1,weekDays)));
        if(month>0)cap=Math.min(cap,Math.floorDiv(month-monthPast,Math.max(1,monthDays)));
        return cap==Long.MAX_VALUE?0:cap;
    }
    static long safeNet(long total,long received){return Math.max(0,total-Math.max(0,Math.min(total,received)));}
    static boolean sameMonthly(LocalDate a,LocalDate b){long d=ChronoUnit.DAYS.between(a,b);return d>=25&&d<=35;}
    static boolean sameWeekly(LocalDate a,LocalDate b){long d=ChronoUnit.DAYS.between(a,b);return d>=6&&d<=8;}
    static long monthlyForecast(long used,long elapsed,long days){return elapsed<1?0:Math.round(used*(days/(double)elapsed));}
}
