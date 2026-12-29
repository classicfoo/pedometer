package com.classicfoo.pedometer;
/** Conservative acceleration-magnitude gait estimate; requires a rhythmic train of peaks. */
final class MotionSteps {
    private double gravity, filtered;
    private boolean initialized, armed;
    private long lastPeak, lastSample;
    private int run;
    void reset(){initialized=false;armed=false;lastPeak=0;lastSample=0;run=0;gravity=filtered=0;}
    int sample(long ns,float x,float y,float z){
        double mag=Math.sqrt(x*x+y*y+z*z);
        if(!Double.isFinite(mag))return 0;
        if(!initialized||ns-lastSample>1_500_000_000L||ns<=lastSample){reset();initialized=true;gravity=mag;lastSample=ns;return 0;}
        double dt=(ns-lastSample)/1e9;lastSample=ns;
        gravity+=(1-Math.exp(-dt/0.75))*(mag-gravity);
        filtered+=(1-Math.exp(-dt/0.055))*(mag-gravity-filtered);
        if(lastPeak!=0&&ns-lastPeak>1_300_000_000L){run=0;lastPeak=0;}
        if(filtered<0.25)armed=true;
        if(!armed||filtered<0.95)return 0;
        armed=false;
        if(lastPeak!=0&&ns-lastPeak<280_000_000L)return 0;
        if(lastPeak==0){run=1;lastPeak=ns;return 0;}
        lastPeak=ns;run++;
        return run==3?3:run>3?1:0;
    }
}
