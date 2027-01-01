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
 SensorManager sm; float azimuth=0; View compassView; TextView compassTxt;
 int BG,CARD,CARD2,TX,MUT,ACC,GOLD,LINE; boolean dark=true;
 // quran cache
 static class Surah{int n;String ar,en,mean,type;int ayahs;List<String[]> verses=new ArrayList<>();}
 List<Surah> surahs=null; int curSurah=1;
 static final String[] PRAY_BN={"ফজর","সূর্যোদয়","যোহর","আসর","মাগরিব","এশা"};
 static final String[] PRAY_EN={"Fajr","Sunrise","Dhuhr","Asr","Maghrib","Isha"};
 int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
 String locName(){return P.getString("loc","ঢাকা");}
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
  if(dark){BG=0xFF062E26;CARD=0xFF0B3D31;CARD2=0xFF0E4A3A;TX=0xFFF5EFE0;MUT=0xFFB9CFC2;ACC=0xFF7FB069;GOLD=0xFFD4AF37;LINE=0xFF1E5B4A;}
  else{BG=0xFFF7F3E8;CARD=0xFFFFFFFF;CARD2=0xFFEFF3E4;TX=0xFF17352B;MUT=0xFF5F7268;ACC=0xFF5B8C5A;GOLD=0xFFB8912A;LINE=0xFFDCE3D2;}
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
 }
 @Override protected void onCreate(Bundle b){super.onCreate(b);
  P=getSharedPreferences("ramadan",MODE_PRIVATE);applyTheme();
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
   requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},5);
  root=new FrameLayout(this);root.setBackgroundColor(BG);setContentView(root);
  tts=new TextToSpeech(this,s->{ttsReady=s==TextToSpeech.SUCCESS;
   if(ttsReady){int r=tts.setLanguage(new Locale("ar")); if(r==TextToSpeech.LANG_MISSING_DATA||r==TextToSpeech.LANG_NOT_SUPPORTED)ttsReady=false;}});
  sm=(SensorManager)getSystemService(SENSOR_SERVICE);
  splash(); scheduleAll(this); checkUpdate(false);
 }
 @Override protected void onResume(){super.onResume();
  Sensor s=sm.getDefaultSensor(Sensor.TYPE_ORIENTATION);
  if(s!=null)sm.registerListener(this,s,SensorManager.SENSOR_DELAY_UI);
  startTicker();
 }
 @Override protected void onPause(){super.onPause();sm.unregisterListener(this);stopTicker();}
 @Override protected void onDestroy(){stopAudio();if(tts!=null)tts.shutdown();super.onDestroy();}
 public void onSensorChanged(SensorEvent e){azimuth=e.values[0];if(compassView!=null)compassView.invalidate();
  if(compassTxt!=null)compassTxt.setText(compassText());}
 public void onAccuracyChanged(Sensor s,int a){}
 String compassText(){double q=Prayer.qibla(lat(),lng());
  double diff=((q-azimuth)%360+360)%360; if(diff>180)diff-=360;
  return "কিবলা "+Prayer.bn((int)Math.round(q))+"° • "+(Math.abs(diff)<5?"ঠিক দিকে আছেন ✓":diff>0?"ডানে "+Prayer.bn((int)Math.abs(diff))+"° ঘুরুন":"বামে "+Prayer.bn((int)Math.abs(diff))+"° ঘুরুন");}
 void startTicker(){stopTicker();ticker=new Runnable(){public void run(){
   if(screen.equals("home")&&page!=null)show("home",false,true);
   H.postDelayed(this,30000);}};H.postDelayed(ticker,30000);}
 void stopTicker(){if(ticker!=null)H.removeCallbacks(ticker);}
 // ---------- UI helpers ----------
 GradientDrawable round(int color,int r,int stroke){GradientDrawable g=new GradientDrawable();
  g.setColor(color);g.setCornerRadius(dp(r));if(stroke!=0)g.setStroke(dp(1),stroke);return g;}
 TextView tv(String s,float sp,int color,boolean bold){TextView t=new TextView(this);
  t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setLineSpacing(dp(2),1.05f);
  if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);return t;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);
  l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 LinearLayout card(){LinearLayout l=col();l.setBackground(round(CARD,18,LINE));
  l.setPadding(dp(16),dp(14),dp(16),dp(14));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(14),dp(6),dp(14),dp(6));l.setLayoutParams(lp);return l;}
 void addGap(LinearLayout l,int h){View v=new View(this);v.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(h)));l.addView(v);}
 Button btn(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);
  b.setTextSize(15);b.setTypeface(Typeface.DEFAULT_BOLD);
  b.setTextColor(primary?0xFF062E26:TX);
  b.setBackground(round(primary?GOLD:CARD2,14,primary?0:LINE));
  b.setPadding(dp(14),dp(10),dp(14),dp(10));return b;}
 TextView chip(String s,boolean sel){TextView t=tv(s,13,sel?0xFF062E26:TX,true);
  t.setBackground(round(sel?GOLD:CARD2,20,sel?0:LINE));t.setPadding(dp(14),dp(8),dp(14),dp(8));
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
  LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setBackgroundColor(BG);
  ImageView im=new ImageView(this);im.setImageResource(R.mipmap.ic_launcher);
  im.setLayoutParams(new LinearLayout.LayoutParams(dp(110),dp(110)));l.addView(im);
  addGap(l,14);TextView t=tv("My Ramadan",30,GOLD,true);t.setGravity(Gravity.CENTER);l.addView(t);
  TextView s=tv("Ramadan, prayer & peace",15,MUT,false);s.setGravity(Gravity.CENTER);l.addView(s);
  addGap(l,10);TextView w=tv("আসসালামু আলাইকুম ওয়া রাহমাতুল্লাহ\nরমজান, নামাজ ও শান্তির সঙ্গী ইনশাআল্লাহ",16,TX,false);
  w.setGravity(Gravity.CENTER);l.addView(w);
  addGap(l,22);ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  pb.setLayoutParams(new LinearLayout.LayoutParams(dp(180),dp(8)));pb.setMax(100);l.addView(pb);
  root.removeAllViews();root.addView(l);
  l.setAlpha(0f);l.animate().alpha(1f).setDuration(600).start();
  final long t0=System.currentTimeMillis();
  Runnable r=new Runnable(){public void run(){long e=System.currentTimeMillis()-t0;
   pb.setProgress((int)Math.min(100,e*100/2200));
   if(e<2200)H.postDelayed(this,40);else show("home",false);}};
  H.postDelayed(r,40);
  l.setOnClickListener(v->{H.removeCallbacks(r);show("home",false);});
 }
 void show(String scr,boolean push){show(scr,push,false);}
 void show(String scr,boolean push,boolean silent){
  if(push&&!scr.equals(screen))stack.push(screen);
  screen=scr;compassView=null;compassTxt=null;
  LinearLayout shell=col();shell.setBackgroundColor(BG);
  shell.addView(header(scr));
  scroll=new ScrollView(this);scroll.setFillViewport(true);
  page=col();page.setPadding(0,dp(6),0,dp(90));
  scroll.addView(page);
  shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  shell.addView(bottomNav(scr));
  root.removeAllViews();root.addView(shell);
  if(!silent){shell.setAlpha(0f);shell.setTranslationX(dp(28));
   shell.animate().alpha(1f).translationX(0).setDuration(260)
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
   case "developer":pageDeveloper();break;
   case "features":pageFeatures();break;
   case "tasbih":pageTasbih();break;
   case "names":pageNames();break;
   case "zakat":pageZakat();break;
   case "location":pageLocation();break;
   case "search":pageSearch();break;
   default:pageHome();
  }
  scroll.post(()->scroll.scrollTo(0,0));
 }
 LinearLayout header(String scr){
  LinearLayout h=row();h.setPadding(dp(14),dp(12),dp(14),dp(8));
  boolean main=Arrays.asList("home","calendar","ibadah","quran","profile").contains(scr);
  if(!main){LinearLayout b=iconBtn("back","",false,v->onBackPressed());h.addView(b);}
  ImageView im=new ImageView(this);im.setImageResource(R.mipmap.ic_launcher);
  im.setLayoutParams(new LinearLayout.LayoutParams(dp(42),dp(42)));h.addView(im);
  LinearLayout tt=col();tt.setPadding(dp(10),0,0,0);
  tt.addView(tv("My Ramadan",19,TX,true));
  tt.addView(tv("জ্ঞান নয়, ইবাদত বাড়ান",12,MUT,false));
  h.addView(tt,new LinearLayout.LayoutParams(0,-2,1));
  h.addView(iconBtn("search","",scr.equals("search"),v->show("search",true)));
  h.addView(iconBtn("gear","",scr.equals("settings"),v->show("settings",true)));
  return h;
 }
 LinearLayout bottomNav(String scr){
  LinearLayout n=row();n.setBackground(round(CARD,0,LINE));n.setPadding(dp(6),dp(4),dp(6),dp(6));
  String[][] items={{"home","হোম","home"},{"calendar","ক্যালেন্ডার","calendar"},
   {"ibadah","ইবাদত","beads"},{"quran","কুরআন","book"},{"profile","প্রোফাইল","person"}};
  for(String[] it:items){LinearLayout b=iconBtn(it[2],it[1],scr.equals(it[0])||(it[0].equals("quran")&&scr.equals("surah")),
    v->{stack.clear();show(it[0],false);});
   n.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
  return n;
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
 class Ring extends View{double frac;String big,small;
  Ring(double f,String b,String s){super(MainActivity.this);frac=f;big=b;small=s;}
  protected void onMeasure(int w,int h){setMeasuredDimension(dp(230),dp(230));}
  protected void onDraw(Canvas cv){float cx=getWidth()/2f,cy=getHeight()/2f,r=dp(100);
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);
   p.setStrokeWidth(dp(13));p.setStrokeCap(Paint.Cap.ROUND);p.setColor(LINE);
   cv.drawCircle(cx,cy,r,p);p.setColor(ACC);
   cv.drawArc(cx-r,cy-r,cx+r,cy+r,-90,(float)(360*Math.max(0,Math.min(1,frac))),false,p);
   p.setStyle(Paint.Style.FILL);p.setColor(GOLD);
   double a=Math.toRadians(-90+360*Math.max(0,Math.min(1,frac)));
   cv.drawCircle(cx+(float)(r*Math.cos(a)),cy+(float)(r*Math.sin(a)),dp(9),p);
   Paint t=new Paint(Paint.ANTI_ALIAS_FLAG);t.setTextAlign(Paint.Align.CENTER);
   t.setColor(MUT);t.setTextSize(dp(15));cv.drawText(small,cx,cy-dp(38),t);
   t.setColor(TX);t.setTextSize(dp(40));t.setTypeface(Typeface.DEFAULT_BOLD);
   cv.drawText(big,cx,cy+dp(12),t);
   t.setColor(GOLD);t.setTextSize(dp(15));t.setTypeface(Typeface.DEFAULT);
   cv.drawText("বাকি ইনশাআল্লাহ",cx,cy+dp(42),t);}}
 String remain(double targetH,Calendar now){
  double cur=now.get(Calendar.HOUR_OF_DAY)+now.get(Calendar.MINUTE)/60.0+now.get(Calendar.SECOND)/3600.0;
  double d=targetH-cur; if(d<0)d+=24;
  int h=(int)d,m=(int)Math.round((d-h)*60); if(m==60){h++;m=0;}
  return Prayer.bn(h)+":"+Prayer.bn2(m);
 }
 void pageHome(){
  Calendar now=Calendar.getInstance();Prayer.Times t=times(now);
  double cur=now.get(Calendar.HOUR_OF_DAY)+now.get(Calendar.MINUTE)/60.0;
  double sehri=sehriEnd(now),ift=iftar(now);
  boolean toIftar=cur>=sehri&&cur<ift;
  double target=toIftar?ift:sehri;
  if(!toIftar&&cur>=ift){Calendar tm=(Calendar)now.clone();tm.add(Calendar.DAY_OF_MONTH,1);target=sehriEnd(tm)+24;}
  double start=toIftar?sehri:ift-24; if(!toIftar&&cur<sehri)start=ift-24;
  double frac=(cur-start)/Math.max(0.01,(target-start));
  int[] hj=Prayer.hijri(now);
  LinearLayout c=card();
  LinearLayout top=row();
  LinearLayout lt=col();lt.addView(tv(dateLine(now),14,TX,true));
  lt.addView(tv(hj[1]==8?"রমজানের "+Prayer.bn(hj[0])+"তম দিন 🌙":"রমজান আসতে বাকি—প্রস্তুতি নিন ইনশাআল্লাহ",14,GOLD,true));
  top.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout loc=iconBtn("pin",locName(),false,v->show("location",true));top.addView(loc);
  c.addView(top);
  Ring ring=new Ring(frac,remain(target%24,now),toIftar?"ইফতারের বাকি":"সেহরি শেষ হতে বাকি");
  LinearLayout rw=row();rw.setGravity(Gravity.CENTER);rw.addView(ring);c.addView(rw);
  LinearLayout two=row();
  two.addView(timeBox("moon","সেহরি শেষ",Prayer.fmt(sehri),!toIftar),new LinearLayout.LayoutParams(0,-2,1));
  two.addView(timeBox("sun","ইফতার",Prayer.fmt(ift),toIftar),new LinearLayout.LayoutParams(0,-2,1));
  c.addView(two);
  LinearLayout two2=row();
  two2.addView(timeBox("sun","সূর্যোদয়",Prayer.fmt(t.sunrise),false),new LinearLayout.LayoutParams(0,-2,1));
  two2.addView(timeBox("moon","সূর্যাস্ত",Prayer.fmt(t.maghrib),false),new LinearLayout.LayoutParams(0,-2,1));
  c.addView(two2);
  page.addView(c);
  // prayers
  LinearLayout pc=card();pc.addView(tv("আজকের নামাজ",18,TX,true));
  double[] pv={t.fajr,t.sunrise,t.dhuhr,t.asr,t.maghrib,t.isha};
  int next=-1;for(int i=0;i<6;i++)if(pv[i]>cur){next=i;break;}
  for(int i=0;i<6;i++){LinearLayout r=row();r.setPadding(dp(6),dp(9),dp(6),dp(9));
   if(i==next)r.setBackground(round(CARD2,12,GOLD));
   r.addView(new Icon(i==1?"sun":i==0||i==5?"moon":"mosque",i==next?GOLD:ACC));
   TextView nm=tv("  "+PRAY_BN[i],16,i==next?GOLD:TX,i==next);
   r.addView(nm,new LinearLayout.LayoutParams(0,-2,1));
   if(i==next)r.addView(tv("পরের • "+remain(pv[i],now)+" বাকি  ",13,GOLD,true));
   r.addView(tv(Prayer.fmt(pv[i]),16,TX,true));pc.addView(r);}
  pc.addView(tv("তারাবি: এশার পর • তাহাজ্জুদ: শেষ রাতে (ফজরের আগে)",13,MUT,false));
  page.addView(pc);
  // quick actions
  LinearLayout qc=card();qc.addView(tv("দ্রুত যান",18,TX,true));
  LinearLayout g1=row();
  g1.addView(quick("dua","দোয়া","dua"),new LinearLayout.LayoutParams(0,-2,1));
  g1.addView(quick("compass","কিবলা","qibla"),new LinearLayout.LayoutParams(0,-2,1));
  g1.addView(quick("beads","তাসবিহ","tasbih"),new LinearLayout.LayoutParams(0,-2,1));
  g1.addView(quick("star","৯৯ নাম","names"),new LinearLayout.LayoutParams(0,-2,1));
  qc.addView(g1);page.addView(qc);
  // today amal + hadith/dua
  LinearLayout ac=card();ac.addView(tv("আজকের আমল",18,TX,true));
  String[] amal={"রোজা","৫ ওয়াক্ত নামাজ","তারাবি","কুরআন তিলাওয়াত","যিকির","দান-সদকা"};
  int done=0;String today=new SimpleDateFormat("yyyyMMdd",Locale.US).format(now.getTime());
  for(String a:amal)if(P.getBoolean("amal_"+today+"_"+a,false))done++;
  ac.addView(tv(Prayer.bn(done)+"/"+Prayer.bn(amal.length)+" সম্পন্ন",14,GOLD,true));
  ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  pb.setMax(amal.length);pb.setProgress(done);ac.addView(pb);
  Button go=btn("আমল checklist খুলুন",true);go.setOnClickListener(v->show("ibadah",true));ac.addView(go);
  page.addView(ac);
  int di=now.get(Calendar.DAY_OF_YEAR)%Data.DUAS.length;
  String[] d=Data.DUAS[di].split("\\|");
  LinearLayout dc=card();dc.addView(tv("আজকের দোয়া — "+d[1],17,TX,true));
  TextView ar=tv(d[2],22,GOLD,false);ar.setGravity(Gravity.RIGHT);dc.addView(ar);
  dc.addView(tv(d[3],15,ACC,false));dc.addView(tv(d[4],15,TX,false));
  dc.addView(tv("সূত্র: "+d[5],12,MUT,false));
  LinearLayout dr=row();
  Button play=btn("▶ শুনুন",true);play.setOnClickListener(v->speakArabic(d[2]));
  Button all=btn("সব দোয়া",false);all.setOnClickListener(v->show("dua",true));
  dr.addView(play,new LinearLayout.LayoutParams(0,-2,1));dr.addView(all,new LinearLayout.LayoutParams(0,-2,1));
  dc.addView(dr);page.addView(dc);
 }
 LinearLayout timeBox(String icon,String label,String val,boolean hl){
  LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(dp(8),dp(10),dp(8),dp(10));
  l.setBackground(round(hl?CARD2:BG,14,hl?GOLD:LINE));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
  l.setLayoutParams(lp);
  l.addView(new Icon(icon,hl?GOLD:ACC));
  TextView a=tv(label,13,MUT,false);a.setGravity(Gravity.CENTER);l.addView(a);
  TextView b=tv(val,19,hl?GOLD:TX,true);b.setGravity(Gravity.CENTER);l.addView(b);return l;}
 LinearLayout quick(String icon,String label,String scr){
  LinearLayout l=iconBtn(icon,label,false,v->show(scr,true));
  l.setBackground(round(CARD2,14,LINE));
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
  LinearLayout hc=card();
  hc.addView(tv("রমজান ক্যালেন্ডার 🌙",20,TX,true));
  hc.addView(tv(locName()+" অনুযায়ী • location বদলালে সব সময় বদলাবে",14,MUT,false));
  hc.addView(tv(hj[1]==8?"আজ রমজানের "+Prayer.bn(hj[0])+"তম দিন":"রমজান শুরু: "+new SimpleDateFormat("d MMMM yyyy",Locale.ENGLISH).format(start.getTime()),15,GOLD,true));
  page.addView(hc);
  for(int i=0;i<30;i++){Calendar c=(Calendar)start.clone();c.add(Calendar.DAY_OF_MONTH,i);
   Prayer.Times t=times(c);boolean today=hj[1]==8&&hj[0]==i+1;
   LinearLayout cd=card();if(today)cd.setBackground(round(CARD2,18,GOLD));
   LinearLayout r=row();
   LinearLayout lt=col();
   lt.addView(tv(Prayer.bn(i+1)+" রমজান"+(today?" • আজ":""),17,today?GOLD:TX,true));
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
  LinearLayout c=card();c.addView(tv("আজকের আমল checklist",19,TX,true));
  String[] amal={"রোজা","ফজর","যোহর","আসর","মাগরিব","এশা","তারাবি","কুরআন তিলাওয়াত","সকালের যিকির","সন্ধ্যার যিকির","দান-সদকা","দরুদ শরিফ"};
  for(String a:amal){CheckBox cb=new CheckBox(this);cb.setText(a);cb.setTextSize(16);cb.setTextColor(TX);
   cb.setChecked(P.getBoolean("amal_"+today+"_"+a,false));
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
  LinearLayout c=card();c.addView(tv("ডিজিটাল তাসবিহ",20,TX,true));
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
  Button tap=btn("＋ গুনুন",true);tap.setTextSize(22);
  tap.setOnClickListener(v->{count[0]++;P.edit().putInt("tasbih_"+cur,count[0]).apply();
   big.setText(Prayer.bn(count[0]));
   ((Vibrator)getSystemService(VIBRATOR_SERVICE)).vibrate(count[0]%33==0?120:25);});
  c.addView(tap);
  Button reset=btn("Reset",false);
  reset.setOnClickListener(v->{count[0]=0;P.edit().putInt("tasbih_"+cur,0).apply();big.setText("০");});
  c.addView(reset);page.addView(c);
 }
 void pageNames(){
  LinearLayout hc=card();hc.addView(tv("মহান আল্লাহ তায়ালার ৯৯ নাম",20,TX,true));
  hc.addView(tv("অর্থসহ — tap করলে শোনা যাবে (আরবি উচ্চারণ)",13,MUT,false));page.addView(hc);
  for(int i=0;i<Data.NAMES99.length;i+=2){LinearLayout r=row();r.setPadding(dp(14),0,dp(14),0);
   for(int j=i;j<Math.min(i+2,Data.NAMES99.length);j++){String[] p=Data.NAMES99[j].split("\\|");
    LinearLayout cd=col();cd.setBackground(round(CARD,16,LINE));cd.setPadding(dp(14),dp(12),dp(14),dp(12));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
    cd.setLayoutParams(lp);
    cd.addView(tv(Prayer.bn(j+1),12,GOLD,true));
    cd.addView(tv(p[0],19,TX,true));cd.addView(tv(p[1],13,MUT,false));
    final String nm=p[0];cd.setOnClickListener(v->speakArabic(nm));
    r.addView(cd);}
   page.addView(r);}
 }
 void pageZakat(){
  LinearLayout c=card();c.addView(tv("যাকাত ও ফিতরা হিসাব",20,TX,true));
  c.addView(tv("নিসাব পরিমাণ সম্পদে ২.৫% যাকাত। সোনা ৭.৫ ভরি / রুপা ৫২.৫ ভরি নিসাব।",13,MUT,false));
  EditText cash=moneyInput("নগদ টাকা (৳)");EditText gold=moneyInput("সোনার মূল্য (৳)");
  EditText silver=moneyInput("রুপার মূল্য (৳)");EditText goods=moneyInput("ব্যবসার পণ্যের মূল্য (৳)");
  EditText debt=moneyInput("ঋণ বাদ যাবে (৳)");
  c.addView(cash);c.addView(gold);c.addView(silver);c.addView(goods);c.addView(debt);
  TextView res=tv("",17,GOLD,true);c.addView(res);
  Button calc=btn("হিসাব করুন",true);
  calc.setOnClickListener(v->{double total=num(cash)+num(gold)+num(silver)+num(goods)-num(debt);
   if(total<0)total=0;double z=total*0.025;
   res.setText("মোট যাকাতযোগ্য: ৳"+Prayer.bn(String.format(Locale.US,"%,.0f",total))
    +"\nযাকাত (২.৫%): ৳"+Prayer.bn(String.format(Locale.US,"%,.0f",z)));});
  c.addView(calc);
  c.addView(tv("ফিতরা: জনপ্রতি নির্ধারিত পরিমাণ × পরিবারের সদস্য। স্থানীয় আলেম/ইসলামিক ফাউন্ডেশনের ঘোষিত হার অনুযায়ী দিন।",13,MUT,false));
  EditText per=moneyInput("জনপ্রতি ফিতরা (৳)");EditText members=moneyInput("সদস্য সংখ্যা");
  c.addView(per);c.addView(members);
  TextView fres=tv("",17,GOLD,true);c.addView(fres);
  Button fc=btn("ফিতরা হিসাব",false);
  fc.setOnClickListener(v->fres.setText("মোট ফিতরা: ৳"+Prayer.bn(String.format(Locale.US,"%,.0f",num(per)*num(members)))));
  c.addView(fc);page.addView(c);
 }
 EditText moneyInput(String hint){EditText e=new EditText(this);e.setHint(hint);
  e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  e.setTextColor(TX);e.setHintTextColor(MUT);e.setBackground(round(CARD2,12,LINE));
  e.setPadding(dp(14),dp(12),dp(14),dp(12));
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
  LinearLayout hc=card();hc.addView(tv("আল-কুরআন",20,TX,true));
  hc.addView(tv("১১৪ সূরা • আরবি + বাংলা উচ্চারণ + বাংলা অর্থ (মুহিউদ্দীন খান) • online তিলাওয়াত",13,MUT,false));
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
   TextView num=tv(Prayer.bn(s.n),16,GOLD,true);num.setGravity(Gravity.CENTER);
   num.setBackground(round(CARD2,12,LINE));num.setPadding(dp(10),dp(10),dp(10),dp(10));r.addView(num);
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
 void pageSurah(){
  LinearLayout hc=card();
  hc.addView(tv("সূরা "+Data.SURAH_BN[curSurah-1],22,TX,true));
  page.addView(hc);
  LinearLayout box=col();page.addView(box);
  box.addView(tv("  Load হচ্ছে…",15,MUT,false));
  loadQuran(()->{box.removeAllViews();Surah s=surahs.get(curSurah-1);
   hc.addView(tv(s.ar+" • "+s.en+" • "+Prayer.bn(s.ayahs)+" আয়াত",14,GOLD,false));
   LinearLayout ar=row();
   Button playAll=btn("▶ পুরো সূরা শুনুন (online)",true);
   playAll.setOnClickListener(v->playUrl("https://cdn.islamic.network/quran/audio-surah/128/ar.alafasy/"+s.n+".mp3","সূরা "+Data.SURAH_BN[s.n-1]));
   Button stop=btn("■ বন্ধ",false);stop.setOnClickListener(v->stopAudio());
   ar.addView(playAll,new LinearLayout.LayoutParams(0,-2,1));ar.addView(stop,new LinearLayout.LayoutParams(0,-2,1));
   hc.addView(ar);
   float fs=P.getFloat("quran_font",24f);
   LinearLayout fr=row();
   Button fminus=btn("A−",false),fplus=btn("A＋",false);
   fminus.setOnClickListener(v->{P.edit().putFloat("quran_font",Math.max(18f,fs-2)).apply();show("surah",false);});
   fplus.setOnClickListener(v->{P.edit().putFloat("quran_font",Math.min(36f,fs+2)).apply();show("surah",false);});
   fr.addView(fminus,new LinearLayout.LayoutParams(0,-2,1));fr.addView(fplus,new LinearLayout.LayoutParams(0,-2,1));
   hc.addView(fr);
   // পুরো সূরা একসাথে এক page/card-এ: আরবি, বাংলা উচ্চারণ, অর্থ ও তরজমা
   P.edit().putInt("quran_last_surah",s.n).apply();
   StringBuilder arAll=new StringBuilder(),prAll=new StringBuilder(),meAll=new StringBuilder();
   if(s.n!=1&&s.n!=9){
    arAll.append("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ\n\n");
    prAll.append("বিসমিল্লাহির রাহমানির রাহীম। ");
    meAll.append("পরম করুণাময়, অসীম দয়ালু মহান আল্লাহ তায়ালার নামে শুরু করছি। ");}
   for(String[] v:s.verses){int ay=Integer.parseInt(v[0]);
    arAll.append(v[1].trim()).append(" \uFD3F").append(arabicNum(ay)).append("\uFD3E ");
    prAll.append("(").append(Prayer.bn(ay)).append(") ").append(v[2].trim()).append(" ");
    meAll.append("(").append(Prayer.bn(ay)).append(") ").append(v[3].trim()).append(" ");}
   LinearLayout whole=card();
   whole.addView(tv("আরবি — পুরো সূরা",17,GOLD,true));
   TextView arT=tv(arAll.toString().trim(),fs,TX,false);arT.setGravity(Gravity.RIGHT);
   arT.setLineSpacing(dp(6),1.25f);whole.addView(arT);
   whole.addView(tv("বাংলা উচ্চারণ — পুরো সূরা",17,GOLD,true));
   TextView prT=tv(prAll.toString().trim(),16,ACC,false);prT.setLineSpacing(dp(4),1.2f);whole.addView(prT);
   whole.addView(tv("বাংলা অর্থ ও তরজমা — পুরো সূরা",17,GOLD,true));
   TextView meT=tv(meAll.toString().trim(),16,TX,false);meT.setLineSpacing(dp(4),1.2f);whole.addView(meT);
   Button shareAll=btn("পুরো সূরা share করুন",false);
   shareAll.setOnClickListener(vv->shareText("সূরা "+Data.SURAH_BN[s.n-1]+"\n\nআরবি:\n"+arAll
    +"\n\nবাংলা উচ্চারণ:\n"+prAll+"\n\nবাংলা অর্থ ও তরজমা:\n"+meAll+"\n— My Ramadan"));
   whole.addView(shareAll);
   box.addView(whole);
   LinearLayout nav=row();nav.setPadding(dp(14),dp(8),dp(14),dp(8));
   if(s.n>1){Button prev=btn("← আগের সূরা",false);
    prev.setOnClickListener(v->{curSurah=s.n-1;show("surah",false);});
    nav.addView(prev,new LinearLayout.LayoutParams(0,-2,1));}
   if(s.n<114){Button next=btn("পরের সূরা →",true);
    next.setOnClickListener(v->{curSurah=s.n+1;show("surah",false);});
    nav.addView(next,new LinearLayout.LayoutParams(0,-2,1));}
   box.addView(nav);
  });
 }
 // ---------- AUDIO ----------
 void playUrl(String url,String label){
  stopAudio();toast(label+" — online audio load হচ্ছে…");
  try{player=new MediaPlayer();player.setAudioAttributes(new AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
   player.setDataSource(url);player.setOnPreparedListener(MediaPlayer::start);
   player.setOnErrorListener((mp,w,e)->{toast("Audio চলেনি — internet check করুন");return true;});
   player.prepareAsync();
  }catch(Exception e){toast("Audio চলেনি — internet check করুন");}
 }
 void stopAudio(){if(player!=null){try{player.stop();player.release();}catch(Exception e){}player=null;}
  if(tts!=null)tts.stop();}
 void speakArabic(String text){
  if(ttsReady){tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,"dua");toast("দোয়া শোনানো হচ্ছে…");}
  else toast("এই phone-এ আরবি voice নেই — উচ্চারণ পড়ে নিন");
 }
 // ---------- DUA ----------
 void pageDua(){
  LinearLayout hc=card();hc.addView(tv("দোয়া ও যিকির",20,TX,true));
  hc.addView(tv("আরবি + বাংলা উচ্চারণ + অর্থ + সূত্র • ▶ চাপলে আরবি শোনা যাবে",13,MUT,false));
  page.addView(hc);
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
   r.addView(tv(d[1],17,TX,true),new LinearLayout.LayoutParams(0,-2,1));
   r.addView(chip(d[0],false));
   LinearLayout play=iconBtn("play","শুনুন",false,v->speakArabic(d[2]));r.addView(play);
   LinearLayout sh=iconBtn("share","",false,v->shareText(d[1]+"\n"+d[2]+"\n"+d[3]+"\n"+d[4]+"\nসূত্র: "+d[5]+" (My Ramadan)"));
   r.addView(sh);cd.addView(r);
   TextView ar=tv(d[2],23,GOLD,false);ar.setGravity(Gravity.RIGHT);cd.addView(ar);
   cd.addView(tv("উচ্চারণ: "+d[3],15,ACC,false));
   cd.addView(tv("অর্থ: "+d[4],15,TX,false));
   cd.addView(tv("সূত্র: "+d[5],12,MUT,false));
   page.addView(cd);}
 }
 List<String> prepend(String first,Collection<String> rest){List<String> l=new ArrayList<>();
  l.add(first);l.addAll(rest);return l;}
 // ---------- QIBLA ----------
 void pageQibla(){
  LinearLayout c=card();c.addView(tv("কিবলা কম্পাস 🧭",20,TX,true));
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
 // ---------- PROFILE ----------
 void pageProfile(){
  LinearLayout c=card();
  LinearLayout r=row();
  ImageView im=new ImageView(this);
  String photo=P.getString("profile_photo","");
  if(!photo.isEmpty()){try{im.setImageURI(Uri.parse(photo));}catch(Exception e){im.setImageResource(R.mipmap.ic_launcher);}}
  else im.setImageResource(R.mipmap.ic_launcher);
  im.setLayoutParams(new LinearLayout.LayoutParams(dp(72),dp(72)));im.setScaleType(ImageView.ScaleType.CENTER_CROP);
  r.addView(im);
  LinearLayout lt=col();lt.setPadding(dp(14),0,0,0);
  String name=P.getString("profile_name","");
  lt.addView(tv(name.isEmpty()?"আপনার নাম":name,20,TX,true));
  lt.addView(tv(locName()+" • "+dateLine(Calendar.getInstance()).split("\n")[0],13,MUT,false));
  r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
  c.addView(r);
  int kept=0;for(int i=1;i<=30;i++)if(P.getString("fast_"+i,"").equals("kept"))kept++;
  c.addView(tv("রোজা রেখেছেন: "+Prayer.bn(kept)+" • খতম পড়েছেন: "+Prayer.bn(P.getInt("khatm_read",0))+" পৃষ্ঠা",15,GOLD,true));
  Button edit=btn("Profile Edit",true);edit.setOnClickListener(v->editProfile());c.addView(edit);
  page.addView(c);
  LinearLayout qc=card();qc.addView(tv("আমার ইবাদত",18,TX,true));
  LinearLayout g=row();
  g.addView(quick("beads","আমল","ibadah"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("book","কুরআন","quran"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("dua","দোয়া","dua"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("compass","কিবলা","qibla"),new LinearLayout.LayoutParams(0,-2,1));
  qc.addView(g);page.addView(qc);
  menuCard(new String[][]{{"pin","Location বদলান","location"},{"gear","সেটিংস","settings"},
   {"star","সব Feature","features"},{"person","Developer Info","developer"}});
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
  for(String[] it:items){LinearLayout r=row();r.setPadding(dp(4),dp(11),dp(4),dp(11));
   r.addView(new Icon(it[0],ACC));
   r.addView(tv("  "+it[1],16,TX,false),new LinearLayout.LayoutParams(0,-2,1));
   r.addView(tv("›",20,MUT,false));
   r.setOnClickListener(v->show(it[2],true));c.addView(r);}
  page.addView(c);
 }
 // ---------- SETTINGS ----------
 void pageSettings(){
  LinearLayout c=card();c.addView(tv("সেটিংস",20,TX,true));
  c.addView(tv("Appearance",15,GOLD,true));
  LinearLayout tr=row();
  String theme=P.getString("theme","dark");
  for(String[] o:new String[][]{{"dark","Dark"},{"light","Light"},{"system","System"}}){
   TextView ch=chip(o[1],o[0].equals(theme));
   ch.setOnClickListener(v->{P.edit().putString("theme",o[0]).apply();applyTheme();show("settings",false);});
   tr.addView(ch);}
  c.addView(tr);
  c.addView(tv("Location",15,GOLD,true));
  LinearLayout lr=row();lr.addView(new Icon("pin",ACC));
  lr.addView(tv("  "+locName()+" ("+lat()+", "+lng()+")",15,TX,false),new LinearLayout.LayoutParams(0,-2,1));
  Button lb=btn("বদলান",false);lb.setOnClickListener(v->show("location",true));lr.addView(lb);c.addView(lr);
  c.addView(tv("আযান ও Reminder",15,GOLD,true));
  String[][] toggles={{"azan_fajr","ফজরের আযান notification"},{"azan_all","সব নামাজের notification"},
   {"rem_sehri","সেহরির আগে জাগার reminder (৩০ মিনিট আগে)"},{"rem_iftar","ইফতারের ১০ মিনিট আগে reminder"}};
  for(String[] tg:toggles){Switch sw=new Switch(this);sw.setText(tg[1]);sw.setTextSize(15);sw.setTextColor(TX);
   sw.setChecked(P.getBoolean(tg[0],true));
   sw.setOnCheckedChangeListener((v,ch)->{P.edit().putBoolean(tg[0],ch).apply();scheduleAll(this);});
   c.addView(sw);}
  c.addView(tv("সময় ঠিক করা (মসজিদের সঙ্গে মেলাতে, মিনিট)",15,GOLD,true));
  for(String[] o:new String[][]{{"sehri","সেহরি"},{"iftar","ইফতার"}}){
   LinearLayout r=row();r.addView(tv(o[1],15,TX,false),new LinearLayout.LayoutParams(0,-2,1));
   Button m=btn("−",false),p=btn("＋",false);
   TextView val=tv(Prayer.bn(P.getInt("off_"+o[0],0))+" মিনিট",15,GOLD,true);
   m.setOnClickListener(v->{P.edit().putInt("off_"+o[0],P.getInt("off_"+o[0],0)-1).apply();show("settings",false);});
   p.setOnClickListener(v->{P.edit().putInt("off_"+o[0],P.getInt("off_"+o[0],0)+1).apply();show("settings",false);});
   r.addView(m);r.addView(val);r.addView(p);c.addView(r);}
  c.addView(tv("নামাজের সময়: Karachi পদ্ধতি (ফজর/এশা ১৮°), হানাফি আসর। নিজের মসজিদের সঙ্গে মিলিয়ে নিন।",12,MUT,false));
  page.addView(c);
  LinearLayout c2=card();c2.addView(tv("Backup ও Update",18,TX,true));
  Button exp=btn("Backup Export",false);
  exp.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
   i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"my-ramadan-backup.json");
   startActivityForResult(i,43);});
  Button imp=btn("Backup Import",false);
  imp.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
   i.setType("*/*");startActivityForResult(i,44);});
  Button upd=btn("Update Check",true);upd.setOnClickListener(v->checkUpdate(true));
  c2.addView(exp);c2.addView(imp);c2.addView(upd);
  c2.addView(tv("Version 1.1 • My Ramadan",12,MUT,false));
  page.addView(c2);
  menuCard(new String[][]{{"star","সব Feature","features"},{"person","Developer Info","developer"}});
  LinearLayout c3=card();
  Button bug=btn("Bug Report (Email)",false);
  bug.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_SENDTO,
    Uri.parse("mailto:whyitworks.science@gmail.com?subject=My%20Ramadan%20Bug%20Report"));
   try{startActivity(i);}catch(Exception e){toast("Email app নেই");}});
  c3.addView(bug);
  c3.addView(tv("Privacy: আপনার তথ্য শুধু এই phone-এ থাকে। Location শুধু নামাজের সময়ের জন্য। Online audio ছাড়া internet লাগে না।",13,MUT,false));
  page.addView(c3);
 }
 void exportBackup(Uri u){try{JSONObject o=new JSONObject();
   for(Map.Entry<String,?> e:P.getAll().entrySet())o.put(e.getKey(),String.valueOf(e.getValue()));
   OutputStream os=getContentResolver().openOutputStream(u);
   os.write(o.toString().getBytes("UTF-8"));os.close();toast("Backup save হয়েছে ✓");
  }catch(Exception e){toast("Backup হয়নি");}}
 void importBackup(Uri u){try{InputStream is=getContentResolver().openInputStream(u);
   ByteArrayOutputStream bo=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
   while((n=is.read(buf))>0)bo.write(buf,0,n);is.close();
   JSONObject o=new JSONObject(bo.toString("UTF-8"));SharedPreferences.Editor ed=P.edit();
   Iterator<String> it=o.keys();while(it.hasNext()){String k=it.next();ed.putString(k,o.optString(k));}
   ed.apply();applyTheme();show("settings",false);toast("Backup restore হয়েছে ✓");
  }catch(Exception e){toast("Backup পড়া যায়নি");}}
 // ---------- LOCATION ----------
 void pageLocation(){
  LinearLayout hc=card();hc.addView(tv("Location বাছুন",20,TX,true));
  hc.addView(tv("সেহরি, ইফতার, নামাজ, সূর্যোদয়, সূর্যাস্ত — সব এই জায়গা অনুযায়ী বদলাবে ইনশাআল্লাহ",13,MUT,false));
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
  LinearLayout hc=card();hc.addView(tv("খুঁজুন",20,TX,true));
  EditText q=new EditText(this);q.setHint("সূরা, দোয়া, feature…");
  q.setTextColor(TX);q.setHintTextColor(MUT);q.setBackground(round(CARD2,12,LINE));
  q.setPadding(dp(14),dp(12),dp(14),dp(12));hc.addView(q);page.addView(hc);
  LinearLayout box=col();page.addView(box);
  q.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){
    box.removeAllViews();String query=s.toString().trim();if(query.isEmpty())return;
    for(int i=0;i<114;i++)if(Data.SURAH_BN[i].contains(query)){
     LinearLayout cd=card();cd.addView(tv("সূরা "+Data.SURAH_BN[i]+" ("+Prayer.bn(i+1)+")",16,TX,true));
     final int n=i+1;cd.setOnClickListener(v->{curSurah=n;show("surah",true);});box.addView(cd);}
    for(String ds:Data.DUAS){String[] d=ds.split("\\|");
     if(d[1].contains(query)||d[0].contains(query)){
      LinearLayout cd=card();cd.addView(tv(d[1]+" — "+d[0],16,TX,true));
      cd.addView(tv(d[3],13,ACC,false));
      cd.setOnClickListener(v->{P.edit().putString("dua_cat",d[0]).apply();show("dua",true);});
      box.addView(cd);}}
    if(box.getChildCount()==0)box.addView(tv("  কিছু পাওয়া যায়নি",15,MUT,false));}
   public void afterTextChanged(Editable s){}});
 }
 void pageFeatures(){
  LinearLayout c=card();c.addView(tv("সব Feature",20,TX,true));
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
  lt.addView(tv("My Ramadan v1.1 • ©2027",13,MUT,false));
  r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));c.addView(r);
  page.addView(c);
  LinearLayout hc=card();hc.addView(tv("আমার বাকি app",18,TX,true));page.addView(hc);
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
    double h=(Double)a[1];int hh=(int)h,mm=(int)Math.round((h-hh)*60);
    c.set(Calendar.HOUR_OF_DAY,hh%24);c.set(Calendar.MINUTE,mm%60);c.set(Calendar.SECOND,0);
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
   if(con.getResponseCode()!=200){if(manual)H.post(()->toast("Update check হয়নি"));return;}
   BufferedReader br=new BufferedReader(new InputStreamReader(con.getInputStream(),"UTF-8"));
   StringBuilder sb=new StringBuilder();String l;while((l=br.readLine())!=null)sb.append(l);
   JSONObject o=new JSONObject(sb.toString());
   String tag=o.optString("tag_name","v1.0").replace("v","");
   String cur=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
   String url="";JSONArray assets=o.optJSONArray("assets");
   if(assets!=null)for(int i=0;i<assets.length();i++){
    JSONObject a=assets.getJSONObject(i);
    if(a.optString("name","").endsWith(".apk"))url=a.optString("browser_download_url");}
   final String fUrl=url;
   if(compareVer(tag,cur)>0&&!fUrl.isEmpty()){
    H.post(()->new AlertDialog.Builder(this).setTitle("নতুন version "+tag)
     .setMessage("My Ramadan-এর নতুন update এসেছে ইনশাআল্লাহ।")
     .setPositiveButton("Update", (d,w)->downloadInstall(fUrl))
     .setNegativeButton("পরে",null).show());
   }else if(manual)H.post(()->toast("সর্বশেষ version-ই আছে ✓"));
  }catch(Exception e){if(manual)H.post(()->toast("Update check হয়নি"));}}).start();
 }
 int compareVer(String a,String b){String[] x=a.split("\\."),y=b.split("\\.");
  for(int i=0;i<Math.max(x.length,y.length);i++){
   int xi=i<x.length?parseInt(x[i]):0,yi=i<y.length?parseInt(y[i]):0;
   if(xi!=yi)return xi-yi;}return 0;}
 int parseInt(String s){try{return Integer.parseInt(s.replaceAll("[^0-9]",""));}catch(Exception e){return 0;}}
 void downloadInstall(String url){
  toast("Download হচ্ছে…");
  new Thread(()->{try{
   File f=new File(getCacheDir(),"MyRamadan.apk");
   HttpURLConnection con=(HttpURLConnection)new URL(url).openConnection();
   con.setInstanceFollowRedirects(true);
   InputStream is=con.getInputStream();FileOutputStream os=new FileOutputStream(f);
   byte[] buf=new byte[8192];int n;while((n=is.read(buf))>0)os.write(buf,0,n);
   os.close();is.close();
   H.post(()->{Intent i=new Intent(Intent.ACTION_VIEW);
    i.setDataAndType(ShareProvider.uriFor(this,f),"application/vnd.android.package-archive");
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
    try{startActivity(i);}catch(Exception e){toast("Install খোলা যায়নি");}});
  }catch(Exception e){H.post(()->toast("Download হয়নি"));}}).start();
 }
}
