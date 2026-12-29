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
    private Sensor sensor;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private long notified=-1;
    private java.time.LocalDate lastDay;
    static boolean allowed(Context c){return c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)==PackageManager.PERMISSION_GRANTED;}
    static Sensor find(Context c){SensorManager sm=c.getSystemService(SensorManager.class);if(sm==null)return null;Sensor s=sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);return s!=null?s:sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR);}
    static boolean start(Context c){try{c.startForegroundService(new Intent(c,StepService.class));return true;}catch(RuntimeException e){error="Tracking couldn't start. Open the app and try again.";return false;}}
    static void pause(Context c){StepStore.setEnabled(c,false);c.stopService(new Intent(c,StepService.class));}
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){super.onCreate();manager=getSystemService(SensorManager.class);NotificationChannel channel=new NotificationChannel(CHANNEL,"Step tracking",NotificationManager.IMPORTANCE_LOW);channel.setSound(null,null);channel.enableVibration(false);getSystemService(NotificationManager.class).createNotificationChannel(channel);}
    private Notification notification(){
        Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent show=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,StepService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_notification).setContentTitle("Pedometer · "+NumberFormat.getIntegerInstance().format(StepStore.count(this,StepStore.today()))+" steps").setContentText("Counting steps on this phone").setOngoing(true).setOnlyAlertOnce(true).setContentIntent(show).addAction(new Notification.Action.Builder(null,"Pause",stop).build()).build();
    }
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i!=null&&STOP.equals(i.getAction())){StepStore.setEnabled(this,false);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
        if(!StepStore.enabled(this)||!allowed(this)){stopSelf();return START_NOT_STICKY;}
        sensor=find(this);if(sensor==null||manager==null){error="This phone has no compatible step sensor.";StepStore.setEnabled(this,false);stopSelf();return START_NOT_STICKY;}
        if(running)return START_STICKY;
        try{
            if(Build.VERSION.SDK_INT>=34)startForeground(NOTIFICATION,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH);
            else startForeground(NOTIFICATION,notification());
            if(!manager.registerListener(this,sensor,SensorManager.SENSOR_DELAY_NORMAL,0)){throw new IllegalStateException("Step sensor registration failed");}
            error="";running=true;StepStore.ensure(this,StepStore.today());handler.post(tick);
        }catch(RuntimeException ex){error="Tracking couldn't start. Check permissions and retry.";running=false;StepStore.setEnabled(this,false);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
        return START_STICKY;
    }
    private final Runnable tick=new Runnable(){public void run(){if(!running)return;if(!allowed(StepService.this)||!StepStore.enabled(StepService.this)){stopSelf();return;}java.time.LocalDate d=StepStore.today();StepStore.ensure(StepService.this,d);long n=StepStore.count(StepService.this,d);if(n!=notified||!d.equals(lastDay)){notified=n;lastDay=d;getSystemService(NotificationManager.class).notify(NOTIFICATION,notification());}handler.postDelayed(this,15000);}};
    @Override public void onSensorChanged(SensorEvent e){if(!running||!allowed(this)||e.values.length==0)return;java.time.LocalDate day=StepStore.day(e.timestamp);if(e.sensor.getType()==Sensor.TYPE_STEP_COUNTER)StepStore.recordCounter(this,(long)e.values[0],day);else if(e.sensor.getType()==Sensor.TYPE_STEP_DETECTOR)StepStore.recordStep(this,day);}
    @Override public void onAccuracyChanged(Sensor s,int accuracy){}
    @Override public void onDestroy(){running=false;if(manager!=null)manager.unregisterListener(this);handler.removeCallbacksAndMessages(null);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
