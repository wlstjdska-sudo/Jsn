package com.daywallet.app;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Pocket date-only CSV rows. Deterministic identity preserves repeated imports. */
final class PocketImport {
    static final String[] HEADER={"날짜","카드","가맹점","분류","원금","취소","집계액","상태"};
    static boolean header(List<String> r){return r.equals(Arrays.asList(HEADER));}
    static final class Row {
        String id,merchant,category,source,status,reason;
        long time,amount,original,cancelled,net;
        boolean refund;
    }
    static Row from(List<String> r,ZoneId zone,Map<String,Integer> seen){
        if(r.size()!=HEADER.length)throw new IllegalArgumentException("Pocket CSV 열 수 오류");
        Row e=new Row();String k=String.join("\n",r);int occurrence=seen.getOrDefault(k,0)+1;seen.put(k,occurrence);
        e.id=UUID.nameUUIDFromBytes(("Pocket-v1\n"+k+"\n"+occurrence).getBytes(StandardCharsets.UTF_8)).toString();
        e.time=LocalDate.parse(r.get(0).trim()).atStartOfDay(zone).toInstant().toEpochMilli();
        e.source=r.get(1);e.merchant=r.get(2);e.category=r.get(3).equals("카페")?"카페·간식":r.get(3);
        e.original=number(r.get(4));e.cancelled=number(r.get(5));e.net=number(r.get(6));String status=r.get(7).trim();
        if(e.original<0||e.original>1000000000L||e.cancelled<0||e.cancelled>1000000000L||e.net>1000000000L||e.net< -1000000000L)throw new IllegalArgumentException("Pocket 금액 오류");
        if(status.equals("반영")){e.status="ok";e.reason="";e.amount=Math.abs(e.net);e.refund=e.net<0;}
        else{e.status=status.equals("확인")?"review":"ignored";e.reason=e.status.equals("review")?"Pocket 확인 대기 · 원본에서 미집계":"Pocket 집계 제외";e.amount=Math.max(0,e.original-e.cancelled);e.refund=false;}
        return e;
    }
    private static long number(String s){return Long.parseLong(s.replace(",","").trim());}
}
