package com.classicfoo.pedometer;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.hardware.*;
import android.os.*;
import java.text.NumberFormat;
final public class StepService extends Service implements SensorEventListener {
    static final String STOP="com.classicfoo.pedometer.STOP";
    static final String CHANNEL="tracking";
    static volatile boolean running=false;
    static volatile String error="";
    static final int NOTIFICATION=11;
    private SensorManager manager;
    private Sensor sensor, motion;
    private final MotionSteps motionSteps=new MotionSteps();
    private int pendingMotion;
    private final java.util.Map<java.time.LocalDate,Integer> pendingDays=new java.util.HashMap<>();
    private long firstMotionNs;
    private PowerManager.WakeLock motionLock;
    static volatile String source="";
    static volatile long nativeEvents=0, lastStepMs=0;
    static volatile boolean waiting=false;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private long notified=-1;
    private java.time.LocalDate lastDay;
    private final SharedPreferences.OnSharedPreferenceChangeListener settingsListener=(prefs,key)->{
        if("showOnLockScreen".equals(key)&&running)getSystemService(NotificationManager.class).notify(NOTIFICATION,notification());
    };
    static boolean allowed(Context c){return c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)==PackageManager.PERMISSION_GRANTED;}
    static Sensor find(Context c){SensorManager sm=c.getSystemService(SensorManager.class);if(sm==null)return null;Sensor s=sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);if(s==null)s=sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR);return s!=null?s:sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);}
    static boolean start(Context c){try{c.startForegroundService(new Intent(c,StepService.class));return true;}catch(RuntimeException e){error="Tracking couldn't start. Open the app and try again.";return false;}}
    static void pause(Context c){StepStore.setEnabled(c,false);c.stopService(new Intent(c,StepService.class));}
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){super.onCreate();manager=getSystemService(SensorManager.class);StepStore.prefs(this).registerOnSharedPreferenceChangeListener(settingsListener);NotificationChannel channel=new NotificationChannel(CHANNEL,"Step tracking",NotificationManager.IMPORTANCE_LOW);channel.setSound(null,null);channel.enableVibration(false);getSystemService(NotificationManager.class).createNotificationChannel(channel);}
    private Notification notification(){
        Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent show=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,StepService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setVisibility(StepStore.showOnLockScreen(this)?Notification.VISIBILITY_PUBLIC:Notification.VISIBILITY_SECRET).setSmallIcon(R.drawable.ic_notification).setContentTitle("Pedometer · "+NumberFormat.getIntegerInstance().format(StepStore.count(this,StepStore.today()))+" steps").setContentText("Counting steps on this phone").setOngoing(true).setOnlyAlertOnce(true).setContentIntent(show).addAction(new Notification.Action.Builder(null,"Pause",stop).build()).build();
    }
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i!=null&&STOP.equals(i.getAction())){StepStore.setEnabled(this,false);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
        if(!StepStore.enabled(this)||!allowed(this)){stopSelf();return START_NOT_STICKY;}
        sensor=find(this);if(sensor==null||manager==null){error="This phone has no compatible step sensor.";StepStore.setEnabled(this,false);stopSelf();return START_NOT_STICKY;}
        if(running)return START_STICKY;
        try{
            if(Build.VERSION.SDK_INT>=34)startForeground(NOTIFICATION,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH);
            else startForeground(NOTIFICATION,notification());
            error="";running=true;nativeEvents=0;lastStepMs=0;waiting=true;pendingMotion=0;pendingDays.clear();firstMotionNs=0;motionSteps.reset();
            StepStore.ensure(this,StepStore.today());
            motion=manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            // Prefer the accurate low-power cumulative hardware counter.
            Sensor detector=manager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR);
            Sensor counter=manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
            if(counter!=null&&manager.registerListener(this,counter,SensorManager.SENSOR_DELAY_NORMAL,0)){
                sensor=counter;source="Hardware step counter";
            }else if(detector!=null&&manager.registerListener(this,detector,SensorManager.SENSOR_DELAY_NORMAL,0)){
                sensor=detector;source="Hardware step detector";
            }else{
                sensor=null;
                if(!startMotion())throw new IllegalStateException("No working sensor");
            }
            // Probe actual walking while waiting for a native step. Stop probe once native steps arrive.
            if(sensor!=null&&motion!=null&&!manager.registerListener(this,motion,20000,0))motion=null;
            handler.post(tick);
        }catch(RuntimeException ex){error="Tracking couldn't start. Check permissions and retry.";running=false;StepStore.setEnabled(this,false);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
        return START_STICKY;
    }
    private final Runnable tick=new Runnable(){public void run(){if(!running)return;if(!allowed(StepService.this)||!StepStore.enabled(StepService.this)){stopSelf();return;}java.time.LocalDate d=StepStore.today();StepStore.ensure(StepService.this,d);long n=StepStore.count(StepService.this,d);if(n!=notified||!d.equals(lastDay)){notified=n;lastDay=d;getSystemService(NotificationManager.class).notify(NOTIFICATION,notification());}handler.postDelayed(this,15000);}};
    private boolean startMotion(){
        if(motion==null||!manager.registerListener(this,motion,20000,0))return false;
        if(sensor!=null){manager.unregisterListener(this,sensor);sensor=null;}
        StepStore.resetCounter(this);source="Motion sensor (estimated steps)";
        // Software counting needs the CPU awake while the display is off.
        PowerManager pm=getSystemService(PowerManager.class);
        if(pm!=null&&!motion.isWakeUpSensor()){
            motionLock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"pedometer:motion");
            motionLock.setReferenceCounted(false);motionLock.acquire();
        }
        return true;
    }
    private void receivedStep(){
        waiting=false;lastStepMs=SystemClock.elapsedRealtime();
        if(sensor!=null&&motion!=null){manager.unregisterListener(this,motion);motion=null;pendingMotion=0;pendingDays.clear();}
    }
    @Override public void onSensorChanged(SensorEvent e){
        if(!running||!allowed(this)||e.values.length==0)return;
        java.time.LocalDate day=StepStore.day(e.timestamp);
        if(e.sensor==sensor){
            nativeEvents++;
            long before=StepStore.count(this,day);
            if(e.sensor.getType()==Sensor.TYPE_STEP_COUNTER)StepStore.recordCounter(this,(long)e.values[0],day);
            else if(e.sensor.getType()==Sensor.TYPE_STEP_DETECTOR&&e.values[0]>0)StepStore.recordStep(this,day);
            if(StepStore.count(this,day)>before)receivedStep();
        }else if(e.sensor==motion&&e.values.length>=3){
            int n=motionSteps.sample(e.timestamp,e.values[0],e.values[1],e.values[2]);
            if(n<=0)return;
            if(sensor==null){StepStore.recordSteps(this,day,n);receivedStep();return;}
            if(firstMotionNs==0)firstMotionNs=e.timestamp;
            pendingMotion+=n;pendingDays.merge(day,n,Integer::sum);
            // If the hardware never reports a step despite sustained walking, switch once.
            if(pendingMotion>=25&&e.timestamp-firstMotionNs>=25_000_000_000L&&waiting){
                if(startMotion()){
                    for(java.util.Map.Entry<java.time.LocalDate,Integer> entry:pendingDays.entrySet())StepStore.recordSteps(this,entry.getKey(),entry.getValue());
                    pendingMotion=0;pendingDays.clear();receivedStep();
                }
            }
        }
    }
    @Override public void onAccuracyChanged(Sensor s,int accuracy){}
    @Override public void onDestroy(){running=false;waiting=false;StepStore.prefs(this).unregisterOnSharedPreferenceChangeListener(settingsListener);if(motionLock!=null&&motionLock.isHeld())motionLock.release();if(manager!=null)manager.unregisterListener(this);handler.removeCallbacksAndMessages(null);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
