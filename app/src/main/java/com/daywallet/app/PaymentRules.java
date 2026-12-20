package com.daywallet.app;

import java.util.*;
import java.util.regex.*;

/** Pure Java parser: known payment apps only, no SMS, no network. */
public final class PaymentRules {
    static final Pattern WON = Pattern.compile("(?<![\\d,])(?:KRW\\s*|₩\\s*)?([0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,10})\\s*(?:원|KRW|₩)",Pattern.CASE_INSENSITIVE);
    static final Pattern PREFIX = Pattern.compile("(?:KRW|₩)\\s*([0-9][0-9,]{0,13})(?![0-9,])",Pattern.CASE_INSENSITIVE);
    static final Pattern AUTH = Pattern.compile("(?:승인번호|거래번호|결제번호)\\s*[:：]?\\s*([A-Za-z0-9-]{5,30})");
    static final Pattern CARD = Pattern.compile("(?:카드|현대|신한|하나|KB국민|삼성|롯데|우리|BC)\\s*[(*·\\s]*([0-9]{4})(?:[)\\s*]|$)");
    static final String PAYMENT = "승인|결제 완료|결제완료|결제되었습니다|결제했어요|결제했|결제내역|결제 내역|이용내역|이용 내역|이용하셨|이용 금액|결제금액|결제 금액|사용완료|사용 승인|결제 알림|결제알림|결제 취소|결제취소|승인취소|승인 취소|카드사용|카드 사용|일시불|할부";
    static final Pattern ACTION = Pattern.compile(PAYMENT);
    static final Pattern NOISE = Pattern.compile("인증번호|인증 코드|결제 예정|결제예정|결제일 안내|결제일은|명세서|납부 안내|납부예정|혜택 안내|광고|캐시백 지급|포인트 적립|한도 변경|카드 발급|카드 배송|결제 요청|결제요청|승인 거절|승인거절|승인 실패|승인실패|결제 실패|결제실패|잔액 부족|결제 예정일|자동이체 예정|카드대금|결제대금|대금 납부|자동납부|납부 완료|송금|입금|출금|머니 충전|잔액 충전|포인트 충전");
    static final Pattern CANCEL = Pattern.compile("취소|환불|매입취소|승인철회");
    static final Pattern FUEL = Pattern.compile("주유소|충전소|셀프주유|셀프 주유|주유|오일뱅크|S-OIL|에쓰오일|SK에너지|GS칼텍스|알뜰주유", Pattern.CASE_INSENSITIVE);
    public static final class Event {
        public String pkg, source, kind, merchant, auth, card, raw, key;
        public long amount, time;
        public boolean fuel, cancel, uncertain;
    }
    public static String source(String pkg) {
        String p=pkg.toLowerCase(Locale.ROOT);
        if (p.equals("com.kakao.talk") || p.contains("kakaopay") || p.equals("com.kakao.pay")) return "카카오페이";
        if (p.contains("samsung.android.spay") || p.contains("samsung.android.samsungpay") || p.contains("samsungpay")) return "삼성페이";
        if (p.contains("naverpay") || p.contains("naver.pay") || p.equals("com.nhn.android.search")) return "네이버페이";
        if (p.contains("hyundaicard") || p.contains("hyundai.card")) return "현대카드";
        if (p.contains("shcard") || (p.contains("shinhan") && (p.contains("card") || p.contains("smart")))) return "신한카드";
        if (p.contains("hanacard") || p.contains("hanaskcard") || p.contains("hana.card") || p.contains("hanamembers")) return "하나카드";
        if (p.contains("kbcard") || p.contains("kbpay")) return "국민카드";
        if (p.contains("samsungcard")) return "삼성카드";
        if (p.contains("lottecard")) return "롯데카드";
        if (p.contains("wooricard")) return "우리카드";
        if (p.contains("bccard") || p.contains("paybooc")) return "BC카드";
        return null;
    }
    static String kind(String source) { return source.endsWith("페이") ? "wallet" : "card"; }
    static String clean(String v){ return v==null?"":v.replace("\u200b","").replace("\u00a0"," ").trim(); }
    static String norm(String v) {
        return clean(v).toLowerCase(Locale.ROOT).replace("주식회사","").replace("(주)","").replace("㈜","")
            .replaceAll("[^\\p{L}\\p{N}]", "");
    }
    static boolean merchantMatch(String a,String b){
        String x=norm(a), y=norm(b);
        if(x.length()<2 || y.length()<2 || badMerchant(a) || badMerchant(b)) return false;
        return x.equals(y) || (Math.min(x.length(),y.length())>=3 && (x.contains(y)||y.contains(x)));
    }
    static String group(Pattern p,String s) { Matcher m=p.matcher(s); return m.find()?m.group(1):""; }
    static boolean explicitPayment(String s) { return ACTION.matcher(s).find() || (s.contains("결제") && (s.contains("원")||s.contains("₩")||s.contains("KRW")) && !NOISE.matcher(s).find()); }
    public static Event parse(String pkg,String key,String title,String body,long time) {
        String source=source(pkg);
        if(source==null) return null;
        title=clean(title); body=clean(body);
        String raw=title+"\n"+body;
        if ((pkg.equals("com.kakao.talk") && !raw.contains("카카오페이")) ||
            (pkg.equals("com.nhn.android.search") && !(raw.contains("네이버페이")||raw.contains("Npay")))) return null;
        if(NOISE.matcher(raw).find() && !CANCEL.matcher(raw).find()) return null;
        if(!explicitPayment(raw)&&!CANCEL.matcher(raw).find()) return null;
        // Prefer the actual transaction line, not limits, balances, accumulated sums or rewards.
        ArrayList<Long> values=new ArrayList<>();
        for(String line:raw.split("\\n")){
            String x=line.replaceAll("(?:누적(?:이용)?(?:금액)?|잔여(?:한도)?|잔액|사용가능(?:금액)?|이용한도|포인트|적립금|혜택금액|할인금액|수수료)\\s*[:：]?\\s*[₩]?[0-9,]+\\s*원?", "");
            Matcher m=WON.matcher(x);
            while(m.find()){try{long a=Long.parseLong(m.group(1).replace(",",""));if(a>0&&!values.contains(a))values.add(a);}catch(Exception ignored){}}
            if(!m.reset().find()){m=PREFIX.matcher(x);while(m.find()){try{long a=Long.parseLong(m.group(1).replace(",",""));if(a>0&&!values.contains(a))values.add(a);}catch(Exception ignored){}}}
        }
        Event e=new Event();e.pkg=pkg;e.key=key;e.source=source;e.kind=kind(source);e.raw=raw;e.time=time;
        e.amount=values.size()==1?values.get(0):0;
        e.cancel=CANCEL.matcher(raw).find();
        e.auth=group(AUTH,raw);e.card=group(CARD,raw);
        e.merchant=merchant(raw,source);
        e.fuel=FUEL.matcher(e.merchant).find() || FUEL.matcher(raw).find();
        e.uncertain=values.size()!=1;
        return e;
    }
    static final String UNKNOWN="가맹점 미확인";
    static final int MERCHANT_VERSION=2;
    static final String AMOUNT_TEXT="(?:KRW\\s*|₩\\s*)?(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,10})\\s*(?:원|KRW|₩)";
    // The Korean accusative/subject particles are part of the payment sentence, not the merchant.
    static final Pattern AT_PAYMENT=Pattern.compile("^(.{1,160}?)에서\\s*(?:"+AMOUNT_TEXT+"\\s*(?:을|를|이|가|은|는)?\\s*)?(?:결제|이용|승인|사용|취소|환불)",Pattern.CASE_INSENSITIVE);
    static final Pattern FIELD=Pattern.compile("(?:가맹점(?:명)?|사용처|결제처|이용처|상점(?:명)?|매장(?:명)?|판매처)\\s*[:：]\\s*(.+)");
    static final Pattern SLASH_META=Pattern.compile("\\s*/\\s*(?=(?:신용|체크|현금|선불|직불|일시불|할부|승인|결제|취소|카드|누적|잔액|한도|\\d|[(*]|/|$))");
    static final Pattern GENERIC=Pattern.compile("^(?:결제|카드\\s*결제|카드\\s*이용|이용|사용|승인|결제금액|이용금액|금액|취소|환불|알림|이용알림|이용내역|결제내역)(?:\\s*(?:이|가|을|를|은|는|이용|카드|금액|내역|알림))*\\s*(?:(?:완료|되었|됐|되었습니다|되었어요|했어요|하셨|성공|내역|안내|확인|취소|되었습니다|이용|승인|알림|금액|했습니다|했|처리).*)?$");
    static boolean badMerchant(String value){
        String s=clean(value);
        if(s.length()<2||s.length()>160||s.equals(UNKNOWN)||!s.matches(".*[\\p{L}].*"))return true;
        if(GENERIC.matcher(s).matches()||s.matches("^(?:이|가|을|를|은|는)?\\s*(?:완료|되었|됐|되었어요|했습니다|했어요|처리|승인|알림|확인).*")&&s.length()<30)return true;
        if(s.matches(".*(?:완료되었어요|완료됐어요|결제했어요|결제했습니다|승인되었습니다|이용하셨습니다|결제되었습니다|결제가 완료|결제 완료|승인 완료).*"))return true;
        if(s.matches("^(?:누적|잔액|사용가능|잔여|이용한도|한도|카드번호|승인번호|거래번호|결제번호|주유량|리터당|이용일시|결제일시|결제시간|결제금액|이용금액|포인트|적립금|수수료|할인금액|고객님|본인|일시불|할부|신용\\s*[,(*]|체크\\s*[,(*]).*"))return true;
        if(s.matches("^(?:\\[?[^\\]\\n]{0,22}(?:카드|페이|월렛|SOL페이|Npay)\\]?\\s*(?:[(*0-9\\s,./:-]|님|승인|이용|결제|알림)*)$"))return true;
        if(s.matches(".*[가-힣][*]{1,3}[가-힣].*")||s.startsWith("님"))return true;
        return false;
    }
    static String tidyMerchant(String value,String source){
        String s=clean(value).replaceAll("^[-•·]\\s*","");
        // Structured card-app messages use the first slash-separated field for the merchant.
        Matcher slash=SLASH_META.matcher(s);if(slash.find())s=s.substring(0,slash.start()).trim();
        s=s.replaceAll("^\\[(?:광고|"+Pattern.quote(source)+")\\]\\s*","")
            .replaceAll("^(?:고객님|결제처|가맹점|사용처|이용처)\\s*[,：:]\\s*","")
            .replaceAll("(?:\\s*[,;/|]\\s*|\\s+)(?:신용|체크|선불|일시불|할부)\\s*[,(*].*$","")
            .replaceAll("[\\s/|,;:：]+$","").trim();
        if(s.equals(source)||badMerchant(s)||WON.matcher(s).find()||PREFIX.matcher(s).find())return UNKNOWN;
        return s.length()>90?s.substring(0,90).trim():s;
    }
    static String structuredMerchant(String raw,String source) {
        if(raw==null)return UNKNOWN;
        String[] lines=raw.replace("\r\n","\n").replace('\r','\n').split("\\n");
        // An explicitly labelled merchant or a payment sentence beats a generic title.
        for(String line:lines){Matcher f=FIELD.matcher(clean(line));if(f.find()){String v=tidyMerchant(f.group(1),source);if(!v.equals(UNKNOWN))return v;}}
        for(String line:lines){String s=clean(line).replaceAll("^[-•·]\\s*","");Matcher at=AT_PAYMENT.matcher(s);if(at.find()){
            String v=tidyMerchant(at.group(1),source);if(!v.equals(UNKNOWN))return v;
        }}
        for(String line:lines){String s=clean(line);Matcher slash=SLASH_META.matcher(s);if(slash.find()){
            String v=tidyMerchant(s.substring(0,slash.start()),source);if(!v.equals(UNKNOWN))return v;
        }}
        return UNKNOWN;
    }
    static String merchant(String raw,String source) {
        String structured=structuredMerchant(raw,source);if(!structured.equals(UNKNOWN))return structured;
        if(raw==null)return UNKNOWN;
        String[] lines=raw.split("\\r?\\n");
        // Ordinary multi-line card notifications often put the merchant on a line by itself.
        // Reject the full heading first; never turn "결제가 완료되었어요" into a store name.
        for(int i=lines.length-1;i>=0;i--){
            String s=clean(lines[i]);if(badMerchant(s)||s.equals(source))continue;
            s=s.replaceAll("(?:누적(?:이용)?(?:금액)?|잔액|사용가능(?:금액)?|한도)\\s*[:：]?\\s*[0-9,]+원?","");
            s=s.replaceAll("(?<!\\d)\\d{1,2}[/.-]\\d{1,2}(?:\\s+\\d{1,2}:\\d{2})?","").replaceAll("\\d{1,2}:\\d{2}(?::\\d{2})?","");
            s=WON.matcher(s).replaceAll("");s=PREFIX.matcher(s).replaceAll("");
            s=s.replaceAll("(^|\\s)(?:일시불|[0-9]{1,2}개월|할부|승인(?:완료|취소)?|결제(?:완료|취소)?)(?=\\s|$)"," ").trim();
            if(s.contains("했어요")||s.contains("되었습니다")||s.contains("하셨")||s.contains("취소")||s.startsWith("[")||s.matches(".*[0-9][*]{1,4}[0-9].*"))continue;
            String v=tidyMerchant(s,source);if(!v.equals(UNKNOWN))return v;
        }
        return UNKNOWN;
    }
    static boolean repairableMerchant(String old,String extracted,String raw,String source){
        if(old==null||extracted==null||extracted.equals(UNKNOWN)||old.equals(extracted)||badMerchant(extracted))return false;
        return badMerchant(old)||SLASH_META.matcher(old).find()||extracted.equals(structuredMerchant(raw,source));
    }
    public static boolean definite(Event a,Event b) {
        if(a.amount<=0||a.amount!=b.amount||a.cancel!=b.cancel||Math.abs(a.time-b.time)>120000) return false;
        if(a.source.equals(b.source)) return !a.auth.isEmpty() && a.auth.equals(b.auth) && (a.card.isEmpty()||b.card.isEmpty()||a.card.equals(b.card));
        if(!a.card.isEmpty()&&!b.card.isEmpty()&&!a.card.equals(b.card)) return false;
        if(!a.auth.isEmpty()&&!b.auth.isEmpty()&&a.auth.equals(b.auth)) return true;
        if(a.kind.equals(b.kind)) return false; // two distinct cards or wallets may be real payments
        return merchantMatch(a.merchant,b.merchant);
    }
    public static boolean possible(Event a,Event b) {
        if(a.amount<=0||a.amount!=b.amount||a.cancel!=b.cancel||Math.abs(a.time-b.time)>120000) return false;
        if(a.source.equals(b.source)) return false;
        if(a.kind.equals(b.kind)) return a.kind.equals("wallet") && merchantMatch(a.merchant,b.merchant);
        if(!a.card.isEmpty()&&!b.card.isEmpty()&&!a.card.equals(b.card)) return false;
        return !definite(a,b);
    }
    static int installmentCount(String raw){Matcher m=Pattern.compile("(?:할부\\s*)?([0-9]{1,2})\\s*개월(?:\\s*할부)?").matcher(raw);if(m.find()&&(raw.contains("할부")||raw.contains("무이자"))){try{return Math.max(1,Math.min(60,Integer.parseInt(m.group(1))));}catch(Exception ignored){}}return 1;}
    public static double economy(double previousOdo,double currentOdo,double liters){return currentOdo>previousOdo&&liters>0?(currentOdo-previousOdo)/liters:Double.NaN;}
}
