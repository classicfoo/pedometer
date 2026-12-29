package com.classicfoo.pedometer;
final class StepMath {
    static long delta(long previous,long current,int previousBoot,int currentBoot){
        if(previous<0||current<0||previousBoot!=currentBoot||current<previous)return 0;
        return current-previous;
    }
    static long add(long prior,long delta){return Math.max(0,prior)+Math.max(0,delta);}
}
