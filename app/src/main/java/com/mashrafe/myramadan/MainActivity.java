package com.mashrafe.myramadan;
import android.app.*;import android.content.*;import android.content.pm.PackageManager;
import android.graphics.*;import android.graphics.drawable.*;import android.hardware.*;
import android.location.*;import android.media.*;import android.net.Uri;import android.os.*;
import android.speech.tts.TextToSpeech;import android.text.*;import android.view.*;
import android.view.animation.*;import android.widget.*;
import java.io.*;import java.net.*;import java.text.SimpleDateFormat;import java.util.*;
import org.json.*;
public class MainActivity extends Activity implements SensorEventListener{
 SharedPreferences P; FrameLayout root; LinearLayout page; ScrollView scroll;
 String screen="home"; ArrayDeque<String> stack=new ArrayDeque<>();
 Handler H=new Handler(Looper.getMainLooper()); Runnable ticker;
 MediaPlayer player; TextToSpeech tts; boolean ttsReady=false;
 SeekBar audioSeek; TextView audioTime,audioState; View audioPlayIcon; boolean audioPrepared=false,audioSeeking=false; String audioLabel=""; Runnable audioTicker;
 SensorManager sm; float azimuth=0; View compassView; TextView compassTxt;
 TextView countdownTxt; double countdownTargetH=-1; ArcView countdownArc; double countdownStartH=0;
 int BG,CARD,CARD2,TX,MUT,ACC,GOLD,LINE,SAGE,DEEP; boolean dark=true;
 Typeface SERIF,SANS,SEMIB,ARAB;
 // quran cache
 static class Surah{int n;String ar,en,mean,type;int ayahs;List<String[]> verses=new ArrayList<>();}
 List<Surah> surahs=null; int curSurah=1;
 static final String[] PRAY_BN={"ফজর","সূর্যোদয়","যোহর","আসর","মাগরিব","এশা"};
 static final String[] PRAY_EN={"Fajr","Sunrise","Dhuhr","Asr","Maghrib","Isha"};
 int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
 String locName(){return P.getString("loc","ঢাকা");}
 boolean en(){return P.getString("lang","bn").equals("en");}
 String L(String bn,String en){return en()?en:bn;}
 double lat(){return Double.parseDouble(P.getString("lat","23.8103"));}
 double lng(){return Double.parseDouble(P.getString("lng","90.4125"));}
 double tz(){return TimeZone.getDefault().getOffset(System.currentTimeMillis())/3600000.0;}
 Prayer.Times times(Calendar c){return Prayer.calc(c,lat(),lng(),tz());}
 double off(String k){return P.getInt("off_"+k,0)/60.0;}
 double sehriEnd(Calendar c){return times(c).fajr-5/60.0+off("sehri");}
 double iftar(Calendar c){return times(c).maghrib+off("iftar");}
 void applyTheme(){
  String m=P.getString("theme","dark");
  if(m.equals("system")){int u=getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK;
   dark=u==android.content.res.Configuration.UI_MODE_NIGHT_YES;}
  else dark=!m.equals("light");
  if(dark){BG=0xFF041A13;CARD=0xFF0A2B20;CARD2=0xFF10382A;TX=0xFFF3EBD8;MUT=0xFFA9BFA9;ACC=0xFF8FC1A0;GOLD=0xFFC9A44C;LINE=0xFF1D4A38;SAGE=0xFF7FA98C;DEEP=0xFF06231B;}
  else{BG=0xFFF6F1E6;CARD=0xFFFFFDF7;CARD2=0xFFE9EFE0;TX=0xFF17352B;MUT=0xFF68796B;ACC=0xFF5F8663;GOLD=0xFFB08A2E;LINE=0xFFDFE4D2;SAGE=0xFF7A9B7E;DEEP=0xFF1E4636;}
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
 }
 @Override protected void onCreate(Bundle b){super.onCreate(b);
  P=getSharedPreferences("ramadan",MODE_PRIVATE);applyTheme();
  try{SERIF=Typeface.createFromAsset(getAssets(),"fonts/serif_bn_bold.ttf");
   SANS=Typeface.createFromAsset(getAssets(),"fonts/sans_bn.ttf");
   SEMIB=Typeface.createFromAsset(getAssets(),"fonts/sans_bn_semi.ttf");
   ARAB=Typeface.createFromAsset(getAssets(),"fonts/naskh_ar.ttf");}catch(Exception e){}
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
   requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},5);
  root=new FrameLayout(this);root.setBackgroundColor(BG);setContentView(root);
  if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
   android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::onBackPressed);
  tts=new TextToSpeech(this,s->{ttsReady=s==TextToSpeech.SUCCESS;
   if(ttsReady){int r=tts.setLanguage(new Locale("ar")); if(r==TextToSpeech.LANG_MISSING_DATA||r==TextToSpeech.LANG_NOT_SUPPORTED)ttsReady=false;}});
  sm=(SensorManager)getSystemService(SENSOR_SERVICE);
  splash(); scheduleAll(this);
 }
 @Override protected void onResume(){super.onResume();
  Sensor s=sm.getDefaultSensor(Sensor.TYPE_ORIENTATION);
  if(s!=null)sm.registerListener(this,s,SensorManager.SENSOR_DELAY_UI);
  startTicker();
 }
 @Override protected void onPause(){super.onPause();sm.unregisterListener(this);stopTicker();
  if(player!=null&&audioPrepared&&player.isPlaying()){player.pause();setAudioUi("▶  Play","Pause করা আছে");}}
 @Override protected void onDestroy(){stopAudio();if(tts!=null)tts.shutdown();super.onDestroy();}
 public void onSensorChanged(SensorEvent e){azimuth=e.values[0];if(compassView!=null)compassView.invalidate();
  if(compassTxt!=null)compassTxt.setText(compassText());}
 public void onAccuracyChanged(Sensor s,int a){}
 String compassText(){double q=Prayer.qibla(lat(),lng());
  double diff=((q-azimuth)%360+360)%360; if(diff>180)diff-=360;
  return "কিবলা "+Prayer.bn((int)Math.round(q))+"° • "+(Math.abs(diff)<5?"ঠিক দিকে আছেন ✓":diff>0?"ডানে "+Prayer.bn((int)Math.abs(diff))+"° ঘুরুন":"বামে "+Prayer.bn((int)Math.abs(diff))+"° ঘুরুন");}
 void startTicker(){stopTicker();ticker=new Runnable(){public void run(){
   if(screen.equals("home")&&countdownTxt!=null&&countdownTargetH>=0){
    Calendar now=Calendar.getInstance();
    double curH=now.get(Calendar.HOUR_OF_DAY)+now.get(Calendar.MINUTE)/60.0+now.get(Calendar.SECOND)/3600.0;
    if(curH>=countdownTargetH&&countdownTargetH<24){show("home",false,true);return;}
    countdownTxt.setText(remainHMS(countdownTargetH,now));
    if(countdownArc!=null){double cur=now.get(Calendar.HOUR_OF_DAY)+now.get(Calendar.MINUTE)/60.0+now.get(Calendar.SECOND)/3600.0;
     double span=countdownTargetH-countdownStartH;
     countdownArc.frac=span>0?Math.max(0,Math.min(1,(cur-countdownStartH)/span)):0;
     countdownArc.invalidate();}}
   H.postDelayed(this,1000);}};H.postDelayed(ticker,1000);}
 void stopTicker(){if(ticker!=null)H.removeCallbacks(ticker);}
 // ---------- UI helpers ----------
 GradientDrawable round(int color,int r,int stroke){GradientDrawable g=new GradientDrawable();
  g.setColor(color);g.setCornerRadius(dp(r));if(stroke!=0)g.setStroke(dp(1),stroke);return g;}
 TextView tv(String s,float sp,int color,boolean bold){TextView t=new TextView(this);
  t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setLineSpacing(dp(3),1.12f);
  t.setTypeface(bold&&sp>=16.5f&&SERIF!=null?SERIF:bold&&SEMIB!=null?SEMIB:SANS);
  t.setIncludeFontPadding(true);return t;}
 TextView heading(String s,float sp,int color){TextView t=tv(s,sp,color,true);
  if(SERIF!=null)t.setTypeface(SERIF);return t;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);
  l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 LinearLayout card(){LinearLayout l=col();l.setBackground(round(CARD,24,dark?0xFF2A5B44:LINE));
  l.setPadding(dp(19),dp(17),dp(19),dp(17));l.setElevation(dp(3));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(16),dp(7),dp(16),dp(7));l.setLayoutParams(lp);return l;}
 LinearLayout hero(String title,String sub){
  FrameLayout f=new FrameLayout(this);
  LinearLayout.LayoutParams flp=new LinearLayout.LayoutParams(-1,-2);
  flp.setMargins(dp(16),dp(8),dp(16),dp(7));f.setLayoutParams(flp);
  f.setBackground(round(dark?0xFF0B3527:0xFFE7EDDA,26,GOLD));f.setElevation(dp(4));
  PatternView pv=new PatternView();f.addView(pv,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout l=col();l.setPadding(dp(22),dp(20),dp(84),dp(20));
  l.addView(heading(title,27,dark?TX:DEEP));
  if(sub!=null&&!sub.isEmpty()){TextView st=tv(sub,13.5f,dark?MUT:0xFF52665A,false);
   st.setPadding(0,dp(5),0,0);l.addView(st);}
  f.addView(l);
  CrescentView cv=new CrescentView();FrameLayout.LayoutParams clp=new FrameLayout.LayoutParams(dp(58),dp(58));
  clp.gravity=Gravity.RIGHT|Gravity.CENTER_VERTICAL;clp.setMargins(0,0,dp(20),0);f.addView(cv,clp);
  page.addView(f);return l;}
 class PatternView extends View{PatternView(){super(MainActivity.this);}
  protected void onDraw(Canvas cv){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);
   p.setColor(dark?0x22C9A44C:0x2E7A9B7E);
   int step=dp(54);
   for(int cx=step/2;cx<getWidth()+step;cx+=step)for(int cy=step/2;cy<getHeight()+step;cy+=step){
    Path pa=new Path();
    for(int i=0;i<16;i++){float r=i%2==0?dp(24):dp(10);double a=Math.PI*i/8;
     float x=cx+(float)(r*Math.cos(a)),y=cy+(float)(r*Math.sin(a));
     if(i==0)pa.moveTo(x,y);else pa.lineTo(x,y);}
    pa.close();cv.drawPath(pa,p);}}}
 class CrescentView extends View{CrescentView(){super(MainActivity.this);}
  protected void onDraw(Canvas cv){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(GOLD);
   float w=getWidth(),h=getHeight();
   Path pa=new Path();pa.addCircle(w*0.46f,h*0.52f,w*0.38f,Path.Direction.CW);
   Path cut=new Path();cut.addCircle(w*0.66f,h*0.38f,w*0.34f,Path.Direction.CW);
   pa.op(cut,Path.Op.DIFFERENCE);cv.drawPath(pa,p);
   Path st=new Path();
   for(int i=0;i<10;i++){float r=i%2==0?w*0.13f:w*0.055f;double a=-Math.PI/2+i*Math.PI/5;
    float x=w*0.80f+(float)(r*Math.cos(a)),y=h*0.30f+(float)(r*Math.sin(a));
    if(i==0)st.moveTo(x,y);else st.lineTo(x,y);}
   st.close();cv.drawPath(st,p);}}
 LinearLayout iconCircle(String kind,int bg,int fg,int size){
  FrameLayout f=new FrameLayout(this);f.setBackground(round(bg,size/2,0));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(size),dp(size));f.setLayoutParams(lp);
  Icon ic=new Icon(kind,fg);FrameLayout.LayoutParams ilp=new FrameLayout.LayoutParams(dp(24),dp(24));
  ilp.gravity=Gravity.CENTER;f.addView(ic,ilp);
  LinearLayout wrap=col();wrap.addView(f);return wrap;}
 void addGap(LinearLayout l,int h){View v=new View(this);v.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(h)));l.addView(v);}
 Button btn(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);
  b.setTextSize(15);b.setTypeface(SEMIB);b.setLetterSpacing(0.01f);
  b.setTextColor(primary?0xFF1C2A1A:TX);b.setMinHeight(dp(52));b.setElevation(primary?dp(3):0);
  GradientDrawable bgd=round(primary?GOLD:CARD2,28,primary?0:LINE);
  android.graphics.drawable.RippleDrawable rip=new android.graphics.drawable.RippleDrawable(
   android.content.res.ColorStateList.valueOf(dark?0x33FFFFFF:0x22000000),bgd,null);
  b.setBackground(rip);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(dp(3),dp(5),dp(3),dp(5));
  b.setLayoutParams(lp);
  b.setPadding(dp(18),dp(12),dp(18),dp(12));return b;}
 TextView chip(String s,boolean sel){TextView t=tv(s,13,sel?0xFFFFFFFF:TX,true);
  t.setBackground(round(sel?SAGE:CARD2,22,sel?0:LINE));t.setPadding(dp(16),dp(9),dp(16),dp(9));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
  t.setLayoutParams(lp);return t;}
 // professional drawn icons
 class Icon extends View{String kind;int color;Icon(String k,int c){super(MainActivity.this);kind=k;color=c;}
  protected void onMeasure(int w,int h){setMeasuredDimension(dp(26),dp(26));}
  protected void onDraw(Canvas cv){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
   float W=getWidth(),Hh=getHeight(),u=W/24f;Path pa=new Path();
   switch(kind){
    case "home":pa.moveTo(4*u,11*u);pa.lineTo(12*u,4*u);pa.lineTo(20*u,11*u);pa.moveTo(6*u,9.5f*u);pa.lineTo(6*u,20*u);pa.lineTo(18*u,20*u);pa.lineTo(18*u,9.5f*u);
     pa.moveTo(10*u,20*u);pa.lineTo(10*u,14*u);pa.lineTo(14*u,14*u);pa.lineTo(14*u,20*u);cv.drawPath(pa,p);break;
    case "calendar":cv.drawRoundRect(3*u,5*u,21*u,21*u,3*u,3*u,p);cv.drawLine(3*u,10*u,21*u,10*u,p);
     cv.drawLine(8*u,3*u,8*u,7*u,p);cv.drawLine(16*u,3*u,16*u,7*u,p);
     p.setStyle(Paint.Style.FILL);cv.drawCircle(8*u,14*u,1.4f*u,p);cv.drawCircle(12*u,14*u,1.4f*u,p);cv.drawCircle(16*u,14*u,1.4f*u,p);cv.drawCircle(8*u,18*u,1.4f*u,p);cv.drawCircle(12*u,18*u,1.4f*u,p);break;
    case "beads":for(int i=0;i<10;i++){double a=Math.PI*2*i/10-Math.PI/2;
      cv.drawCircle((float)(12*u+7.5*u*Math.cos(a)),(float)(11*u+7.5*u*Math.sin(a)),1.9f*u,p);}
     cv.drawLine(12*u,18.5f*u,12*u,21*u,p);p.setStyle(Paint.Style.FILL);cv.drawCircle(12*u,22*u,1.3f*u,p);break;
    case "book":pa.moveTo(12*u,6*u);pa.cubicTo(9*u,4*u,5*u,4*u,3*u,5*u);pa.lineTo(3*u,20*u);pa.cubicTo(5*u,19*u,9*u,19*u,12*u,21*u);
     pa.cubicTo(15*u,19*u,19*u,19*u,21*u,20*u);pa.lineTo(21*u,5*u);pa.cubicTo(19*u,4*u,15*u,4*u,12*u,6*u);pa.lineTo(12*u,21*u);cv.drawPath(pa,p);break;
    case "person":cv.drawCircle(12*u,8*u,4*u,p);pa.moveTo(4*u,21*u);pa.cubicTo(5*u,15*u,19*u,15*u,20*u,21*u);cv.drawPath(pa,p);break;
    case "moon":pa.moveTo(20*u,15*u);pa.cubicTo(15*u,17*u,9*u,14*u,8*u,9*u);pa.cubicTo(7.5f*u,6*u,9*u,3.5f*u,11*u,3*u);
     pa.cubicTo(6*u,5*u,4*u,9*u,5*u,14*u);pa.cubicTo(6*u,19*u,11*u,21*u,16*u,20*u);pa.cubicTo(18*u,19.5f*u,19.5f*u,17.5f*u,20*u,15*u);cv.drawPath(pa,p);break;
    case "sun":cv.drawCircle(12*u,12*u,4.5f*u,p);
     for(int i=0;i<8;i++){double a=Math.PI*i/4;cv.drawLine((float)(12*u+6.5*u*Math.cos(a)),(float)(12*u+6.5*u*Math.sin(a)),
      (float)(12*u+9*u*Math.cos(a)),(float)(12*u+9*u*Math.sin(a)),p);}break;
    case "sunrise":pa.moveTo(5*u,17*u);pa.cubicTo(7*u,10*u,17*u,10*u,19*u,17*u);cv.drawPath(pa,p);
     cv.drawLine(3*u,20*u,21*u,20*u,p);cv.drawLine(12*u,4*u,12*u,7*u,p);
     pa.moveTo(9*u,6*u);pa.lineTo(12*u,3.5f*u);pa.lineTo(15*u,6*u);cv.drawPath(pa,p);break;
    case "sunset":pa.moveTo(5*u,17*u);pa.cubicTo(7*u,10*u,17*u,10*u,19*u,17*u);cv.drawPath(pa,p);
     cv.drawLine(3*u,20*u,21*u,20*u,p);cv.drawLine(12*u,7*u,12*u,4*u,p);
     pa.moveTo(9*u,5*u);pa.lineTo(12*u,7.5f*u);pa.lineTo(15*u,5*u);cv.drawPath(pa,p);break;
    case "compass":cv.drawCircle(12*u,12*u,9*u,p);pa.moveTo(16*u,8*u);pa.lineTo(13.5f*u,13.5f*u);pa.lineTo(8*u,16*u);pa.lineTo(10.5f*u,10.5f*u);pa.close();cv.drawPath(pa,p);
     p.setStyle(Paint.Style.FILL);cv.drawCircle(12*u,12*u,1.2f*u,p);break;
    case "dua":pa.moveTo(7*u,21*u);pa.lineTo(7*u,12*u);pa.cubicTo(7*u,8*u,9*u,5*u,10.5f*u,7*u);pa.lineTo(11*u,11*u);
     pa.moveTo(17*u,21*u);pa.lineTo(17*u,12*u);pa.cubicTo(17*u,8*u,15*u,5*u,13.5f*u,7*u);pa.lineTo(13*u,11*u);
     pa.moveTo(7*u,16*u);pa.cubicTo(9*u,19*u,15*u,19*u,17*u,16*u);cv.drawPath(pa,p);break;
    case "gear":cv.drawCircle(12*u,12*u,3.2f*u,p);
     for(int i=0;i<8;i++){double a=Math.PI*i/4;cv.drawLine((float)(12*u+5.5*u*Math.cos(a)),(float)(12*u+5.5*u*Math.sin(a)),
      (float)(12*u+8.5*u*Math.cos(a)),(float)(12*u+8.5*u*Math.sin(a)),p);}break;
    case "pin":pa.moveTo(12*u,21*u);pa.cubicTo(6*u,15*u,4.5f*u,12*u,4.5f*u,9.5f*u);
     pa.cubicTo(4.5f*u,5*u,8*u,3*u,12*u,3*u);pa.cubicTo(16*u,3*u,19.5f*u,5*u,19.5f*u,9.5f*u);
     pa.cubicTo(19.5f*u,12*u,18*u,15*u,12*u,21*u);cv.drawPath(pa,p);cv.drawCircle(12*u,9.5f*u,2.6f*u,p);break;
    case "bell":pa.moveTo(6*u,18*u);pa.lineTo(18*u,18*u);pa.moveTo(7*u,18*u);pa.cubicTo(7*u,11*u,8*u,6*u,12*u,6*u);
     pa.cubicTo(16*u,6*u,17*u,11*u,17*u,18*u);pa.moveTo(10*u,21*u);pa.cubicTo(11*u,22.5f*u,13*u,22.5f*u,14*u,21*u);cv.drawPath(pa,p);break;
    case "search":cv.drawCircle(10.5f*u,10.5f*u,6.5f*u,p);cv.drawLine(15.5f*u,15.5f*u,21*u,21*u,p);break;
    case "play":p.setStyle(Paint.Style.FILL);pa.moveTo(8*u,5*u);pa.lineTo(19*u,12*u);pa.lineTo(8*u,19*u);pa.close();cv.drawPath(pa,p);break;
    case "pause":p.setStyle(Paint.Style.FILL);cv.drawRoundRect(6*u,5*u,10*u,19*u,1.5f*u,1.5f*u,p);
     cv.drawRoundRect(14*u,5*u,18*u,19*u,1.5f*u,1.5f*u,p);break;
    case "star":for(int i=0;i<10;i++){double a=-Math.PI/2+i*Math.PI/5;float r=i%2==0?9*u:4*u;
      float x=(float)(12*u+r*Math.cos(a)),y=(float)(12*u+r*Math.sin(a));
      if(i==0)pa.moveTo(x,y);else pa.lineTo(x,y);}pa.close();cv.drawPath(pa,p);break;
    case "check":pa.moveTo(4*u,13*u);pa.lineTo(9.5f*u,18.5f*u);pa.lineTo(20*u,6*u);cv.drawPath(pa,p);break;
    case "share":cv.drawCircle(6*u,12*u,2.6f*u,p);cv.drawCircle(17*u,5.5f*u,2.6f*u,p);cv.drawCircle(17*u,18.5f*u,2.6f*u,p);
     cv.drawLine(8.3f*u,10.8f*u,14.7f*u,6.7f*u,p);cv.drawLine(8.3f*u,13.2f*u,14.7f*u,17.3f*u,p);break;
    case "mosque":pa.moveTo(4*u,21*u);pa.lineTo(4*u,13*u);pa.moveTo(20*u,21*u);pa.lineTo(20*u,13*u);
     pa.moveTo(4*u,21*u);pa.lineTo(20*u,21*u);pa.moveTo(7*u,13*u);pa.cubicTo(7*u,8*u,10*u,6*u,12*u,4*u);
     pa.cubicTo(14*u,6*u,17*u,8*u,17*u,13*u);pa.moveTo(10*u,21*u);pa.lineTo(10*u,16*u);
     pa.cubicTo(10*u,13.5f*u,14*u,13.5f*u,14*u,16*u);pa.lineTo(14*u,21*u);cv.drawPath(pa,p);break;
    case "heart":pa.moveTo(12*u,20*u);pa.cubicTo(4*u,14*u,4*u,7*u,8*u,5.5f*u);
     pa.cubicTo(10.5f*u,4.8f*u,12*u,7*u,12*u,8*u);pa.cubicTo(12*u,7*u,13.5f*u,4.8f*u,16*u,5.5f*u);
     pa.cubicTo(20*u,7*u,20*u,14*u,12*u,20*u);cv.drawPath(pa,p);break;
    case "chart":cv.drawLine(4*u,4*u,4*u,20*u,p);cv.drawLine(4*u,20*u,21*u,20*u,p);
     pa.moveTo(7*u,16*u);pa.lineTo(11*u,10*u);pa.lineTo(14*u,13*u);pa.lineTo(19*u,6*u);cv.drawPath(pa,p);break;
    case "back":pa.moveTo(15*u,4*u);pa.lineTo(7*u,12*u);pa.lineTo(15*u,20*u);cv.drawPath(pa,p);break;
    default:cv.drawCircle(12*u,12*u,8*u,p);
   }}}
 LinearLayout iconBtn(String kind,String label,boolean sel,View.OnClickListener cl){
  LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(dp(6),dp(7),dp(6),dp(5));
  Icon ic=new Icon(kind,sel?GOLD:MUT);l.addView(ic);
  TextView t=tv(label,11,sel?GOLD:MUT,sel);t.setGravity(Gravity.CENTER);l.addView(t);
  if(sel)l.setBackground(round(CARD2,14,0));
  l.setOnClickListener(cl);return l;}
 // ---------- navigation ----------
 void splash(){
  FrameLayout f=new FrameLayout(this);f.setBackgroundColor(DEEP);
  PatternView pv=new PatternView();f.addView(pv,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(dp(36),0,dp(36),0);
  ImageView im=new ImageView(this);im.setImageResource(R.mipmap.ic_launcher);
  im.setLayoutParams(new LinearLayout.LayoutParams(dp(132),dp(132)));l.addView(im);
  addGap(l,20);
  TextView t=heading("My Ramadan",38,0xFFF3EBD8);t.setGravity(Gravity.CENTER);l.addView(t);
  TextView en=tv("v3.1",13,0xFFC9A44C,true);en.setGravity(Gravity.CENTER);
  en.setLetterSpacing(0.18f);l.addView(en);
  addGap(l,14);
  View div=new View(this);div.setBackgroundColor(GOLD);
  LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(dp(64),dp(2));
  dlp.gravity=Gravity.CENTER_HORIZONTAL;div.setLayoutParams(dlp);l.addView(div);
  addGap(l,16);
  TextView w=tv("আসসালামু আলাইকুম ওয়া রাহমাতুল্লাহ\nরমজান, নামাজ ও শান্তির সঙ্গী ইনশাআল্লাহ",16,0xFFD8E4D2,false);
  w.setGravity(Gravity.CENTER);l.addView(w);
  addGap(l,34);
  // progress line
  FrameLayout track=new FrameLayout(this);
  track.setBackground(round(0xFF1D4A38,4,0));
  LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(dp(210),dp(5));
  tlp.gravity=Gravity.CENTER_HORIZONTAL;track.setLayoutParams(tlp);
  View fill=new View(this);fill.setBackground(round(GOLD,4,0));
  track.addView(fill,new FrameLayout.LayoutParams(0,-1));
  l.addView(track);
  addGap(l,12);
  TextView tap=tv("চালিয়ে যেতে tap করুন",12.5f,0xFF9DB8A4,false);tap.setGravity(Gravity.CENTER);l.addView(tap);
  f.addView(l,new FrameLayout.LayoutParams(-1,-1));
  root.removeAllViews();root.addView(f);
  l.setAlpha(0f);l.setScaleX(0.96f);l.setScaleY(0.96f);
  l.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650)
   .setInterpolator(new DecelerateInterpolator()).start();
  final boolean[] done={false};
  Runnable open=()->{if(done[0])return;done[0]=true;
   f.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(320)
    .setInterpolator(new AccelerateInterpolator())
    .withEndAction(()->{show("home",false);checkUpdate(false);}).start();};
  final long t0=System.currentTimeMillis();
  Runnable r=new Runnable(){public void run(){if(done[0])return;
   long e=System.currentTimeMillis()-t0;float frac=Math.min(1f,e/2400f);
   fill.setLayoutParams(new FrameLayout.LayoutParams((int)(dp(210)*frac),-1));
   if(frac<1f)H.postDelayed(this,16);else open.run();}};
  H.postDelayed(r,16);
  f.setOnClickListener(v->{fill.setLayoutParams(new FrameLayout.LayoutParams(dp(210),-1));
   H.postDelayed(open,140);});
 }
 void show(String scr,boolean push){show(scr,push,false);}
 void show(String scr,boolean push,boolean silent){int keepScroll=silent&&scroll!=null?scroll.getScrollY():0;
  if(!scr.equals("surah"))stopAudio();
  if(push&&!scr.equals(screen))stack.push(screen);
  screen=scr;compassView=null;compassTxt=null;countdownTxt=null;countdownArc=null;
  LinearLayout shell=col();
  GradientDrawable shellBg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   dark?new int[]{0xFF07271D,0xFF041A13,0xFF03130E}:new int[]{0xFFFFF8EA,0xFFF6F1E6,0xFFEEF2E2});
  shell.setBackground(shellBg);
  shell.addView(header(scr));
  scroll=new ScrollView(this);scroll.setFillViewport(true);
  page=col();page.setPadding(0,dp(4),0,dp(26));
  scroll.addView(page);
  shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  shell.addView(bottomNav(scr));
  root.removeAllViews();root.addView(shell);
  if(!silent){shell.setAlpha(0f);shell.setTranslationY(dp(22));shell.setScaleX(0.985f);shell.setScaleY(0.985f);
   shell.animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f).setDuration(340)
    .setInterpolator(new DecelerateInterpolator()).start();}
  switch(scr){
   case "calendar":pageCalendar();break;
   case "ibadah":pageIbadah();break;
   case "quran":pageQuran();break;
   case "surah":pageSurah();break;
   case "dua":pageDua();break;
   case "qibla":pageQibla();break;
   case "profile":pageProfile();break;
   case "settings":pageSettings();break;
   case "privacy":pagePrivacy();break;
   case "developer":pageDeveloper();break;
   case "features":pageFeatures();break;
   case "tasbih":pageTasbih();break;
   case "names":pageNames();break;
   case "zakat":pageZakat();break;
   case "location":pageLocation();break;
   case "search":pageSearch();break;
   default:pageHome();
  }
  scroll.post(()->scroll.scrollTo(0,keepScroll));
 }
 LinearLayout header(String scr){
  LinearLayout h=row();h.setPadding(dp(18),dp(14),dp(16),dp(8));
  boolean main=Arrays.asList("home","calendar","ibadah","quran","profile").contains(scr);
  if(!main){LinearLayout b=iconCircle("back",CARD2,ACC,42);
   b.setOnClickListener(v->onBackPressed());h.addView(b);addGapH(h,10);}
  // logo circle like mockup
  FrameLayout logoF=new FrameLayout(this);
  logoF.setBackground(round(dark?0xFF33523F:0xFFDCE6D2,24,0));
  logoF.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(48)));
  Icon mi=new Icon("mosque",dark?0xFFF3EBD8:DEEP);
  FrameLayout.LayoutParams mlp=new FrameLayout.LayoutParams(dp(30),dp(30));
  mlp.gravity=Gravity.CENTER;logoF.addView(mi,mlp);
  logoF.setOnClickListener(v->{stack.clear();show("home",false);});
  h.addView(logoF);
  LinearLayout tt=col();tt.setPadding(dp(12),0,0,0);
  tt.addView(heading("My Ramadan",21,TX));
  TextView en=tv("v3.1",11,MUT,false);tt.addView(en);
  h.addView(tt,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout gear=iconCircle("gear",CARD,ACC,44);
  gear.setOnClickListener(v->show("settings",true));h.addView(gear);addGapH(h,8);
  LinearLayout loc=row();loc.setBackground(round(CARD,22,LINE));
  loc.setPadding(dp(12),dp(8),dp(14),dp(8));loc.setElevation(dp(2));
  loc.addView(new Icon("pin",ACC));
  LinearLayout lt=col();lt.setPadding(dp(6),0,0,0);
  lt.addView(tv(locName()+", বাংলাদেশ",12.5f,TX,true));
  lt.addView(tv(locName(),11,MUT,false));
  loc.addView(lt);loc.setOnClickListener(v->show("location",true));
  h.addView(loc);
  return h;
 }
 void addGapH(LinearLayout l,int w){View v=new View(this);
  v.setLayoutParams(new LinearLayout.LayoutParams(dp(w),1));l.addView(v);}
 LinearLayout bottomNav(String scr){
  LinearLayout wrap=col();wrap.setPadding(dp(16),dp(4),dp(16),dp(14));
  LinearLayout n=row();n.setBackground(round(CARD,30,LINE));n.setElevation(dp(6));
  n.setPadding(dp(8),dp(7),dp(8),dp(7));
  String[][] items={{"home","হোম","Home","home"},{"calendar","ক্যালেন্ডার","Calendar","calendar"},
   {"ibadah","ইবাদত","Ibadah","beads"},{"quran","কুরআন","Quran","book"},{"profile","প্রোফাইল","Profile","person"}};
  for(String[] it:items){
   boolean sel=scr.equals(it[0])||(it[0].equals("quran")&&scr.equals("surah"));
   LinearLayout b=col();b.setGravity(Gravity.CENTER);b.setPadding(dp(4),dp(7),dp(4),dp(6));
   if(sel)b.setBackground(round(dark?0xFF2C5B44:0xFFDCE6D2,24,0));
   Icon ic=new Icon(it[3],sel?(dark?0xFFF3EBD8:DEEP):MUT);
   LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(dp(25),dp(25));
   ilp.gravity=Gravity.CENTER_HORIZONTAL;ic.setLayoutParams(ilp);b.addView(ic);
   TextView bn=tv(en()?it[2]:it[1],11.5f,sel?TX:MUT,sel);bn.setGravity(Gravity.CENTER);b.addView(bn);
   b.setOnClickListener(v->{stack.clear();show(it[0],false);});
   n.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
  wrap.addView(n);return wrap;
 }
 @Override public void onBackPressed(){
  if(!stack.isEmpty()){show(stack.pop(),false);return;}
  if(!screen.equals("home")){show("home",false);return;}
  super.onBackPressed();
 }
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 String dateLine(Calendar c){
  int[] hj=Prayer.hijri(c);
  String[] wd={"রবিবার","সোমবার","মঙ্গলবার","বুধবার","বৃহস্পতিবার","শুক্রবার","শনিবার"};
  SimpleDateFormat f=new SimpleDateFormat("d MMMM yyyy",Locale.ENGLISH);
  return wd[c.get(Calendar.DAY_OF_WEEK)-1]+" • "+Prayer.bn(hj[0])+" "+Prayer.HIJRI[hj[1]]+" "+Prayer.bn(hj[2])+" হিজরি\n"
   +Prayer.banglaDate(c)+" বঙ্গাব্দ • "+Prayer.bn(f.format(c.getTime()));
 }
 // ---------- HOME ----------
 class ArcView extends View{double frac;ArcView(double f){super(MainActivity.this);frac=f;}
  protected void onMeasure(int w,int h){setMeasuredDimension(dp(292),dp(218));}
  protected void onDraw(Canvas cv){
   float cx=getWidth()/2f,cy=dp(150),r=dp(128);
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);
   p.setStrokeWidth(dp(15));p.setStrokeCap(Paint.Cap.ROUND);
   p.setColor(dark?0xFF24473A:0xFFD8E0CC);
   cv.drawArc(cx-r,cy-r,cx+r,cy+r,160,220,false,p);
   p.setColor(SAGE);
   float sweep=(float)(220*Math.max(0,Math.min(1,frac)));
   cv.drawArc(cx-r,cy-r,cx+r,cy+r,160,sweep,false,p);
   double a=Math.toRadians(160+sweep);
   float dx=cx+(float)(r*Math.cos(a)),dy=cy+(float)(r*Math.sin(a));
   p.setStyle(Paint.Style.FILL);p.setColor(0x55C9A44C);cv.drawCircle(dx,dy,dp(15),p);
   p.setColor(GOLD);cv.drawCircle(dx,dy,dp(8),p);
   p.setColor(dark?0xFFFFF3D6:0xFFFFFFFF);cv.drawCircle(dx,dy,dp(3.5f),p);}}
 class MosqueSilhouette extends View{MosqueSilhouette(){super(MainActivity.this);}
  protected void onDraw(Canvas cv){
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setColor(dark?0xFF123B2C:0xFFCBDCC4);
   float w=getWidth(),h=getHeight(),base=h;
   // domes + minarets silhouette along bottom
   float[] domes={0.14f,0.34f,0.50f,0.66f,0.86f};
   float[] rads={0.075f,0.10f,0.13f,0.10f,0.075f};
   for(int i=0;i<domes.length;i++){float cx=w*domes[i],r=w*rads[i];
    cv.drawArc(cx-r,base-r*1.25f,cx+r,base+r*0.75f,180,180,true,p);
    cv.drawRect(cx-r,base-r*0.28f,cx+r,base,p);
    Path sp=new Path();sp.moveTo(cx-r*0.16f,base-r*1.18f);sp.lineTo(cx+r*0.16f,base-r*1.18f);
    sp.lineTo(cx,base-r*1.62f);sp.close();cv.drawPath(sp,p);}
   for(float fx:new float[]{0.045f,0.955f}){float x=w*fx;
    cv.drawRect(x-dp(4),base-dp(86),x+dp(4),base,p);
    Path sp=new Path();sp.moveTo(x-dp(10),base-dp(84));sp.lineTo(x+dp(10),base-dp(84));
    sp.lineTo(x,base-dp(112));sp.close();cv.drawPath(sp,p);}}}
 String remainHMS(double targetH,Calendar now){
  double cur=now.get(Calendar.HOUR_OF_DAY)+now.get(Calendar.MINUTE)/60.0+now.get(Calendar.SECOND)/3600.0;
  double d=targetH-cur; if(d<0)d+=24;
  int total=(int)Math.round(d*3600);int h=total/3600,m=(total%3600)/60,sec=total%60;
  return String.format(Locale.US,"%02d : %02d : %02d",h,m,sec);}
 String remain(double targetH,Calendar now){
  double cur=now.get(Calendar.HOUR_OF_DAY)+now.get(Calendar.MINUTE)/60.0+now.get(Calendar.SECOND)/3600.0;
  double d=targetH-cur; if(d<0)d+=24;
  int h=(int)d,m=(int)Math.round((d-h)*60); if(m==60){h++;m=0;}
  return Prayer.bn(h)+":"+Prayer.bn2(m);
 }
 void pageHome(){
  Calendar now=Calendar.getInstance();Prayer.Times t=times(now);
  double cur=now.get(Calendar.HOUR_OF_DAY)+now.get(Calendar.MINUTE)/60.0+now.get(Calendar.SECOND)/3600.0;
  double sehri=sehriEnd(now),ift=iftar(now);
  boolean toIftar=cur>=sehri&&cur<ift;
  double target=toIftar?ift:sehri;
  if(!toIftar&&cur>=ift){Calendar tm=(Calendar)now.clone();tm.add(Calendar.DAY_OF_MONTH,1);target=sehriEnd(tm)+24;}
  double start=toIftar?sehri:ift-24; if(!toIftar&&cur<sehri)start=ift-24;
  double frac=(cur-start)/Math.max(0.01,(target-start));
  int[] hj=Prayer.hijri(now);
  String[] wd={"রবিবার","সোমবার","মঙ্গলবার","বুধবার","বৃহস্পতিবার","শুক্রবার","শনিবার"};
  // --- date card (mockup) ---
  LinearLayout dc=card();dc.setPadding(dp(20),dp(18),dp(16),dp(18));
  LinearLayout drow=row();
  LinearLayout dl=col();
  dl.addView(tv(wd[now.get(Calendar.DAY_OF_WEEK)-1],13,MUT,false));
  String[] bnMon={"জানুয়ারি","ফেব্রুয়ারি","মার্চ","এপ্রিল","মে","জুন","জুলাই","আগস্ট","সেপ্টেম্বর","অক্টোবর","নভেম্বর","ডিসেম্বর"};
  dl.addView(heading(Prayer.bn(now.get(Calendar.DAY_OF_MONTH))+" "+bnMon[now.get(Calendar.MONTH)]
    +" "+Prayer.bn(now.get(Calendar.YEAR)),25,TX));
  dl.addView(tv(new SimpleDateFormat("EEEE, d MMMM yyyy",Locale.ENGLISH).format(now.getTime()),12.5f,MUT,false));
  addGap(dl,7);
  TextView hijriChip=chip(Prayer.bn(hj[0])+" "+Prayer.HIJRI[hj[1]]+" "+Prayer.bn(hj[2])+" হিজরি",false);
  hijriChip.setBackground(round(dark?0xFF2C5B44:0xFFDCE6D2,16,0));
  hijriChip.setTextColor(dark?0xFFF3EBD8:DEEP);
  LinearLayout chipWrap=row();chipWrap.addView(hijriChip);dl.addView(chipWrap);
  dl.addView(tv(Prayer.banglaDate(now)+" বঙ্গাব্দ • "+hj[0]+" "+Prayer.HIJRI_EN[hj[1]]+" "+hj[2]+" AH"
    +(hj[1]==8?"  •  রমজানের "+Prayer.bn(hj[0])+"তম দিন":""),12,MUT,false));
  drow.addView(dl,new LinearLayout.LayoutParams(0,-2,1.35f));
  View vdiv=new View(this);vdiv.setBackgroundColor(LINE);
  drow.addView(vdiv,new LinearLayout.LayoutParams(dp(1),dp(104)));
  LinearLayout dr=col();dr.setPadding(dp(14),0,0,0);
  dr.addView(miniLabel("sun","সেহরি",Prayer.fmt(sehri),"Sehri"));
  addGap(dr,12);
  dr.addView(miniLabel("moon","ইফতার",Prayer.fmt(ift),"Iftar"));
  drow.addView(dr,new LinearLayout.LayoutParams(0,-2,1));
  dc.addView(drow);page.addView(dc);
  // --- hero countdown (mockup) ---
  FrameLayout heroF=new FrameLayout(this);
  LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(-1,-2);
  hlp.setMargins(dp(16),dp(7),dp(16),dp(7));heroF.setLayoutParams(hlp);
  heroF.setBackground(round(dark?0xFF0B3527:0xFFE9EFE0,28,LINE));heroF.setElevation(dp(4));
  heroF.setClipToOutline(true);
  heroF.addView(new PatternView(),new FrameLayout.LayoutParams(-1,-1));
  MosqueSilhouette ms=new MosqueSilhouette();
  FrameLayout.LayoutParams mslp=new FrameLayout.LayoutParams(-1,dp(92));
  mslp.gravity=Gravity.BOTTOM;heroF.addView(ms,mslp);
  LinearLayout hc=col();hc.setPadding(dp(18),dp(20),dp(18),dp(18));
  TextView ht=heading(toIftar?"ইফতারের বাকি সময়":"সেহরি শেষ হতে বাকি",23,TX);
  ht.setGravity(Gravity.CENTER);hc.addView(ht);
  TextView hs=tv(toIftar?"Time until Iftar":"Time until Sehri ends",12.5f,MUT,false);
  hs.setGravity(Gravity.CENTER);hc.addView(hs);
  FrameLayout arcF=new FrameLayout(this);
  ArcView arc=new ArcView(frac);countdownArc=arc;countdownTargetH=target;countdownStartH=start;
  FrameLayout.LayoutParams alp=new FrameLayout.LayoutParams(dp(292),dp(218));
  alp.gravity=Gravity.CENTER_HORIZONTAL;arcF.addView(arc,alp);
  LinearLayout center=col();center.setGravity(Gravity.CENTER);
  countdownTxt=tv(remainHMS(target,now),37,TX,true);
  countdownTxt.setGravity(Gravity.CENTER);countdownTxt.setLetterSpacing(0.02f);
  center.addView(countdownTxt);
  LinearLayout lab=row();lab.setGravity(Gravity.CENTER);
  String[][] labs={{"ঘণ্টা","Hours"},{"মিনিট","Minutes"},{"সেকেন্ড","Seconds"}};
  for(int i=0;i<3;i++){LinearLayout lc=col();lc.setGravity(Gravity.CENTER);
   TextView a=tv(labs[i][0],12.5f,MUT,false);a.setGravity(Gravity.CENTER);lc.addView(a);
   TextView b=tv(labs[i][1],11,MUT,false);b.setGravity(Gravity.CENTER);lc.addView(b);
   lab.addView(lc,new LinearLayout.LayoutParams(dp(74),-2));
   if(i<2)lab.addView(tv(" ",12,MUT,false));}
  center.addView(lab);
  FrameLayout.LayoutParams clp=new FrameLayout.LayoutParams(-1,-2);
  clp.gravity=Gravity.CENTER;clp.setMargins(0,dp(38),0,0);arcF.addView(center,clp);
  hc.addView(arcF);
  TextView pill=chip((toIftar?"ইফতার ":"সেহরি শেষ ")+Prayer.fmt(toIftar?ift:sehri)+"  •  "+locName(),false);
  LinearLayout pillWrap=row();pillWrap.setGravity(Gravity.CENTER);pillWrap.addView(pill);hc.addView(pillWrap);
  LinearLayout tiles=row();tiles.setPadding(0,dp(10),0,0);
  tiles.addView(heroTile("book","আজকের আয়াত","Quran 2:183",v->{
    curSurah=2;show("surah",true);}),new LinearLayout.LayoutParams(0,-2,1));
  tiles.addView(heroTile("moon","রোজার নিয়ত","Tap to view",v->{
    new AlertDialog.Builder(this).setTitle("রোজার নিয়ত")
     .setMessage("نَوَيْتُ أَنْ أَصُومَ غَدًا مِنْ شَهْرِ رَمَضَانَ\n\nউচ্চারণ: নাওয়াইতু আন আসুমা গাদাম মিন শাহরি রামাদান।\nঅর্থ: আমি রমজান মাসের আগামীকালের রোজা রাখার নিয়ত করলাম।")
     .setPositiveButton("ঠিক আছে",null).show();}),new LinearLayout.LayoutParams(0,-2,1));
  hc.addView(tiles);
  heroF.addView(hc);
  page.addView(heroF);
  // --- sunrise/sunset strip ---
  LinearLayout sc=card();LinearLayout srow=row();
  srow.addView(timeBox("sun","সূর্যোদয়",Prayer.fmt(t.sunrise),false),new LinearLayout.LayoutParams(0,-2,1));
  srow.addView(timeBox("moon","সূর্যাস্ত",Prayer.fmt(t.maghrib),false),new LinearLayout.LayoutParams(0,-2,1));
  sc.addView(srow);page.addView(sc);
  // --- prayer list (mockup grouped) ---
  LinearLayout ph=row();ph.setPadding(dp(20),dp(14),dp(20),dp(2));
  LinearLayout pht=col();pht.addView(heading("আজকের ওয়াক্ত",21,TX));
  pht.addView(tv("Prayer Times",12,MUT,false));
  ph.addView(pht,new LinearLayout.LayoutParams(0,-2,1));
  TextView viewAll=chip("সব দেখুন ›",false);
  viewAll.setOnClickListener(v->show("calendar",true));ph.addView(viewAll);
  page.addView(ph);
  LinearLayout pc=card();pc.setPadding(dp(10),dp(8),dp(10),dp(8));
  double[] pv={t.fajr,t.dhuhr,t.asr,t.maghrib,t.isha};
  String[] icons={"sunrise","sun","sunset","sunset","moon"};
  int next=-1;for(int i=0;i<5;i++)if(pv[i]>cur){next=i;break;} boolean tomorrow=next<0; if(tomorrow)next=0;
  for(int i=0;i<5;i++){
   boolean isNext=i==next, passed=!tomorrow&&pv[i]<=cur;
   LinearLayout r=row();r.setPadding(dp(10),dp(11),dp(10),dp(11));
   if(isNext)r.setBackground(round(dark?0xFF2C5B44:SAGE,20,0));
   r.addView(iconCircle(icons[i],isNext?(dark?0xFF3E6B50:0xFF9DBE9F):(dark?0xFF1B4332:0xFFF1E8CF),
     isNext?0xFFF3EBD8:GOLD,44));
   TextView nm=tv("   "+PRAY_BN[i==0?0:i+1]+"  "+PRAY_EN[i==0?0:i+1],16.5f,
     isNext?0xFFFFFFFF:TX,isNext);
   r.addView(nm,new LinearLayout.LayoutParams(0,-2,1));
   if(isNext){r.addView(tv(Prayer.fmt(pv[i])+"  ",15.5f,0xFFFFFFFF,true));
    TextView nowChip=chip(tomorrow?"আগামীকাল":"● পরের ওয়াক্ত",false);
    nowChip.setBackground(round(0xFFF3EBD8,18,0));nowChip.setTextColor(0xFF1E4636);
    r.addView(nowChip);}
   else{r.addView(tv(Prayer.fmt(pv[i]),15.5f,TX,true));
    if(passed){addGapH(r,8);
     FrameLayout ck=new FrameLayout(this);ck.setBackground(round(SAGE,13,0));
     ck.setLayoutParams(new LinearLayout.LayoutParams(dp(26),dp(26)));
     Icon ci=new Icon("check",0xFFFFFFFF);
     FrameLayout.LayoutParams cilp=new FrameLayout.LayoutParams(dp(17),dp(17));
     cilp.gravity=Gravity.CENTER;ck.addView(ci,cilp);r.addView(ck);}}
   pc.addView(r);
   if(i<4){View dv=new View(this);dv.setBackgroundColor(LINE);
    LinearLayout.LayoutParams dvp=new LinearLayout.LayoutParams(-1,dp(1));
    dvp.setMargins(dp(64),0,dp(8),0);dv.setLayoutParams(dvp);pc.addView(dv);}}
  pc.addView(tv("তারাবি: এশার পর  •  তাহাজ্জুদ: শেষ রাতে (ফজরের আগে)",12.5f,MUT,false));
  page.addView(pc);
  // --- ramadan tracker (mockup) ---
  LinearLayout tc=card();
  LinearLayout thr=row();
  LinearLayout thl=col();thl.addView(heading("রমজান ট্র্যাকার",20,TX));
  thl.addView(tv("Ramadan Journey",12,MUT,false));
  thr.addView(thl,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout thr2=col();
  TextView d1=tv(hj[1]==8?"দিন "+Prayer.bn(hj[0])+" / ৩০":"রমজান আসছে",13,MUT,false);
  d1.setGravity(Gravity.RIGHT);thr2.addView(d1);
  TextView d2=tv(hj[1]==8?"Day "+hj[0]+" of 30":"",12,MUT,false);
  d2.setGravity(Gravity.RIGHT);thr2.addView(d2);
  thr.addView(thr2);tc.addView(thr);
  int kept=0;for(int i=1;i<=30;i++)if(P.getString("fast_"+i,"").equals("kept"))kept++;
  for(int rowI=0;rowI<3;rowI++){LinearLayout dotRow=row();dotRow.setPadding(0,dp(7),0,0);
   for(int j=1;j<=10;j++){int day=rowI*10+j;
    boolean done=P.getString("fast_"+day,"").equals("kept");
    boolean today=hj[1]==8&&hj[0]==day;
    TextView dot=tv(Prayer.bn(day),12.5f,done||today?0xFFFFFFFF:MUT,true);
    dot.setGravity(Gravity.CENTER);
    dot.setBackground(round(done?SAGE:today?GOLD:(dark?0xFF1B4332:0xFFE4E9D8),18,today?GOLD:0));
    LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(0,dp(34),1);
    dlp.setMargins(dp(3),0,dp(3),0);dot.setLayoutParams(dlp);
    dot.setPadding(0,dp(7),0,0);
    final int dd=day;
    dot.setOnClickListener(v->{String curS=P.getString("fast_"+dd,"");
     P.edit().putString("fast_"+dd,curS.equals("kept")?"":"kept").apply();show("home",false,true);});
    dotRow.addView(dot);}
   tc.addView(dotRow);}
  TextView doneTxt=tv(Prayer.bn(kept)+"টি রোজা সম্পন্ন • আলহামদুলিল্লাহ",13.5f,TX,false);
  doneTxt.setGravity(Gravity.CENTER);doneTxt.setPadding(0,dp(12),0,0);tc.addView(doneTxt);
  ProgressBar tpb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  tpb.setMax(30);tpb.setProgress(kept);tc.addView(tpb);
  page.addView(tc);
  // quick actions
  LinearLayout qc=card();qc.addView(heading("দ্রুত যান",19,TX));
  LinearLayout g1=row();
  g1.addView(quick("dua","দোয়া","dua"),new LinearLayout.LayoutParams(0,-2,1));
  g1.addView(quick("compass","কিবলা","qibla"),new LinearLayout.LayoutParams(0,-2,1));
  g1.addView(quick("beads","তাসবিহ","tasbih"),new LinearLayout.LayoutParams(0,-2,1));
  g1.addView(quick("star","৯৯ নাম","names"),new LinearLayout.LayoutParams(0,-2,1));
  qc.addView(g1);page.addView(qc);
  // today amal
  LinearLayout ac=card();ac.addView(heading("আজকের আমল",19,TX));
  String[] amal={"রোজা","৫ ওয়াক্ত নামাজ","তারাবি","কুরআন তিলাওয়াত","যিকির","দান-সদকা"};
  int done=0;String today=new SimpleDateFormat("yyyyMMdd",Locale.US).format(now.getTime());
  for(String a:amal){boolean ok=P.getBoolean("amal_"+today+"_"+a,false);
   if(a.equals("৫ ওয়াক্ত নামাজ")){ok=true;for(String pr:new String[]{"ফজর","যোহর","আসর","মাগরিব","এশা"})
    if(!P.getBoolean("amal_"+today+"_"+pr,false))ok=false;}
   if(ok)done++;}
  ac.addView(tv(Prayer.bn(done)+"/"+Prayer.bn(amal.length)+" সম্পন্ন",14,GOLD,true));
  ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  pb.setMax(amal.length);pb.setProgress(done);ac.addView(pb);
  Button go=btn("আমল checklist খুলুন",true);go.setOnClickListener(v->show("ibadah",true));ac.addView(go);
  page.addView(ac);
  int di=now.get(Calendar.DAY_OF_YEAR)%Data.DUAS.length;
  String[] d=Data.DUAS[di].split("\\|");
  LinearLayout dcc=card();dcc.addView(heading("আজকের দোয়া — "+d[1],19,TX));
  TextView ar=tv(d[2],24,GOLD,false);ar.setGravity(Gravity.RIGHT);
  if(ARAB!=null)ar.setTypeface(ARAB);dcc.addView(ar);
  dcc.addView(tv(d[3],15,ACC,false));dcc.addView(tv(d[4],15,TX,false));
  dcc.addView(tv("সূত্র: "+d[5],12,MUT,false));
  LinearLayout drr=row();
  Button play=btn("▶ শুনুন",true);play.setOnClickListener(v->speakArabic(d[2]));
  Button all=btn("সব দোয়া",false);all.setOnClickListener(v->show("dua",true));
  drr.addView(play,new LinearLayout.LayoutParams(0,-2,1));drr.addView(all,new LinearLayout.LayoutParams(0,-2,1));
  dcc.addView(drr);page.addView(dcc);
 }
 LinearLayout miniLabel(String icon,String bn,String val,String en){
  LinearLayout r=row();r.addView(new Icon(icon,GOLD));
  LinearLayout l=col();l.setPadding(dp(8),0,0,0);
  l.addView(tv(bn,13,MUT,false));
  l.addView(tv(val,15.5f,TX,true));
  l.addView(tv(en,11,MUT,false));
  r.addView(l);return r;}
 LinearLayout heroTile(String icon,String bn,String en,View.OnClickListener cl){
  LinearLayout r=row();r.setBackground(round(dark?0xFF10382A:0xFFFFFDF7,20,LINE));
  r.setPadding(dp(14),dp(13),dp(12),dp(13));r.setElevation(dp(2));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
  lp.setMargins(dp(4),0,dp(4),0);r.setLayoutParams(lp);
  r.addView(new Icon(icon,ACC));
  LinearLayout l=col();l.setPadding(dp(9),0,0,0);
  l.addView(tv(bn,14.5f,TX,true));l.addView(tv(en,11.5f,MUT,false));
  r.addView(l,new LinearLayout.LayoutParams(0,-2,1));
  r.addView(tv("›",20,MUT,false));
  r.setOnClickListener(cl);return r;}
 LinearLayout timeBox(String icon,String label,String val,boolean hl){
  LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(dp(8),dp(10),dp(8),dp(10));
  l.setBackground(round(hl?CARD2:BG,14,hl?GOLD:LINE));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
  l.setLayoutParams(lp);
  l.addView(new Icon(icon,hl?GOLD:ACC));
  TextView a=tv(label,13,MUT,false);a.setGravity(Gravity.CENTER);l.addView(a);
  TextView b=tv(val,19,hl?GOLD:TX,true);b.setGravity(Gravity.CENTER);l.addView(b);return l;}
 LinearLayout quick(String icon,String label,String scr){
  LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(dp(6),dp(13),dp(6),dp(11));
  l.addView(iconCircle(icon,dark?0xFF1B4332:0xFFF1E8CF,GOLD,48));
  TextView qt=tv(label,13,TX,true);qt.setGravity(Gravity.CENTER);qt.setPadding(0,dp(7),0,0);l.addView(qt);
  l.setOnClickListener(v->show(scr,true));
  l.setBackground(round(CARD2,20,LINE));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
  l.setLayoutParams(lp);return l;}
 // ---------- CALENDAR ----------
 Calendar ramadanStart(){
  Calendar c=Calendar.getInstance();
  for(int i=-40;i<400;i++){Calendar x=(Calendar)c.clone();x.add(Calendar.DAY_OF_MONTH,i);
   int[] h=Prayer.hijri(x);if(h[1]==8&&h[0]==1)return x;}
  return c;
 }
 void pageCalendar(){
  Calendar start=ramadanStart();Calendar now=Calendar.getInstance();int[] hj=Prayer.hijri(now);
  hero(L("ক্যালেন্ডার","Calendar"),L("রমজান ","Ramadan ")+Prayer.bn(Prayer.hijri(start)[2])+" • "+locName()+"\n"+Prayer.banglaDate(now)+" বঙ্গাব্দ • "+new SimpleDateFormat("d MMMM yyyy",Locale.ENGLISH).format(now.getTime()));
  LinearLayout hc=card();
  hc.addView(tv(hj[1]==8?"আজ রমজানের "+Prayer.bn(hj[0])+"তম দিন 🌙":"রমজান শুরু: "+new SimpleDateFormat("d MMMM yyyy",Locale.ENGLISH).format(start.getTime()),16,GOLD,true));
  hc.addView(tv(locName()+" অনুযায়ী • location বদলালে সেহরি, ইফতার, নামাজ সব বদলাবে",13.5f,MUT,false));
  page.addView(hc);
  for(int i=0;i<30;i++){Calendar c=(Calendar)start.clone();c.add(Calendar.DAY_OF_MONTH,i);
   Prayer.Times t=times(c);boolean today=hj[1]==8&&hj[0]==i+1;
   LinearLayout cd=card();if(today)cd.setBackground(round(CARD2,18,GOLD));
   LinearLayout r=row();
   r.addView(iconCircle("moon",dark?0xFF2C5B44:0xFFDCE6D2,dark?0xFFF3EBD8:DEEP,46));
   LinearLayout lt=col();lt.setPadding(dp(13),0,0,0);
   lt.addView(tv(Prayer.bn(i+1)+" রমজান"+(today?" • আজ":""),17.5f,today?GOLD:TX,true));
   lt.addView(tv(new SimpleDateFormat("EEEE, d MMMM yyyy",Locale.ENGLISH).format(c.getTime())
     +" • "+Prayer.banglaDate(c),12,MUT,false));
   r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
   if(i>=19&&(i+1)%2==1)r.addView(chip("কদরের রাত হতে পারে",true));
   cd.addView(r);
   LinearLayout times=row();
   times.addView(miniTime("সেহরি শেষ",Prayer.fmt(sehriEnd(c))),new LinearLayout.LayoutParams(0,-2,1));
   times.addView(miniTime("ফজর",Prayer.fmt(t.fajr)),new LinearLayout.LayoutParams(0,-2,1));
   times.addView(miniTime("ইফতার",Prayer.fmt(iftar(c))),new LinearLayout.LayoutParams(0,-2,1));
   times.addView(miniTime("এশা/তারাবি",Prayer.fmt(t.isha)),new LinearLayout.LayoutParams(0,-2,1));
   cd.addView(times);
   final int day=i+1;
   cd.setOnClickListener(v->dayDetail(day,c));
   page.addView(cd);}
  LinearLayout nc=card();nc.addView(tv("বিশেষ দিন",18,TX,true));
  nc.addView(tv("শেষ ১০ রাত: ইতিকাফ ও লাইলাতুল কদর খুঁজুন (বেজোড় রাত)।\nঈদুল ফিতর: ১ শাওয়াল — চাঁদ দেখার অফিসিয়াল ঘোষণা অনুযায়ী।\nশবে বরাত: ১৫ শাবান • আশুরা: ১০ মুহাররম • আরাফা: ৯ জিলহজ।",15,TX,false));
  page.addView(nc);
 }
 LinearLayout miniTime(String l,String v){LinearLayout x=col();x.setGravity(Gravity.CENTER);
  TextView a=tv(l,11,MUT,false);a.setGravity(Gravity.CENTER);x.addView(a);
  TextView b=tv(v,14,TX,true);b.setGravity(Gravity.CENTER);x.addView(b);return x;}
 void dayDetail(int day,Calendar c){
  Prayer.Times t=times(c);
  new AlertDialog.Builder(this).setTitle(Prayer.bn(day)+" রমজান — "+locName())
   .setMessage(dateLine(c)+"\n\nসেহরি শেষ: "+Prayer.fmt(sehriEnd(c))+"\nফজর: "+Prayer.fmt(t.fajr)
    +"\nসূর্যোদয়: "+Prayer.fmt(t.sunrise)+"\nযোহর: "+Prayer.fmt(t.dhuhr)+"\nআসর: "+Prayer.fmt(t.asr)
    +"\nইফতার/মাগরিব: "+Prayer.fmt(iftar(c))+"\nসূর্যাস্ত: "+Prayer.fmt(t.maghrib)+"\nএশা/তারাবি: "+Prayer.fmt(t.isha))
   .setPositiveButton("ঠিক আছে",null)
   .setNeutralButton("Share", (d,w)->shareText(Prayer.bn(day)+" রমজান ("+locName()+") সেহরি শেষ "+Prayer.fmt(sehriEnd(c))+" • ইফতার "+Prayer.fmt(iftar(c))+" — My Ramadan"))
   .show();
 }
 void shareText(String s){Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");
  i.putExtra(Intent.EXTRA_TEXT,s);startActivity(Intent.createChooser(i,"Share"));}
 // ---------- IBADAH ----------
 void pageIbadah(){
  Calendar now=Calendar.getInstance();
  String today=new SimpleDateFormat("yyyyMMdd",Locale.US).format(now.getTime());
  hero(L("ইবাদত","Ibadah"),L("আজকের আমল, রোজা ও নামাজ tracker","Today's deeds, fasting & prayer tracker"));
  LinearLayout c=card();c.addView(heading("আজকের আমল checklist",19,TX));
  String[] amal={"রোজা","ফজর","যোহর","আসর","মাগরিব","এশা","তারাবি","কুরআন তিলাওয়াত","সকালের যিকির","সন্ধ্যার যিকির","দান-সদকা","দরুদ শরিফ"};
  for(String a:amal){CheckBox cb=new CheckBox(this);cb.setText(a);cb.setTextSize(16);cb.setTextColor(TX);
   cb.setChecked(P.getBoolean("amal_"+today+"_"+a,false));
   cb.setButtonTintList(android.content.res.ColorStateList.valueOf(SAGE));cb.setPadding(dp(6),dp(9),0,dp(9));
   cb.setOnCheckedChangeListener((v,ch)->{P.edit().putBoolean("amal_"+today+"_"+a,ch).apply();});
   c.addView(cb);}
  page.addView(c);
  // fasting tracker
  LinearLayout fc=card();fc.addView(tv("রোজার tracker",19,TX,true));
  int kept=0,kaza=0;
  for(int i=1;i<=30;i++){String s=P.getString("fast_"+i,"");if(s.equals("kept"))kept++;if(s.equals("kaza"))kaza++;}
  fc.addView(tv("রেখেছেন: "+Prayer.bn(kept)+" • কাজা বাকি: "+Prayer.bn(kaza),15,GOLD,true));
  for(int i=1;i<=30;i+=5){LinearLayout r=row();
   for(int j=i;j<Math.min(i+5,31);j++){final int day=j;String s=P.getString("fast_"+day,"");
    TextView ch=chip(Prayer.bn(day)+(s.equals("kept")?" ✓":s.equals("kaza")?" কাজা":""),s.equals("kept"));
    ch.setOnClickListener(v->{String cur=P.getString("fast_"+day,"");
     String nx=cur.equals("")?"kept":cur.equals("kept")?"kaza":"";
     P.edit().putString("fast_"+day,nx).apply();show("ibadah",false);});
    r.addView(ch,new LinearLayout.LayoutParams(0,-2,1));}
   fc.addView(r);}
  fc.addView(tv("দিনে tap: রেখেছি ✓ → কাজা → খালি",12,MUT,false));
  page.addView(fc);
  // prayer tracker summary
  LinearLayout pc=card();pc.addView(tv("নামাজ tracker (আজ)",19,TX,true));
  String[] pr={"ফজর","যোহর","আসর","মাগরিব","এশা"};
  for(String a:pr){LinearLayout r=row();r.addView(tv(a,16,TX,false),new LinearLayout.LayoutParams(0,-2,1));
   for(String opt:new String[]{"জামাতে","একা","কাজা"}){String key="pray_"+today+"_"+a;
    TextView ch=chip(opt,opt.equals(P.getString(key,"")));
    ch.setOnClickListener(v->{P.edit().putString(key,opt).apply();show("ibadah",false);});
    r.addView(ch);}pc.addView(r);}
  page.addView(pc);
  LinearLayout qc=card();qc.addView(tv("আরও ইবাদত",19,TX,true));
  LinearLayout g=row();
  g.addView(quick("dua","দোয়া","dua"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("beads","তাসবিহ","tasbih"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("star","৯৯ নাম","names"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("chart","যাকাত","zakat"),new LinearLayout.LayoutParams(0,-2,1));
  qc.addView(g);page.addView(qc);
 }
 void pageTasbih(){
  final String[] zikr={"সুবহানাল্লাহ","আলহামদুলিল্লাহ","আল্লাহু আকবার","লা ইলাহা ইল্লাল্লাহ","আসতাগফিরুল্লাহ","আল্লাহুম্মা সাল্লি আলা মুহাম্মদ"};
  hero(L("তাসবিহ","Tasbih"),L("যিকির গুনুন, লক্ষ্য পূরণ করুন ইনশাআল্লাহ","Count dhikr and reach your goal"));
  LinearLayout c=card();
  String cur=P.getString("tasbih_zikr",zikr[0]);
  LinearLayout chips=row();HorizontalScrollView hs=new HorizontalScrollView(this);
  LinearLayout inner=row();
  for(String z:zikr){TextView ch=chip(z,z.equals(cur));
   ch.setOnClickListener(v->{P.edit().putString("tasbih_zikr",z).apply();show("tasbih",false);});inner.addView(ch);}
  hs.addView(inner);c.addView(hs);
  final int[] count={P.getInt("tasbih_"+cur,0)};
  TextView big=tv(Prayer.bn(count[0]),64,GOLD,true);big.setGravity(Gravity.CENTER);c.addView(big);
  TextView name=tv(cur,22,TX,true);name.setGravity(Gravity.CENTER);c.addView(name);
  c.addView(tv("লক্ষ্য: ৩৩ / ১০০ — বড় বাটনে tap করুন",13,MUT,false));
  FrameLayout tapF=new FrameLayout(this);
  GradientDrawable tapBg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{dark?0xFF2C5B44:SAGE,dark?0xFF123B2C:0xFF5F8663});
  tapBg.setShape(GradientDrawable.OVAL);tapBg.setStroke(dp(3),GOLD);
  tapF.setBackground(tapBg);tapF.setElevation(dp(6));
  LinearLayout.LayoutParams tapLp=new LinearLayout.LayoutParams(dp(168),dp(168));
  tapLp.gravity=Gravity.CENTER_HORIZONTAL;tapLp.setMargins(0,dp(16),0,dp(16));
  tapF.setLayoutParams(tapLp);
  TextView tapTxt=tv("＋\nগুনুন",20,0xFFFFFFFF,true);tapTxt.setGravity(Gravity.CENTER);
  FrameLayout.LayoutParams ttlp=new FrameLayout.LayoutParams(-2,-2);ttlp.gravity=Gravity.CENTER;
  tapF.addView(tapTxt,ttlp);
  tapF.setOnClickListener(v->{count[0]++;P.edit().putInt("tasbih_"+cur,count[0]).apply();
   big.setText(Prayer.bn(count[0]));
   tapF.animate().scaleX(0.94f).scaleY(0.94f).setDuration(70)
    .withEndAction(()->tapF.animate().scaleX(1f).scaleY(1f).setDuration(140).start()).start();
   ((Vibrator)getSystemService(VIBRATOR_SERVICE)).vibrate(count[0]%33==0?120:25);});
  c.addView(tapF);
  Button reset=btn("Reset",false);
  reset.setOnClickListener(v->{count[0]=0;P.edit().putInt("tasbih_"+cur,0).apply();big.setText("০");});
  c.addView(reset);page.addView(c);
 }
 void pageNames(){
  hero(L("৯৯ নাম","99 Names"),"মহান আল্লাহ তায়ালার ৯৯ নাম • অর্থসহ, tap করলে শোনা যাবে");
  for(int i=0;i<Data.NAMES99.length;i+=2){LinearLayout r=row();r.setPadding(dp(14),0,dp(14),0);
   for(int j=i;j<Math.min(i+2,Data.NAMES99.length);j++){String[] p=Data.NAMES99[j].split("\\|");
    LinearLayout cd=col();cd.setBackground(round(CARD,20,LINE));cd.setPadding(dp(16),dp(14),dp(16),dp(14));cd.setElevation(dp(2));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
    cd.setLayoutParams(lp);
    cd.addView(tv(Prayer.bn(j+1),12,GOLD,true));
    cd.addView(tv(p[0],19,TX,true));cd.addView(tv(p[1],13,MUT,false));
    final String nm=p[0];cd.setOnClickListener(v->speakArabic(nm));
    r.addView(cd);}
   page.addView(r);}
 }
 void pageZakat(){
  hero(L("যাকাত ও ফিতরা","Zakat & Fitra"),L("সহজ হিসাব, সঠিকভাবে আদায় করুন ইনশাআল্লাহ","Simple calculation"));
  LinearLayout c=card();
  c.addView(tv("নিসাব পরিমাণ সম্পদে ২.৫% যাকাত। সোনা ৭.৫ ভরি / রুপা ৫২.৫ ভরি নিসাব।",13,MUT,false));
  EditText cash=moneyInput("নগদ টাকা (৳)");EditText gold=moneyInput("সোনার মূল্য (৳)");
  EditText silver=moneyInput("রুপার মূল্য (৳)");EditText goods=moneyInput("ব্যবসার পণ্যের মূল্য (৳)");
  EditText debt=moneyInput("ঋণ বাদ যাবে (৳)");
  c.addView(cash);c.addView(gold);c.addView(silver);c.addView(goods);c.addView(debt);
  TextView res=tv("",17,GOLD,true);c.addView(res);
  Button calc=btn("হিসাব করুন",true);
  calc.setOnClickListener(v->{double total=num(cash)+num(gold)+num(silver)+num(goods)-num(debt);
   if(total<0)total=0;double z=total*0.025;
   res.setText((total<=0?"সম্পদ নেই। ":"নিসাব পূর্ণ হলে ")+"মোট যাকাতযোগ্য: ৳"+Prayer.bn(String.format(Locale.US,"%,.0f",total))
    +"\nযাকাত (২.৫%): ৳"+Prayer.bn(String.format(Locale.US,"%,.0f",z)));});
  c.addView(calc);
  c.addView(tv("ফিতরা: জনপ্রতি নির্ধারিত পরিমাণ × পরিবারের সদস্য। স্থানীয় আলেম/ইসলামিক ফাউন্ডেশনের ঘোষিত হার অনুযায়ী দিন।",13,MUT,false));
  EditText per=moneyInput("জনপ্রতি ফিতরা (৳)");EditText members=moneyInput("সদস্য সংখ্যা");
  c.addView(per);c.addView(members);
  TextView fres=tv("",17,GOLD,true);c.addView(fres);
  Button fc=btn("ফিতরা হিসাব",false);
  fc.setOnClickListener(v->fres.setText("মোট ফিতরা: ৳"+Prayer.bn(String.format(Locale.US,"%,.0f",num(per)*Math.round(num(members))))));
  c.addView(fc);page.addView(c);
 }
 EditText moneyInput(String hint){EditText e=new EditText(this);e.setHint(hint);
  e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  e.setTextColor(TX);e.setHintTextColor(MUT);e.setBackground(round(CARD2,18,LINE));e.setTypeface(SANS);
  e.setPadding(dp(18),dp(15),dp(18),dp(15));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(5),0,dp(5));
  e.setLayoutParams(lp);return e;}
 double num(EditText e){try{return Double.parseDouble(e.getText().toString());}catch(Exception x){return 0;}}
 // ---------- QURAN ----------
 void loadQuran(Runnable done){
  if(surahs!=null){done.run();return;}
  new Thread(()->{try{
   BufferedReader br=new BufferedReader(new InputStreamReader(getAssets().open("quran.txt"),"UTF-8"));
   List<Surah> list=new ArrayList<>();Surah cur=null;String line;
   while((line=br.readLine())!=null){String[] p=line.split("\\|",-1);
    if(p[0].equals("S")){cur=new Surah();cur.n=Integer.parseInt(p[1]);cur.ar=p[2];cur.en=p[3];
     cur.mean=p[4];cur.type=p[5];cur.ayahs=Integer.parseInt(p[6]);list.add(cur);}
    else if(cur!=null)cur.verses.add(new String[]{p[1],p[2],p[3],p[4]});}
   surahs=list;H.post(done);
  }catch(Exception e){H.post(()->toast("কুরআন load হয়নি"));}}).start();
 }
 void pageQuran(){
  hero(L("কুরআন","Quran"),L("খতম পরিকল্পনা • ১১৪ সূরা, আরবি + বাংলা উচ্চারণ + অর্থ, online তিলাওয়াত","114 surahs with Bangla pronunciation & meaning"));
  LinearLayout hc=card();
  int last=P.getInt("quran_last_surah",0);
  if(last>0){Button cont=btn("Continue: সূরা "+Data.SURAH_BN[last-1],true);
   cont.setOnClickListener(v->{curSurah=last;show("surah",true);});hc.addView(cont);}
  // khatm plan
  int read=P.getInt("khatm_read",0);
  hc.addView(tv("খতম plan: ৬০৪ পৃষ্ঠা • পড়েছেন "+Prayer.bn(read)+" পৃষ্ঠা • রমজানে দিনে "+Prayer.bn((int)Math.ceil((604-read)/30.0))+" পৃষ্ঠা",14,GOLD,true));
  LinearLayout kr=row();
  Button minus=btn("− পৃষ্ঠা",false),plus=btn("＋ পৃষ্ঠা",false);
  minus.setOnClickListener(v->{P.edit().putInt("khatm_read",Math.max(0,P.getInt("khatm_read",0)-1)).apply();show("quran",false);});
  plus.setOnClickListener(v->{P.edit().putInt("khatm_read",Math.min(604,P.getInt("khatm_read",0)+1)).apply();show("quran",false);});
  kr.addView(minus,new LinearLayout.LayoutParams(0,-2,1));kr.addView(plus,new LinearLayout.LayoutParams(0,-2,1));
  hc.addView(kr);page.addView(hc);
  EditText search=new EditText(this);search.setHint("সূরা খুঁজুন… (নাম/নম্বর)");
  search.setTextColor(TX);search.setHintTextColor(MUT);search.setBackground(round(CARD,14,LINE));
  search.setPadding(dp(16),dp(12),dp(16),dp(12));
  LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,-2);slp.setMargins(dp(14),dp(6),dp(14),dp(6));
  search.setLayoutParams(slp);page.addView(search);
  LinearLayout listBox=col();page.addView(listBox);
  loadQuran(()->renderSurahList(listBox,""));
  search.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){if(surahs!=null)renderSurahList(listBox,s.toString());}
   public void afterTextChanged(Editable s){}});
 }
 void renderSurahList(LinearLayout box,String q){
  box.removeAllViews();q=q.trim().toLowerCase(Locale.ROOT);
  for(Surah s:surahs){
   if(!q.isEmpty()&&!(Data.SURAH_BN[s.n-1].contains(q)||s.en.toLowerCase(Locale.ROOT).contains(q)
     ||String.valueOf(s.n).equals(q)||s.ar.contains(q)))continue;
   LinearLayout cd=card();LinearLayout r=row();
   FrameLayout numF=new FrameLayout(this);
   numF.setBackground(round(dark?0xFF2C5B44:0xFFDCE6D2,23,0));
   numF.setLayoutParams(new LinearLayout.LayoutParams(dp(46),dp(46)));
   TextView num=tv(Prayer.bn(s.n),15,dark?0xFFF3EBD8:DEEP,true);num.setGravity(Gravity.CENTER);
   FrameLayout.LayoutParams nlp=new FrameLayout.LayoutParams(-2,-2);nlp.gravity=Gravity.CENTER;
   numF.addView(num,nlp);r.addView(numF);
   LinearLayout lt=col();lt.setPadding(dp(12),0,0,0);
   lt.addView(tv("সূরা "+Data.SURAH_BN[s.n-1],17,TX,true));
   lt.addView(tv(s.en+" • "+(s.type.equals("Meccan")?"মাক্কী":"মাদানী")+" • "+Prayer.bn(s.ayahs)+" আয়াত",12,MUT,false));
   r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
   TextView ar=tv(s.ar,19,GOLD,false);r.addView(ar);
   cd.addView(r);
   final int n=s.n;cd.setOnClickListener(v->{curSurah=n;show("surah",true);});
   box.addView(cd);}
  if(box.getChildCount()==0)box.addView(tv("  কিছু পাওয়া যায়নি",15,MUT,false));
 }
 int globalAyah(int surah,int ayah){int g=ayah;for(int i=0;i<surah-1;i++)g+=surahs.get(i).ayahs;return g;}
 String arabicNum(int n){String d="٠١٢٣٤٥٦٧٨٩";StringBuilder b=new StringBuilder();
  for(char c:String.valueOf(n).toCharArray())b.append(d.charAt(c-'0'));return b.toString();}
 LinearLayout surahSection(String icon,String title,String subtitle,int accent){
  LinearLayout c=card();c.setPadding(dp(20),dp(18),dp(20),dp(20));
  LinearLayout h=row();
  h.addView(iconCircle(icon,dark?0xFF1B4332:0xFFF1E8CF,accent,46));
  LinearLayout t=col();t.setPadding(dp(12),0,0,0);
  t.addView(heading(title,19,TX));t.addView(tv(subtitle,12,MUT,false));
  h.addView(t,new LinearLayout.LayoutParams(0,-2,1));
  c.addView(h);
  View div=new View(this);div.setBackgroundColor(accent);
  LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(dp(54),dp(3));
  dlp.setMargins(0,dp(13),0,dp(15));div.setLayoutParams(dlp);c.addView(div);
  return c;
 }
 void pageSurah(){
  hero("সূরা "+Data.SURAH_BN[curSurah-1],L("পুরো সূরা একসাথে • আরবি, বাংলা উচ্চারণ, অর্থ ও তরজমা","Whole surah • Arabic, pronunciation & meaning"));
  LinearLayout box=col();page.addView(box);
  LinearLayout load=card();load.addView(tv("কুরআন load হচ্ছে…",15,MUT,false));box.addView(load);
  loadQuran(()->{box.removeAllViews();Surah s=surahs.get(curSurah-1);
   P.edit().putInt("quran_last_surah",s.n).apply();
   // identity card
   LinearLayout id=card();id.setPadding(dp(22),dp(20),dp(22),dp(20));
   TextView arName=tv(s.ar,34,GOLD,false);arName.setGravity(Gravity.CENTER);
   if(ARAB!=null)arName.setTypeface(ARAB);id.addView(arName);
   TextView bnName=heading("সূরা "+Data.SURAH_BN[s.n-1],23,TX);bnName.setGravity(Gravity.CENTER);id.addView(bnName);
   TextView meta=tv(s.en+" • "+s.mean+" • "+(s.type.equals("Meccan")?"মাক্কী":"মাদানী")+" • "+Prayer.bn(s.ayahs)+" আয়াত",13,MUT,false);
   meta.setGravity(Gravity.CENTER);id.addView(meta);
   LinearLayout chips=row();chips.setGravity(Gravity.CENTER);chips.setPadding(0,dp(10),0,0);
   chips.addView(chip("সূরা "+Prayer.bn(s.n),true));
   chips.addView(chip(Prayer.bn(s.ayahs)+" আয়াত",false));
   chips.addView(chip(s.type.equals("Meccan")?"মাক্কী":"মাদানী",false));
   id.addView(chips);box.addView(id);
   // premium player
   LinearLayout pc=card();pc.setPadding(dp(20),dp(18),dp(20),dp(18));
   pc.setBackground(round(dark?0xFF0B3527:0xFFE9EFE0,28,GOLD));
   LinearLayout ph=row();ph.addView(iconCircle("play",GOLD,0xFF1C2A1A,48));
   LinearLayout pt=col();pt.setPadding(dp(12),0,0,0);
   pt.addView(heading("পুরো সূরার তিলাওয়াত",18,TX));
   audioState=tv("Mishary Rashid Alafasy • online audio",12.5f,MUT,false);pt.addView(audioState);
   ph.addView(pt,new LinearLayout.LayoutParams(0,-2,1));
   TextView live=chip("● AUDIO",true);ph.addView(live);pc.addView(ph);
   audioSeek=new SeekBar(this);audioSeek.setMax(1000);audioSeek.setProgress(0);
   audioSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
   audioSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(GOLD));
   audioSeek.setPadding(dp(6),dp(18),dp(6),dp(4));
   audioSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onProgressChanged(SeekBar sb,int pr,boolean user){
     if(user&&player!=null&&audioPrepared&&player.getDuration()>0)
      audioTime.setText(fmtMs((int)((long)player.getDuration()*pr/1000))+" / "+fmtMs(player.getDuration()));}
    public void onStartTrackingTouch(SeekBar sb){audioSeeking=true;}
    public void onStopTrackingTouch(SeekBar sb){audioSeeking=false;
     if(player!=null&&audioPrepared&&player.getDuration()>0)
      player.seekTo((int)((long)player.getDuration()*sb.getProgress()/1000));}});
   pc.addView(audioSeek);
   audioTime=tv("০:০০ / ০:০০",13,MUT,true);audioTime.setGravity(Gravity.CENTER);pc.addView(audioTime);
   LinearLayout controls=row();controls.setGravity(Gravity.CENTER);controls.setPadding(0,dp(10),0,0);
   Button back=btn("−১০ সেকেন্ড",false);back.setOnClickListener(v->seekAudio(-10000));
   Button play=btn(player!=null&&audioPrepared&&player.isPlaying()?"❚❚  Pause":"▶  Play",true);
   audioPlayIcon=play;
   play.setOnClickListener(v->toggleSurahAudio(s));
   Button fwd=btn("＋১০ সেকেন্ড",false);fwd.setOnClickListener(v->seekAudio(10000));
   controls.addView(back,new LinearLayout.LayoutParams(0,-2,1));
   controls.addView(play,new LinearLayout.LayoutParams(0,-2,1.25f));
   controls.addView(fwd,new LinearLayout.LayoutParams(0,-2,1));
   pc.addView(controls);
   LinearLayout tools=row();
   float fs=P.getFloat("quran_font",27f);
   Button fminus=btn("A−",false),fplus=btn("A＋",false);
   fminus.setOnClickListener(v->{P.edit().putFloat("quran_font",Math.max(20f,fs-2)).apply();show("surah",false,true);});
   fplus.setOnClickListener(v->{P.edit().putFloat("quran_font",Math.min(40f,fs+2)).apply();show("surah",false,true);});
   boolean fav=P.getBoolean("fav_surah_"+s.n,false);
   Button favBtn=btn(fav?"★ Favourite":"☆ Favourite",false);
   favBtn.setOnClickListener(v->{P.edit().putBoolean("fav_surah_"+s.n,!fav).apply();show("surah",false,true);});
   tools.addView(fminus,new LinearLayout.LayoutParams(0,-2,1));
   tools.addView(fplus,new LinearLayout.LayoutParams(0,-2,1));
   tools.addView(favBtn,new LinearLayout.LayoutParams(0,-2,1.4f));
   pc.addView(tools);box.addView(pc);
   // whole texts
   StringBuilder arAll=new StringBuilder(),prAll=new StringBuilder(),meAll=new StringBuilder();
   for(String[] v:s.verses){int ay=Integer.parseInt(v[0]);
    String arVerse=v[1].trim();
    if(ay==1&&s.n!=1&&s.n!=9)arVerse=arVerse.replaceFirst("^بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ\\s*","");
    arAll.append(arVerse).append(" \uFD3F").append(arabicNum(ay)).append("\uFD3E ");
    prAll.append("(").append(Prayer.bn(ay)).append(") ").append(v[2].trim()).append(" ");
    meAll.append("(").append(Prayer.bn(ay)).append(") ").append(v[3].trim()).append(" ");}
   if(s.n!=1&&s.n!=9){
    LinearLayout bis=surahSection("moon","বিসমিল্লাহ","শুরু করার আগে",GOLD);
    TextView ba=tv("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",30,GOLD,false);ba.setGravity(Gravity.CENTER);
    if(ARAB!=null)ba.setTypeface(ARAB);bis.addView(ba);
    TextView bp=tv("বিসমিল্লাহির রাহমানির রাহীম",16,ACC,true);bp.setGravity(Gravity.CENTER);bis.addView(bp);
    TextView bm=tv("পরম করুণাময়, অসীম দয়ালু মহান আল্লাহ তায়ালার নামে শুরু করছি।",15,TX,false);
    bm.setGravity(Gravity.CENTER);bis.addView(bm);box.addView(bis);}
   LinearLayout arSec=surahSection("book","আরবি","পুরো সূরা • আয়াত নম্বরসহ",GOLD);
   TextView arT=tv(arAll.toString().trim(),fs,TX,false);arT.setGravity(Gravity.RIGHT);
   arT.setTextDirection(View.TEXT_DIRECTION_RTL);arT.setLineSpacing(dp(8),1.35f);
   if(ARAB!=null)arT.setTypeface(ARAB);arSec.addView(arT);box.addView(arSec);
   LinearLayout prSec=surahSection("dua","বাংলা উচ্চারণ","পুরো সূরা • আয়াত নম্বরসহ",ACC);
   TextView prT=tv(prAll.toString().trim(),17,ACC,false);prT.setLineSpacing(dp(5),1.3f);prSec.addView(prT);box.addView(prSec);
   LinearLayout meSec=surahSection("star","বাংলা অর্থ ও তরজমা","পুরো সূরা • আয়াত নম্বরসহ",SAGE);
   TextView meT=tv(meAll.toString().trim(),17,TX,false);meT.setLineSpacing(dp(5),1.3f);meSec.addView(meT);
   Button shareAll=btn("পুরো সূরা share করুন",false);
   shareAll.setOnClickListener(vv->shareText("সূরা "+Data.SURAH_BN[s.n-1]+"\n\nআরবি:\n"+arAll
    +"\n\nবাংলা উচ্চারণ:\n"+prAll+"\n\nবাংলা অর্থ ও তরজমা:\n"+meAll+"\n— My Ramadan"));
   meSec.addView(shareAll);box.addView(meSec);
   LinearLayout nav=row();nav.setPadding(dp(14),dp(8),dp(14),dp(8));
   if(s.n>1){Button prev=btn("← আগের সূরা",false);
    prev.setOnClickListener(v->{stopAudio();curSurah=s.n-1;show("surah",false);});
    nav.addView(prev,new LinearLayout.LayoutParams(0,-2,1));}
   if(s.n<114){Button next=btn("পরের সূরা →",true);
    next.setOnClickListener(v->{stopAudio();curSurah=s.n+1;show("surah",false);});
    nav.addView(next,new LinearLayout.LayoutParams(0,-2,1));}
   box.addView(nav);
   startAudioTicker();
  });
 }
 String fmtMs(int ms){int sec=Math.max(0,ms/1000);return Prayer.bn(sec/60)+":"+Prayer.bn2(sec%60);}
 void seekAudio(int delta){if(player!=null&&audioPrepared){
  int d=player.getDuration();player.seekTo(Math.max(0,Math.min(d,player.getCurrentPosition()+delta)));}}
 void toggleSurahAudio(Surah s){
  if(player!=null&&!audioPrepared){toast("Audio load হচ্ছে…");return;}
  if(player!=null&&audioPrepared){
   if(player.isPlaying()){player.pause();setAudioUi("▶  Play","Pause করা আছে");}
   else{player.start();setAudioUi("❚❚  Pause","তিলাওয়াত চলছে…");}
   return;}
  playUrl("https://cdn.islamic.network/quran/audio-surah/128/ar.alafasy/"+s.n+".mp3","সূরা "+Data.SURAH_BN[s.n-1]);
 }
 void setAudioUi(String btn,String state){
  if(audioPlayIcon instanceof Button)((Button)audioPlayIcon).setText(btn);
  if(audioState!=null)audioState.setText(state);}
 void startAudioTicker(){
  if(audioTicker!=null)H.removeCallbacks(audioTicker);
  audioTicker=new Runnable(){public void run(){
   if(player!=null&&audioPrepared&&audioSeek!=null&&!audioSeeking){
    int d=player.getDuration(),pos=player.getCurrentPosition();
    if(d>0){audioSeek.setProgress((int)((long)pos*1000/d));
     if(audioTime!=null)audioTime.setText(fmtMs(pos)+" / "+fmtMs(d));}}
   if(screen.equals("surah"))H.postDelayed(this,500);}};
  H.post(audioTicker);}
 // ---------- AUDIO ----------
 void playUrl(String url,String label){
  stopAudio();audioLabel=label;audioPrepared=false;
  setAudioUi("…  Load হচ্ছে","Online audio load হচ্ছে…");
  try{player=new MediaPlayer();player.setAudioAttributes(new AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
   player.setDataSource(url);
   player.setOnPreparedListener(mp->{audioPrepared=true;mp.start();
    setAudioUi("❚❚  Pause","তিলাওয়াত চলছে…");startAudioTicker();});
   player.setOnCompletionListener(mp->{setAudioUi("▶  আবার শুনুন","তিলাওয়াত শেষ");
    if(audioSeek!=null)audioSeek.setProgress(1000);});
   player.setOnErrorListener((mp,w,e)->{audioPrepared=false;
    setAudioUi("▶  Play","Audio চলেনি — internet check করুন");
    toast("Audio চলেনি — internet check করুন");return true;});
   player.prepareAsync();
  }catch(Exception e){setAudioUi("▶  Play","Audio চলেনি — internet check করুন");
   toast("Audio চলেনি — internet check করুন");}
 }
 void stopAudio(){if(audioTicker!=null)H.removeCallbacks(audioTicker);
  if(player!=null){try{player.stop();}catch(Exception e){}
   try{player.release();}catch(Exception e){}player=null;}
  audioPrepared=false;
  if(tts!=null)tts.stop();}
 void speakArabic(String text){
  if(ttsReady){tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,"dua");toast("দোয়া শোনানো হচ্ছে…");}
  else toast("এই phone-এ আরবি voice নেই — উচ্চারণ পড়ে নিন");
 }
 // ---------- DUA ----------
 void pageDua(){
  hero(L("দোয়া ও যিকির","Dua & Dhikr"),"আরবি + বাংলা উচ্চারণ + অর্থ + সূত্র • ▶ চাপলে শোনা যাবে");
  LinkedHashSet<String> cats=new LinkedHashSet<>();
  for(String d:Data.DUAS)cats.add(d.split("\\|")[0]);
  String sel=P.getString("dua_cat","সব");
  HorizontalScrollView hs=new HorizontalScrollView(this);LinearLayout inner=row();
  inner.setPadding(dp(10),dp(4),dp(10),dp(4));
  for(String cat:prepend("সব",cats)){TextView ch=chip(cat,cat.equals(sel));
   ch.setOnClickListener(v->{P.edit().putString("dua_cat",cat).apply();show("dua",false);});inner.addView(ch);}
  hs.addView(inner);page.addView(hs);
  for(String ds:Data.DUAS){String[] d=ds.split("\\|");
   if(!sel.equals("সব")&&!d[0].equals(sel))continue;
   LinearLayout cd=card();
   LinearLayout r=row();
   r.addView(heading(d[1],17.5f,TX),new LinearLayout.LayoutParams(0,-2,1));
   r.addView(chip(d[0],false));
   LinearLayout play=iconBtn("play","শুনুন",false,v->speakArabic(d[2]));r.addView(play);
   LinearLayout sh=iconBtn("share","",false,v->shareText(d[1]+"\n"+d[2]+"\n"+d[3]+"\n"+d[4]+"\nসূত্র: "+d[5]+" (My Ramadan)"));
   r.addView(sh);cd.addView(r);
   TextView ar=tv(d[2],25,GOLD,false);ar.setGravity(Gravity.RIGHT);if(ARAB!=null)ar.setTypeface(ARAB);cd.addView(ar);
   cd.addView(tv("উচ্চারণ: "+d[3],15,ACC,false));
   cd.addView(tv("অর্থ: "+d[4],15,TX,false));
   cd.addView(tv("সূত্র: "+d[5],12,MUT,false));
   page.addView(cd);}
 }
 List<String> prepend(String first,Collection<String> rest){List<String> l=new ArrayList<>();
  l.add(first);l.addAll(rest);return l;}
 // ---------- QIBLA ----------
 void pageQibla(){
  hero(L("কিবলা","Qibla"),L("কাবা শরিফের দিক ও দূরত্ব","Direction & distance to the Kaaba"));
  LinearLayout c=card();
  c.addView(tv(locName()+" থেকে কাবা শরিফের দিক • দূরত্ব প্রায় "+Prayer.bn(String.format(Locale.US,"%,.0f",Prayer.distKm(lat(),lng())))+" কিমি",14,MUT,false));
  View comp=new View(this){
   protected void onMeasure(int w,int h){setMeasuredDimension(dp(280),dp(280));}
   protected void onDraw(Canvas cv){float cx=getWidth()/2f,cy=getHeight()/2f,r=dp(125);
    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(CARD2);cv.drawCircle(cx,cy,r,p);
    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setColor(LINE);cv.drawCircle(cx,cy,r,p);
    p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(16));
    String[] dirs={"উ","পূ","দ","প"};
    for(int i=0;i<4;i++){double a=Math.toRadians(i*90-azimuth);
     p.setColor(i==0?GOLD:MUT);
     cv.drawText(dirs[i],cx+(float)((r-dp(20))*Math.sin(a)),cy-(float)((r-dp(20))*Math.cos(a))+dp(6),p);}
    double q=Math.toRadians(Prayer.qibla(lat(),lng())-azimuth);
    float ex=cx+(float)((r-dp(38))*Math.sin(q)),ey=cy-(float)((r-dp(38))*Math.cos(q));
    p.setColor(GOLD);p.setStrokeWidth(dp(5));p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
    cv.drawLine(cx,cy,ex,ey,p);
    p.setStyle(Paint.Style.FILL);cv.drawCircle(ex,ey,dp(17),p);
    p.setColor(0xFF062E26);p.setTextSize(dp(15));cv.drawText("কাবা",ex,ey+dp(5),p);
    p.setColor(TX);cv.drawCircle(cx,cy,dp(6),p);}};
  LinearLayout rw=row();rw.setGravity(Gravity.CENTER);rw.addView(comp);c.addView(rw);
  compassView=comp;
  compassTxt=tv(compassText(),17,GOLD,true);compassTxt.setGravity(Gravity.CENTER);c.addView(compassTxt);
  c.addView(tv("Phone সমতল ধরে আস্তে ঘুরান। সোনালি তীর কাবার দিকে। কাছের মসজিদ খুঁজতে map ব্যবহার করুন।",13,MUT,false));
  Button map=btn("কাছের মসজিদ (Map)",true);
  map.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,
    Uri.parse("geo:"+lat()+","+lng()+"?q=mosque")));}catch(Exception e){toast("Map app নেই");}});
  c.addView(map);page.addView(c);
 }
 LinearLayout premiumCard(int bg,int stroke){
  LinearLayout c=card();c.setBackground(round(bg,28,stroke));c.setElevation(dp(5));
  c.setPadding(dp(20),dp(19),dp(20),dp(19));return c;}
 LinearLayout statTile(String icon,String value,String label,String sub){
  LinearLayout c=col();c.setBackground(round(CARD,24,LINE));c.setElevation(dp(3));
  c.setPadding(dp(16),dp(15),dp(16),dp(15));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
  lp.setMargins(dp(5),dp(5),dp(5),dp(5));c.setLayoutParams(lp);
  c.addView(iconCircle(icon,dark?0xFF1B4332:0xFFF1E8CF,GOLD,44));
  TextView v=heading(value,24,TX);v.setPadding(0,dp(9),0,0);c.addView(v);
  c.addView(tv(label,14,TX,true));c.addView(tv(sub,11.5f,MUT,false));return c;}
 LinearLayout settingRow(String icon,String title,String sub,View right,View.OnClickListener cl){
  LinearLayout r=row();r.setPadding(dp(4),dp(12),dp(4),dp(12));
  r.addView(iconCircle(icon,dark?0xFF1B4332:0xFFF1E8CF,GOLD,46));
  LinearLayout t=col();t.setPadding(dp(12),0,dp(8),0);
  t.addView(tv(title,16,TX,true));
  if(sub!=null&&!sub.isEmpty())t.addView(tv(sub,12,MUT,false));
  r.addView(t,new LinearLayout.LayoutParams(0,-2,1));
  if(right!=null)r.addView(right);else r.addView(tv("›",22,MUT,false));
  if(cl!=null)r.setOnClickListener(cl);return r;}
 void addDivider(LinearLayout c){View d=new View(this);d.setBackgroundColor(LINE);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));
  lp.setMargins(dp(58),0,0,0);d.setLayoutParams(lp);c.addView(d);}
 Switch premiumSwitch(String key,boolean def){
  Switch sw=new Switch(this);sw.setChecked(P.getBoolean(key,def));
  sw.setThumbTintList(android.content.res.ColorStateList.valueOf(GOLD));
  sw.setTrackTintList(android.content.res.ColorStateList.valueOf(SAGE));
  sw.setOnCheckedChangeListener((v,ch)->{P.edit().putBoolean(key,ch).apply();scheduleAll(this);});
  return sw;}
 // ---------- PROFILE ----------
 void pageProfile(){
  hero(L("প্রোফাইল","Profile"),L("আপনার ইবাদতের সুন্দর হিসাব","Your worship journey"));
  String name=P.getString("profile_name","");
  int kept=0,kaza=0;for(int i=1;i<=30;i++){String st=P.getString("fast_"+i,"");
   if(st.equals("kept"))kept++;if(st.equals("kaza"))kaza++;}
  int khatm=P.getInt("khatm_read",0);
  // member identity card
  FrameLayout mf=new FrameLayout(this);
  LinearLayout.LayoutParams mlp=new LinearLayout.LayoutParams(-1,-2);
  mlp.setMargins(dp(16),dp(7),dp(16),dp(7));mf.setLayoutParams(mlp);
  GradientDrawable mg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   dark?new int[]{0xFF14532D,0xFF0B3527,0xFF6B5518}:new int[]{0xFF1E4636,0xFF33523F,0xFFB08A2E});
  mg.setCornerRadius(dp(30));mg.setStroke(dp(1),GOLD);mf.setBackground(mg);mf.setElevation(dp(7));
  mf.setClipToOutline(true);
  mf.addView(new PatternView(),new FrameLayout.LayoutParams(-1,-1));
  LinearLayout mc=col();mc.setPadding(dp(22),dp(21),dp(22),dp(21));
  LinearLayout top=row();
  ImageView im=new ImageView(this);
  String photo=P.getString("profile_photo","");
  if(!photo.isEmpty()){try{im.setImageURI(Uri.parse(photo));}catch(Exception e){im.setImageResource(R.mipmap.ic_launcher);}}
  else im.setImageResource(R.mipmap.ic_launcher);
  im.setLayoutParams(new LinearLayout.LayoutParams(dp(82),dp(82)));
  im.setScaleType(ImageView.ScaleType.CENTER_CROP);
  im.setBackground(round(0xFF123B2C,41,GOLD));im.setClipToOutline(true);
  top.addView(im);
  LinearLayout lt=col();lt.setPadding(dp(15),0,0,0);
  lt.addView(tv("MY RAMADAN MEMBER",10.5f,0xFFE8CF8A,true));
  lt.addView(heading(name.isEmpty()?"আপনার নাম":name,25,0xFFF3EBD8));
  lt.addView(tv(locName()+" • "+Prayer.banglaDate(Calendar.getInstance()),12.5f,0xFFD8E4D2,false));
  top.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
  top.addView(new CrescentView(),new LinearLayout.LayoutParams(dp(44),dp(44)));
  mc.addView(top);
  addGap(mc,16);
  LinearLayout prog=row();
  prog.addView(tv("রমজান অগ্রগতি",13,0xFFD8E4D2,true),new LinearLayout.LayoutParams(0,-2,1));
  prog.addView(tv(Prayer.bn(kept)+"/৩০ রোজা",13,0xFFE8CF8A,true));mc.addView(prog);
  ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  pb.setMax(30);pb.setProgress(kept);
  pb.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
  pb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF24473A));
  mc.addView(pb);
  Button edit=btn("Profile Edit",true);edit.setOnClickListener(v->editProfile());mc.addView(edit);
  mf.addView(mc);page.addView(mf);
  // stats grid
  LinearLayout g1=row();g1.setPadding(dp(11),0,dp(11),0);
  g1.addView(statTile("moon",Prayer.bn(kept),"রোজা রেখেছেন","কাজা বাকি "+Prayer.bn(kaza)));
  g1.addView(statTile("book",Prayer.bn(khatm),"খতম পৃষ্ঠা","৬০৪ পৃষ্ঠার মধ্যে"));
  page.addView(g1);
  String today=new SimpleDateFormat("yyyyMMdd",Locale.US).format(Calendar.getInstance().getTime());
  int amalDone=0;String[] amal={"রোজা","ফজর","যোহর","আসর","মাগরিব","এশা","তারাবি","কুরআন তিলাওয়াত","সকালের যিকির","সন্ধ্যার যিকির","দান-সদকা","দরুদ শরিফ"};
  for(String a:amal)if(P.getBoolean("amal_"+today+"_"+a,false))amalDone++;
  LinearLayout g2=row();g2.setPadding(dp(11),0,dp(11),0);
  g2.addView(statTile("check",Prayer.bn(amalDone)+"/"+Prayer.bn(amal.length),"আজকের আমল","আজ সম্পন্ন"));
  int last=P.getInt("quran_last_surah",0);
  g2.addView(statTile("star",last>0?Prayer.bn(last):"—","শেষ সূরা",last>0?Data.SURAH_BN[last-1]:"এখনো শুরু হয়নি"));
  page.addView(g2);
  // journey actions
  LinearLayout qc=premiumCard(CARD,LINE);qc.addView(heading("আমার ইবাদত",19,TX));
  qc.addView(tv("এক tap-এ প্রতিদিনের কাজে যান",12.5f,MUT,false));
  LinearLayout g=row();g.setPadding(0,dp(8),0,0);
  g.addView(quick("beads","আমল","ibadah"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("book","কুরআন","quran"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("dua","দোয়া","dua"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("compass","কিবলা","qibla"),new LinearLayout.LayoutParams(0,-2,1));
  qc.addView(g);page.addView(qc);
  LinearLayout menu=premiumCard(CARD,LINE);
  menu.addView(settingRow("pin","Location",locName()+" অনুযায়ী সব সময়",null,v->show("location",true)));
  addDivider(menu);
  menu.addView(settingRow("gear","সেটিংস","Theme, ভাষা, আযান ও backup",null,v->show("settings",true)));
  addDivider(menu);
  menu.addView(settingRow("heart","Privacy","আপনার তথ্য কীভাবে থাকে",null,v->show("privacy",true)));
  addDivider(menu);
  menu.addView(settingRow("star","সব Feature","My Ramadan-এর সব সুবিধা",null,v->show("features",true)));
  addDivider(menu);
  menu.addView(settingRow("person","Developer Info","Md. Mashrafe Fardoush ও বাকি app",null,v->show("developer",true)));
  page.addView(menu);
 }
 void editProfile(){
  LinearLayout l=col();l.setPadding(dp(20),dp(10),dp(20),0);
  EditText name=new EditText(this);name.setHint("আপনার নাম");
  name.setText(P.getString("profile_name",""));l.addView(name);
  Button photo=btn("Gallery থেকে ছবি",false);
  photo.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
   i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);
   i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
   startActivityForResult(i,42);});
  l.addView(photo);
  new AlertDialog.Builder(this).setTitle("Profile Edit").setView(l)
   .setPositiveButton("Save",(d,w)->{P.edit().putString("profile_name",name.getText().toString().trim()).apply();
    show("profile",false);toast("Save হয়েছে ✓");})
   .setNegativeButton("Cancel",null).show();
 }
 @Override public void onRequestPermissionsResult(int req,String[] perms,int[] res){
  super.onRequestPermissionsResult(req,perms,res);
  if(req==6){if(res.length>0&&res[0]==PackageManager.PERMISSION_GRANTED)useGps();
   else toast("Location permission দেওয়া হয়নি");}}
 @Override protected void onActivityResult(int req,int res,Intent data){
  super.onActivityResult(req,res,data);
  if(res!=RESULT_OK||data==null||data.getData()==null)return;
  Uri u=data.getData();
  if(req==42){try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){}
   P.edit().putString("profile_photo",u.toString()).apply();show("profile",false);}
  else if(req==43){exportBackup(u);}
  else if(req==44){importBackup(u);}
 }
 void menuCard(String[][] items){
  LinearLayout c=card();
  for(String[] it:items){LinearLayout r=row();r.setPadding(dp(2),dp(9),dp(2),dp(9));
   r.addView(iconCircle(it[0],CARD2,ACC,44));
   r.addView(tv("   "+it[1],16,TX,false),new LinearLayout.LayoutParams(0,-2,1));
   r.addView(tv("›",20,MUT,false));
   r.setOnClickListener(v->show(it[2],true));c.addView(r);}
  page.addView(c);
 }
 // ---------- SETTINGS ----------
 void pageSettings(){
  hero(L("সেটিংস","Settings"),L("আপনার মতো করে সাজান","Make it yours"));
  // appearance preview segmented
  LinearLayout c=premiumCard(CARD,LINE);
  c.addView(settingHead("star","Appearance / Theme"));
  LinearLayout previews=row();
  String theme=P.getString("theme","dark");
  String[][] themes={{"dark","Dark","0xFF06231B","0xFFF3EBD8"},{"light","Light","0xFFF6F1E6","0xFF17352B"},{"system","System","0xFF7A9B7E","0xFFFFFFFF"}};
  for(String[] o:themes){
   LinearLayout tile=col();tile.setGravity(Gravity.CENTER);
   boolean sel=o[0].equals(theme);
   tile.setBackground(round(sel?CARD2:BG,22,sel?GOLD:LINE));tile.setPadding(dp(10),dp(12),dp(10),dp(11));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
   lp.setMargins(dp(4),dp(4),dp(4),dp(4));tile.setLayoutParams(lp);
   FrameLayout swatch=new FrameLayout(this);
   swatch.setBackground(round((int)Long.parseLong(o[2].substring(2),16),16,GOLD));
   swatch.setLayoutParams(new LinearLayout.LayoutParams(dp(58),dp(42)));
   Icon mi=new Icon("moon",(int)Long.parseLong(o[3].substring(2),16));
   FrameLayout.LayoutParams ilp=new FrameLayout.LayoutParams(dp(24),dp(24));ilp.gravity=Gravity.CENTER;
   swatch.addView(mi,ilp);tile.addView(swatch);
   TextView lab=tv((sel?"✓ ":"")+o[1],14,sel?GOLD:TX,true);lab.setGravity(Gravity.CENTER);tile.addView(lab);
   tile.setOnClickListener(v->{P.edit().putString("theme",o[0]).apply();applyTheme();
    root.setBackgroundColor(BG);show("settings",false,true);});
   previews.addView(tile);}
  c.addView(previews);
  c.addView(settingHead("book","ভাষা / Language"));
  LinearLayout lr2=row();
  for(String[] o:new String[][]{{"bn","বাংলা"},{"en","English"}}){
   TextView ch=chip(o[1],o[0].equals(P.getString("lang","bn")));ch.setGravity(Gravity.CENTER);
   ch.setOnClickListener(v->{P.edit().putString("lang",o[0]).apply();show("settings",false,true);});
   lr2.addView(ch,new LinearLayout.LayoutParams(0,-2,1));}
  c.addView(lr2);page.addView(c);
  // location & reminders
  LinearLayout cL=premiumCard(CARD,LINE);
  cL.addView(settingHead("pin","Location ও Reminder"));
  cL.addView(settingRow("pin",locName(),"সেহরি, ইফতার ও নামাজ এই জায়গা অনুযায়ী",null,v->show("location",true)));
  addDivider(cL);
  cL.addView(settingRow("bell","ফজরের আযান","ফজরের সময় notification",premiumSwitch("azan_fajr",true),null));
  addDivider(cL);
  cL.addView(settingRow("mosque","সব নামাজ","প্রতিটি ওয়াক্তে notification",premiumSwitch("azan_all",true),null));
  addDivider(cL);
  cL.addView(settingRow("moon","সেহরি reminder","সেহরি শেষের ৩০ মিনিট আগে",premiumSwitch("rem_sehri",true),null));
  addDivider(cL);
  cL.addView(settingRow("sunset","ইফতার reminder","ইফতারের ১০ মিনিট আগে",premiumSwitch("rem_iftar",true),null));
  page.addView(cL);
  // time adjustment
  LinearLayout ct=premiumCard(CARD,LINE);
  ct.addView(settingHead("calendar","সময় ঠিক করা"));
  ct.addView(tv("নিজের মসজিদের সঙ্গে মেলাতে ±৩০ মিনিট পর্যন্ত বদলান। Karachi পদ্ধতি, হানাফি আসর।",12.5f,MUT,false));
  for(String[] o:new String[][]{{"sehri","সেহরি শেষ"},{"iftar","ইফতার"}}){
   LinearLayout r=row();r.setPadding(dp(2),dp(10),dp(2),dp(6));
   r.addView(tv(o[1],15.5f,TX,true),new LinearLayout.LayoutParams(0,-2,1));
   Button m=btn("−",false),pp=btn("＋",false);
   TextView val=tv(Prayer.bn(P.getInt("off_"+o[0],0))+" মিনিট",15,GOLD,true);
   val.setGravity(Gravity.CENTER);val.setMinWidth(dp(86));
   m.setOnClickListener(v->{P.edit().putInt("off_"+o[0],Math.max(-30,P.getInt("off_"+o[0],0)-1)).apply();scheduleAll(this);show("settings",false,true);});
   pp.setOnClickListener(v->{P.edit().putInt("off_"+o[0],Math.min(30,P.getInt("off_"+o[0],0)+1)).apply();scheduleAll(this);show("settings",false,true);});
   r.addView(m);r.addView(val);r.addView(pp);ct.addView(r);}
  page.addView(ct);
  // backup/update
  LinearLayout c2=premiumCard(CARD,LINE);
  c2.addView(settingHead("chart","Backup ও Update"));
  c2.addView(settingRow("share","Backup Export","সব হিসাব file-এ save করুন",null,v->{
   Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");
   i.putExtra(Intent.EXTRA_TITLE,"my-ramadan-backup.json");startActivityForResult(i,43);}));
  addDivider(c2);
  c2.addView(settingRow("back","Backup Import","আগের backup ফিরিয়ে আনুন",null,v->{
   Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");startActivityForResult(i,44);}));
  addDivider(c2);
  c2.addView(settingRow("star","Update Check","My Ramadan v3.1",null,v->checkUpdate(true)));
  page.addView(c2);
  // more
  LinearLayout menu=premiumCard(CARD,LINE);
  menu.addView(settingRow("search","খুঁজুন / Search","সূরা, দোয়া ও feature",null,v->show("search",true)));
  addDivider(menu);
  menu.addView(settingRow("heart","Privacy","আপনার তথ্য শুধু আপনার ফোনে",null,v->show("privacy",true)));
  addDivider(menu);
  menu.addView(settingRow("star","সব Feature","সব সুবিধা এক জায়গায়",null,v->show("features",true)));
  addDivider(menu);
  menu.addView(settingRow("person","Developer Info","Developer ও বাকি app",null,v->show("developer",true)));
  addDivider(menu);
  menu.addView(settingRow("dua","Bug Report","Email-এ সমস্যা জানান",null,v->{
   Intent i=new Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:whyitworks.science@gmail.com?subject=My%20Ramadan%20Bug%20Report"));
   try{startActivity(i);}catch(Exception e){toast("Email app নেই");}}));
  page.addView(menu);
 }
 void pagePrivacy(){
  hero(L("Privacy","Privacy"),L("আপনার তথ্য, আপনার নিয়ন্ত্রণে","Your data, under your control"));
  LinearLayout heroC=premiumCard(dark?0xFF0B3527:0xFFE9EFE0,GOLD);
  LinearLayout hr=row();hr.addView(iconCircle("heart",GOLD,0xFF1C2A1A,56));
  LinearLayout ht=col();ht.setPadding(dp(14),0,0,0);
  ht.addView(heading("কোনো account লাগে না",20,TX));
  ht.addView(tv("নাম, ছবি, রোজা, নামাজ ও আমলের হিসাব শুধু এই ফোনেই থাকে ইনশাআল্লাহ।",13.5f,MUT,false));
  hr.addView(ht,new LinearLayout.LayoutParams(0,-2,1));heroC.addView(hr);page.addView(heroC);
  String[][] items={
   {"person","Profile তথ্য","নাম ও Gallery ছবি শুধু আপনার ফোনে save হয়; কোথাও পাঠানো হয় না।"},
   {"pin","Location","GPS বা বেছে নেওয়া জেলা শুধু সেহরি, ইফতার ও নামাজের সময় হিসাবের জন্য।"},
   {"book","কুরআন audio","তিলাওয়াত শুনলে online audio load হয়; না শুনলে internet লাগে না।"},
   {"bell","Notification","আযান ও reminder আপনার ফোনেই তৈরি হয়।"},
   {"chart","Backup","Export করলে file আপনার বেছে নেওয়া জায়গায় যায়; Import-এ সেই file থেকেই ফেরে।"},
   {"star","Update","নতুন version আছে কিনা GitHub-এ check হয়; Update Now চাপলেই download হয়।"}};
  LinearLayout c=premiumCard(CARD,LINE);
  for(int i=0;i<items.length;i++){
   c.addView(settingRow(items[i][0],items[i][1],items[i][2],null,null));
   if(i<items.length-1)addDivider(c);}
  page.addView(c);
  LinearLayout note=premiumCard(CARD2,LINE);
  note.addView(heading("আপনি চাইলে মুছতে পারবেন",17,TX));
  note.addView(tv("App uninstall করলে ফোনের সব হিসাব মুছে যাবে। Backup file রাখলে পরে আবার ফিরিয়ে আনা যাবে।",13.5f,MUT,false));
  Button settings=btn("সেটিংসে ফিরুন",true);
  settings.setOnClickListener(v->show("settings",true));note.addView(settings);
  page.addView(note);
 }
 LinearLayout settingHead(String icon,String title){
  LinearLayout r=row();r.setPadding(0,dp(12),0,dp(8));
  r.addView(iconCircle(icon,CARD2,GOLD,40));
  r.addView(heading("   "+title,17.5f,TX),new LinearLayout.LayoutParams(0,-2,1));
  return r;}
 void exportBackup(Uri u){try{JSONObject o=new JSONObject();
   for(Map.Entry<String,?> e:P.getAll().entrySet()){JSONObject v=new JSONObject();
    v.put("t",e.getValue() instanceof Boolean?"b":e.getValue() instanceof Integer?"i":e.getValue() instanceof Float?"f":"s");
    v.put("v",String.valueOf(e.getValue()));o.put(e.getKey(),v);}
   OutputStream os=getContentResolver().openOutputStream(u);
   os.write(o.toString().getBytes("UTF-8"));os.close();toast("Backup save হয়েছে ✓");
  }catch(Exception e){toast("Backup হয়নি");}}
 void importBackup(Uri u){try{InputStream is=getContentResolver().openInputStream(u);
   ByteArrayOutputStream bo=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
   while((n=is.read(buf))>0)bo.write(buf,0,n);is.close();
   JSONObject o=new JSONObject(bo.toString("UTF-8"));SharedPreferences.Editor ed=P.edit();
   Iterator<String> it=o.keys();while(it.hasNext()){String k=it.next();
    Object raw=o.opt(k);
    if(raw instanceof JSONObject){JSONObject v=(JSONObject)raw;String t=v.optString("t","s"),val=v.optString("v","");
     if(t.equals("b"))ed.putBoolean(k,Boolean.parseBoolean(val));
     else if(t.equals("i")){try{ed.putInt(k,Integer.parseInt(val));}catch(Exception e){}}
     else if(t.equals("f")){try{ed.putFloat(k,Float.parseFloat(val));}catch(Exception e){}}
     else ed.putString(k,val);}
    else ed.putString(k,o.optString(k));}
   try{double la=Double.parseDouble(o.optString("lat","23.8103"));
    if(la<-90||la>90)ed.putString("lat","23.8103");}catch(Exception e){ed.putString("lat","23.8103");}
   try{double ln=Double.parseDouble(o.optString("lng","90.4125"));
    if(ln<-180||ln>180)ed.putString("lng","90.4125");}catch(Exception e){ed.putString("lng","90.4125");}
   ed.apply();
   int ls=P.getInt("quran_last_surah",0);if(ls<0||ls>114)P.edit().putInt("quran_last_surah",0).apply();
   applyTheme();show("settings",false);toast("Backup restore হয়েছে ✓");
  }catch(Exception e){toast("Backup পড়া যায়নি");}}
 // ---------- LOCATION ----------
 void pageLocation(){
  hero(L("Location","Location"),"সেহরি, ইফতার, নামাজ, সূর্যোদয়, সূর্যাস্ত — সব এই জায়গা অনুযায়ী বদলাবে ইনশাআল্লাহ");
  LinearLayout hc=card();
  Button gps=btn("◎ GPS দিয়ে আমার location",true);
  gps.setOnClickListener(v->useGps());hc.addView(gps);page.addView(hc);
  EditText search=new EditText(this);search.setHint("জেলা খুঁজুন…");
  search.setTextColor(TX);search.setHintTextColor(MUT);search.setBackground(round(CARD,14,LINE));
  search.setPadding(dp(16),dp(12),dp(16),dp(12));
  LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,-2);slp.setMargins(dp(14),dp(6),dp(14),dp(6));
  search.setLayoutParams(slp);page.addView(search);
  LinearLayout box=col();page.addView(box);
  Runnable render=()->{box.removeAllViews();String q=search.getText().toString().trim();
   for(String s:Data.PLACES){String[] p=s.split("\\|");
    if(!q.isEmpty()&&!p[0].contains(q))continue;
    LinearLayout cd=card();LinearLayout r=row();r.addView(new Icon("pin",ACC));
    r.addView(tv("  "+p[0],16,TX,p[0].equals(locName())),new LinearLayout.LayoutParams(0,-2,1));
    if(p[0].equals(locName()))r.addView(new Icon("check",GOLD));
    cd.addView(r);
    cd.setOnClickListener(v->{P.edit().putString("loc",p[0]).putString("lat",p[1]).putString("lng",p[2]).apply();
     scheduleAll(this);toast(p[0]+" set হয়েছে ✓");show("home",false);});
    box.addView(cd);}};
  render.run();
  search.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){render.run();}
   public void afterTextChanged(Editable s){}});
 }
 void useGps(){
  if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
   requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION},6);return;}
  LocationManager lm=(LocationManager)getSystemService(LOCATION_SERVICE);
  toast("GPS location নেওয়া হচ্ছে…");
  try{lm.requestSingleUpdate(LocationManager.GPS_PROVIDER,new LocationListener(){
   public void onLocationChanged(Location loc){
    P.edit().putString("loc","আমার location").putString("lat",String.valueOf(loc.getLatitude()))
     .putString("lng",String.valueOf(loc.getLongitude())).apply();
    scheduleAll(MainActivity.this);toast("GPS location set ✓");show("home",false);}
   public void onStatusChanged(String p,int s,Bundle b){}
   public void onProviderEnabled(String p){}
   public void onProviderDisabled(String p){toast("GPS বন্ধ আছে");}
  },Looper.getMainLooper());
  }catch(Exception e){toast("GPS পাওয়া যায়নি");}
 }
 // ---------- SEARCH / FEATURES / DEVELOPER ----------
 void pageSearch(){
  hero(L("খুঁজুন","Search"),L("সূরা, দোয়া ও feature খুঁজুন","Find surahs, duas & features"));
  LinearLayout hc=card();
  EditText q=new EditText(this);q.setHint("সূরা, দোয়া, feature…");
  q.setTextColor(TX);q.setHintTextColor(MUT);q.setBackground(round(CARD2,12,LINE));
  q.setPadding(dp(14),dp(12),dp(14),dp(12));hc.addView(q);page.addView(hc);
  LinearLayout box=col();page.addView(box);
  q.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){
    box.removeAllViews();String query=s.toString().trim();if(query.isEmpty())return;
    for(int i=0;i<114;i++)if(Data.SURAH_BN[i].contains(query)||String.valueOf(i+1).equals(query)){
     LinearLayout cd=card();cd.addView(tv("সূরা "+Data.SURAH_BN[i]+" ("+Prayer.bn(i+1)+")",16,TX,true));
     final int n=i+1;cd.setOnClickListener(v->{curSurah=n;show("surah",true);});box.addView(cd);}
    for(String ds:Data.DUAS){String[] d=ds.split("\\|");
     if(d[1].contains(query)||d[0].contains(query)||d[3].contains(query)||d[4].contains(query)){
      LinearLayout cd=card();cd.addView(tv(d[1]+" — "+d[0],16,TX,true));
      cd.addView(tv(d[3],13,ACC,false));
      cd.setOnClickListener(v->{P.edit().putString("dua_cat",d[0]).apply();show("dua",true);});
      box.addView(cd);}}
    if(box.getChildCount()==0)box.addView(tv("  কিছু পাওয়া যায়নি",15,MUT,false));}
   public void afterTextChanged(Editable s){}});
 }
 void pageFeatures(){
  hero(L("সব Feature","All Features"),"My Ramadan-এর সব সুবিধা এক জায়গায়");
  LinearLayout c=card();
  String[] f={"সেহরি-ইফতার countdown (ইফতারের পর সেহরির বাকি সময়)","৫ ওয়াক্ত নামাজ + সূর্যোদয়/সূর্যাস্ত",
   "Location অনুযায়ী সব সময় (৬৪ জেলা + GPS)","বাংলা, হিজরি ও ইংরেজি তারিখ",
   "৩০ দিনের রমজান ক্যালেন্ডার","আমল checklist ও নামাজ/রোজা tracker","কাজা রোজার হিসাব",
   "পুরো সূরা একসাথে: আরবি + বাংলা উচ্চারণ + অর্থ ও তরজমা","Online পুরো সূরার তিলাওয়াত",
   "খতম plan ও Continue","বিভিন্ন category-র দোয়া: আরবি + উচ্চারণ + অর্থ + সূত্র, শোনা যাবে",
   "ডিজিটাল তাসবিহ","মহান আল্লাহ তায়ালার ৯৯ নাম অর্থসহ","কিবলা কম্পাস ও কাছের মসজিদ",
   "যাকাত ও ফিতরা হিসাব","আযান/sehri/iftar reminder","Dark / Light / System mode",
   "Backup Export/Import","Update popup ও app-এর ভিতরে download/install","Developer Info ও বাকি app"};
  for(int i=0;i<f.length;i++){LinearLayout r=row();r.setPadding(dp(2),dp(7),dp(2),dp(7));
   r.addView(new Icon("check",ACC));
   r.addView(tv("  "+Prayer.bn(i+1)+". "+f[i],15,TX,false),new LinearLayout.LayoutParams(0,-2,1));
   c.addView(r);}
  page.addView(c);
 }
 void pageDeveloper(){
  LinearLayout c=card();
  LinearLayout r=row();
  ImageView im=new ImageView(this);im.setImageResource(R.drawable.developer);
  im.setLayoutParams(new LinearLayout.LayoutParams(dp(84),dp(84)));im.setScaleType(ImageView.ScaleType.CENTER_CROP);
  r.addView(im);
  LinearLayout lt=col();lt.setPadding(dp(14),0,0,0);
  lt.addView(tv("DESIGNED & DEVELOPED BY",11,GOLD,true));
  lt.addView(tv("Md. Mashrafe Fardoush",19,TX,true));
  lt.addView(tv("My Ramadan v3.1 • ©2027",13,MUT,false));
  r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));c.addView(r);
  page.addView(c);
  hero(L("Developer Info","Developer Info"),"আমার বাকি appসমূহ");
  LinearLayout hc=card();hc.addView(heading("আমার বাকি app",18,TX));page.addView(hc);
  String[][] apps={
   {"1","My Strength Builder","You are stronger than the urge.","promo_strength_builder","https://github.com/Mashrafe0274/my-strength-builder-updates/releases/latest/download/My-Strength-Builder.apk","Open Now"},
   {"2","My Step Counter","Walk daily, stay healthy.","promo_step_counter","https://github.com/Mashrafe0274/MyStepCounter/releases/latest/download/MyStepCounter.apk","Open Now"},
   {"3","My Expense","Track easily, spend wisely.","promo_expense","https://github.com/Mashrafe0274/MyExpense/releases/latest/download/MyExpense.apk","Open Now"},
   {"4","My Social Tracker","All followers in one place.","promo_social_tracker","https://github.com/Mashrafe0274/MySocialTracker/releases/latest/download/MySocialTracker.apk","Open Now"},
   {"5","My Gaming App","Play, win, level up.","promo_gaming_app","https://github.com/Mashrafe0274/MyGamingApp/releases/latest/download/MyGamingApp.apk","Play Now"},
   {"6","My GK Master","Grow knowledge, be a Master.","promo_gk_master","https://github.com/Mashrafe0274/MyGKMaster/releases/latest/download/MyGKMaster.apk","Open Now"},
   {"7","My Weather App","Weather, alerts and disasters.","promo_weather","https://github.com/Mashrafe0274/MyWeatherApp/releases/latest/download/MyWeatherApp.apk","Open Now"},
   {"8","My Calculator Pro","Fast, exact, professional.","promo_calculator_pro","https://github.com/Mashrafe0274/MyCalculatorPro/releases/latest/download/MyCalculatorPro.apk","Open Now"},
   {"9","My Theme","Dark themes, fonts & wallpapers.","promo_theme","https://github.com/Mashrafe0274/MyTheme/releases/latest/download/MyTheme.apk","Open Now"}};
  for(int i=0;i<apps.length;i+=2){LinearLayout rowL=row();rowL.setPadding(dp(14),0,dp(14),0);
   for(int j=i;j<Math.min(i+2,apps.length);j++){String[] a=apps[j];
    LinearLayout cd=col();cd.setBackground(round(CARD,16,LINE));cd.setPadding(dp(12),dp(12),dp(12),dp(12));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
    cd.setLayoutParams(lp);
    ImageView logo=new ImageView(this);
    int res=getResources().getIdentifier(a[3],"drawable",getPackageName());
    if(res!=0)logo.setImageResource(res);
    logo.setLayoutParams(new LinearLayout.LayoutParams(dp(56),dp(56)));cd.addView(logo);
    cd.addView(tv(a[0]+". "+a[1],15,TX,true));cd.addView(tv(a[2],12,MUT,false));
    Button open=btn(a[5],true);
    open.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(a[4])));}catch(Exception e){}});
    cd.addView(open);rowL.addView(cd);}
   page.addView(rowL);}
 }
 // ---------- ALARMS / UPDATE ----------
 public static void scheduleAll(Context ctx){
  try{SharedPreferences P=ctx.getSharedPreferences("ramadan",Context.MODE_PRIVATE);
   double lat=Double.parseDouble(P.getString("lat","23.8103"));
   double lng=Double.parseDouble(P.getString("lng","90.4125"));
   double tz=TimeZone.getDefault().getOffset(System.currentTimeMillis())/3600000.0;
   AlarmManager am=(AlarmManager)ctx.getSystemService(Context.ALARM_SERVICE);
   for(int code0=100;code0<180;code0++){Intent ci=new Intent(ctx,AlarmReceiver.class);
    PendingIntent cpi=PendingIntent.getBroadcast(ctx,code0,ci,
     PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);
    if(cpi!=null){am.cancel(cpi);cpi.cancel();}}
   Calendar now=Calendar.getInstance();
   List<Object[]> alarms=new ArrayList<>();
   for(int d=0;d<2;d++){Calendar c=(Calendar)now.clone();c.add(Calendar.DAY_OF_MONTH,d);
    Prayer.Times t=Prayer.calc(c,lat,lng,tz);
    double sehri=t.fajr-5/60.0+P.getInt("off_sehri",0)/60.0;
    double ift=t.maghrib+P.getInt("off_iftar",0)/60.0;
    if(P.getBoolean("rem_sehri",true))alarms.add(new Object[]{c,sehri-0.5,"সেহরির সময় হচ্ছে 🌙","সেহরি শেষ হতে ৩০ মিনিট বাকি ইনশাআল্লাহ"});
    if(P.getBoolean("rem_iftar",true))alarms.add(new Object[]{c,ift-10/60.0,"ইফতারের সময় হচ্ছে 🌙","ইফতারের ১০ মিনিট বাকি — দোয়া করুন ইনশাআল্লাহ"});
    double[] pv={t.fajr,t.dhuhr,t.asr,t.maghrib,t.isha};
    String[] pn={"ফজর","যোহর","আসর","মাগরিব","এশা"};
    for(int i=0;i<5;i++){boolean on=i==0?P.getBoolean("azan_fajr",true):P.getBoolean("azan_all",true);
     if(on)alarms.add(new Object[]{c,pv[i],pn[i]+" নামাজের সময় 🕌","আযান হয়েছে — নামাজ আদায় করুন ইনশাআল্লাহ"});}}
   int code=100;
   for(Object[] a:alarms){Calendar c=(Calendar)((Calendar)a[0]).clone();
    double h=(Double)a[1];int totalMin=(int)Math.round(h*60);int hh=totalMin/60,mm=totalMin%60;
    c.set(Calendar.HOUR_OF_DAY,hh%24);c.set(Calendar.MINUTE,mm);if(hh>=24)c.add(Calendar.DAY_OF_MONTH,1);c.set(Calendar.SECOND,0);
    if(c.getTimeInMillis()<=System.currentTimeMillis())continue;
    Intent i=new Intent(ctx,AlarmReceiver.class);
    i.putExtra("title",(String)a[2]);i.putExtra("body",(String)a[3]);
    PendingIntent pi=PendingIntent.getBroadcast(ctx,code++,i,
     PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    try{am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.getTimeInMillis(),pi);}
    catch(Exception e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.getTimeInMillis(),pi);}}
  }catch(Exception ignored){}
 }
 void checkUpdate(boolean manual){
  new Thread(()->{try{
   HttpURLConnection con=(HttpURLConnection)new URL(
    "https://api.github.com/repos/Mashrafe0274/MyRamadan/releases/latest").openConnection();
   con.setConnectTimeout(8000);con.setReadTimeout(8000);
   con.setRequestProperty("Accept","application/vnd.github+json");
   if(con.getResponseCode()!=200){if(manual)H.post(()->toast("Update check হয়নি"));return;}
   BufferedReader br=new BufferedReader(new InputStreamReader(con.getInputStream(),"UTF-8"));
   StringBuilder sb=new StringBuilder();String l;while((l=br.readLine())!=null)sb.append(l);
   JSONObject o=new JSONObject(sb.toString());
   String tag=o.optString("tag_name","v1.0").replace("v","");
   String cur=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
   String body=o.optString("body","");
   String changelog=decodeChangelog(body);
   String url="";JSONArray assets=o.optJSONArray("assets");
   if(assets!=null)for(int i=0;i<assets.length();i++){
    JSONObject a=assets.getJSONObject(i);
    if(a.optString("name","").endsWith(".apk"))url=a.optString("browser_download_url");}
   final String fUrl=url,fTag=tag,fLog=changelog;
   if(compareVer(tag,cur)>0&&!fUrl.isEmpty()){
    H.post(()->showUpdatePopup(fTag,fLog,fUrl));
   }else if(manual)H.post(()->toast("সর্বশেষ version-ই আছে ✓"));
  }catch(Exception e){if(manual)H.post(()->toast("Update check হয়নি"));}}).start();
 }
 String decodeChangelog(String body){
  try{int i=body.indexOf("MSC1:");if(i<0)return "";
   int j=body.indexOf("-->",i);if(j<0)j=body.length();
   String b64=body.substring(i+5,j).trim();
   return new String(android.util.Base64.decode(b64,android.util.Base64.DEFAULT),"UTF-8");
  }catch(Exception e){return "";}}
 void showUpdatePopup(String version,String changelog,String url){
  Dialog dlg=new Dialog(this);
  dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
  FrameLayout dim=new FrameLayout(this);
  dim.setBackgroundColor(0x99000000);
  LinearLayout sheet=col();
  GradientDrawable sd=new GradientDrawable();sd.setColor(CARD);
  sd.setCornerRadii(new float[]{dp(30),dp(30),dp(30),dp(30),0,0,0,0});
  sheet.setBackground(sd);sheet.setPadding(dp(24),dp(12),dp(24),dp(26));
  // drag handle
  View handle=new View(this);handle.setBackground(round(LINE,4,0));
  LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(dp(52),dp(5));
  hlp.gravity=Gravity.CENTER_HORIZONTAL;hlp.setMargins(0,0,0,dp(16));
  handle.setLayoutParams(hlp);sheet.addView(handle);
  LinearLayout hr=row();
  hr.addView(iconCircle("moon",CARD2,GOLD,52));
  LinearLayout ht=col();ht.setPadding(dp(14),0,0,0);
  ht.addView(heading("নতুন update এসেছে",21,TX));
  ht.addView(tv("My Ramadan Version "+version,13.5f,GOLD,true));
  hr.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  sheet.addView(hr);
  addGap(sheet,14);
  sheet.addView(tv("What Is New In This Version",15,ACC,true));
  ScrollView sv=new ScrollView(this);
  LinearLayout.LayoutParams svlp=new LinearLayout.LayoutParams(-1,dp(230));
  svlp.setMargins(0,dp(8),0,dp(8));sv.setLayoutParams(svlp);
  TextView log=tv(changelog==null||changelog.trim().isEmpty()
    ?"১. নতুন design ও উন্নত feature।":changelog.trim(),15,TX,false);
  log.setLineSpacing(dp(5),1.25f);sv.addView(log);sheet.addView(sv);
  LinearLayout btns=row();
  Button cancel=btn("Cancel",false);
  cancel.setOnClickListener(v->dismissSheet(dlg,sheet));
  Button update=btn("Update Now",true);
  update.setOnClickListener(v->{dlg.dismiss();downloadInstall(url);});
  btns.addView(cancel,new LinearLayout.LayoutParams(0,-2,1));
  btns.addView(update,new LinearLayout.LayoutParams(0,-2,1.4f));
  sheet.addView(btns);
  TextView hint=tv("নিচে swipe করলেও বন্ধ হবে",11.5f,MUT,false);
  hint.setGravity(Gravity.CENTER);hint.setPadding(0,dp(10),0,0);sheet.addView(hint);
  FrameLayout.LayoutParams slp=new FrameLayout.LayoutParams(-1,-2);
  slp.gravity=Gravity.BOTTOM;dim.addView(sheet,slp);
  dim.setOnClickListener(v->dismissSheet(dlg,sheet));
  sheet.setOnClickListener(v->{});
  // swipe down to dismiss
  final float[] startY={0};
  sheet.setOnTouchListener((v,e)->{
   if(e.getAction()==MotionEvent.ACTION_DOWN){startY[0]=e.getRawY();return false;}
   if(e.getAction()==MotionEvent.ACTION_MOVE){
    float dy=e.getRawY()-startY[0];
    if(dy>0)sheet.setTranslationY(dy);
    return dy>dp(12);}
   if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL){
    if(sheet.getTranslationY()>dp(110)){dismissSheet(dlg,sheet);}
    else sheet.animate().translationY(0).setDuration(220)
      .setInterpolator(new DecelerateInterpolator()).start();
    return sheet.getTranslationY()>0;}
   return false;});
  dlg.setContentView(dim);
  Window w=dlg.getWindow();
  if(w!=null){w.setLayout(-1,-1);w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
   w.setGravity(Gravity.BOTTOM);}
  dlg.show();
  sheet.setTranslationY(dp(420));
  sheet.animate().translationY(0).setDuration(380)
   .setInterpolator(new DecelerateInterpolator()).start();
 }
 void dismissSheet(Dialog dlg,View sheet){
  sheet.animate().translationY(sheet.getHeight()+dp(40)).setDuration(280)
   .setInterpolator(new AccelerateInterpolator())
   .withEndAction(dlg::dismiss).start();}
 int compareVer(String a,String b){String[] x=a.split("\\."),y=b.split("\\.");
  for(int i=0;i<Math.max(x.length,y.length);i++){
   int xi=i<x.length?parseInt(x[i]):0,yi=i<y.length?parseInt(y[i]):0;
   if(xi!=yi)return xi-yi;}return 0;}
 int parseInt(String s){try{return Integer.parseInt(s.replaceAll("[^0-9]",""));}catch(Exception e){return 0;}}
 void downloadInstall(String url){
  Dialog dlg=new Dialog(this);dlg.setCancelable(false);
  LinearLayout l=col();l.setBackground(round(CARD,26,LINE));
  l.setPadding(dp(26),dp(24),dp(26),dp(24));
  l.addView(heading("Update download হচ্ছে",19,TX));
  TextView st=tv("অপেক্ষা করুন ইনশাআল্লাহ…",13.5f,MUT,false);l.addView(st);
  addGap(l,14);
  ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  pb.setMax(100);l.addView(pb);
  TextView pct=tv("০%",15,GOLD,true);pct.setGravity(Gravity.CENTER);l.addView(pct);
  dlg.setContentView(l);
  if(dlg.getWindow()!=null)dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
  dlg.show();
  new Thread(()->{try{
   File f=new File(getCacheDir(),"MyRamadan.apk");
   HttpURLConnection con=(HttpURLConnection)new URL(url).openConnection();
   con.setInstanceFollowRedirects(true);con.setConnectTimeout(15000);con.setReadTimeout(30000);
   if(con.getResponseCode()!=200)throw new IOException("HTTP "+con.getResponseCode());
   long total=con.getContentLengthLong();
   InputStream is=con.getInputStream();FileOutputStream os=new FileOutputStream(f);
   byte[] buf=new byte[8192];int n;long got=0;
   while((n=is.read(buf))>0){os.write(buf,0,n);got+=n;
    if(total>0){int pc=(int)(got*100/total);
     H.post(()->{pb.setProgress(pc);pct.setText(Prayer.bn(pc)+"%");});}}
   os.close();is.close();
   if(total>0&&got!=total)throw new IOException("size mismatch");
   android.content.pm.PackageInfo pi=getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(),0);
   if(pi==null||!getPackageName().equals(pi.packageName))throw new IOException("wrong package");
   H.post(()->{dlg.dismiss();
    Intent i=new Intent(Intent.ACTION_VIEW);
    i.setDataAndType(ShareProvider.uriFor(this,f),"application/vnd.android.package-archive");
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
    try{startActivity(i);}catch(Exception e){toast("Install খোলা যায়নি");}});
  }catch(Exception e){H.post(()->{dlg.dismiss();toast("Download হয়নি — internet check করুন");});}}).start();
 }
}
