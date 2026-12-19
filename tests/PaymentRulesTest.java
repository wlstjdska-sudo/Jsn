package com.daywallet.app;
public class PaymentRulesTest {
    static void test(boolean result,String desc){if(!result)throw new AssertionError(desc);}
    public static void main(String[] args){
        long t=1000000;
        PaymentRules.Event a=PaymentRules.parse("com.samsung.android.spay","a","삼성페이","결제 완료\n12,500원\n가맹점: 스타벅스",t);
        PaymentRules.Event b=PaymentRules.parse("com.hyundaicard.appcard","b","현대카드 승인","12,500원 일시불\n가맹점: 스타벅스\n누적 550,000원",t+3000);
        test(a!=null&&b!=null&&a.amount==12500&&b.amount==12500,"parse amount");
        test(PaymentRules.definite(a,b),"wallet+card merge");
        PaymentRules.Event c=PaymentRules.parse("com.samsung.android.spay","c","삼성페이","결제 완료\n12,500원\n가맹점: 스타벅스",t+1000);
        test(!PaymentRules.definite(a,c)&&!PaymentRules.possible(a,c),"same-source separate transaction");
        PaymentRules.Event d=PaymentRules.parse("com.hanaskcard.paycla","d","하나카드 승인","12,500원\n가맹점: 이마트",t+1000);
        test(PaymentRules.possible(a,d),"ambiguous amount to review");
        test(!PaymentRules.definite(b,d),"two different card transactions");
        PaymentRules.Event e=PaymentRules.parse("com.kakao.talk","e","친구","결제 완료 3,000원",t);
        test(e==null,"ignore KakaoTalk chat");
        PaymentRules.Event f=PaymentRules.parse("com.kakaopay.app","f","카카오페이","결제취소\n12,500원\n가맹점: 스타벅스",t);
        test(f!=null&&f.cancel&&!PaymentRules.definite(a,f),"cancellation separate");
        test(PaymentRules.parse("com.hyundaicard.appcard","h","현대카드","인증번호 123456 결제 500원",t)==null,"ignore verification code");
        test(PaymentRules.parse("com.samsung.android.spay","i","삼성페이","결제 완료 50,000원\n가맹점: GS칼텍스",t).fuel,"fuel detection");
        test(PaymentRules.parse("com.hyundaicard.appcard","j","현대카드","결제 완료 12,000원, 10,000원",t).uncertain,"ambiguous amount");
        test(Math.abs(PaymentRules.economy(10000,10500,40)-12.5)<0.001,"economy");
        test(Double.isNaN(PaymentRules.economy(10000,9999,40)),"invalid odometer");
        System.out.println("ALL 12 TESTS PASSED");
    }
}
