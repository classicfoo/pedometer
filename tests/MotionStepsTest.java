package com.classicfoo.pedometer;
public final class MotionStepsTest {
    public static void main(String[] args){
        MotionSteps m=new MotionSteps();long ns=1_000_000_000L;int count=0;
        for(int i=0;i<250;i++,ns+=20_000_000L)count+=m.sample(ns,0,0,9.81f);
        if(count!=0)throw new AssertionError("stationary");
        for(int i=0;i<500;i++,ns+=20_000_000L)count+=m.sample(ns,0,0,(float)(9.81+2.3*Math.sin(2*Math.PI*i/25)));
        if(count<18||count>21)throw new AssertionError("walking "+count);
        int old=count;
        for(int i=0;i<250;i++,ns+=20_000_000L)count+=m.sample(ns,0,0,9.81f);
        if(count!=old)throw new AssertionError("stopped");
        m.reset();count=0;
        for(int i=0;i<200;i++,ns+=20_000_000L)count+=m.sample(ns,0,0,i==75?15:9.81f);
        if(count!=0)throw new AssertionError("single impact");
        System.out.println("Motion estimate tests passed");
    }
}
