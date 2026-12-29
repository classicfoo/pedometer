package com.classicfoo.pedometer;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.text.NumberFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BG=0xfffafafa, INK=0xff171717, MUTED=0xff686868, LINE=0xffdedede;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final DateTimeFormatter dayFormat=DateTimeFormatter.ofPattern("EEEE, d MMM",Locale.getDefault());
    private final DateTimeFormatter shortFormat=DateTimeFormatter.ofPattern("EEE",Locale.getDefault());
    private final NumberFormat number=NumberFormat.getIntegerInstance();
    private LocalDate selected=LocalDate.now(),lastToday=LocalDate.now();
    private Ring ring;
    private Chart chart;
    private TextView date,remaining,avg,total,tracking;
    private ImageButton prev,next;
    private Button trackingButton;
    private LinearLayout weekdays;
    private boolean resumed;
    private boolean requestedNotifications;
    private String lastWeek="";
    private final Runnable refreshTick=new Runnable(){public void run(){if(resumed){refresh();handler.postDelayed(this,1000);}}};
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable background(int fill,int stroke,int radius){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private TextView text(String s,int size,int color,boolean medium){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(medium)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    private TextView metric(){TextView t=text("—",28,INK,false);t.setFontFeatureSettings("tnum");return t;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void space(LinearLayout l,int h){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void divider(LinearLayout l){space(l,22);View v=new View(this);v.setBackgroundColor(LINE);l.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));space(l,16);}
    private void weight(LinearLayout r,View v){r.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    private ImageButton icon(int res,String desc,Runnable action){ImageButton b=new ImageButton(this);b.setImageResource(res);b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);b.setContentDescription(desc);b.setBackground(background(BG,LINE,24));b.setOnClickListener(v->action.run());return b;}
    private void addIcon(LinearLayout l, ImageButton b){l.addView(b,new LinearLayout.LayoutParams(dp(46),dp(46)));}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);if(b!=null){try{selected=LocalDate.parse(b.getString("date"));}catch(Exception ignored){}}
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout root=col();root.setPadding(dp(24),dp(20),dp(24),dp(24));scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        if(Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(safe.left,safe.top,safe.right,safe.bottom);return insets;});
        LinearLayout header=row();weight(header,text("Pedometer",30,INK,true));addIcon(header,icon(R.drawable.ic_settings,"Settings",this::editGoal));root.addView(header);
        space(root,12);tracking=text("",13,MUTED,false);tracking.setGravity(Gravity.CENTER);root.addView(tracking);space(root,8);
        trackingButton=new Button(this);trackingButton.setAllCaps(false);trackingButton.setTextColor(0xffffffff);trackingButton.setTextSize(15);trackingButton.setBackground(background(INK,0,28));trackingButton.setStateListAnimator(null);trackingButton.setMinHeight(dp(52));trackingButton.setOnClickListener(v->toggleTracking());root.addView(trackingButton,new LinearLayout.LayoutParams(-1,dp(52)));
        space(root,20);LinearLayout nav=row();prev=icon(R.drawable.ic_chevron_left,"Previous day",()->{selected=selected.minusDays(1);refresh();});
        next=icon(R.drawable.ic_chevron_right,"Next day",()->{selected=selected.plusDays(1);refresh();});
        addIcon(nav,prev);date=text("",16,INK,true);date.setGravity(Gravity.CENTER);weight(nav,date);addIcon(nav,next);root.addView(nav);
        space(root,10);ring=new Ring();LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.gravity=Gravity.CENTER;root.addView(ring,rp);
        remaining=text("",14,MUTED,false);remaining.setGravity(Gravity.CENTER);root.addView(remaining);divider(root);
        LinearLayout title=row();weight(title,text("Last 7 days",17,INK,true));title.addView(text("Tap a day",13,MUTED,false));root.addView(title);
        space(root,12);chart=new Chart();root.addView(chart,new LinearLayout.LayoutParams(-1,dp(118)));
        weekdays=row();root.addView(weekdays,new LinearLayout.LayoutParams(-1,-2));
        TextView guide=text("Dashed line = daily goal · history begins when tracking starts",12,MUTED,false);guide.setGravity(Gravity.CENTER);root.addView(guide);
        divider(root);
        LinearLayout metrics=row();LinearLayout a=col(),t=col();avg=metric();total=metric();a.addView(avg);a.addView(text("Daily average",13,MUTED,false));t.addView(total);t.addView(text("Last 7 days",13,MUTED,false));weight(metrics,a);
        View sep=new View(this);sep.setBackgroundColor(LINE);LinearLayout.LayoutParams sepP=new LinearLayout.LayoutParams(dp(1),dp(52));sepP.leftMargin=dp(14);sepP.rightMargin=dp(14);metrics.addView(sep,sepP);weight(metrics,t);root.addView(metrics);
        TextView privacy=text("Steps stay on this device.",12,MUTED,false);privacy.setGravity(Gravity.CENTER);space(root,10);root.addView(privacy);
        setContentView(scroll);refresh();
    }
    @Override protected void onResume(){super.onResume();resumed=true;if(StepStore.enabled(this)&&StepService.allowed(this)&&!StepService.running)StepService.start(this);handler.removeCallbacks(refreshTick);refreshTick.run();}
    @Override protected void onPause(){resumed=false;handler.removeCallbacks(refreshTick);super.onPause();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("date",selected.toString());}
    private void toggleTracking(){
        if(StepStore.enabled(this)&&StepService.running){StepService.pause(this);refresh();return;}
        if(StepService.find(this)==null){Toast.makeText(this,"No compatible motion or step sensor",Toast.LENGTH_LONG).show();return;}
        if(!StepService.allowed(this)){requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION},20);return;}
        enableTracking();
    }
    private void enableTracking(){
        if(!StepStore.enabled(this))StepStore.setEnabled(this,true);
        StepService.start(this);
        if(Build.VERSION.SDK_INT>=33&&!requestedNotifications&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestedNotifications=true;requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},21);
        }
        refresh();
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==20&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)enableTracking();else refresh();}
    private void editGoal(){
        EditText input=new EditText(this);input.setInputType(InputType.TYPE_CLASS_NUMBER);input.setText(String.valueOf(StepStore.goal(this)));input.setSelectAllOnFocus(true);input.setTextSize(24);
        LinearLayout pad=col();pad.setPadding(dp(24),dp(10),dp(24),dp(6));
        pad.addView(text("Daily step goal",14,INK,true));pad.addView(input);
        space(pad,20);
        Switch lock=new Switch(this);lock.setText("Show steps on lock screen");lock.setTextColor(INK);lock.setTextSize(15);lock.setChecked(StepStore.showOnLockScreen(this));
        pad.addView(lock,new LinearLayout.LayoutParams(-1,dp(52)));
        pad.addView(text("When off, the tracking notification stays hidden on the secure lock screen. Android notification settings also apply.",12,MUTED,false));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Settings").setView(pad).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{int n=Integer.parseInt(input.getText().toString());if(n<500||n>100000)throw new IllegalArgumentException();StepStore.goal(this,n);StepStore.showOnLockScreen(this,lock.isChecked());dialog.dismiss();refresh();}catch(Exception ex){input.setError("Enter 500–100,000 steps");}}));dialog.show();
    }
    private void select(LocalDate d){selected=d;refresh();}
    private String fmt(long n){return number.format(n);}
    private void refresh(){
        LocalDate now=StepStore.today();if(!now.equals(lastToday)){if(selected.equals(lastToday))selected=now;lastToday=now;}
        LocalDate earliest=now.minusDays(6);if(selected.isBefore(earliest))selected=earliest;if(selected.isAfter(now))selected=now;
        prev.setEnabled(selected.isAfter(earliest));prev.setAlpha(prev.isEnabled()?1f:.3f);next.setEnabled(selected.isBefore(now));next.setAlpha(next.isEnabled()?1f:.3f);
        date.setText(selected.equals(now)?"Today · "+selected.format(DateTimeFormatter.ofPattern("d MMM",Locale.getDefault())):selected.format(dayFormat));
        long steps=StepStore.count(this,selected);boolean recorded=StepStore.has(this,selected);int goal=StepStore.goal(this);
        ring.setValue(steps,goal,recorded||selected.equals(now));
        remaining.setText(!recorded&&!selected.equals(now)?"No recorded steps":steps>=goal?"Daily goal reached":fmt(goal-steps)+" steps to go");
        long[] values=new long[7];boolean[] known=new boolean[7];long sum=0;int days=0,selectedIndex=0;
        StringBuilder key=new StringBuilder(now.toString()).append('/').append(selected).append('/').append(goal);
        for(int i=0;i<7;i++){LocalDate d=earliest.plusDays(i);values[i]=StepStore.count(this,d);known[i]=StepStore.has(this,d);if(known[i]){days++;sum+=values[i];}if(selected.equals(d))selectedIndex=i;key.append('/').append(values[i]).append(known[i]);}
        if(!key.toString().equals(lastWeek)){lastWeek=key.toString();chart.setValues(values,known,goal,selectedIndex);weekdays.removeAllViews();
            for(int i=0;i<7;i++){LocalDate d=earliest.plusDays(i);TextView label=text(d.format(shortFormat)+"\n"+(known[i]?fmt(values[i]):"—"),12,i==selectedIndex?INK:MUTED,i==selectedIndex);label.setGravity(Gravity.CENTER);label.setContentDescription(d.format(dayFormat)+", "+(known[i]?fmt(values[i])+" steps":"no record"));label.setOnClickListener(v->select(d));label.setFocusable(true);label.setMinHeight(dp(44));weight(weekdays,label);}
        }
        avg.setText(days==0?"—":fmt(Math.round((double)sum/days)));total.setText(days==0?"—":fmt(sum));
        if(StepService.find(this)==null){tracking.setText("No compatible motion or step sensor.");trackingButton.setText("Unavailable");trackingButton.setEnabled(false);}
        else if(StepService.running&&StepStore.enabled(this)){tracking.setText(StepService.source+(StepService.waiting?" · waiting for steps":" · tracking active")+(StepService.source.startsWith("Motion")?"\nUses more battery":""));trackingButton.setText("Pause tracking");trackingButton.setEnabled(true);}
        else{tracking.setText(!StepService.error.isEmpty()?StepService.error:StepStore.enabled(this)?"Tracking interrupted. Tap to resume.":"Start tracking to count steps on this phone.");trackingButton.setText(StepStore.enabled(this)?"Resume tracking":"Start tracking");trackingButton.setEnabled(true);}
        trackingButton.setAlpha(trackingButton.isEnabled()?1f:.45f);
    }
    private final class Ring extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);long steps;int goal=8000;boolean known;
        Ring(){super(MainActivity.this);}
        void setValue(long n,int g,boolean k){if(n==steps&&g==goal&&k==known)return;steps=n;goal=g;known=k;setContentDescription(k?fmt(n)+" steps, "+Math.round(n*100.0/g)+" percent of goal":"No recorded steps");invalidate();}
        @Override protected void onMeasure(int w,int h){int size=Math.min(MeasureSpec.getSize(w),dp(306));setMeasuredDimension(size,size);}
        private void line(Canvas c,String s,float size,float y,int color,Typeface font){p.setStyle(Paint.Style.FILL);p.setTextSize(size*getResources().getDisplayMetrics().scaledDensity);p.setTextAlign(Paint.Align.CENTER);p.setColor(color);p.setTypeface(font);c.drawText(s,getWidth()/2f,y-(p.ascent()+p.descent())/2,p);}
        @Override protected void onDraw(Canvas c){
            float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y)-dp(10),width=dp(10);p.setColor(LINE);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(width);c.drawCircle(x,y,r,p);
            p.setColor(INK);if(known&&steps>0)c.drawArc(x-r,y-r,x+r,y+r,-90,Math.min(1f,(float)steps/goal)*360f,false,p);
            Typeface font=Typeface.create("sans-serif",Typeface.NORMAL);String n=known?fmt(steps):"—";line(c,n,n.length()>6?45:55,y-dp(17),INK,font);line(c,"Steps",15,y+dp(22),MUTED,font);line(c,known?Math.round(steps*100.0/goal)+"% of goal":"No record",13,y+dp(43),MUTED,font);
        }
    }
    private final class Chart extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);long[] values=new long[7];boolean[] known=new boolean[7];int goal=8000,selectedIndex=6;
        Chart(){super(MainActivity.this);setContentDescription("Seven-day step chart. Tap a day to review it.");}
        void setValues(long[] a,boolean[] k,int g,int i){values=a;known=k;goal=g;selectedIndex=i;invalidate();}
        @Override protected void onDraw(Canvas c){float w=getWidth()/7f,h=getHeight()-dp(4);long max=goal;for(long n:values)max=Math.max(max,n);float scale=max*1.07f;float line=h-h*goal/scale;
            p.setColor(0xff999999);p.setStrokeWidth(dp(1));p.setPathEffect(new DashPathEffect(new float[]{dp(4),dp(4)},0));c.drawLine(0,line,getWidth(),line,p);p.setPathEffect(null);p.setStyle(Paint.Style.FILL);
            for(int i=0;i<7;i++){if(!known[i])continue;float height=Math.max(dp(2),h*values[i]/scale),cx=w*(i+.5f),half=Math.min(w*.33f,dp(15));p.setColor(i==selectedIndex?INK:0xffbbbbbb);c.drawRoundRect(cx-half,h-height,cx+half,h,dp(5),dp(5),p);}
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_UP){int i=Math.max(0,Math.min(6,(int)(e.getX()/getWidth()*7)));select(StepStore.today().minusDays(6).plusDays(i));performClick();return true;}return true;}
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
