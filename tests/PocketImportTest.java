package com.daywallet.app;
import java.time.*;
import java.util.*;
class PocketImportTest {
 static void t(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 public static void main(String[] args){
  Map<String,Integer> seen=new HashMap<>();ZoneId z=ZoneId.of("Asia/Seoul");
  t(PocketImport.header(Arrays.asList(PocketImport.HEADER)),"header");
  List<String> a=Arrays.asList("2026-12-01","테스트카드","가상가맹점","카페","10000","2000","8000","반영");
  PocketImport.Row p=PocketImport.from(a,z,seen),q=PocketImport.from(a,z,seen),p2=PocketImport.from(a,z,new HashMap<>());
  t(p.amount==8000&&p.status.equals("ok")&&p.cancelled==2000,"net approved");
  t(!p.id.equals(q.id)&&p.id.equals(p2.id),"identical same-day payments retained and reimport stable");
  t(p.category.equals("카페·간식"),"category mapping");
  t(z.equals(ZoneId.of("Asia/Seoul"))&&Instant.ofEpochMilli(p.time).atZone(z).toLocalDate().equals(LocalDate.of(2026,12,1)),"date only");
  var review=PocketImport.from(Arrays.asList("2026-12-01","테스트","가상","기타","5000","0","0","확인"),z,seen);
  t(review.status.equals("review")&&review.amount==5000,"pending not counted");
  var ignore=PocketImport.from(Arrays.asList("2026-12-01","테스트","가상","기타","3000","0","0","제외"),z,seen);
  t(ignore.status.equals("ignored"),"excluded");
  var zero=PocketImport.from(Arrays.asList("2026-12-01","테스트","가상","기타","0","0","0","확인"),z,seen);
  t(zero.status.equals("review")&&zero.amount==0,"unknown amount");
  System.out.println("ALL 8 POCKET IMPORT TESTS PASSED");
 }
}
