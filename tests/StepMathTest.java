package com.classicfoo.pedometer;
final class StepMathTest {
 static void eq(long a,long b){if(a!=b)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
    eq(StepMath.delta(-1,43000,2,2),0);
    eq(StepMath.delta(43000,43008,2,2),8);
    eq(StepMath.delta(43008,43008,2,2),0);
    eq(StepMath.delta(43008,3,2,3),0);
    eq(StepMath.delta(10,2,2,2),0);
    eq(StepMath.add(4386,8),4394);
    System.out.println("Cumulative sensor baseline, reboot and duplicate tests passed");
 }
}
