package com.daywallet.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;
import java.time.*;

/** Local-only transaction store. All read/modify/write operations serialized. */
final class WalletStore {
    static final String[] PERIODS={"오늘","이번 주","이번 달"};
    static final String[] CATEGORIES={"식비","카페·간식","교통","주유","쇼핑","생활","기타"};
    static final Object LOCK=new Object();
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("daywallet_private",Context.MODE_PRIVATE);}
    static long rev(Context c){return prefs(c).getLong("revision",0);}
    static class Entry {
        String id=UUID.randomUUID().toString(), merchant="가맹점 미확인", category="기타", status="ok", reason="", linked="";
        long time=System.currentTimeMillis(), amount=0;
        boolean cancel=false, fuel=false, full=false;
        double odo=0, liters=0, unit=0;
        ArrayList<PaymentRules.Event> events=new ArrayList<>();
        String sources(){LinkedHashSet<String> p=new LinkedHashSet<>();for(PaymentRules.Event e:events)p.add(e.source);return p.isEmpty()?"직접 입력":String.join(" + ",p);}
        long signedAmount(){return cancel?-amount:amount;}
        boolean counted(){return status.equals("ok");}
        JSONObject json() throws JSONException {
            JSONObject j=new JSONObject();j.put("id",id).put("merchant",merchant).put("category",category).put("status",status).put("reason",reason).put("linked",linked)
                .put("time",time).put("amount",amount).put("cancel",cancel).put("fuel",fuel).put("full",full).put("odo",odo).put("liters",liters).put("unit",unit);
            JSONArray a=new JSONArray();
            for(PaymentRules.Event e:events)a.put(new JSONObject().put("pkg",e.pkg).put("source",e.source).put("kind",e.kind).put("merchant",e.merchant).put("auth",e.auth).put("card",e.card).put("raw",e.raw).put("key",e.key).put("time",e.time).put("amount",e.amount).put("cancel",e.cancel).put("fuel",e.fuel).put("uncertain",e.uncertain));
            return j.put("events",a);
        }
        static Entry from(JSONObject j){
            Entry e=new Entry();e.id=j.optString("id",e.id);e.merchant=j.optString("merchant","가맹점 미확인");e.category=j.optString("category","기타");e.status=j.optString("status","ok");e.reason=j.optString("reason");e.linked=j.optString("linked");
            e.time=j.optLong("time");e.amount=j.optLong("amount");e.cancel=j.optBoolean("cancel");e.fuel=j.optBoolean("fuel");e.full=j.optBoolean("full");e.odo=j.optDouble("odo",0);e.liters=j.optDouble("liters",0);e.unit=j.optDouble("unit",0);
            JSONArray a=j.optJSONArray("events");
            if(a!=null)for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x==null)continue;PaymentRules.Event p=new PaymentRules.Event();p.pkg=x.optString("pkg");p.source=x.optString("source");p.kind=x.optString("kind");p.merchant=x.optString("merchant");p.auth=x.optString("auth");p.card=x.optString("card");p.raw=x.optString("raw");p.key=x.optString("key");p.time=x.optLong("time");p.amount=x.optLong("amount");p.cancel=x.optBoolean("cancel");p.fuel=x.optBoolean("fuel");p.uncertain=x.optBoolean("uncertain");e.events.add(p);}
            return e;
        }
    }
    static ArrayList<Entry> list(Context c){
        synchronized(LOCK){ArrayList<Entry> l=new ArrayList<>();try{JSONArray a=new JSONArray(prefs(c).getString("transactions","[]"));for(int i=0;i<a.length();i++)l.add(Entry.from(a.getJSONObject(i)));}catch(JSONException x){throw new IllegalStateException("기록 파일을 읽을 수 없습니다.",x);}l.sort((a,b)->Long.compare(b.time,a.time));return l;}
    }
    static void save(Context c,List<Entry> entries){
        synchronized(LOCK){JSONArray a=new JSONArray();try{for(Entry e:entries)a.put(e.json());}catch(JSONException x){throw new IllegalStateException(x);}if(!prefs(c).edit().putString("transactions",a.toString()).putLong("revision",rev(c)+1).commit())throw new IllegalStateException("기록 저장 실패");}
    }
    static void put(Context c,Entry entry){
        synchronized(LOCK){ArrayList<Entry> l=list(c);for(int i=0;i<l.size();i++)if(l.get(i).id.equals(entry.id)){
            // Preserve newly merged alert references if the edit dialog was opened before a notification arrived.
            Entry current=l.get(i);for(PaymentRules.Event p:current.events){boolean found=false;for(PaymentRules.Event q:entry.events)if(sameReplay(p,q)){found=true;break;}if(!found)entry.events.add(p);}
            l.set(i,entry);save(c,l);return;}l.add(entry);save(c,l);}
    }
    static void remove(Context c,String id){synchronized(LOCK){ArrayList<Entry> l=list(c);for(Entry e:l)if(e.id.equals(id)){e.status="ignored";e.reason="직접 제외";}save(c,l);}}
    static Entry find(List<Entry> l,String id){for(Entry e:l)if(e.id.equals(id))return e;return null;}
    static boolean sameReplay(PaymentRules.Event a,PaymentRules.Event b){return a.pkg.equals(b.pkg)&&a.key.equals(b.key)&&a.raw.equals(b.raw)&&a.time==b.time;}
    static String category(String merchant,boolean fuel){if(fuel)return "주유";String m=merchant.toLowerCase(Locale.ROOT);
        if(m.matches(".*(카페|커피|스타벅스|메가커피|이디야|투썸|컴포즈|빵집|베이커리).*"))return "카페·간식";
        if(m.matches(".*(식당|음식|밥|김밥|치킨|배달|버거|피자|맥도날드|국밥|한식|분식|쿠팡이츠).*"))return "식비";
        if(m.matches(".*(택시|지하철|버스|주차|철도|코레일|하이패스|통행료).*"))return "교통";
        if(m.matches(".*(쿠팡|백화점|무신사|마트|다이소|편의점|올리브영).*"))return "쇼핑";return "기타";}
    static Entry ingest(Context c,PaymentRules.Event p){
        synchronized(LOCK){
            ArrayList<Entry> l=list(c);
            for(Entry e:l)for(PaymentRules.Event q:e.events)if(sameReplay(p,q))return null;
            ArrayList<Entry> strong=new ArrayList<>(),maybe=new ArrayList<>();
            for(Entry e:l){
                if(e.status.equals("ignored")||e.cancel!=p.cancel||Math.abs(e.time-p.time)>120000)continue;
                if(e.amount!=p.amount||p.amount<=0)continue;
                boolean match=false, possible=false, sameSource=false,auth=false;
                for(PaymentRules.Event q:e.events){
                    if(q.source.equals(p.source)){sameSource=true;if(!q.auth.isEmpty()&&q.auth.equals(p.auth)&&PaymentRules.definite(p,q))auth=true;
                        if(q.pkg.equals(p.pkg)&&q.key.equals(p.key)&&q.raw.equals(p.raw)) possible=true;
                    }
                    if(PaymentRules.definite(p,q))match=true;if(PaymentRules.possible(p,q))possible=true;
                }
                if((match&&!sameSource)||auth)strong.add(e);
                else if(possible)maybe.add(e);
            }
            if(!p.uncertain&&strong.size()==1&&maybe.isEmpty()){
                Entry e=strong.get(0);e.events.add(p);
                if(e.merchant.equals("가맹점 미확인")&&!p.merchant.equals("가맹점 미확인")){e.merchant=p.merchant;e.category=category(e.merchant,e.fuel||p.fuel);}
                if(p.fuel){e.fuel=true;e.category="주유";}
                save(c,l);return e;
            }
            Entry e=new Entry();e.events.add(p);e.amount=p.amount;e.time=p.time;e.cancel=p.cancel;e.merchant=p.merchant;e.fuel=p.fuel&&!p.cancel;e.category=category(e.merchant,p.fuel);
            if(p.uncertain){e.status="review";e.reason="결제금액을 하나로 특정하지 못했습니다.";}
            else if(!strong.isEmpty()||!maybe.isEmpty()){e.status="review";e.reason="같은 금액의 알림이 가까운 시각에 도착했습니다.";e.linked=(!strong.isEmpty()?strong.get(0):maybe.get(0)).id;}
            else if(p.cancel){
                ArrayList<Entry> originals=new ArrayList<>();
                for(Entry a:l)if(a.counted()&&!a.cancel&&a.amount==p.amount&&p.time>=a.time&&p.time-a.time<=90L*86400000L&&PaymentRules.merchantMatch(a.merchant,p.merchant)){
                    boolean used=false; for(Entry z:l)if(z.counted()&&z.cancel&&z.linked.equals(a.id))used=true;
                    if(!used) originals.add(a);
                }
                if(originals.size()==1){e.linked=originals.get(0).id;}
                else{e.status="review";e.reason="취소 알림입니다. 원 결제 확인이 필요합니다.";}
            }
            l.add(e);save(c,l);return e;
        }
    }
    static boolean merge(Context c,String from,String into){
        synchronized(LOCK){
            ArrayList<Entry> l=list(c);Entry a=find(l,from), b=find(l,into);
            if(a==null||b==null||a.id.equals(b.id)||a.amount!=b.amount||a.cancel!=b.cancel||!b.counted())return false;
            for(PaymentRules.Event q:a.events)b.events.add(q);
            if(b.merchant.equals("가맹점 미확인"))b.merchant=a.merchant;
            if(a.fuel&&!a.cancel){b.fuel=true;b.category="주유";}
            a.status="ignored";a.reason="직접 중복 합침";a.linked=b.id;save(c,l);return true;
        }
    }
    static LocalDate date(long t){return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate();}
    static LocalDate start(int period){LocalDate n=LocalDate.now();return period==0?n:period==1?n.minusDays(n.getDayOfWeek().getValue()-1):n.withDayOfMonth(1);}
    static boolean inPeriod(Entry e,int period){LocalDate d=date(e.time);return !d.isBefore(start(period))&&!d.isAfter(LocalDate.now());}
    static long spend(List<Entry> l,int period){long a=0;for(Entry e:l)if(e.counted()&&inPeriod(e,period))a+=e.signedAmount();return a;}
    static long budget(Context c,int p){return prefs(c).getLong("budget"+p,0);}
    static void budgets(Context c,long[] b){synchronized(LOCK){prefs(c).edit().putLong("budget0",b[0]).putLong("budget1",b[1]).putLong("budget2",b[2]).putLong("revision",rev(c)+1).commit();}}
    static class FuelStat {Entry e;double km=Double.NaN, liters=0;FuelStat(Entry e){this.e=e;}}
    static ArrayList<FuelStat> fuelStats(List<Entry> entries){
        ArrayList<Entry> ordered=new ArrayList<>(); HashSet<String> cancelled=new HashSet<>();
        for(Entry e:entries)if(e.counted()&&e.cancel&&!e.linked.isEmpty())cancelled.add(e.linked);
        for(Entry e:entries)if(e.counted()&&e.fuel&&!e.cancel&&!cancelled.contains(e.id))ordered.add(e);
        ordered.sort(Comparator.comparingLong(e->e.time));
        ArrayList<FuelStat> result=new ArrayList<>();double base=0,liters=0,last=0;boolean valid=false;
        for(Entry e:ordered){
            FuelStat s=new FuelStat(e);result.add(s);
            if(e.odo<=0||e.liters<=0||e.odo<last){valid=false;liters=0;continue;}
            last=e.odo;
            if(valid)liters+=e.liters;
            if(e.full){if(valid&&e.odo>base&&liters>0){s.km=PaymentRules.economy(base,e.odo,liters);s.liters=liters;}
                base=e.odo;liters=0;valid=true;}
        }
        Collections.reverse(result);return result;
    }
}
