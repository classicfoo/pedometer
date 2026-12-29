package com.classicfoo.pedometer;
import android.content.*;
import android.os.SystemClock;
import android.provider.Settings;
import java.time.*;
final class StepStore {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("steps",Context.MODE_PRIVATE);}
    static LocalDate today(){return LocalDate.now();}
    static LocalDate day(long eventNs){
        long eventMs=System.currentTimeMillis()-(SystemClock.elapsedRealtimeNanos()-eventNs)/1_000_000;
        return Instant.ofEpochMilli(eventMs).atZone(ZoneId.systemDefault()).toLocalDate();
    }
    static int boot(Context c){return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,0);}
    static boolean enabled(Context c){return prefs(c).getBoolean("enabled",false);}
    static long count(Context c,LocalDate d){return prefs(c).getLong("day."+d,0);}
    static boolean has(Context c,LocalDate d){return prefs(c).contains("day."+d);}
    static boolean showOnLockScreen(Context c){return prefs(c).getBoolean("showOnLockScreen",false);}
    static void showOnLockScreen(Context c,boolean show){prefs(c).edit().putBoolean("showOnLockScreen",show).apply();}
    static int goal(Context c){return prefs(c).getInt("goal",8000);}
    static void goal(Context c,int v){prefs(c).edit().putInt("goal",v).apply();}
    static void setEnabled(Context c,boolean on){SharedPreferences.Editor e=prefs(c).edit().putBoolean("enabled",on);e.remove("raw").remove("rawBoot");e.apply();}
    static void resetCounter(Context c){prefs(c).edit().remove("raw").remove("rawBoot").apply();}
    static synchronized void recordSteps(Context c,LocalDate day,int n){
        if(enabled(c)&&n>0)prefs(c).edit().putLong("day."+day,StepMath.add(count(c,day),n)).apply();
    }
    static void ensure(Context c,LocalDate d){if(!has(c,d))prefs(c).edit().putLong("day."+d,0).apply();}
    static synchronized void recordCounter(Context c,long raw,LocalDate day){
        SharedPreferences p=prefs(c);if(!enabled(c))return;
        int boot=boot(c);
        long delta=StepMath.delta(p.getLong("raw",-1),raw,p.getInt("rawBoot",-1),boot);
        p.edit().putLong("raw",raw).putInt("rawBoot",boot).putLong("day."+day,StepMath.add(count(c,day),delta)).apply();
    }
    static synchronized void recordStep(Context c,LocalDate day){
        recordSteps(c,day,1);
    }
}
