package com.daywallet.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.*;
import java.time.temporal.ChronoUnit;
import org.json.*;
import java.util.*;
import java.time.*;

/** Local-only transaction store. All read/modify/write operations serialized. */
final class WalletStore {
    static final String[] PERIODS={"오늘","이번 주","이번 달"};
    static final String[] CATEGORIES={"식비","카페·간식","교통","주유","쇼핑","생활","고정비","정기구독","주차·통행","차량정비","차량보험","업무비","의료","여행","편의점","기타"};
    static final Object LOCK=new Object();
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("daywallet_private",Context.MODE_PRIVATE);}
    static long rev(Context c){return prefs(c).getLong("revision",0);}
    static void changed(Context c){prefs(c).edit().putLong("revision",rev(c)+1).apply();WalletWidget.refresh(c);}
    static volatile Db db;
    static class Db extends SQLiteOpenHelper {
        Db(Context c){super(c.getApplicationContext(),"walletledger.db",null,1);}
        public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE entries (id TEXT PRIMARY KEY, time INTEGER NOT NULL, data TEXT NOT NULL)");db.execSQL("CREATE INDEX ix_entries_time ON entries(time)");}
        public void onUpgrade(SQLiteDatabase db,int from,int to){}
    }
    static SQLiteDatabase database(Context c){
        if(db==null)db=new Db(c);
        SQLiteDatabase d=db.getWritableDatabase();
        if(!prefs(c).getBoolean("sqliteMigrated",false)){
            try{JSONArray a=new JSONArray(prefs(c).getString("transactions","[]"));d.beginTransaction();try{for(int i=0;i<a.length();i++){Entry e=Entry.from(a.getJSONObject(i));writeRow(d,e);}d.setTransactionSuccessful();}finally{d.endTransaction();}prefs(c).edit().putBoolean("sqliteMigrated",true).remove("transactions").commit();}catch(JSONException ex){throw new IllegalStateException("기록 이전 실패",ex);}
        }
        return d;
    }
    static void writeRow(SQLiteDatabase d,Entry e)throws JSONException{ContentValues v=new ContentValues();v.put("id",e.id);v.put("time",e.time);v.put("data",e.json().toString());if(d.insertWithOnConflict("entries",null,v,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IllegalStateException("기록 저장 실패");}
    static class Entry {
        String id=UUID.randomUUID().toString(), merchant="가맹점 미확인", category="기타", status="ok", reason="", linked="";
        long time=System.currentTimeMillis(), amount=0, received=0, expected=0;
        String note="", sourceLabel="", importOrigin="";
        long importOriginal=0,importCancelled=0,importNet=0; boolean dateOnly=false;
        int installments=1, recurring=0, merchantVersion=PaymentRules.MERCHANT_VERSION; boolean merchantEdited=false;
        boolean fixed=false, vehicle=false, litersEstimated=false;
        boolean cancel=false, fuel=false, full=false;
        double odo=0, liters=0, unit=0;
        ArrayList<PaymentRules.Event> events=new ArrayList<>();
        String sources(){LinkedHashSet<String> p=new LinkedHashSet<>();for(PaymentRules.Event e:events)p.add(e.source);return p.isEmpty()?(sourceLabel.isEmpty()?"직접 입력":sourceLabel):String.join(" + ",p);}
        long signedAmount(){return cancel?-amount:amount;}
        long personalAmount(){return cancel?-amount:BudgetMath.safeNet(amount,received);}
        boolean vehicleCost(){return vehicle||fuel||category.equals("주차·통행")||category.equals("차량정비")||category.equals("차량보험");}
        boolean counted(){return status.equals("ok");}
        JSONObject json() throws JSONException {
            JSONObject j=new JSONObject();j.put("id",id).put("merchant",merchant).put("category",category).put("status",status).put("reason",reason).put("linked",linked)
                .put("time",time).put("amount",amount).put("cancel",cancel).put("fuel",fuel).put("full",full).put("odo",odo).put("liters",liters).put("unit",unit).put("received",received).put("expected",expected).put("note",note).put("sourceLabel",sourceLabel).put("installments",installments).put("recurring",recurring).put("fixed",fixed).put("vehicle",vehicle).put("litersEstimated",litersEstimated).put("dateOnly",dateOnly).put("importOrigin",importOrigin).put("importOriginal",importOriginal).put("importCancelled",importCancelled).put("importNet",importNet).put("merchantVersion",merchantVersion).put("merchantEdited",merchantEdited);
            JSONArray a=new JSONArray();
            for(PaymentRules.Event e:events)a.put(new JSONObject().put("pkg",e.pkg).put("source",e.source).put("kind",e.kind).put("merchant",e.merchant).put("auth",e.auth).put("card",e.card).put("raw",e.raw).put("key",e.key).put("time",e.time).put("amount",e.amount).put("cancel",e.cancel).put("fuel",e.fuel).put("uncertain",e.uncertain));
            return j.put("events",a);
        }
        static Entry from(JSONObject j){
            Entry e=new Entry();e.id=j.optString("id",e.id);e.merchant=j.optString("merchant","가맹점 미확인");e.category=j.optString("category","기타");e.status=j.optString("status","ok");e.reason=j.optString("reason");e.linked=j.optString("linked");
            e.time=j.optLong("time");e.amount=j.optLong("amount");e.cancel=j.optBoolean("cancel");e.fuel=j.optBoolean("fuel");e.full=j.optBoolean("full");e.odo=j.optDouble("odo",0);e.liters=j.optDouble("liters",0);e.unit=j.optDouble("unit",0);
            e.received=Math.max(0,Math.min(e.amount,j.optLong("received")));e.expected=Math.max(0,Math.min(e.amount,j.optLong("expected")));e.note=j.optString("note");e.sourceLabel=j.optString("sourceLabel");e.installments=Math.max(1,Math.min(60,j.optInt("installments",1)));e.recurring=Math.max(0,Math.min(2,j.optInt("recurring",0)));e.fixed=j.optBoolean("fixed");e.vehicle=j.optBoolean("vehicle");e.litersEstimated=j.optBoolean("litersEstimated");e.dateOnly=j.optBoolean("dateOnly");e.importOrigin=j.optString("importOrigin");e.importOriginal=j.optLong("importOriginal");e.importCancelled=j.optLong("importCancelled");e.importNet=j.optLong("importNet");e.merchantVersion=j.optInt("merchantVersion",0);e.merchantEdited=j.optBoolean("merchantEdited",false);
            JSONArray a=j.optJSONArray("events");
            if(a!=null)for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x==null)continue;PaymentRules.Event p=new PaymentRules.Event();p.pkg=x.optString("pkg");p.source=x.optString("source");p.kind=x.optString("kind");p.merchant=x.optString("merchant");p.auth=x.optString("auth");p.card=x.optString("card");p.raw=x.optString("raw");p.key=x.optString("key");p.time=x.optLong("time");p.amount=x.optLong("amount");p.cancel=x.optBoolean("cancel");p.fuel=x.optBoolean("fuel");p.uncertain=x.optBoolean("uncertain");e.events.add(p);}
            repairMerchant(e);return e;
        }
    }
    static void repairMerchant(Entry e){
        if(e.merchantVersion>=PaymentRules.MERCHANT_VERSION)return;String original=e.merchant,replacement=null;
        for(PaymentRules.Event p:e.events){String old=p.merchant;String parsed=PaymentRules.merchant(p.raw,p.source);if(PaymentRules.repairableMerchant(old,parsed,p.raw,p.source)){p.merchant=parsed;if(!e.merchantEdited&&original.equals(old)&&replacement==null)replacement=parsed;}}
        if(!e.merchantEdited&&replacement==null&&PaymentRules.badMerchant(original))for(PaymentRules.Event p:e.events)if(!PaymentRules.badMerchant(p.merchant)){replacement=p.merchant;break;}
        if(replacement!=null)e.merchant=replacement;e.merchantVersion=PaymentRules.MERCHANT_VERSION;
    }
    static ArrayList<Entry> list(Context c){
        synchronized(LOCK){SQLiteDatabase d=database(c);ArrayList<Entry> l=new ArrayList<>(),repaired=new ArrayList<>();
            try(Cursor cur=d.query("entries",new String[]{"data"},null,null,null,null,"time DESC")){while(cur.moveToNext())try{JSONObject raw=new JSONObject(cur.getString(0));Entry e=Entry.from(raw);l.add(e);if(raw.optInt("merchantVersion",0)<PaymentRules.MERCHANT_VERSION)repaired.add(e);}catch(JSONException x){throw new IllegalStateException("기록 파일을 읽을 수 없습니다.",x);}}
            if(!repaired.isEmpty()){d.beginTransaction();try{for(Entry e:repaired)writeRow(d,e);d.setTransactionSuccessful();}catch(JSONException ex){throw new IllegalStateException("가맹점 정리 실패",ex);}finally{d.endTransaction();}}
            return l;}
    }
    static void save(Context c,List<Entry> entries){
        synchronized(LOCK){SQLiteDatabase d=database(c);HashMap<String,String> old=new HashMap<>();try(Cursor cur=d.query("entries",new String[]{"id","data"},null,null,null,null,null)){while(cur.moveToNext())old.put(cur.getString(0),cur.getString(1));}
            d.beginTransaction();try{for(Entry e:entries)if(!e.json().toString().equals(old.get(e.id)))writeRow(d,e);d.setTransactionSuccessful();}catch(JSONException x){throw new IllegalStateException(x);}finally{d.endTransaction();}changed(c);}
    }
    static void put(Context c,Entry entry){
        synchronized(LOCK){ArrayList<Entry> l=list(c);for(int i=0;i<l.size();i++)if(l.get(i).id.equals(entry.id)){
            // Preserve newly merged alert references if the edit dialog was opened before a notification arrived.
            Entry current=l.get(i);for(PaymentRules.Event p:current.events){boolean found=false;for(PaymentRules.Event q:entry.events)if(sameReplay(p,q)){found=true;break;}if(!found)entry.events.add(p);}
            l.set(i,entry);save(c,l);return;}l.add(entry);save(c,l);}
    }
    static Entry memoTarget(List<Entry> list,String id){Entry e=find(list,id);if(e!=null&&e.status.equals("ignored")&&e.reason.equals("직접 중복 합침")&&!e.linked.isEmpty()){Entry target=find(list,e.linked);if(target!=null)return target;}return e;}
    static Entry saveMemo(Context c,String id,String note,boolean append){
        synchronized(LOCK){Entry e=memoTarget(list(c),id);if(e==null)return null;String n=note==null?"":note.trim();
            if(append&&!e.note.isEmpty()&&!n.isEmpty()&&!n.equals(e.note))n=e.note+"\n"+n;if(n.length()>5000)n=n.substring(0,5000);e.note=n;
            try{writeRow(database(c),e);}catch(JSONException ex){throw new IllegalStateException(ex);}changed(c);return e;}
    }
    static void remove(Context c,String id){synchronized(LOCK){ArrayList<Entry> l=list(c);for(Entry e:l)if(e.id.equals(id)){e.status="ignored";e.reason="직접 제외";}save(c,l);}}
    static Entry find(List<Entry> l,String id){for(Entry e:l)if(e.id.equals(id))return e;return null;}
    static boolean sameReplay(PaymentRules.Event a,PaymentRules.Event b){return a.pkg.equals(b.pkg)&&a.key.equals(b.key)&&a.raw.equals(b.raw)&&a.time==b.time;}
    static String category(String merchant,boolean fuel){if(fuel)return "주유";String m=merchant.toLowerCase(Locale.ROOT);
        if(m.matches(".*(카페|커피|스타벅스|메가커피|이디야|투썸|컴포즈|빵집|베이커리).*"))return "카페·간식";
        if(m.matches(".*(식당|음식|밥|김밥|치킨|배달|버거|피자|맥도날드|국밥|한식|분식|쿠팡이츠).*"))return "식비";
        if(m.matches(".*(주차|하이패스|통행료|톨게이트).*"))return "주차·통행";
        if(m.matches(".*(타이어|오토큐|정비|카센터|엔진오일|카닥|블루핸즈|세차).*"))return "차량정비";
        if(m.matches(".*(넷플릭스|netflix|유튜브 프리미엄|spotify|스포티파이|티빙|왓챠|웨이브|디즈니플러스).*"))return "정기구독";
        if(m.matches(".*(병원|의원|약국|치과|한의원).*"))return "의료";
        if(m.matches(".*(택시|지하철|버스|철도|코레일).*"))return "교통";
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
                if(!e.merchantEdited&&PaymentRules.badMerchant(e.merchant)&&!PaymentRules.badMerchant(p.merchant)){e.merchant=p.merchant;e.category=category(e.merchant,e.fuel||p.fuel);}
                if(p.fuel&&!p.cancel){e.fuel=true;e.category="주유";}if(e.installments==1)e.installments=PaymentRules.installmentCount(p.raw);
                save(c,l);return e;
            }
            Entry e=new Entry();e.events.add(p);e.amount=p.amount;e.time=p.time;e.cancel=p.cancel;e.merchant=p.merchant;e.fuel=p.fuel&&!p.cancel;e.category=category(e.merchant,p.fuel);applyLearned(c,e);e.installments=PaymentRules.installmentCount(p.raw);
            if(p.uncertain){e.status="review";e.reason="결제금액을 하나로 특정하지 못했습니다.";}
            else if(!strong.isEmpty()||!maybe.isEmpty()){e.status="review";e.reason="같은 금액의 알림이 가까운 시각에 도착했습니다.";e.linked=(!strong.isEmpty()?strong.get(0):maybe.get(0)).id;}
            else if(p.cancel){
                ArrayList<Entry> originals=new ArrayList<>();
                for(Entry a:l)if(a.counted()&&!a.cancel&&a.amount==p.amount&&p.time>=a.time&&p.time-a.time<=90L*86400000L&&PaymentRules.merchantMatch(a.merchant,p.merchant)){
                    boolean used=false; for(Entry z:l)if(z.counted()&&z.cancel&&z.linked.equals(a.id))used=true;
                    if(!used) originals.add(a);
                }
                if(originals.size()==1){e.linked=originals.get(0).id;e.category=originals.get(0).category;e.fixed=originals.get(0).fixed;e.vehicle=originals.get(0).vehicleCost();}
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
            if(!a.note.isEmpty()&&!a.note.equals(b.note)){b.note=b.note.isEmpty()?a.note:b.note+"\n"+a.note;if(b.note.length()>5000)b.note=b.note.substring(0,5000);}
            if(!b.merchantEdited&&PaymentRules.badMerchant(b.merchant)&&!PaymentRules.badMerchant(a.merchant))b.merchant=a.merchant;
            if(a.fuel&&!a.cancel){b.fuel=true;b.category="주유";}
            a.status="ignored";a.reason="직접 중복 합침";a.linked=b.id;save(c,l);return true;
        }
    }
    static LocalDate date(long t){return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate();}
    static int payday(Context c){return prefs(c).getInt("payday",1);}
    static LocalDate start(Context c,int period){return BudgetMath.start(LocalDate.now(),period,payday(c));}
    static LocalDate end(Context c,int period){return BudgetMath.endExclusive(LocalDate.now(),period,payday(c));}
    static boolean inPeriod(Context c,Entry e,int p){LocalDate d=date(e.time);return !d.isBefore(start(c,p))&&d.isBefore(end(c,p))&&!d.isAfter(LocalDate.now());}
    static Set<String> fullCancelled(List<Entry> l){Set<String> r=new HashSet<>();for(Entry e:l)if(e.counted()&&e.cancel&&!e.linked.isEmpty()){Entry orig=find(l,e.linked);if(orig!=null&&orig.counted()&&!orig.cancel&&e.amount>=orig.amount)r.add(orig.id);}return r;}
    static long effect(Entry e,LocalDate start,LocalDate end,Set<String> cancelled,boolean includeFixed){
        if(!e.counted()||(!includeFixed&&e.fixed)||cancelled.contains(e.id)||(e.cancel&&cancelled.contains(e.linked)))return 0;
        LocalDate d=date(e.time);long net=e.personalAmount();if(e.cancel)return !d.isBefore(start)&&d.isBefore(end)?net:0;
        long total=0;for(int i=0;i<Math.max(1,e.installments);i++){LocalDate x=d.plusMonths(i);if(!x.isBefore(start)&&x.isBefore(end))total+=BudgetMath.installmentPart(net,e.installments,i);}return total;
    }
    static long rangeSpend(List<Entry> l,LocalDate start,LocalDate end,boolean includeFixed){Set<String> cancelled=fullCancelled(l);long a=0;for(Entry e:l)a+=effect(e,start,end,cancelled,includeFixed);return a;}
    static long spend(Context c,List<Entry> l,int p){return rangeSpend(l,start(c,p),LocalDate.now().plusDays(1),false);}
    static long gross(Context c,List<Entry> l,int p){long a=0;for(Entry e:l)if(e.counted()&&inPeriod(c,e,p))a+=e.signedAmount();return a;}
    static long budget(Context c,int p){return prefs(c).getLong("budget"+p,0);}
    static boolean hasBudget(Context c){return budget(c,0)>0||budget(c,1)>0||budget(c,2)>0;}
    static long carry(Context c,List<Entry> l){
        if(!prefs(c).getBoolean("carry",false)||budget(c,0)<=0)return 0;
        LocalDate end=LocalDate.now(),s=start(c,2);
        try{LocalDate started=LocalDate.parse(prefs(c).getString("carrySince",end.toString()));if(started.isAfter(s))s=started;}catch(Exception ignored){}
        long days=Math.max(0,ChronoUnit.DAYS.between(s,end));return days*budget(c,0)-rangeSpend(l,s,end,false);
    }
    static long todayLimit(Context c,List<Entry> l){LocalDate now=LocalDate.now();return BudgetMath.todayLimit(budget(c,0),budget(c,1),budget(c,2),carry(c,l),rangeSpend(l,start(c,1),now,false),rangeSpend(l,start(c,2),now,false),BudgetMath.daysLeft(now,1,payday(c)),BudgetMath.daysLeft(now,2,payday(c)));}
    static long todayRemaining(Context c,List<Entry> l){return todayLimit(c,l)-spend(c,l,0);}
    static void budgets(Context c,long[] b,int payday,boolean carry){synchronized(LOCK){SharedPreferences p=prefs(c);SharedPreferences.Editor ed=p.edit().putLong("budget0",b[0]).putLong("budget1",b[1]).putLong("budget2",b[2]).putInt("payday",Math.max(1,Math.min(28,payday))).putBoolean("carry",carry);
        if(b[0]!=budget(c,0)||carry!=p.getBoolean("carry",false)||!p.contains("carrySince"))ed.putString("carrySince",LocalDate.now().toString());ed.commit();changed(c);}}
    static void set(Context c,String key,Object v){SharedPreferences.Editor ed=prefs(c).edit();if(v instanceof Boolean)ed.putBoolean(key,(Boolean)v);else if(v instanceof Integer)ed.putInt(key,(Integer)v);else if(v instanceof Long)ed.putLong(key,(Long)v);else ed.putString(key,String.valueOf(v));ed.apply();changed(c);}
    static JSONObject learned(Context c){try{return new JSONObject(prefs(c).getString("learned","{}"));}catch(Exception e){return new JSONObject();}}
    static void learn(Context c,Entry e){if(e.merchant.equals("가맹점 미확인"))return;try{JSONObject j=learned(c);j.put(PaymentRules.norm(e.merchant),new JSONObject().put("category",e.category).put("fixed",e.fixed).put("vehicle",e.vehicle).put("recurring",e.recurring));prefs(c).edit().putString("learned",j.toString()).apply();}catch(Exception ignored){}}
    static void applyLearned(Context c,Entry e){JSONObject v=learned(c).optJSONObject(PaymentRules.norm(e.merchant));if(v!=null){e.category=v.optString("category",e.category);e.fixed=v.optBoolean("fixed");e.vehicle=v.optBoolean("vehicle");e.recurring=v.optInt("recurring");}}
    static class Repeat {Entry latest;int interval;boolean confirmed;Repeat(Entry e,int i,boolean c){latest=e;interval=i;confirmed=c;}LocalDate next(){return interval==1?date(latest.time).plusWeeks(1):date(latest.time).plusMonths(1);}}
    static ArrayList<Repeat> repeats(List<Entry> l){
        ArrayList<Repeat> out=new ArrayList<>();HashSet<String> seen=new HashSet<>();Set<String> canceled=fullCancelled(l);
        for(Entry e:l){if(!e.counted()||e.cancel||e.amount<=0||canceled.contains(e.id))continue;String key=PaymentRules.norm(e.merchant);if(key.length()<2||key.equals("가맹점미확인")||!seen.add(key))continue;
            if(e.recurring>0){out.add(new Repeat(e,e.recurring,true));continue;}for(Entry older:l)if(older.time<e.time&&older.counted()&&!older.cancel&&!canceled.contains(older.id)&&older.amount==e.amount&&PaymentRules.merchantMatch(e.merchant,older.merchant)){
                if(BudgetMath.sameMonthly(date(older.time),date(e.time))){out.add(new Repeat(e,2,false));break;}if(BudgetMath.sameWeekly(date(older.time),date(e.time))){out.add(new Repeat(e,1,false));break;}
            }
        }
        return out;
    }
    static class FuelStat {Entry e;double km=Double.NaN, liters=0,distance=0,cost=0;FuelStat(Entry e){this.e=e;}}
    static ArrayList<FuelStat> fuelStats(List<Entry> entries){
        ArrayList<Entry> ordered=new ArrayList<>(); HashSet<String> cancelled=new HashSet<>();
        cancelled.addAll(fullCancelled(entries));
        for(Entry e:entries)if(e.counted()&&e.fuel&&!e.cancel&&!cancelled.contains(e.id))ordered.add(e);
        ordered.sort(Comparator.comparingLong(e->e.time));
        ArrayList<FuelStat> result=new ArrayList<>();double base=0,liters=0,last=0,cost=0;boolean valid=false;
        for(Entry e:ordered){
            FuelStat s=new FuelStat(e);result.add(s);
            if(e.odo<=0||e.liters<=0||e.odo<last){valid=false;liters=0;cost=0;continue;}
            last=e.odo;
            if(valid){liters+=e.liters;cost+=e.amount;}
            if(e.full){if(valid&&e.odo>base&&liters>0){s.km=PaymentRules.economy(base,e.odo,liters);s.liters=liters;s.distance=e.odo-base;s.cost=cost;}
                base=e.odo;liters=0;cost=0;valid=true;}
        }
        Collections.reverse(result);return result;
    }
}
