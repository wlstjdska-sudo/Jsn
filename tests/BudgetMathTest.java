package com.daywallet.app;
import java.time.*;
class BudgetMathTest {
 static void assertEq(long actual,long expected,String msg){if(actual!=expected)throw new AssertionError(msg+" "+actual+" != "+expected);}
 static void eq(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 public static void main(String[] args){
  LocalDate d=LocalDate.of(2026,12,19);
  eq(BudgetMath.start(d,1,25).equals(LocalDate.of(2026,12,14)),"Monday");
  eq(BudgetMath.start(d,2,25).equals(LocalDate.of(2026,11,25)),"payday");
  eq(BudgetMath.endExclusive(d,2,25).equals(LocalDate.of(2026,12,25)),"payday end");
  assertEq(BudgetMath.daysLeft(d,2,25),6,"days left");
  assertEq(BudgetMath.todayLimit(30000,210000,900000,5000,100000,700000,2,6),33333,"most restrictive budget");
  assertEq(BudgetMath.todayLimit(20000,0,0,-7000,0,0,1,1),13000,"negative carry");
  assertEq(BudgetMath.todayLimit(0,10000,0,0,20000,0,2,1),-5000,"over budget");
  assertEq(BudgetMath.installmentPart(10000,3,0)+BudgetMath.installmentPart(10000,3,1)+BudgetMath.installmentPart(10000,3,2),10000,"equal split");
  assertEq(BudgetMath.safeNet(120000,90000),30000,"settlement");
  assertEq(BudgetMath.safeNet(120000,200000),0,"clamp reimbursement");
  assertEq(BudgetMath.monthlyForecast(100000,10,30),300000,"forecast");
  eq(BudgetMath.sameMonthly(LocalDate.of(2026,11,20),d),"monthly");
  System.out.println("ALL 12 BUDGET TESTS PASSED");
 }
}
