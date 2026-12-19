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
        if(x.length()<2 || y.length()<2 || x.equals("가맹점미확인") || y.equals("가맹점미확인")) return false;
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
    static String merchant(String raw,String source) {
        Matcher field=Pattern.compile("(?:가맹점|사용처|결제처|이용처|상점|매장|판매처)\\s*[:：]\\s*([^\\n]+)").matcher(raw);
        if(field.find()) {String v=clean(field.group(1));if(!v.isEmpty())return v.length()>90?v.substring(0,90):v;}
        Matcher at=Pattern.compile("([^\\n]{2,55})에서\\s*(?:[0-9,]+원\\s*)?(?:결제|이용|승인)").matcher(raw);
        if(at.find()){String v=clean(at.group(1).replaceAll(".*[!。]\\s*",""));if(!v.isEmpty())return v;}
        String[] lines=raw.split("\\n");
        for(int i=lines.length-1;i>=0;i--){
            String s=clean(lines[i]).replaceAll("^[-•·]\\s*","");
            s=s.replaceAll("(?:누적(?:이용)?(?:금액)?|잔액|사용가능(?:금액)?|한도)\\s*[:：]?\\s*[0-9,]+원?","");
            s=s.replaceAll("(?<!\\d)\\d{1,2}[/.-]\\d{1,2}(?:\\s+\\d{1,2}:\\d{2})?","").replaceAll("\\d{1,2}:\\d{2}(?::\\d{2})?","");
            s=WON.matcher(s).replaceAll("");s=PREFIX.matcher(s).replaceAll("");
            s=s.replaceAll("일시불|[0-9]{1,2}개월|할부|승인(?:완료|취소)?|결제(?:완료|취소)?","").trim();
            if(s.length()<2||s.length()>70||s.equals(source)||s.contains("카드")||s.contains("페이")||s.contains("누적")||s.contains("한도")||s.contains("잔액")||s.contains("고객")||s.contains("주유량")||s.contains("리터당")||s.contains("이용내역")||s.contains("알림")||s.contains("하셨")||s.contains("했어요")||s.contains("되었습니다")||s.contains("취소")||s.matches("[\\d\\s*()•:/.-]+"))continue;
            // Avoid cardholder mask and generic message fragments.
            if(s.matches(".*[가-힣][*]{1,3}[가-힣].*")||s.startsWith("[")||s.startsWith("님"))continue;
            if(s.matches(".*[\\p{L}].*")) return s;
        }
        return "가맹점 미확인";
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
