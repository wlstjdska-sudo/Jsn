package com.daywallet.app;
import android.content.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
final class WalletBackup {
    static final String[] LONG_KEYS={"budget0","budget1","budget2","goal","saved","currentOdo","oilOdo","oilInterval","tireOdo","tireInterval","serviceOdo","serviceInterval"};
    static final String[] INT_KEYS={"payday","summaryHour","summaryMinute"};
    static final String[] BOOL_KEYS={"carry","thresholdAlerts","purchaseAlert","dailyAlert","connectionAlert","memoAlert","widgetPrivate","dark"};
    static final String[] STR_KEYS={"carrySince","vehicleName","oilDate","tireDate","serviceDate","learned"};
    static String serialize(Context c)throws JSONException{
        JSONObject root=new JSONObject().put("format","DayWallet").put("version",2);JSONObject settings=new JSONObject();SharedPreferences p=WalletStore.prefs(c);
        for(String k:LONG_KEYS)if(p.contains(k))settings.put(k,p.getLong(k,0));
        for(String k:INT_KEYS)if(p.contains(k))settings.put(k,p.getInt(k,0));
        for(String k:BOOL_KEYS)if(p.contains(k))settings.put(k,p.getBoolean(k,false));
        for(String k:STR_KEYS)if(p.contains(k))settings.put(k,p.getString(k,""));
        JSONArray a=new JSONArray();for(WalletStore.Entry e:WalletStore.list(c))a.put(e.json());return root.put("settings",settings).put("entries",a).toString(2);
    }
    static String csvQuote(String v){return "\""+v.replace("\"","\"\"")+"\"";}
    static String safeCell(String v){if(!v.isEmpty()&&"=+-@\t\r".indexOf(v.charAt(0))>=0)v="'"+v;return csvQuote(v);}
    static String csv(Context c){
        StringBuilder b=new StringBuilder("\ufeff날짜,가맹점,금액,카테고리,출처,집계상태,누적주행거리,주유량,가득주유,본인부담,정산예정,정산완료,용돈제외,할부개월,차량비,메모,ID,시각없음,가져온앱,원본원금,원본취소,원본집계액\n");
        for(WalletStore.Entry e:WalletStore.list(c)){
            b.append(csvQuote(Instant.ofEpochMilli(e.time).atZone(ZoneId.systemDefault()).toString())).append(",").append(safeCell(e.merchant)).append(",").append(e.signedAmount()).append(",").append(csvQuote(e.category)).append(",").append(safeCell(e.sources())).append(",").append(csvQuote(e.status)).append(",").append(e.odo).append(",").append(e.liters).append(",").append(e.full).append(",").append(e.personalAmount()).append(",").append(e.expected).append(",").append(e.received).append(",").append(e.fixed).append(",").append(e.installments).append(",").append(e.vehicleCost()).append(",").append(safeCell(e.note)).append(",").append(csvQuote(e.id)).append(",").append(e.dateOnly).append(",").append(csvQuote(e.importOrigin)).append(",").append(e.importOriginal).append(",").append(e.importCancelled).append(",").append(e.importNet).append("\n");
        }return b.toString();
    }
    static String read(InputStream stream)throws IOException{
        if(stream==null)throw new IOException("파일 없음");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=stream.read(buf))!=-1){out.write(buf,0,n);if(out.size()>32*1024*1024)throw new IOException("백업은 32MB 이하만 지원합니다.");}return out.toString("UTF-8").replaceFirst("^\ufeff","");
    }
    static class Import {ArrayList<WalletStore.Entry> entries=new ArrayList<>();JSONObject settings;boolean isJson,isPocket;}
    static Import parse(String body)throws Exception{
        Import result=new Import();if(body.trim().startsWith("{")){JSONObject r=new JSONObject(body);if(!"DayWallet".equals(r.optString("format"))||r.optInt("version")!=2)throw new JSONException("지원하지 않는 백업 형식");JSONArray a=r.getJSONArray("entries");if(a.length()>100000)throw new JSONException("기록 너무 많음");for(int i=0;i<a.length();i++){WalletStore.Entry e=WalletStore.Entry.from(a.getJSONObject(i));validate(e);result.entries.add(e);}result.settings=r.optJSONObject("settings");result.isJson=true;return result;}
        ArrayList<ArrayList<String>> rows=parseCsv(body);
        if(!rows.isEmpty()&&PocketImport.header(rows.get(0))){
            result.isPocket=true;HashMap<String,Integer> seen=new HashMap<>();
            for(int i=1;i<rows.size();i++){ArrayList<String> r=rows.get(i);if(r.size()==1&&r.get(0).isEmpty())continue;PocketImport.Row p=PocketImport.from(r,ZoneId.systemDefault(),seen);WalletStore.Entry e=new WalletStore.Entry();
                e.id=p.id;e.time=p.time;e.dateOnly=true;e.merchant=p.merchant;e.category=p.category;e.sourceLabel=p.source;e.status=p.status;e.reason=p.reason;e.amount=p.amount;e.cancel=p.refund;e.fuel=!e.cancel&&e.category.equals("주유");e.importOrigin="Pocket";e.importOriginal=p.original;e.importCancelled=p.cancelled;e.importNet=p.net;validate(e);result.entries.add(e);
            }return result;
        }
        if(rows.isEmpty()||rows.get(0).size()<9||!rows.get(0).get(0).equals("날짜")||!rows.get(0).get(1).equals("가맹점"))throw new IllegalArgumentException("하루지갑 또는 Pocket CSV 파일이 아닙니다.");
        for(int i=1;i<rows.size();i++){ArrayList<String> r=rows.get(i);if(r.size()==1&&r.get(0).isEmpty())continue;if(r.size()<9)throw new IllegalArgumentException("CSV 행 형식 오류");
            WalletStore.Entry e=new WalletStore.Entry();e.time=ZonedDateTime.parse(r.get(0)).toInstant().toEpochMilli();e.merchant=r.get(1);long amt=Long.parseLong(r.get(2));e.cancel=amt<0;e.amount=Math.abs(amt);e.category=r.get(3);e.sourceLabel=r.get(4);e.status=r.get(5);e.odo=Double.parseDouble(r.get(6));e.liters=Double.parseDouble(r.get(7));e.full=Boolean.parseBoolean(r.get(8));e.fuel=!e.cancel&&e.category.equals("주유");
            if(r.size()>=17){e.expected=Long.parseLong(r.get(10));e.received=Long.parseLong(r.get(11));e.fixed=Boolean.parseBoolean(r.get(12));e.installments=Integer.parseInt(r.get(13));e.vehicle=Boolean.parseBoolean(r.get(14));e.note=r.get(15);if(!r.get(16).isEmpty())e.id=r.get(16);if(r.size()>=22){e.dateOnly=Boolean.parseBoolean(r.get(17));e.importOrigin=r.get(18);e.importOriginal=Long.parseLong(r.get(19));e.importCancelled=Long.parseLong(r.get(20));e.importNet=Long.parseLong(r.get(21));}}
            validate(e);result.entries.add(e);
        }return result;
    }
    static void validate(WalletStore.Entry e){if(e.id.length()>100||e.id.isEmpty()||e.amount<0||e.amount>1000000000L||e.time<0||e.merchant.length()>500||e.note.length()>5000||!Arrays.asList("ok","review","ignored").contains(e.status)||e.odo<0||e.odo>2000000||e.liters<0||e.liters>400||!Double.isFinite(e.odo)||!Double.isFinite(e.liters)||e.installments<1||e.installments>60||e.received<0||e.received>e.amount)throw new IllegalArgumentException("잘못된 거래 기록");}
    static ArrayList<ArrayList<String>> parseCsv(String s){ArrayList<ArrayList<String>> rows=new ArrayList<>();ArrayList<String> row=new ArrayList<>();StringBuilder v=new StringBuilder();boolean quote=false;
        for(int i=0;i<s.length();i++){char c=s.charAt(i);if(quote){if(c=='"'){if(i+1<s.length()&&s.charAt(i+1)=='"'){v.append('"');i++;}else quote=false;}else v.append(c);}else if(c=='"'&&v.length()==0)quote=true;else if(c==','){row.add(v.toString());v.setLength(0);}else if(c=='\n'||c=='\r'){if(c=='\r'&&i+1<s.length()&&s.charAt(i+1)=='\n')i++;row.add(v.toString());rows.add(row);row=new ArrayList<>();v.setLength(0);}else v.append(c);}
        if(quote)throw new IllegalArgumentException("CSV 따옴표 오류");if(v.length()>0||!row.isEmpty()){row.add(v.toString());rows.add(row);}return rows;
    }
    static String fingerprint(WalletStore.Entry e){return e.time+"|"+e.signedAmount()+"|"+PaymentRules.norm(e.merchant)+"|"+e.sources();}
    static int restore(Context c,Import data,boolean restoreSettings){
        synchronized(WalletStore.LOCK){ArrayList<WalletStore.Entry> l=WalletStore.list(c);HashSet<String> ids=new HashSet<>(),finger=new HashSet<>();for(WalletStore.Entry e:l){ids.add(e.id);finger.add(fingerprint(e));}
            int n=0;for(WalletStore.Entry e:data.entries){if(ids.contains(e.id)||(!data.isJson&&!data.isPocket&&finger.contains(fingerprint(e))))continue;l.add(e);ids.add(e.id);finger.add(fingerprint(e));n++;}
            WalletStore.save(c,l);if(restoreSettings&&data.settings!=null){JSONObject j=data.settings;SharedPreferences.Editor ed=WalletStore.prefs(c).edit();
                for(String k:LONG_KEYS)if(j.has(k))ed.putLong(k,Math.max(0,Math.min(100000000000L,j.optLong(k))));
                for(String k:INT_KEYS)if(j.has(k)){int v=j.optInt(k);ed.putInt(k,k.equals("payday")?Math.max(1,Math.min(28,v)):k.equals("summaryHour")?Math.max(0,Math.min(23,v)):Math.max(0,Math.min(59,v)));}
                for(String k:BOOL_KEYS)if(j.has(k))ed.putBoolean(k,j.optBoolean(k));for(String k:STR_KEYS)if(j.has(k))ed.putString(k,j.optString(k));ed.apply();WalletStore.changed(c);
            }WalletAlerts.schedule(c);return n;}
    }
}
