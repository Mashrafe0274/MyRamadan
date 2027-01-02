package com.mashrafe.myramadan;
import android.app.*;import android.content.*;import android.content.pm.PackageManager;
import android.graphics.*;import android.graphics.drawable.*;import android.hardware.*;
import android.location.*;import android.media.*;import android.net.Uri;import android.os.*;
import android.text.*;import android.view.*;
import android.view.animation.*;import android.widget.*;
import java.io.*;import java.net.*;import java.text.SimpleDateFormat;import java.util.*;
import org.json.*;
public class MainActivity extends Activity implements SensorEventListener{
 SharedPreferences P; FrameLayout root; LinearLayout page; ScrollView scroll;
 static final String VERSION="8.5";
 String screen="home"; int seerahIdx=0,pillarIdx=0; String menuOpen=""; ArrayDeque<String> stack=new ArrayDeque<>();
 java.util.HashMap<String,Integer> scrollMap=new java.util.HashMap<>();
 String lastDayKey=""; int targetAyah=0; boolean quranLoading=false,quranFailed=false;
 String surahQuery="",searchQuery="",duaQuery=""; boolean favOnly=false;
 String pendingPhoto=null; boolean splashActive=false; Runnable splashOpen,splashTick;
 android.media.AudioManager audioMgr; android.media.AudioFocusRequest focusReq;
 boolean downloadCancelled=false; Dialog downloadDlg; long updateSnoozeUntil=0;
 Handler H=new Handler(Looper.getMainLooper()); Runnable ticker;
 MediaPlayer player; int duaAudioIdx=-1; java.util.List<String> audioQueue=new ArrayList<>();
 SeekBar audioSeek; TextView audioTime,audioState; View audioPlayIcon; boolean audioPrepared=false,audioSeeking=false; String audioLabel=""; Runnable audioTicker;
 int audioSurah=0; boolean audioFromPlaylist=false; int seerahAudioIdx=-1,curSeerahAudio=0; android.media.session.MediaSession mediaSession;
 android.media.audiofx.Equalizer equalizer; Runnable sleepRunnable; int sleepMinutes=0;
 WaveView waveView; TextView ayahNowTxt; ProgressBar audioLoading; int juzFilter=0;
 View audioLoadingBox; TextView audioLoadingTxt;
 boolean audioLoadingWanted=false; int audioBufferPct=-1;
 TextView audioTimeCur,audioTimeDur,miniTimeTxt;ProgressBar miniProgress; PlayerArtView playerArt; AlertDialog playerOptionsDlg;
 static final String[][] RECITERS={{"ar.alafasy","Mishary Rashid Alafasy"},{"ar.abdulbasitmurattal","Abdul Basit Abdul Samad"}};
 static final int[][] JUZ_START={{1,1},{2,142},{2,253},{3,93},{4,24},{4,148},{5,82},{6,111},{7,88},{8,41},{9,93},{11,6},{12,53},{15,1},{17,1},{18,75},{21,1},{23,1},{25,21},{27,56},{29,46},{33,31},{36,28},{39,32},{41,47},{46,1},{51,31},{58,1},{67,1},{78,1}};

 // ---------- player premium themes (Settings) ----------
 String playerThemeId(){String t=P.getString("player_theme","emerald");
  return t.equals("midnight")||t.equals("royal")||t.equals("ivory")?t:"emerald";}
 // {bgTop,bgMid,bgBottom,accent,card,text,muted}
 int[] playerThemeColors(){
  switch(playerThemeId()){
   case "midnight":return new int[]{0xFF16265C,0xFF0B1736,0xFF050B1D,0xFFD8B45E,0xFF1B2A52,0xFFF3EBD8,0xFFA9B8D8};
   case "royal":return new int[]{0xFF4B1E63,0xFF2D123F,0xFF170A24,0xFFE8B4A0,0xFF3A1B50,0xFFF7EAF2,0xFFCDB3D8};
   case "ivory":return new int[]{0xFFFFF8EA,0xFFF1E8CF,0xFFE7EDDA,0xFF8A6D1F,0xFFFFFFFF,0xFF17352B,0xFF52665A};
   default:return new int[]{0xFF14532D,0xFF0B3527,0xFF041A13,0xFFC9A44C,0xFF10382A,0xFFF3EBD8,0xFFA9BFA9};}}
 String reciterName(){String r=P.getString("reciter","ar.alafasy");
  for(String[] x:RECITERS)if(x[0].equals(r))return x[1];return RECITERS[0][1];}
 int juzOf(int surah){int j=1;for(int i=0;i<30;i++)if(JUZ_START[i][0]<=surah)j=i+1;return j;}
 java.util.List<Integer> csvInts(String key){java.util.List<Integer> out=new ArrayList<>();
  for(String x:P.getString(key,"").split(","))try{if(!x.trim().isEmpty())out.add(Integer.parseInt(x.trim()));}catch(Exception e){}
  return out;}
 void saveCsv(String key,java.util.List<Integer> v){StringBuilder b=new StringBuilder();
  for(int x:v){if(b.length()>0)b.append(",");b.append(x);}P.edit().putString(key,b.toString()).apply();}
 // ---------- multiple playlists ----------
 void ensurePlaylists(){
  if(P.getInt("playlist_count",0)<=0){
   P.edit().putInt("playlist_count",1)
    .putString("playlist_name_0",L("আমার Playlist","My Playlist"))
    .putString("playlist_list_0",P.getString("playlist_surahs",""))
    .putInt("playlist_active",0).apply();}}
 int playlistCount(){ensurePlaylists();return Math.max(1,P.getInt("playlist_count",1));}
 String playlistName(int i){ensurePlaylists();
  String n=P.getString("playlist_name_"+i,"");return n.isEmpty()?("Playlist "+(i+1)):n;}
 java.util.List<Integer> playlistList(int i){ensurePlaylists();return csvInts("playlist_list_"+i);}
 int activePlaylist(){ensurePlaylists();
  int a=P.getInt("playlist_active",0);return a<0||a>=playlistCount()?0:a;}
 java.util.List<Integer> activePlaylistList(){return playlistList(activePlaylist());}
 void saveActivePlaylist(java.util.List<Integer> v){
  saveCsv("playlist_list_"+activePlaylist(),v);
  if(activePlaylist()==0)saveCsv("playlist_surahs",v);}
 void savePlaylistList(int i,java.util.List<Integer> v){
  saveCsv("playlist_list_"+i,v);if(i==0)saveCsv("playlist_surahs",v);}
 int createPlaylist(String name){
  ensurePlaylists();int i=playlistCount();
  String n=name==null?"":name.trim();if(n.isEmpty())n="Playlist "+(i+1);
  P.edit().putInt("playlist_count",i+1).putString("playlist_name_"+i,n)
   .putString("playlist_list_"+i,"").putInt("playlist_active",i).apply();
  return i;}
 boolean inAnyPlaylist(int surah){
  for(int i=0;i<playlistCount();i++)if(playlistList(i).contains(surah))return true;return false;}
 // Add-playlist sheet: every playlist, save to an existing one, or make a new one
 void addToPlaylistDialog(int surah){
  ensurePlaylists();
  LinearLayout box=col();box.setPadding(dp(18),dp(8),dp(18),dp(8));
  box.addView(tv(L("কোন Playlist-এ save করবেন?","Save to which playlist?"),15,TX,true));
  final AlertDialog[] holder=new AlertDialog[1];
  for(int i=0;i<playlistCount();i++){final int idx=i;
   boolean has=playlistList(i).contains(surah);
   LinearLayout r=row();r.setPadding(dp(4),dp(11),dp(4),dp(11));
   r.addView(iconCircle(has?"check":"list",has?GOLD:CARD2,has?0xFF1C2A1A:ACC,42));
   LinearLayout t=col();t.setPadding(dp(12),0,dp(8),0);
   t.addView(tv(playlistName(i),15.5f,TX,true));
   t.addView(tv(num(playlistList(i).size())+L("টি সূরা"," surahs")
     +(has?L(" • এই সূরা আছে ✓"," • this surah is in it ✓"):""),12.5f,MUT,false));
   r.addView(t,new LinearLayout.LayoutParams(0,-2,1));
   r.addView(tv(has?"✓":"+",20,has?GOLD:MUT,true));
   r.setOnClickListener(v->{
    java.util.List<Integer> cur=playlistList(idx);
    if(cur.contains(surah)){cur.remove((Integer)surah);
     toast(L("Playlist থেকে বাদ: ","Removed from ")+playlistName(idx));}
    else{cur.add(surah);
     toast(L("Save হয়েছে ✓ ","Saved ✓ ")+playlistName(idx));}
    savePlaylistList(idx,cur);
    P.edit().putInt("playlist_active",idx).apply();
    if(holder[0]!=null)holder[0].dismiss();
    show(screen,false,true);});
   box.addView(r);}
  EditText nameIn=new EditText(this);
  nameIn.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);nameIn.setTypeface(SANS);
  nameIn.setHint(L("নতুন Playlist-এর নাম লিখুন…","New playlist name…"));
  nameIn.setTextColor(TX);nameIn.setHintTextColor(MUT);
  box.addView(nameIn);
  Button mk=btn("＋ "+L("নতুন Playlist বানিয়ে save করুন","Create new playlist & save"),true);
  mk.setOnClickListener(v->{
   int idx=createPlaylist(nameIn.getText().toString());
   java.util.List<Integer> cur=new ArrayList<>();cur.add(surah);
   savePlaylistList(idx,cur);
   toast(L("নতুন Playlist-এ save হয়েছে ✓ ","Saved to new playlist ✓ ")+playlistName(idx));
   if(holder[0]!=null)holder[0].dismiss();
   show(screen,false,true);});
  box.addView(mk);
  ScrollView sv=new ScrollView(this);sv.addView(box);
  holder[0]=dlg().setTitle(L("Add playlist — সূরা ","Add playlist — Surah ")+Data.SURAH_BN[surah-1])
   .setView(sv).setNegativeButton(L("বন্ধ","Close"),null).show();}
 void pushRecent(int n){java.util.List<Integer> r=csvInts("recent_surahs");r.remove((Integer)n);r.add(0,n);
  while(r.size()>10)r.remove(r.size()-1);saveCsv("recent_surahs",r);}
 SensorManager sm; float azimuth=0,smoothAzimuth=-999f; boolean qiblaAligned=false; View compassView; TextView compassTxt;
 TextView countdownTxt; double countdownTargetH=-1; ArcView countdownArc; double countdownStartH=0;
 boolean countdownRamadan=false; long countdownRamadanMs=0;
 int BG,CARD,CARD2,TX,MUT,ACC,GOLD,LINE,SAGE,DEEP; boolean dark=true;
 static Typeface SERIF,SANS,SEMIB,ARAB;
 // quran cache
 static class Surah{int n;String ar,en,mean,type;int ayahs;List<String[]> verses=new ArrayList<>();}
 static List<Surah> surahs=null; int curSurah=1;
 static final String[] PRAY_BN={"ফজর","সূর্যোদয়","যোহর","আসর","মাগরিব","এশা"};
 static final String[] PRAY_EN={"Fajr","Sunrise","Dhuhr","Asr","Maghrib","Isha"};
 int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
 String locName(){return P.getString("loc","ঢাকা");}
 boolean en(){return P.getString("lang","bn").equals("en");}
 String L(String bn,String en){return en()?en:bn;}
 double lat(){return Double.parseDouble(P.getString("lat","23.8103"));}
 double lng(){return Double.parseDouble(P.getString("lng","90.4125"));}
 double tz(){String v=P.getString("loc_tz",""); if(!v.isEmpty())try{return Double.parseDouble(v);}catch(Exception e){}
  return TimeZone.getDefault().getOffset(System.currentTimeMillis())/3600000.0;}
 boolean inBangladesh(){double la=lat(),ln=lng();return la>=20.5&&la<=26.8&&ln>=88.0&&ln<=92.8;}
 int[] hijriAdj(Calendar c){Calendar x=(Calendar)c.clone();x.add(Calendar.DAY_OF_MONTH,P.getInt("hijri_off",0));return Prayer.hijri(x);}
 String fmtT(double h){String f=Prayer.fmt(h);if(!en())return f;
  StringBuilder b=new StringBuilder();for(char ch:f.toCharArray())b.append(ch>='০'&&ch<='৯'?(char)('0'+ch-'০'):ch);return b.toString();}
 String num(int n){return en()?String.valueOf(n):Prayer.bn(n);}
 Prayer.Times times(Calendar c){return Prayer.calc(c,lat(),lng(),tz());}
 double off(String k){return P.getInt("off_"+k,0)/60.0;}
 double sehriEnd(Calendar c){double f=times(c).fajr;return Math.min(f-1/60.0,f-5/60.0+off("sehri"));}
 double iftar(Calendar c){double m=times(c).maghrib;return Math.max(m,m+off("iftar"));}
 void applyTheme(){
  String m=P.getString("theme","dark");
  if(m.equals("system")){int u=getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK;
   dark=u==android.content.res.Configuration.UI_MODE_NIGHT_YES;}
  else dark=m.equals("dark")||m.equals("mid");
  if(dark){BG=0xFF041A13;CARD=0xFF0A2B20;CARD2=0xFF10382A;TX=0xFFF3EBD8;MUT=0xFFA9BFA9;ACC=0xFF8FC1A0;GOLD=0xFFC9A44C;LINE=0xFF1D4A38;SAGE=0xFF7FA98C;DEEP=0xFF06231B;}
  else if(m.equals("mid")){BG=0xFF10281F;CARD=0xFF18382B;CARD2=0xFF1F4636;TX=0xFFF3EBD8;MUT=0xFFB9CDB4;ACC=0xFF9CC8AA;GOLD=0xFFD8B45E;LINE=0xFF2A5B44;SAGE=0xFF8FB99A;DEEP=0xFF0B3527;}
  else{BG=0xFFF6F1E6;CARD=0xFFFFFDF7;CARD2=0xFFE9EFE0;TX=0xFF17352B;MUT=0xFF4F6254;ACC=0xFF3F6B4C;GOLD=0xFF8A6D1F;LINE=0xFFDFE4D2;SAGE=0xFF5F8663;DEEP=0xFF1E4636;}
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
  try{android.view.WindowInsetsController ic=getWindow().getInsetsController();
   if(ic!=null)ic.setSystemBarsAppearance(dark?0:android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);}catch(Exception e){}
 }
 @Override protected void onCreate(Bundle b){super.onCreate(b);
  instance=this;P=getSharedPreferences("ramadan",MODE_PRIVATE);applyTheme();
  if(SERIF==null)try{SERIF=Typeface.createFromAsset(getAssets(),"fonts/serif_bn_bold.ttf");
   SANS=Typeface.createFromAsset(getAssets(),"fonts/sans_bn.ttf");
   SEMIB=Typeface.createFromAsset(getAssets(),"fonts/sans_bn_semi.ttf");
   ARAB=Typeface.createFromAsset(getAssets(),"fonts/naskh_ar.ttf");}catch(Exception e){}
  root=new FrameLayout(this);root.setBackgroundColor(BG);setContentView(root);
  int openSurah=getIntent()!=null?getIntent().getIntExtra("open_player_surah",0):0;
  if(openSurah>=1&&openSurah<=114){curSurah=openSurah;screen="player";}
  int openSeerah=getIntent()!=null?getIntent().getIntExtra("open_seerah_audio",-1):-1;
  if(openSeerah>=0&&openSeerah<Seerah.AUDIO.length){curSeerahAudio=openSeerah;screen="seerahplayer";}
  if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
   android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::onBackPressed);
  sm=(SensorManager)getSystemService(SENSOR_SERVICE);
  if(b!=null){screen=b.getString("screen","home");curSurah=b.getInt("curSurah",1);
   String st=b.getString("stack","");if(!st.isEmpty())for(String x:st.split(","))stack.addLast(x);}
  BackupManager.migrate(this);BackupManager.schedule(this);splash(); scheduleAll(this); loadQuran(()->{});
 }
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);
  int openSurah=i!=null?i.getIntExtra("open_player_surah",0):0;
  if(openSurah>=1&&openSurah<=114&&!splashActive){curSurah=openSurah;show("player",true);return;}
  int openSeerah=i!=null?i.getIntExtra("open_seerah_audio",-1):-1;
  if(openSeerah>=0&&openSeerah<Seerah.AUDIO.length&&!splashActive)openSeerahPlayer(openSeerah);}
 void sensorForScreen(){
  // Compass sensor only while the Qibla page is open — everywhere else
  // it just burns battery and CPU on every page.
  try{sm.unregisterListener(this);
   if(screen.equals("qibla")){Sensor s=sm.getDefaultSensor(Sensor.TYPE_ORIENTATION);
    if(s!=null)sm.registerListener(this,s,SensorManager.SENSOR_DELAY_UI);}}catch(Exception e){}}
 @Override protected void onResume(){super.onResume();
  sensorForScreen();
  applyTheme();scheduleAll(this);
  String dk=new SimpleDateFormat("yyyyMMdd",Locale.US).format(Calendar.getInstance().getTime());
  if(!splashActive&&root.getChildCount()>0&&!dk.equals(lastDayKey)&&!lastDayKey.isEmpty())show(screen,false,true);
  lastDayKey=dk;startTicker();BackupManager.schedule(this);BackupManager.maybeCatchUp(this);
 }
 @Override public void onConfigurationChanged(android.content.res.Configuration cfg){super.onConfigurationChanged(cfg);
  applyTheme();if(!splashActive)show(screen,false,true);}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);
  b.putString("screen",screen);b.putInt("curSurah",curSurah);
  StringBuilder sb=new StringBuilder();for(String x:stack){if(sb.length()>0)sb.append(",");sb.append(x);}
  b.putString("stack",sb.toString());if(scroll!=null)scrollMap.put(screen,scroll.getScrollY());}
 @Override protected void onPause(){super.onPause();sm.unregisterListener(this);stopTicker();
  if(scroll!=null)scrollMap.put(screen,scroll.getScrollY());}
 @Override protected void onDestroy(){stopAudio();super.onDestroy();}
 public void onSensorChanged(SensorEvent e){
  // smooth the needle: low-pass filter with wrap-around so the dial
  // glides instead of jittering with every sensor sample
  float raw=e.values[0];
  if(smoothAzimuth<-900f)smoothAzimuth=raw;
  float d=((raw-smoothAzimuth+540f)%360f)-180f;
  smoothAzimuth=(smoothAzimuth+d*0.18f+360f)%360f;
  azimuth=smoothAzimuth;
  if(compassView!=null)compassView.invalidate();
  if(compassTxt!=null)compassTxt.setText(compassText());
  double q=Prayer.qibla(lat(),lng());
  double diff=Math.abs(((q-azimuth)%360+360)%360); if(diff>180)diff=360-diff;
  boolean aligned=compassView!=null&&diff<5;
  if(aligned&&!qiblaAligned){ // gentle buzz once when facing the Kaaba
   try{Vibrator vb=(Vibrator)getSystemService(VIBRATOR_SERVICE);
    if(vb!=null)vb.vibrate(VibrationEffect.createOneShot(60,VibrationEffect.DEFAULT_AMPLITUDE));}catch(Exception ignored){}}
  qiblaAligned=aligned;}
 public void onAccuracyChanged(Sensor s,int a){}
 String compassText(){double q=Prayer.qibla(lat(),lng());
  double diff=((q-azimuth)%360+360)%360; if(diff>180)diff-=360;
  return "কিবলা "+Prayer.bn((int)Math.round(q))+"° • "+(Math.abs(diff)<5?"ঠিক দিকে আছেন ✓":diff>0?"ডানে "+Prayer.bn((int)Math.abs(diff))+"° ঘুরুন":"বামে "+Prayer.bn((int)Math.abs(diff))+"° ঘুরুন");}
 void startTicker(){stopTicker();ticker=new Runnable(){public void run(){
   try{
    Calendar now=Calendar.getInstance();
    String dk=new SimpleDateFormat("yyyyMMddHHmm",Locale.US).format(now.getTime());
    if(screen.equals("home")&&countdownTxt!=null&&countdownRamadan){
     long diff=countdownRamadanMs-now.getTimeInMillis();
     if(diff<=0||!dk.substring(0,8).equals(lastDayKey)){lastDayKey=dk.substring(0,8);show("home",false,true);}
     else{countdownTxt.setText(remainDHMS(diff));
      if(countdownArc!=null){countdownArc.frac=Math.max(0,Math.min(1,1-diff/(40.0*86400000L)));countdownArc.invalidate();}
      if(now.get(Calendar.SECOND)==0&&now.get(Calendar.MINUTE)%10==0)show("home",false,true);}}
    else if(screen.equals("home")&&countdownTxt!=null&&countdownTargetH>=0){
     double curH=now.get(Calendar.HOUR_OF_DAY)+now.get(Calendar.MINUTE)/60.0+now.get(Calendar.SECOND)/3600.0;
     double cmp=countdownTargetH>=24?curH+24:curH;
     if(cmp>=countdownTargetH||!dk.substring(0,8).equals(lastDayKey)){lastDayKey=dk.substring(0,8);show("home",false,true);}
     else{countdownTxt.setText(remainHMS(countdownTargetH,now));
      if(countdownArc!=null){double span=countdownTargetH-countdownStartH;
       countdownArc.frac=span>0?Math.max(0,Math.min(1,(cmp-countdownStartH)/span)):0;
       countdownArc.invalidate();}
      if(now.get(Calendar.SECOND)==0&&now.get(Calendar.MINUTE)%10==0)show("home",false,true);}}
   }catch(Exception e){}
   H.postDelayed(this,1000);}};H.postDelayed(ticker,1000);}
 void stopTicker(){if(ticker!=null)H.removeCallbacks(ticker);}
 // ---------- UI helpers ----------
 GradientDrawable round(int color,int r,int stroke){GradientDrawable g=new GradientDrawable();
  g.setColor(color);g.setCornerRadius(dp(r));if(stroke!=0)g.setStroke(dp(1),stroke);return g;}
 TextView tv(String s,float sp,int color,boolean bold){TextView t=new TextView(this);
  // One type scale on every page (dp, immune to phone font-scale):
  // 12.5 caption / 13.5 small / 15 body / 16 subtitle / 17 / 19 / 22 / 26.
  // Anything a page asks for snaps to the scale, so no page drifts.
  if(sp<=12.5f)sp=12.5f;else if(sp<=13.5f)sp=13.5f;else if(sp<=15f)sp=15f;
  else if(sp<=16f)sp=16f;else if(sp<=17.5f)sp=17f;else if(sp<=20f)sp=19f;
  else if(sp<=23f)sp=22f;else if(sp<=27f)sp=26f;
  t.setText(s);t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,sp);t.setTextColor(color);t.setLineSpacing(dp(3),1.12f);
  t.setTypeface(bold&&sp>=16.5f&&SERIF!=null?SERIF:bold&&SEMIB!=null?SEMIB:SANS);
  t.setIncludeFontPadding(true);return t;}
 TextView heading(String s,float sp,int color){TextView t=tv(s,sp,color,true);
  if(SERIF!=null)t.setTypeface(SERIF);t.setLetterSpacing(0.01f);return t;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);
  l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 LinearLayout card(){LinearLayout l=col();
  GradientDrawable cg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   dark?new int[]{0xFF0D3325,0xFF082619}:new int[]{0xFFFFFFFF,0xFFF3EFE0});
  cg.setCornerRadius(dp(28));cg.setStroke(dp(1),dark?0xFF2A5B44:LINE);
  l.setBackground(cg);l.setClipToOutline(true);
  try{android.util.TypedValue tvv=new android.util.TypedValue();
   getTheme().resolveAttribute(android.R.attr.selectableItemBackground,tvv,true);
   l.setForeground(getDrawable(tvv.resourceId));}catch(Exception e){}
  l.setPadding(dp(19),dp(17),dp(19),dp(17));l.setElevation(dp(6));
  l.setOutlineAmbientShadowColor(dark?0xFF000000:0xFFB9C4A8);
  l.setOutlineSpotShadowColor(dark?0xFF000000:0xFFB9C4A8);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(16),dp(4),dp(16),dp(4));l.setLayoutParams(lp);return l;}
 LinearLayout hero(String title,String sub){
  FrameLayout f=new FrameLayout(this);
  LinearLayout.LayoutParams flp=new LinearLayout.LayoutParams(-1,-2);
  flp.setMargins(dp(16),dp(8),dp(16),dp(7));f.setLayoutParams(flp);
  GradientDrawable hg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   dark?new int[]{0xFF14532D,0xFF0B3527,0xFF3A2E10}:new int[]{0xFFFFF8EA,0xFFE7EDDA,0xFFF1E3BC});
  hg.setCornerRadius(dp(30));hg.setStroke(dp(1),GOLD);
  f.setBackground(hg);f.setElevation(dp(7));f.setClipToOutline(true);
  f.setForeground(new PatternDrawable());
  LinearLayout l=col();l.setPadding(dp(20),dp(17),dp(76),dp(17));
  l.addView(heading(title,22,dark?TX:DEEP));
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
 class PatternDrawable extends Drawable{
  public void draw(Canvas cv){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);
   p.setColor(dark?0x22C9A44C:0x2E7A9B7E);
   android.graphics.Rect b=getBounds();int step=dp(54);
   cv.save();cv.clipRect(b);
   for(int cx=b.left+step/2;cx<b.right+step;cx+=step)for(int cy=b.top+step/2;cy<b.bottom+step;cy+=step){
    Path pa=new Path();
    for(int i=0;i<16;i++){float r=i%2==0?dp(24):dp(10);double a=Math.PI*i/8;
     float x=cx+(float)(r*Math.cos(a)),y=cy+(float)(r*Math.sin(a));
     if(i==0)pa.moveTo(x,y);else pa.lineTo(x,y);}
    pa.close();cv.drawPath(pa,p);}
   cv.restore();}
  public void setAlpha(int a){}
  public void setColorFilter(ColorFilter cf){}
  public int getOpacity(){return PixelFormat.TRANSLUCENT;}}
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
 LinearLayout iconCircle(String kind,int bg,int fg,int size){return iconCircle(kind,bg,fg,size,24);}
 LinearLayout iconCircle(String kind,int bg,int fg,int size,int iconSize){
  FrameLayout f=new FrameLayout(this);f.setBackground(round(bg,size/2,0));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(size),dp(size));f.setLayoutParams(lp);
  Icon ic=new Icon(kind,fg);FrameLayout.LayoutParams ilp=new FrameLayout.LayoutParams(dp(iconSize),dp(iconSize));
  ilp.gravity=Gravity.CENTER;f.addView(ic,ilp);
  LinearLayout wrap=col();wrap.setGravity(Gravity.CENTER);
  wrap.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));
  wrap.addView(f);return wrap;}
 // Make a whole button tree (wrap + circle + icon) receive the tap, so a
 // tap anywhere on the visible circle works — not only on the outer wrap.
 void clickTree(View v,View.OnClickListener cl){
  v.setClickable(true);v.setFocusable(true);v.setOnClickListener(cl);
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;
   for(int i=0;i<g.getChildCount();i++)clickTree(g.getChildAt(i),cl);}}
 void addGap(LinearLayout l,int h){View v=new View(this);v.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(h)));l.addView(v);}
 Button btn(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);
  b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);b.setTypeface(SEMIB);b.setLetterSpacing(0.01f);
  b.setTextColor(primary?0xFF1C2A1A:TX);b.setMinimumHeight(dp(52));b.setElevation(primary?dp(3):0);
  GradientDrawable bgd=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
   primary?new int[]{0xFFE3C878,GOLD,0xFFB08A2E}:new int[]{CARD2,CARD});
  bgd.setCornerRadius(dp(28));if(!primary)bgd.setStroke(dp(1),LINE);
  android.graphics.drawable.RippleDrawable rip=new android.graphics.drawable.RippleDrawable(
   android.content.res.ColorStateList.valueOf(dark?0x33FFFFFF:0x22000000),bgd,null);
  b.setBackground(rip);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(dp(3),dp(5),dp(3),dp(5));
  b.setLayoutParams(lp);
  b.setPadding(dp(18),dp(12),dp(18),dp(12));
  b.setOnTouchListener((v,ev)->{
   if(ev.getAction()==MotionEvent.ACTION_DOWN)v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start();
   else if(ev.getAction()==MotionEvent.ACTION_UP||ev.getAction()==MotionEvent.ACTION_CANCEL)
    v.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
   return false;});
  return b;}
 TextView chip(String s,boolean sel){TextView t=tv(s,13,sel?(dark?0xFF0B3527:0xFFFFFFFF):TX,true);t.setMinimumHeight(dp(40));t.setGravity(Gravity.CENTER);
  t.setBackground(round(sel?SAGE:CARD2,22,sel?0:LINE));t.setPadding(dp(16),dp(9),dp(16),dp(9));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
  t.setLayoutParams(lp);return t;}
 // professional drawn icons
 class Icon extends View{String kind;int color;Icon(String k,int c){super(MainActivity.this);kind=k;color=c;}
  protected void onMeasure(int w,int h){
   int ws=MeasureSpec.getMode(w)==MeasureSpec.EXACTLY?MeasureSpec.getSize(w):dp(26);
   int hs=MeasureSpec.getMode(h)==MeasureSpec.EXACTLY?MeasureSpec.getSize(h):dp(26);
   setMeasuredDimension(ws,hs);}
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
      cv.drawCircle((float)(12*u+7.5f*u*Math.cos(a)),(float)(11*u+7.5f*u*Math.sin(a)),1.9f*u,p);}
     cv.drawLine(12*u,18.5f*u,12*u,21*u,p);p.setStyle(Paint.Style.FILL);cv.drawCircle(12*u,22*u,1.3f*u,p);break;
    case "book":pa.moveTo(12*u,6*u);pa.cubicTo(9*u,4*u,5*u,4*u,3*u,5*u);pa.lineTo(3*u,20*u);pa.cubicTo(5*u,19*u,9*u,19*u,12*u,21*u);
     pa.cubicTo(15*u,19*u,19*u,19*u,21*u,20*u);pa.lineTo(21*u,5*u);pa.cubicTo(19*u,4*u,15*u,4*u,12*u,6*u);pa.lineTo(12*u,21*u);cv.drawPath(pa,p);break;
    case "person":cv.drawCircle(12*u,8*u,4*u,p);pa.moveTo(4*u,21*u);pa.cubicTo(5*u,15*u,19*u,15*u,20*u,21*u);cv.drawPath(pa,p);break;
    case "moon":pa.moveTo(20*u,15*u);pa.cubicTo(15*u,17*u,9*u,14*u,8*u,9*u);pa.cubicTo(7.5f*u,6*u,9*u,3.5f*u,11*u,3*u);
     pa.cubicTo(6*u,5*u,4*u,9*u,5*u,14*u);pa.cubicTo(6*u,19*u,11*u,21*u,16*u,20*u);pa.cubicTo(18*u,19.5f*u,19.5f*u,17.5f*u,20*u,15*u);cv.drawPath(pa,p);break;
    case "sun":cv.drawCircle(12*u,12*u,4.5f*u,p);
     for(int i=0;i<8;i++){double a=Math.PI*i/4;cv.drawLine((float)(12*u+6.5f*u*Math.cos(a)),(float)(12*u+6.5f*u*Math.sin(a)),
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
    case "gear":{p.setStyle(Paint.Style.FILL);
     for(int i=0;i<8;i++){cv.save();cv.rotate(i*45,12*u,12*u);
      cv.drawRoundRect(10.4f*u,2.2f*u,13.6f*u,7*u,1.2f*u,1.2f*u,p);cv.restore();}
     cv.drawCircle(12*u,12*u,6.4f*u,p);
     p.setColor(dark?0xFF0A2B20:0xFFFFFDF7);cv.drawCircle(12*u,12*u,3.1f*u,p);
     p.setColor(color);p.setStyle(Paint.Style.STROKE);}break;
    case "asr":pa.moveTo(5*u,16*u);pa.cubicTo(7*u,9*u,17*u,9*u,19*u,16*u);cv.drawPath(pa,p);
     cv.drawLine(3*u,20*u,21*u,20*u,p);cv.drawLine(12*u,4*u,12*u,6.5f*u,p);
     cv.drawLine(5.5f*u,6.5f*u,7.5f*u,8.5f*u,p);cv.drawLine(18.5f*u,6.5f*u,16.5f*u,8.5f*u,p);break;
    case "clock":cv.drawCircle(12*u,12*u,9*u,p);pa.moveTo(12*u,7*u);pa.lineTo(12*u,12*u);pa.lineTo(15.5f*u,14*u);cv.drawPath(pa,p);break;
    case "bookmark":pa.moveTo(6*u,3*u);pa.lineTo(18*u,3*u);pa.lineTo(18*u,21*u);pa.lineTo(12*u,16.5f*u);pa.lineTo(6*u,21*u);pa.close();cv.drawPath(pa,p);break;
    case "coin":cv.drawCircle(12*u,12*u,9*u,p);cv.drawCircle(12*u,12*u,5.5f*u,p);
     pa.moveTo(12*u,8*u);pa.lineTo(12*u,16*u);cv.drawPath(pa,p);break;
    case "refresh":pa.moveTo(20*u,12*u);pa.cubicTo(20*u,16.5f*u,16.5f*u,20*u,12*u,20*u);
     pa.cubicTo(7.5f*u,20*u,4*u,16.5f*u,4*u,12*u);pa.cubicTo(4*u,7.5f*u,7.5f*u,4*u,12*u,4*u);
     pa.cubicTo(15*u,4*u,17.5f*u,5.5f*u,19*u,8*u);cv.drawPath(pa,p);
     pa.moveTo(19.5f*u,3.5f*u);pa.lineTo(19*u,8.5f*u);pa.lineTo(14.5f*u,7.5f*u);cv.drawPath(pa,p);break;
    case "folder":pa.moveTo(3*u,6*u);pa.lineTo(9*u,6*u);pa.lineTo(11*u,8.5f*u);pa.lineTo(21*u,8.5f*u);
     pa.lineTo(21*u,19*u);pa.lineTo(3*u,19*u);pa.close();cv.drawPath(pa,p);break;
    case "language":cv.drawCircle(12*u,12*u,9*u,p);cv.drawLine(3*u,12*u,21*u,12*u,p);
     pa.moveTo(12*u,3*u);pa.cubicTo(8*u,7*u,8*u,17*u,12*u,21*u);
     pa.cubicTo(16*u,17*u,16*u,7*u,12*u,3*u);cv.drawPath(pa,p);break;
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
    case "mosque":pa.moveTo(4*u,21*u);pa.lineTo(4*u,13*u);pa.moveTo(20*u,21*u);pa.lineTo(20*u,13*u);
     pa.moveTo(4*u,21*u);pa.lineTo(20*u,21*u);pa.moveTo(7*u,13*u);pa.cubicTo(7*u,8*u,10*u,6*u,12*u,4*u);
     pa.cubicTo(14*u,6*u,17*u,8*u,17*u,13*u);pa.moveTo(10*u,21*u);pa.lineTo(10*u,16*u);
     pa.cubicTo(10*u,13.5f*u,14*u,13.5f*u,14*u,16*u);pa.lineTo(14*u,21*u);cv.drawPath(pa,p);break;
    case "heart":pa.moveTo(12*u,20*u);pa.cubicTo(4*u,14*u,4*u,7*u,8*u,5.5f*u);
     pa.cubicTo(10.5f*u,4.8f*u,12*u,7*u,12*u,8*u);pa.cubicTo(12*u,7*u,13.5f*u,4.8f*u,16*u,5.5f*u);
     pa.cubicTo(20*u,7*u,20*u,14*u,12*u,20*u);cv.drawPath(pa,p);break;
    case "chart":cv.drawLine(4*u,4*u,4*u,20*u,p);cv.drawLine(4*u,20*u,21*u,20*u,p);
     pa.moveTo(7*u,16*u);pa.lineTo(11*u,10*u);pa.lineTo(14*u,13*u);pa.lineTo(19*u,6*u);cv.drawPath(pa,p);break;
    case "shield":pa.moveTo(12*u,3*u);pa.lineTo(19*u,5.5f*u);pa.lineTo(19*u,11*u);
     pa.cubicTo(19*u,16*u,16*u,19.5f*u,12*u,21*u);pa.cubicTo(8*u,19.5f*u,5*u,16*u,5*u,11*u);
     pa.lineTo(5*u,5.5f*u);pa.close();cv.drawPath(pa,p);
     pa.moveTo(8.5f*u,12*u);pa.lineTo(11*u,14.5f*u);pa.lineTo(15.5f*u,9.5f*u);cv.drawPath(pa,p);break;
    case "download":cv.drawLine(12*u,4*u,12*u,15*u,p);pa.moveTo(7*u,11*u);pa.lineTo(12*u,16*u);pa.lineTo(17*u,11*u);
     pa.moveTo(4*u,20*u);pa.lineTo(20*u,20*u);cv.drawPath(pa,p);break;
    case "upload":cv.drawLine(12*u,15*u,12*u,4*u,p);pa.moveTo(7*u,8*u);pa.lineTo(12*u,3*u);pa.lineTo(17*u,8*u);
     pa.moveTo(4*u,20*u);pa.lineTo(20*u,20*u);cv.drawPath(pa,p);break;
    case "back":pa.moveTo(15*u,4*u);pa.lineTo(7*u,12*u);pa.lineTo(15*u,20*u);cv.drawPath(pa,p);break;
    case "prev":p.setStyle(Paint.Style.FILL);pa.moveTo(19*u,5*u);pa.lineTo(9*u,12*u);pa.lineTo(19*u,19*u);pa.close();cv.drawPath(pa,p);
     cv.drawRect(4.5f*u,5*u,7*u,19*u,p);break;
    case "next":p.setStyle(Paint.Style.FILL);pa.moveTo(5*u,5*u);pa.lineTo(15*u,12*u);pa.lineTo(5*u,19*u);pa.close();cv.drawPath(pa,p);
     cv.drawRect(17*u,5*u,19.5f*u,19*u,p);break;
    case "rewind":pa.moveTo(5*u,12*u);pa.cubicTo(5*u,7*u,9*u,4*u,13*u,4.5f*u);pa.cubicTo(17.5f*u,5*u,20*u,8*u,20*u,12*u);
     pa.cubicTo(20*u,16.5f*u,16.5f*u,20*u,12*u,20*u);pa.cubicTo(8*u,20*u,5*u,17*u,4.6f*u,13.5f*u);cv.drawPath(pa,p);
     pa.moveTo(4*u,7*u);pa.lineTo(4.8f*u,12.5f*u);pa.lineTo(9.5f*u,10.5f*u);cv.drawPath(pa,p);break;
    case "forward":pa.moveTo(19*u,12*u);pa.cubicTo(19*u,7*u,15*u,4*u,11*u,4.5f*u);pa.cubicTo(6.5f*u,5*u,4*u,8*u,4*u,12*u);
     pa.cubicTo(4*u,16.5f*u,7.5f*u,20*u,12*u,20*u);pa.cubicTo(16*u,20*u,19*u,17*u,19.4f*u,13.5f*u);cv.drawPath(pa,p);
     pa.moveTo(20*u,7*u);pa.lineTo(19.2f*u,12.5f*u);pa.lineTo(14.5f*u,10.5f*u);cv.drawPath(pa,p);break;
    case "repeat":pa.moveTo(17*u,5*u);pa.lineTo(20*u,8*u);pa.lineTo(17*u,11*u);pa.moveTo(20*u,8*u);pa.lineTo(8*u,8*u);
     pa.cubicTo(5*u,8*u,4*u,10*u,4*u,12*u);pa.moveTo(7*u,19*u);pa.lineTo(4*u,16*u);pa.lineTo(7*u,13*u);
     pa.moveTo(4*u,16*u);pa.lineTo(16*u,16*u);pa.cubicTo(19*u,16*u,20*u,14*u,20*u,12*u);cv.drawPath(pa,p);break;
    case "shuffle":pa.moveTo(3*u,6*u);pa.lineTo(8*u,6*u);pa.cubicTo(13*u,6*u,14*u,18*u,19*u,18*u);pa.lineTo(21*u,18*u);
     pa.moveTo(3*u,18*u);pa.lineTo(8*u,18*u);pa.cubicTo(11*u,18*u,12.5f*u,14.5f*u,14*u,12*u);
     pa.moveTo(16*u,6*u);pa.lineTo(21*u,6*u);pa.moveTo(18.5f*u,3.5f*u);pa.lineTo(21*u,6*u);pa.lineTo(18.5f*u,8.5f*u);
     pa.moveTo(18.5f*u,15.5f*u);pa.lineTo(21*u,18*u);pa.lineTo(18.5f*u,20.5f*u);cv.drawPath(pa,p);break;
    case "volume":pa.moveTo(4*u,9*u);pa.lineTo(8*u,9*u);pa.lineTo(14*u,4*u);pa.lineTo(14*u,20*u);pa.lineTo(8*u,15*u);pa.lineTo(4*u,15*u);pa.close();cv.drawPath(pa,p);
     pa.moveTo(17*u,9*u);pa.cubicTo(18.5f*u,11*u,18.5f*u,13*u,17*u,15*u);cv.drawPath(pa,p);break;
    case "menu":case "grid":
     p.setStyle(Paint.Style.FILL);
     cv.drawRoundRect(4*u,4*u,10.5f*u,10.5f*u,2.2f*u,2.2f*u,p);
     cv.drawRoundRect(13.5f*u,4*u,20*u,10.5f*u,2.2f*u,2.2f*u,p);
     cv.drawRoundRect(4*u,13.5f*u,10.5f*u,20*u,2.2f*u,2.2f*u,p);
     cv.drawRoundRect(13.5f*u,13.5f*u,20*u,20*u,2.2f*u,2.2f*u,p);break;
    case "mail":cv.drawRoundRect(3*u,5*u,21*u,19*u,2.5f*u,2.5f*u,p);
     pa.moveTo(3.5f*u,6.5f*u);pa.lineTo(12*u,13*u);pa.lineTo(20.5f*u,6.5f*u);cv.drawPath(pa,p);break;
    case "palette":pa.moveTo(12*u,3*u);pa.cubicTo(6*u,3*u,3*u,7*u,3*u,12*u);
     pa.cubicTo(3*u,17*u,6.5f*u,21*u,11*u,21*u);pa.cubicTo(13*u,21*u,13.5f*u,19.5f*u,13*u,18*u);
     pa.cubicTo(12.5f*u,16.5f*u,14*u,15.5f*u,16*u,15.5f*u);pa.cubicTo(19*u,15.5f*u,21*u,13*u,21*u,10*u);
     pa.cubicTo(21*u,6*u,17*u,3*u,12*u,3*u);cv.drawPath(pa,p);
     p.setStyle(Paint.Style.FILL);cv.drawCircle(7.5f*u,10*u,1.5f*u,p);cv.drawCircle(12*u,7.5f*u,1.5f*u,p);
     cv.drawCircle(16.5f*u,10*u,1.5f*u,p);break;
    case "theme":cv.drawCircle(12*u,12*u,9*u,p);
     p.setStyle(Paint.Style.FILL);pa.moveTo(12*u,3*u);
     pa.cubicTo(17*u,3*u,21*u,7*u,21*u,12*u);pa.cubicTo(21*u,17*u,17*u,21*u,12*u,21*u);pa.close();
     cv.drawPath(pa,p);break;
    case "chevdown":pa.moveTo(6*u,9*u);pa.lineTo(12*u,15*u);pa.lineTo(18*u,9*u);cv.drawPath(pa,p);break;
    case "chevright":pa.moveTo(9*u,5*u);pa.lineTo(15*u,12*u);pa.lineTo(9*u,19*u);cv.drawPath(pa,p);break;
    case "list":cv.drawLine(8*u,6*u,21*u,6*u,p);cv.drawLine(8*u,12*u,21*u,12*u,p);cv.drawLine(8*u,18*u,21*u,18*u,p);
     p.setStyle(Paint.Style.FILL);cv.drawCircle(4*u,6*u,1.4f*u,p);cv.drawCircle(4*u,12*u,1.4f*u,p);cv.drawCircle(4*u,18*u,1.4f*u,p);break;
    case "trash":pa.moveTo(5*u,6*u);pa.lineTo(19*u,6*u);pa.moveTo(9*u,6*u);pa.lineTo(9.5f*u,3.5f*u);pa.lineTo(14.5f*u,3.5f*u);pa.lineTo(15*u,6*u);pa.moveTo(7*u,6*u);pa.lineTo(8*u,20*u);pa.lineTo(16*u,20*u);pa.lineTo(17*u,6*u);pa.moveTo(10.5f*u,10*u);pa.lineTo(10.8f*u,16*u);pa.moveTo(13.5f*u,10*u);pa.lineTo(13.2f*u,16*u);cv.drawPath(pa,p);break;
    case "plus":pa.moveTo(12*u,5*u);pa.lineTo(12*u,19*u);pa.moveTo(5*u,12*u);pa.lineTo(19*u,12*u);cv.drawPath(pa,p);break;
    case "x":pa.moveTo(6*u,6*u);pa.lineTo(18*u,18*u);pa.moveTo(18*u,6*u);pa.lineTo(6*u,18*u);cv.drawPath(pa,p);break;
    default:cv.drawCircle(12*u,12*u,8*u,p);
   }}}
 LinearLayout iconBtn(String kind,String label,boolean sel,View.OnClickListener cl){
  LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(dp(6),dp(7),dp(6),dp(5));
  Icon ic=new Icon(kind,sel?GOLD:MUT);ic.setContentDescription(label);l.setContentDescription(label);l.setMinimumHeight(dp(52));l.addView(ic);
  TextView t=tv(label,11,sel?GOLD:MUT,sel);t.setGravity(Gravity.CENTER);l.addView(t);
  if(sel)l.setBackground(round(CARD2,14,0));
  l.setOnClickListener(cl);return l;}
 // ---------- navigation ----------
 void splash(){splashActive=true;
  FrameLayout f=new FrameLayout(this);f.setBackgroundColor(dark?DEEP:BG);
  f.setForeground(new PatternDrawable());
  LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(dp(36),0,dp(36),0);
  ImageView im=new ImageView(this);im.setImageResource(R.mipmap.ic_launcher);
  im.setLayoutParams(new LinearLayout.LayoutParams(dp(132),dp(132)));l.addView(im);
  addGap(l,20);
  TextView t=heading("My Ramadan",32,dark?0xFFF3EBD8:DEEP);t.setGravity(Gravity.CENTER);l.addView(t);
  TextView en=tv("v"+VERSION,13,0xFFC9A44C,true);en.setGravity(Gravity.CENTER);
  en.setLetterSpacing(0.18f);l.addView(en);
  addGap(l,14);
  View div=new View(this);div.setBackgroundColor(GOLD);
  LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(dp(64),dp(2));
  dlp.gravity=Gravity.CENTER_HORIZONTAL;div.setLayoutParams(dlp);l.addView(div);
  addGap(l,16);
  TextView w=tv(L("আসসালামু আলাইকুম ওয়া রাহমাতুল্লাহ\nরমজান, নামাজ ও শান্তির সঙ্গী ইনশাআল্লাহ","Assalamu alaikum\nRamadan, prayer & peace"),16,dark?0xFFD8E4D2:MUT,false);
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
  TextView tap=tv(L("চালিয়ে যেতে tap করুন","Tap to continue"),12.5f,dark?0xFF9DB8A4:MUT,false);tap.setGravity(Gravity.CENTER);l.addView(tap);
  f.addView(l,new FrameLayout.LayoutParams(-1,-1));
  root.removeAllViews();root.addView(f);
  l.setAlpha(0f);l.setScaleX(0.96f);l.setScaleY(0.96f);
  l.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650)
   .setInterpolator(new DecelerateInterpolator()).start();
  final boolean[] done={false};
  Runnable open=()->{if(done[0])return;done[0]=true;splashActive=false;
   if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},5);
   f.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(320)
    .setInterpolator(new AccelerateInterpolator())
    .withEndAction(()->{show(screen.equals("home")?"home":screen,false);if(P.getBoolean("auto_update",true))checkUpdate(false);}).start();};
  splashOpen=open;
  final long t0=System.currentTimeMillis();
  Runnable r=new Runnable(){public void run(){if(done[0])return;
   long e=System.currentTimeMillis()-t0;float frac=Math.min(1f,e/2400f);
   fill.setLayoutParams(new FrameLayout.LayoutParams((int)(dp(210)*frac),-1));
   if(frac<1f)H.postDelayed(this,16);else open.run();}};
  splashTick=r;H.postDelayed(r,16);
  f.setOnClickListener(v->{fill.setLayoutParams(new FrameLayout.LayoutParams(dp(210),-1));
   H.postDelayed(open,140);});
 }
 void show(String scr,boolean push){show(scr,push,false,false);}
 void show(String scr,boolean push,boolean silent){show(scr,push,silent,false);}
 void show(String scr,boolean push,boolean silent,boolean back){
  if(scroll!=null&&!silent)scrollMap.put(screen,scroll.getScrollY());
  int keepScroll=silent&&scroll!=null?scroll.getScrollY():(back?scrollMap.getOrDefault(scr,0):0);
  if(scr.equals("profile"))scr="settings"; // Profile removed in v6.3
  if(push&&!scr.equals(screen)){
   if(stack.contains(scr)){while(!stack.isEmpty()&&!stack.peek().equals(scr))stack.pop();if(!stack.isEmpty())stack.pop();}
   else stack.push(screen);}
  screen=scr;compassView=null;compassTxt=null;countdownTxt=null;countdownArc=null;countdownRamadan=false;
  if(sm!=null)sensorForScreen();
  LinearLayout shell=col();
  GradientDrawable shellBg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   dark?new int[]{0xFF07271D,0xFF041A13,0xFF03130E}:new int[]{0xFFFFF8EA,0xFFF6F1E6,0xFFEEF2E2});
  shell.setBackground(shellBg);
  boolean fullPlayer=scr.equals("player")||scr.equals("seerahplayer");
  if(!fullPlayer)shell.addView(header(scr));
  scroll=new ScrollView(this);scroll.setFillViewport(true);
  page=col();page.setPadding(0,dp(2),0,dp(36));scroll.setClipToPadding(false);
  scroll.addView(page);
  shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  View mini=miniPlayer(scr);if(mini!=null)shell.addView(mini);
  if(!fullPlayer)shell.addView(bottomNav(scr));
  root.removeAllViews();root.addView(shell);
  switch(scr){
   case "calendar":pageCalendar();break;
   case "ibadah":pageIbadah();break;
   case "quran":pageQuran();break;
   case "hadith":pageHadith();break;
   case "surah":pageSurah();break;
   case "player":pagePlayer();break;
   case "seerahplayer":pageSeerahPlayer();break;
   case "dua":pageDua();break;
   case "qibla":pageQibla();break;
   case "notifications":pageNotifications();break;
   case "settings":pageSettings();break;
   case "privacy":pagePrivacy();break;
   case "developer":pageDeveloper();break;
   case "features":pageFeatures();break;
   case "tasbih":pageTasbih();break;
   case "names":pageNames();break;
   case "zakat":pageZakat();break;
   case "location":pageLocation();break;
   case "search":pageSearch();break;
   case "menu":pageMenu();break;
   case "seerah":pageSeerah();break;
   case "seerahch":pageSeerahChapter();break;
   case "pillars":pagePillars();break;
   case "pillar":pagePillar();break;
   case "downloads":pageDownloads();break;
   case "playlist":pagePlaylist();break;
   default:pageHome();
  }
  if(keepScroll>0){final String fs=scr;final int fy=keepScroll;
   // Back must land exactly where the user was (e.g. the same surah in
   // the list) — re-apply after layout in case the first scroll clamped
   // before the long list was measured. Never yank a user who scrolled on.
   scroll.post(()->scroll.scrollTo(0,fy));
   for(long d:new long[]{80,250})H.postDelayed(()->{
    if(screen.equals(fs)&&scroll!=null&&scroll.getScrollY()<fy-dp(4))
     scroll.scrollTo(0,fy);},d);}
  else scroll.post(()->scroll.scrollTo(0,keepScroll));
  // smooth page transition: content only (header + bottom nav stay still),
  // no stagger flash, and silent refreshes never re-animate
  if(!silent){
   page.setAlpha(0f);page.setTranslationX(back?-dp(20):dp(20));
   page.setLayerType(View.LAYER_TYPE_HARDWARE,null);
   page.animate().alpha(1f).translationX(0).setDuration(210)
    .setInterpolator(new DecelerateInterpolator())
    .withEndAction(()->{if(page!=null)page.setLayerType(View.LAYER_TYPE_NONE,null);}).start();}
 }
 LinearLayout header(String scr){
  LinearLayout h=row();h.setPadding(dp(10),dp(10),dp(10),dp(6));
  boolean main=Arrays.asList("home","calendar","ibadah","quran","hadith","settings").contains(scr);
  float widthDp=getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density;
  if(!main){LinearLayout b=iconCircle("back",CARD2,ACC,38,21);
   b.setContentDescription(L("পেছনে","Back"));
   b.setOnClickListener(v->onBackPressed());h.addView(b);}
  else{
   FrameLayout logoF=new FrameLayout(this);
   logoF.setBackground(round(dark?0xFF33523F:0xFFDCE6D2,18,0));
   logoF.setLayoutParams(new LinearLayout.LayoutParams(dp(38),dp(38)));
   Icon mi=new Icon("mosque",dark?0xFFF3EBD8:DEEP);
   FrameLayout.LayoutParams mlp=new FrameLayout.LayoutParams(dp(22),dp(22));
   mlp.gravity=Gravity.CENTER;logoF.addView(mi,mlp);
   logoF.setContentDescription("My Ramadan Home");
   logoF.setOnClickListener(v->{stack.clear();show("home",false);});
   h.addView(logoF);}
  LinearLayout tt=col();tt.setPadding(dp(8),0,dp(4),0);
  TextView title=heading("My Ramadan",16,TX);
  title.setLetterSpacing(0f);
  title.setMaxLines(1);title.setSingleLine(true);
  tt.addView(title);
  tt.addView(tv("v"+VERSION,12,MUT,false));
  h.addView(tt,new LinearLayout.LayoutParams(0,-2,1));
  // Tidy top bar: logo + name on the left; on the right one neat row of
  // equal 38dp circles in the usual order — Search, Notifications, Menu.
  // No Location up here: it lives inside Timer/Calendar where it is used.
  LinearLayout srch=iconCircle("search",CARD,ACC,38,21);srch.setContentDescription(L("খুঁজুন","Search"));
  srch.setOnClickListener(v->show("search",true));h.addView(srch);addGapH(h,7);
  LinearLayout bell=iconCircle("bell",CARD,ACC,38,21);bell.setContentDescription("Notifications");
  bell.setOnClickListener(v->show("notifications",true));h.addView(bell);addGapH(h,7);
  LinearLayout menuB=iconCircle("grid",GOLD,0xFF1C2A1A,38,19);menuB.setContentDescription("Menu");
  menuB.setOnClickListener(v->show("menu",true));h.addView(menuB);
  return h;
 }
 void addGapH(LinearLayout l,int w){View v=new View(this);
  v.setLayoutParams(new LinearLayout.LayoutParams(dp(w),1));l.addView(v);}
 FrameLayout bottomNav(String scr){
  FrameLayout wrap=new FrameLayout(this);
  wrap.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(100)));wrap.setClipChildren(false);wrap.setClipToPadding(false);
  LinearLayout n=row();n.setBackground(round(CARD,30,LINE));n.setElevation(dp(6));
  n.setPadding(dp(8),dp(6),dp(8),dp(6));
  FrameLayout.LayoutParams nlp=new FrameLayout.LayoutParams(-1,dp(72));
  nlp.setMargins(dp(16),0,dp(16),dp(10));nlp.gravity=Gravity.BOTTOM;
  wrap.addView(n,nlp);
  String[][] items={{"calendar","ক্যালেন্ডার","Calendar","calendar"},
   {"ibadah","ইবাদত","Ibadah","beads"},null,
   {"quran","কুরআন","Quran","book"},{"settings","সেটিংস","Settings","gear"}};
  for(String[] it:items){
   if(it==null){View sp=new View(this);
    n.addView(sp,new LinearLayout.LayoutParams(0,-2,1));continue;}
   boolean sel=scr.equals(it[0])||(it[0].equals("quran")&&Arrays.asList("surah","hadith","downloads","playlist").contains(scr))
    ||(it[0].equals("ibadah")&&Arrays.asList("dua","tasbih","names","zakat","qibla","seerah","seerahch","pillars","pillar").contains(scr))
    ||(it[0].equals("settings")&&Arrays.asList("privacy","developer","features","location","notifications").contains(scr));
   LinearLayout b=col();b.setGravity(Gravity.CENTER);b.setPadding(dp(2),dp(4),dp(2),dp(4));
   if(sel)b.setBackground(round(dark?0xFF2C5B44:0xFFDCE6D2,24,0));
   Icon ic=new Icon(it[3],sel?(dark?0xFFF3EBD8:DEEP):MUT);
   LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(dp(24),dp(24));
   ilp.gravity=Gravity.CENTER_HORIZONTAL;ic.setLayoutParams(ilp);b.addView(ic);
   TextView bn=tv(en()?it[2]:it[1],12,sel?TX:MUT,sel);bn.setGravity(Gravity.CENTER);
   bn.setSingleLine(true);bn.setIncludeFontPadding(false);b.addView(bn);
   b.setContentDescription(it[2]);b.setMinimumHeight(dp(56));
   b.setOnClickListener(v->{if(screen.equals(it[0])){if(scroll!=null)scroll.smoothScrollTo(0,0);return;}
    stack.clear();scrollMap.remove(it[0]);show(it[0],false);});
   n.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
  // raised centre Timer button: always visible, app opens here (home)
  boolean homeSel=scr.equals("home");
  LinearLayout centre=col();centre.setGravity(Gravity.CENTER_HORIZONTAL);
  centre.setContentDescription("Timer");centre.setElevation(dp(10));centre.setClipChildren(false);
  FrameLayout circ=new FrameLayout(this);
  circ.setBackground(round(homeSel?GOLD:(dark?0xFF2C5B44:0xFFDCE6D2),25,homeSel?0xFFF3EBD8:GOLD));
  circ.setElevation(dp(10));
  Icon ci=new Icon("clock",homeSel?0xFF1C2A1A:(dark?0xFFF3EBD8:DEEP));
  FrameLayout.LayoutParams cilp=new FrameLayout.LayoutParams(dp(24),dp(24));
  cilp.gravity=Gravity.CENTER;circ.addView(ci,cilp);
  LinearLayout.LayoutParams cirlp=new LinearLayout.LayoutParams(dp(50),dp(50));
  cirlp.gravity=Gravity.CENTER_HORIZONTAL;centre.addView(circ,cirlp);
  TextView cl=tv(en()?"Timer":"টাইমার",12,homeSel?GOLD:MUT,homeSel);
  cl.setGravity(Gravity.CENTER);cl.setSingleLine(true);cl.setIncludeFontPadding(false);
  LinearLayout.LayoutParams cllp=new LinearLayout.LayoutParams(-1,-2);
  cllp.topMargin=dp(2);centre.addView(cl,cllp);
  centre.setOnClickListener(v->{if(screen.equals("home")){if(scroll!=null)scroll.smoothScrollTo(0,0);return;}
   stack.clear();scrollMap.remove("home");show("home",false);});
  FrameLayout.LayoutParams clp=new FrameLayout.LayoutParams(dp(56),dp(72));
  clp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;wrap.addView(centre,clp);centre.bringToFront();
  return wrap;
 }
 @Override public void onBackPressed(){
  if(splashActive){splashActive=false;if(splashTick!=null)H.removeCallbacks(splashTick);finish();return;}
  if(!stack.isEmpty()){show(stack.pop(),false,false,true);return;}
  if(!screen.equals("home")){show("home",false,false,true);return;}
  super.onBackPressed();
 }
 AlertDialog.Builder dlg(){return new AlertDialog.Builder(this,dark?android.R.style.Theme_DeviceDefault_Dialog_Alert:android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 String dateLine(Calendar c){
  int[] hj=hijriAdj(c);
  String[] wd={"রবিবার","সোমবার","মঙ্গলবার","বুধবার","বৃহস্পতিবার","শুক্রবার","শনিবার"};
  SimpleDateFormat f=new SimpleDateFormat("d MMMM yyyy",Locale.ENGLISH);
  return wd[c.get(Calendar.DAY_OF_WEEK)-1]+" • "+Prayer.bn(hj[0])+" "+Prayer.HIJRI[hj[1]]+" "+Prayer.bn(hj[2])+" হিজরি\n"
   +Prayer.banglaDate(c)+" বঙ্গাব্দ • "+Prayer.bn(f.format(c.getTime()));
 }
 // ---------- HOME ----------
 class ArcView extends View{double frac;int sizeDp=260;
  ArcView(double f){super(MainActivity.this);frac=f;}
  ArcView(double f,int sz){super(MainActivity.this);frac=f;sizeDp=sz;}
  long animStart=0;boolean animRunning=false;
  protected void onMeasure(int w,int h){int ww=dp(sizeDp);setMeasuredDimension(ww,ww);}
  protected void onAttachedToWindow(){super.onAttachedToWindow();
   if(animStart==0)animStart=System.currentTimeMillis();
   if(!animRunning){animRunning=true;postDelayed(new Runnable(){public void run(){
    if(!isAttachedToWindow()){animRunning=false;return;}
    invalidate();postDelayed(this,50);}},50);}}
  protected void onDraw(Canvas cv){
   float cx=getWidth()/2f,cy=getHeight()/2f,r=getWidth()/2f-dp(16);
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);
   p.setStrokeCap(Paint.Cap.ROUND);
   // tick marks
   p.setStrokeWidth(dp(2));p.setColor(dark?0xFF2A5B44:0xFFCBDCC4);
   for(int i=0;i<60;i++){double a=Math.toRadians(i*6-90);float r1=r+dp(7),r2=r+dp(i%5==0?12:9);
    cv.drawLine(cx+(float)(r1*Math.cos(a)),cy+(float)(r1*Math.sin(a)),
     cx+(float)(r2*Math.cos(a)),cy+(float)(r2*Math.sin(a)),p);}
   p.setStyle(Paint.Style.FILL);
   p.setColor(dark?0xFF0A2B20:0xFFFFFDF7);cv.drawCircle(cx,cy,r-dp(4),p);
   p.setStyle(Paint.Style.STROKE);
   p.setStrokeWidth(dp(15));p.setColor(dark?0xFF1D4032:0xFFDCE6D2);
   cv.drawCircle(cx,cy,r,p);
   // golden glow around the ring, gently pulsing
   long nowMs=System.currentTimeMillis();
   float pulse=0.5f+0.5f*(float)Math.sin(nowMs/700.0);
   p.setStrokeWidth(dp(24)+dp(6)*pulse);
   p.setColor(android.graphics.Color.argb((int)(26+26*pulse),201,164,76));cv.drawCircle(cx,cy,r,p);
   p.setStrokeWidth(dp(17)+dp(4)*pulse);
   p.setColor(android.graphics.Color.argb((int)(40+34*pulse),201,164,76));cv.drawCircle(cx,cy,r,p);
   p.setStrokeWidth(dp(2));p.setColor(0x66C9A44C);
   cv.drawCircle(cx,cy,r+dp(11),p);cv.drawCircle(cx,cy,r-dp(11),p);
   // entry animation: ring sweeps in smoothly over ~1.4s
   float entry=animStart==0?1f:Math.min(1f,(nowMs-animStart)/1400f);
   float eased=1f-(1f-entry)*(1f-entry)*(1f-entry);
   float sweep=(float)(360*Math.max(0,Math.min(1,frac))*eased);
   SweepGradient grad=new SweepGradient(cx,cy,
    new int[]{0xFF8A6D1F,GOLD,0xFFF3D98B,GOLD,0xFF8A6D1F},
    new float[]{0f,0.35f,0.62f,0.85f,1f});
   Matrix mx=new Matrix();mx.setRotate(-90,cx,cy);grad.setLocalMatrix(mx);
   p.setShader(grad);
   cv.drawArc(cx-r,cy-r,cx+r,cy+r,-90,sweep,false,p);
   p.setShader(null);
   double a=Math.toRadians(-90+sweep);
   float dx=cx+(float)(r*Math.cos(a)),dy=cy+(float)(r*Math.sin(a));
   p.setStyle(Paint.Style.FILL);p.setColor(0x55C9A44C);cv.drawCircle(dx,dy,dp(15),p);
   p.setColor(GOLD);cv.drawCircle(dx,dy,dp(8),p);
   p.setColor(dark?0xFFFFF3D6:0xFFFFFFFF);cv.drawCircle(dx,dy,dp(3.5f),p);
   // orbiting golden sparkles around the ring
   for(int i=0;i<3;i++){double oa=Math.toRadians((nowMs/36.0+i*120)%360-90);
    float ox=cx+(float)((r+dp(13))*Math.cos(oa)),oy=cy+(float)((r+dp(13))*Math.sin(oa));
    float tw=0.55f+0.45f*(float)Math.sin(nowMs/320.0+i*2.1);
    p.setColor(android.graphics.Color.argb((int)(200*tw),243,217,139));
    cv.drawCircle(ox,oy,dp(2.6f)*tw+dp(1),p);}}}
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
 String remainDHMS(long ms){long sec=Math.max(0,ms/1000);
  return String.format(Locale.US,"%02d : %02d : %02d",(sec/3600)%24,(sec/60)%60,sec%60);}
 String remain(double targetH,Calendar now){
  double cur=now.get(Calendar.HOUR_OF_DAY)+now.get(Calendar.MINUTE)/60.0+now.get(Calendar.SECOND)/3600.0;
  double d=targetH-cur; if(d<0)d+=24;
  int h=(int)d,m=(int)Math.round((d-h)*60); if(m==60){h++;m=0;}
  return Prayer.bn(h)+":"+Prayer.bn2(m);
 }
 String fastKey(int day){int y=hijriAdj(Calendar.getInstance())[2];
  String k="fast_"+y+"_"+day;
  if(!P.contains(k)&&P.contains("fast_"+day))P.edit().putString(k,P.getString("fast_"+day,"")).apply();
  return k;}
 void showAyah(int surah,int ayah){targetAyah=ayah;curSurah=surah;
  loadQuran(()->{Surah su=surahs.get(surah-1);String[] v=su.verses.get(ayah-1);
   dlg().setTitle(L("আজকের আয়াত — সূরা ","Today's Ayah — Surah ")+Data.SURAH_BN[surah-1]+" "+num(ayah))
    .setMessage(v[1]+"\n\n"+L("বাংলা উচ্চারণ: ","Pronunciation: ")+v[2]+"\n\n"+L("অর্থ: ","Meaning: ")+v[3])
    .setPositiveButton(L("সূরা খুলুন","Open surah"),(d,w)->show("surah",true))
    .setNegativeButton(L("বন্ধ","Close"),null).show();});}
 boolean ramadanActive(Calendar c){
  Calendar st=ramadanStart();int len=ramadanLength(st);
  long dayMs=86400000L;
  Calendar a=(Calendar)c.clone();a.set(Calendar.HOUR_OF_DAY,0);a.set(Calendar.MINUTE,0);a.set(Calendar.SECOND,0);a.set(Calendar.MILLISECOND,0);
  Calendar b=(Calendar)st.clone();b.set(Calendar.HOUR_OF_DAY,0);b.set(Calendar.MINUTE,0);b.set(Calendar.SECOND,0);b.set(Calendar.MILLISECOND,0);
  long diff=(a.getTimeInMillis()-b.getTimeInMillis())/dayMs;
  return diff>=-1&&diff<len;}
 int daysToRamadan(Calendar c){
  Calendar st=ramadanStart();long dayMs=86400000L;
  Calendar a=(Calendar)c.clone();a.set(Calendar.HOUR_OF_DAY,0);a.set(Calendar.MINUTE,0);a.set(Calendar.SECOND,0);a.set(Calendar.MILLISECOND,0);
  Calendar b=(Calendar)st.clone();b.set(Calendar.HOUR_OF_DAY,0);b.set(Calendar.MINUTE,0);b.set(Calendar.SECOND,0);b.set(Calendar.MILLISECOND,0);
  return (int)((b.getTimeInMillis()-a.getTimeInMillis())/dayMs);}
 // Location pill inside the page, where the times are actually shown
 // (Timer hero / Calendar summary) — never in the top bar.
 LinearLayout locationPill(){
  LinearLayout loc=row();loc.setBackground(round(dark?0xFF1B4332:0xFFF1E8CF,20,GOLD));
  loc.setPadding(dp(12),dp(8),dp(12),dp(8));loc.setElevation(dp(2));
  loc.setContentDescription(L("Location বদলান","Change location"));
  Icon pin=new Icon("pin",ACC);
  pin.setLayoutParams(new LinearLayout.LayoutParams(dp(19),dp(19)));loc.addView(pin);
  TextView locT=tv("  "+locName()+"  •  "+L("বদলান","Change")+" ›",13,TX,true);
  locT.setMaxLines(1);locT.setSingleLine(true);
  locT.setEllipsize(TextUtils.TruncateAt.END);
  loc.addView(locT);
  loc.setOnClickListener(v->show("location",true));
  return loc;
 }
 // Small location icon on the side of the timer picture — no button/pill.
 // Tap opens location select; the name lives in the description + page.
 FrameLayout locationIcon(){
  FrameLayout f=new FrameLayout(this);
  f.setBackground(round(dark?0xCC10382A:0xE6FFFDF7,21,GOLD));f.setElevation(dp(6));
  Icon pin=new Icon("pin",GOLD);
  FrameLayout.LayoutParams ilp=new FrameLayout.LayoutParams(dp(22),dp(22));
  ilp.gravity=Gravity.CENTER;f.addView(pin,ilp);
  f.setContentDescription(L("Location: ","Location: ")+locName()+L(" — বদলাতে tap করুন"," — tap to change"));
  clickTree(f,v->show("location",true));
  return f;
 }
 void pageHome(){
  // ONE-SCREEN TIMER PAGE (v7.6): date card + golden ring + Sehri/Iftar
  // + Ayah/Hadith tiles + sunrise/sunset + 5 prayer times ALL fit in the
  // visible area — no scroll, nothing cut. The ring is sized from the
  // real screen height (minus header, bottom nav, status bar and the
  // mini player when it is showing), so it shrinks/grows to fit instead
  // of pushing content off-screen. Quick-go / dua / tracker live on
  // Menu, Ibadah and Calendar — they are not lost, just not stacked here.
  page.setPadding(0,0,0,dp(4));
  android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
  float hDp=dm.heightPixels/dm.density, wDp=dm.widthPixels/dm.density;
  // Fit maths (v8.4): header ~54 + bottom nav 100 + status bar ~24
  // + mini player 76 when it shows. Everything on this page besides
  // the ring (date card, title, pill, Sehri/Iftar, tiles, prayer
  // card, margins) is ~292dp after compaction below. The ring gets
  // exactly what is left, so NOTHING is cut and no scroll is needed
  // — with or without the mini player. It is as big as truly fits.
  float avail=hDp-178f-(player!=null?76f:0f);
  int ringDp=(int)Math.min(332f,Math.min(wDp-44f,avail-330f));
  if(ringDp<150)ringDp=150;
  boolean smallRing=ringDp<240;
  Calendar now=Calendar.getInstance();Prayer.Times t=times(now);
  double cur=now.get(Calendar.HOUR_OF_DAY)+now.get(Calendar.MINUTE)/60.0+now.get(Calendar.SECOND)/3600.0;
  double sehri=sehriEnd(now),ift=iftar(now);
  boolean toIftar=cur>=sehri&&cur<ift;
  double target=toIftar?ift:sehri;
  Calendar tmw=(Calendar)now.clone();tmw.add(Calendar.DAY_OF_MONTH,1);
  if(!toIftar&&cur>=ift)target=sehriEnd(tmw)+24;
  double start=toIftar?sehri:(cur>=ift?ift:ift-24);
  double frac=(cur-start)/Math.max(0.01,(target-start));
  int[] hj=hijriAdj(now);
  boolean active=ramadanActive(now);
  String[] wd={"রবিবার","সোমবার","মঙ্গলবার","বুধবার","বৃহস্পতিবার","শুক্রবার","শনিবার"};
  String[] bnMon={"জানুয়ারি","ফেব্রুয়ারি","মার্চ","এপ্রিল","মে","জুন","জুলাই","আগস্ট","সেপ্টেম্বর","অক্টোবর","নভেম্বর","ডিসেম্বর"};
  // --- compact date card: Bangla date left, Hijri/Bangla year right ---
  LinearLayout dc=card();dc.setPadding(dp(14),dp(3),dp(14),dp(3));
  LinearLayout.LayoutParams dclp=new LinearLayout.LayoutParams(-1,-2);
  dclp.setMargins(dp(16),dp(2),dp(16),dp(2));dc.setLayoutParams(dclp);
  LinearLayout drow=row();
  LinearLayout dl=col();
  dl.addView(heading(Prayer.bn(now.get(Calendar.DAY_OF_MONTH))+" "+bnMon[now.get(Calendar.MONTH)]
    +" "+Prayer.bn(now.get(Calendar.YEAR)),16,TX));
  dl.addView(tv(wd[now.get(Calendar.DAY_OF_WEEK)-1]+" • "
    +new SimpleDateFormat("EEEE, d MMMM yyyy",Locale.ENGLISH).format(now.getTime()),12.5f,MUT,false));
  drow.addView(dl,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout dr=col();dr.setGravity(Gravity.RIGHT);
  TextView hijriChip=tv(Prayer.bn(hj[0])+" "+Prayer.HIJRI[hj[1]]+" "+Prayer.bn(hj[2])+" হিজরি",13,dark?0xFFF3EBD8:DEEP,true);
  hijriChip.setBackground(round(dark?0xFF2C5B44:0xFFDCE6D2,16,0));
  hijriChip.setGravity(Gravity.CENTER);hijriChip.setPadding(dp(12),dp(4),dp(12),dp(4));
  dr.addView(hijriChip);
  TextView banglaYr=tv(Prayer.banglaDate(now)+" বঙ্গাব্দ"
    +(hj[1]==8?"  •  রমজানের "+Prayer.bn(hj[0])+"তম দিন":""),12,MUT,false);
  banglaYr.setGravity(Gravity.RIGHT);dr.addView(banglaYr);
  drow.addView(dr);dc.addView(drow);page.addView(dc);
  // --- hero countdown: golden ring, mosque silhouette + crescent ---
  FrameLayout heroF=new FrameLayout(this);
  LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(-1,-2);
  hlp.setMargins(dp(16),dp(2),dp(16),dp(2));heroF.setLayoutParams(hlp);
  GradientDrawable homeG=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   dark?new int[]{0xFF0E3D2A,0xFF07271D,0xFF2E2408}:new int[]{0xFFFFF6DE,0xFFE9EFE0,0xFFF3E3B8});
  homeG.setCornerRadius(dp(32));homeG.setStroke(dp(1),GOLD);
  heroF.setBackground(homeG);heroF.setElevation(dp(8));
  heroF.setClipToOutline(true);
  heroF.setForeground(new PatternDrawable());
  MosqueSilhouette ms=new MosqueSilhouette();
  FrameLayout.LayoutParams mslp=new FrameLayout.LayoutParams(-1,dp(84));
  mslp.gravity=Gravity.BOTTOM;heroF.addView(ms,mslp);
  LinearLayout hc=col();hc.setPadding(dp(8),dp(3),dp(8),dp(4));
  TextView ht=heading(active?(toIftar?"ইফতারের বাকি সময়":"সেহরি শেষ হতে বাকি"):L("রমজান আসছে ইনশাআল্লাহ","Ramadan is coming"),16,TX);
  ht.setGravity(Gravity.CENTER);ht.setPadding(dp(44),0,dp(44),0);hc.addView(ht);
  FrameLayout arcF=new FrameLayout(this);
  double ringFrac=frac;
  if(!active){Calendar rs=ramadanStart();rs.set(Calendar.HOUR_OF_DAY,0);rs.set(Calendar.MINUTE,0);
   rs.set(Calendar.SECOND,0);rs.set(Calendar.MILLISECOND,0);
   countdownRamadanMs=rs.getTimeInMillis();countdownRamadan=true;
   ringFrac=Math.max(0,Math.min(1,1-(countdownRamadanMs-now.getTimeInMillis())/(40.0*86400000L)));}
  ArcView arc=new ArcView(ringFrac,ringDp);countdownArc=arc;
  if(active){countdownTargetH=target;countdownStartH=start;}
  FrameLayout.LayoutParams alp=new FrameLayout.LayoutParams(dp(ringDp),dp(ringDp));
  alp.gravity=Gravity.CENTER_HORIZONTAL;arcF.addView(arc,alp);
  // Center text must fit INSIDE the ring's inner circle: at the top and
  // bottom lines the circle is narrow, so keep the whole block compact
  // (small fonts, tight padding, narrow label columns) — otherwise
  // "TIME LEFT UNTIL" and Hours/Minutes/Seconds touch the ring band.
  LinearLayout center=col();center.setGravity(Gravity.CENTER);
  TextView until=tv("TIME LEFT UNTIL",12,GOLD,true);
  until.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,smallRing?9.5f:11f);
  until.setGravity(Gravity.CENTER);until.setLetterSpacing(0.08f);until.setSingleLine(true);
  until.setIncludeFontPadding(false);center.addView(until);
  TextView bigName=heading(active?(toIftar?L("ইফতার","Iftar"):L("সেহরি","Sehri")):L("রমজান","Ramadan"),smallRing?17:22,TX);
  bigName.setGravity(Gravity.CENTER);bigName.setIncludeFontPadding(false);
  bigName.setPadding(0,dp(2),0,0);center.addView(bigName);
  if(!active){int dtr=daysToRamadan(now);
   TextView big=heading(dtr>1?Prayer.bn(dtr)+" দিন বাকি":dtr==1?"আগামীকাল রমজান":"রমজান শুরু",smallRing?17:22,GOLD);
   big.setGravity(Gravity.CENTER);big.setIncludeFontPadding(false);center.addView(big);}
  countdownTxt=tv(active?remainHMS(target,now):remainDHMS(countdownRamadanMs-now.getTimeInMillis()),26,TX,true);
  countdownTxt.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,ringDp>=310?36:ringDp>=270?32:ringDp>=230?28:24);
  countdownTxt.setSingleLine(true);
  countdownTxt.setGravity(Gravity.CENTER);countdownTxt.setLetterSpacing(0.01f);
  countdownTxt.setIncludeFontPadding(false);countdownTxt.setPadding(0,dp(3),0,0);
  center.addView(countdownTxt);
  LinearLayout lab=row();lab.setGravity(Gravity.CENTER);
  String[] labs={"Hours","Minutes","Seconds"};
  int labW=Math.max(42,(int)(ringDp*0.205f));
  for(int i=0;i<3;i++){LinearLayout lc=col();lc.setGravity(Gravity.CENTER);
   TextView b=tv(labs[i],12,GOLD,true);
   b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,smallRing?10f:11.5f);
   b.setGravity(Gravity.CENTER);b.setSingleLine(true);
   b.setLetterSpacing(0.02f);b.setIncludeFontPadding(false);lc.addView(b);
   lab.addView(lc,new LinearLayout.LayoutParams(dp(labW),-2));
   if(i<2){TextView sp=tv(" ",11,MUT,false);sp.setIncludeFontPadding(false);
    lab.addView(sp,new LinearLayout.LayoutParams(dp(6),-2));}}
  center.addView(lab);
  FrameLayout.LayoutParams clp=new FrameLayout.LayoutParams(dp(Math.max(160,(int)(ringDp*0.72f))),-2);
  clp.gravity=Gravity.CENTER;arcF.addView(center,clp);
  hc.addView(arcF);
  TextView pill=chip(active?(toIftar?L("ইফতার ","Iftar "):cur>=ift?L("আগামীকাল সেহরি শেষ ","Tomorrow Sehri ends "):L("সেহরি শেষ ","Sehri ends "))
    +fmtT(toIftar?ift:cur>=ift?sehriEnd(tmw):sehri)
   :L("রমজান শুরু: ","Ramadan starts: ")
    +new SimpleDateFormat("EEEE, d MMMM yyyy",Locale.ENGLISH).format(ramadanStart().getTime()),false);
  pill.setMinimumHeight(dp(20));pill.setPadding(dp(12),dp(1),dp(12),dp(1));
  LinearLayout.LayoutParams pillLp=new LinearLayout.LayoutParams(-2,-2);
  pillLp.setMargins(dp(4),dp(1),dp(4),dp(1));pill.setLayoutParams(pillLp);
  LinearLayout pillWrap=row();pillWrap.setGravity(Gravity.CENTER);pillWrap.addView(pill);hc.addView(pillWrap);
  // Sehri / Iftar compact cards under the ring
  LinearLayout si=row();si.setPadding(0,dp(3),0,0);
  String[][] siData={{"moon",L("সেহরি শেষ","SEHRI"),"",fmtT(sehri)},
                     {"sunset",L("ইফতার","IFTAR"),"",fmtT(ift)}};
  for(String[] d:siData){
   LinearLayout box=row();
   box.setBackground(round(dark?0xE610382A:0xE6FFFDF7,20,GOLD));
   box.setPadding(dp(8),dp(3),dp(8),dp(3));box.setElevation(dp(3));
   LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(0,-2,1);
   blp.setMargins(dp(4),0,dp(4),0);box.setLayoutParams(blp);
   box.addView(iconCircle(d[0],dark?0xFF1B4332:0xFFF1E8CF,GOLD,30,16));
   LinearLayout bt=col();bt.setPadding(dp(8),0,0,0);
   TextView enT=tv(d[1],12,GOLD,true);enT.setSingleLine(true);enT.setIncludeFontPadding(false);bt.addView(enT);
   TextView tmT=tv(d[3],17,TX,true);tmT.setSingleLine(true);tmT.setIncludeFontPadding(false);bt.addView(tmT);
   box.addView(bt,new LinearLayout.LayoutParams(0,-2,1));si.addView(box);}
  hc.addView(si);
  heroF.addView(hc);
  CrescentView cres=new CrescentView();
  FrameLayout.LayoutParams crlp=new FrameLayout.LayoutParams(dp(42),dp(42));
  crlp.gravity=Gravity.TOP|Gravity.END;crlp.setMargins(0,dp(8),dp(12),0);
  heroF.addView(cres,crlp);
  FrameLayout locIc=locationIcon();
  FrameLayout.LayoutParams lilp=new FrameLayout.LayoutParams(dp(40),dp(40));
  lilp.gravity=Gravity.TOP|Gravity.START;lilp.setMargins(dp(12),dp(8),0,0);
  heroF.addView(locIc,lilp);locIc.bringToFront();
  page.addView(heroF);
  heroF.setAlpha(0f);heroF.setTranslationY(dp(14));
  heroF.animate().alpha(1f).translationY(0f).setDuration(500)
   .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
  // --- Ayah / Hadith (or Niyyat in Ramadan) tiles ---
  LinearLayout tiles=row();tiles.setPadding(dp(12),dp(3),dp(12),0);
  int[][] ayahs={{2,183},{2,186},{94,5},{94,6},{13,28},{65,3},{40,60},{2,152},{14,7},{3,139}};
  int[] ta=ayahs[Math.abs(now.get(Calendar.DAY_OF_YEAR))%ayahs.length];
  LinearLayout tile1=heroTile("book",L("আজকের আয়াত","Today's Ayah"),"Quran "+ta[0]+":"+ta[1],v->showAyah(ta[0],ta[1]));
  tile1.setPadding(dp(10),dp(3),dp(8),dp(3));
  tiles.addView(tile1,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout tile2;
  if(active)tile2=heroTile("moon","রোজার নিয়ত","Tap to view",v->{
    dlg().setTitle("রোজার নিয়ত")
     .setMessage(Data.DUAS[0].split("\\|")[2]+"\n\nউচ্চারণ: "+Data.DUAS[0].split("\\|")[3]+"\nঅর্থ: "+Data.DUAS[0].split("\\|")[4])
     .setPositiveButton("ঠিক আছে",null).show();});
  else tile2=heroTile("bookmark",L("আজকের হাদিস","Today's Hadith"),"Hadith",v->show("hadith",true));
  tile2.setPadding(dp(10),dp(3),dp(8),dp(3));
  tiles.addView(tile2,new LinearLayout.LayoutParams(0,-2,1));
  page.addView(tiles);
  // --- sunrise/sunset + all 5 prayer times in one compact card ---
  LinearLayout pc=card();pc.setPadding(dp(12),dp(3),dp(12),dp(3));
  LinearLayout.LayoutParams pclp=new LinearLayout.LayoutParams(-1,-2);
  pclp.setMargins(dp(16),dp(3),dp(16),dp(0));pc.setLayoutParams(pclp);
  LinearLayout ph=row();
  TextView sunLine=tv(L("সূর্যোদয় ","Sunrise ")+fmtT(t.sunrise)+"   •   "+L("সূর্যাস্ত ","Sunset ")+fmtT(t.maghrib),13,MUT,true);
  sunLine.setSingleLine(true);
  ph.addView(sunLine,new LinearLayout.LayoutParams(0,-2,1));
  TextView viewAll=tv(L("সব দেখুন ›","See all ›"),13,GOLD,true);
  viewAll.setSingleLine(true);
  viewAll.setOnClickListener(v->show("calendar",true));ph.addView(viewAll);
  pc.addView(ph);
  LinearLayout prow=row();prow.setPadding(0,dp(2),0,0);
  double[] pv={t.fajr,t.dhuhr,t.asr,t.maghrib,t.isha};
  int next=-1;for(int i=0;i<5;i++)if(pv[i]>cur){next=i;break;}
  boolean tomorrow=next<0;if(tomorrow)next=0;
  for(int i=0;i<5;i++){
   boolean isNext=i==next,passed=!tomorrow&&pv[i]<=cur;
   LinearLayout cell=col();cell.setGravity(Gravity.CENTER);
   cell.setPadding(dp(2),dp(2),dp(2),dp(2));
   if(isNext)cell.setBackground(round(dark?0xFF2C5B44:SAGE,16,GOLD));
   LinearLayout.LayoutParams cellLp=new LinearLayout.LayoutParams(0,-2,1);
   cellLp.setMargins(dp(2),0,dp(2),0);cell.setLayoutParams(cellLp);
   TextView nm=tv(en()?PRAY_EN[i==0?0:i+1]:PRAY_BN[i==0?0:i+1],12.5f,
     isNext?0xFFFFFFFF:(passed?MUT:TX),true);
   nm.setGravity(Gravity.CENTER);nm.setSingleLine(true);cell.addView(nm);
   double showT=(tomorrow&&i==0)?times(tmw).fajr:pv[i];
   TextView tmv=tv(fmtT(showT),12.5f,isNext?0xFFFFFFFF:(passed?MUT:TX),isNext);
   tmv.setGravity(Gravity.CENTER);tmv.setSingleLine(true);cell.addView(tmv);
   prow.addView(cell);}
  pc.addView(prow);page.addView(pc);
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
  r.setPadding(dp(14),dp(9),dp(12),dp(9));r.setElevation(dp(2));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
  lp.setMargins(dp(4),0,dp(4),0);r.setLayoutParams(lp);
  r.addView(new Icon(icon,ACC));
  LinearLayout l=col();l.setPadding(dp(9),0,0,0);
  l.addView(tv(bn,14.5f,TX,true));l.addView(tv(en,11.5f,MUT,false));
  r.addView(l,new LinearLayout.LayoutParams(0,-2,1));
  r.addView(tv("›",20,MUT,false));
  r.setOnClickListener(cl);return r;}
 LinearLayout timeBox(String icon,String label,String val,boolean hl){
  LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(dp(8),dp(7),dp(8),dp(7));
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
  Calendar c=Calendar.getInstance();int[] nowH=hijriAdj(c);
  int from=(nowH[1]==8)?-40:0;
  for(int i=from;i<400;i++){Calendar x=(Calendar)c.clone();x.add(Calendar.DAY_OF_MONTH,i);
   int[] h=hijriAdj(x);if(h[1]==8&&h[0]==1)return x;}
  return c;
 }
 int ramadanLength(Calendar start){for(int i=28;i<32;i++){Calendar x=(Calendar)start.clone();
   x.add(Calendar.DAY_OF_MONTH,i);int[] h=hijriAdj(x);if(h[1]==9&&h[0]==1)return i;}return 30;}
 Calendar hijriDate(int month,int day){Calendar c=Calendar.getInstance();
  for(int i=-60;i<400;i++){Calendar x=(Calendar)c.clone();x.add(Calendar.DAY_OF_MONTH,i);
   int[] h=hijriAdj(x);if(h[1]==month&&h[0]==day)return x;}return c;}
 void pageCalendar(){
  Calendar start=ramadanStart();Calendar now=Calendar.getInstance();int[] hj=hijriAdj(now);
  hero(L("ক্যালেন্ডার","Calendar"),L("রমজান ","Ramadan ")+Prayer.bn(hijriAdj(start)[2])+"\n"+Prayer.banglaDate(now)+" বঙ্গাব্দ • "+new SimpleDateFormat("d MMMM yyyy",Locale.ENGLISH).format(now.getTime()));
  LinearLayout hc=card();hc.setBackground(round(dark?0xFF0B3527:0xFFE9EFE0,26,GOLD));
  LinearLayout hcr=row();hcr.addView(iconCircle("calendar",GOLD,0xFF1C2A1A,52));
  LinearLayout hcl=col();hcl.setPadding(dp(14),0,dp(28),0);
  hcl.addView(heading(hj[1]==8?"আজ রমজানের "+Prayer.bn(hj[0])+"তম দিন":"রমজান শুরু হতে "+Prayer.bn(Math.max(0,daysToRamadan(now)))+" দিন বাকি",18,TX));
  hcl.addView(tv(new SimpleDateFormat("EEEE, d MMMM yyyy",Locale.ENGLISH).format(start.getTime())
   +" অনুযায়ী সেহরি ও ইফতার",13,MUT,false));
  hcr.addView(hcl,new LinearLayout.LayoutParams(0,-2,1));hc.addView(hcr);
  LinearLayout locWrap=row();locWrap.setPadding(dp(66),dp(10),0,0);
  locWrap.addView(locationPill());hc.addView(locWrap);
  page.addView(hc);
  int rLen=ramadanLength(start);
  // Ramadan in three parts of ten days: Rahmat, Maghfirat, Najat.
  String[][] parts={{"প্রথম ১০ দিন — রহমত","রহমতের দশক: মহান আল্লাহ তায়ালার রহমতের আশায় বেশি বেশি ইবাদত"},
   {"মাঝের ১০ দিন — মাগফিরাত","মাগফিরাতের দশক: ক্ষমা প্রার্থনা ও তাওবায় মন দিন"},
   {"শেষ ১০ দিন — নাজাত","নাজাতের দশক: জাহান্নাম থেকে মুক্তি, লাইলাতুল কদর ও ইতিকাফ"}};
  for(int i=0;i<rLen;i++){Calendar c=(Calendar)start.clone();c.add(Calendar.DAY_OF_MONTH,i);
   if(i%10==0){int part=Math.min(2,i/10);
    LinearLayout ph2=card();ph2.setBackground(round(dark?0xFF0B3527:0xFFE9EFE0,24,GOLD));
    ph2.setPadding(dp(18),dp(12),dp(18),dp(12));
    LinearLayout pr2=row();
    pr2.addView(iconCircle(part==0?"heart":part==1?"dua":"moon",GOLD,0xFF1C2A1A,46));
    LinearLayout pt=col();pt.setPadding(dp(12),0,0,0);
    pt.addView(heading(L(parts[part][0],part==0?"First 10 days — Rahmat (Mercy)":part==1?"Middle 10 days — Maghfirat (Forgiveness)":"Last 10 days — Najat (Salvation)"),17,TX));
    pt.addView(tv(parts[part][1],12.5f,MUT,false));
    pr2.addView(pt,new LinearLayout.LayoutParams(0,-2,1));ph2.addView(pr2);
    page.addView(ph2);}
   Prayer.Times t=times(c);boolean today=hj[1]==8&&hj[0]==i+1;
   LinearLayout cd=card();if(today)cd.setBackground(round(dark?0xFF2C5B44:0xFFDCE6D2,24,GOLD));
   LinearLayout r=row();
   FrameLayout dayF=new FrameLayout(this);
   dayF.setBackground(round(today?GOLD:(dark?0xFF2C5B44:0xFFDCE6D2),25,today?0:GOLD));
   dayF.setLayoutParams(new LinearLayout.LayoutParams(dp(50),dp(50)));
   TextView dayN=heading(Prayer.bn(i+1),19,today?0xFF1C2A1A:(dark?0xFFF3EBD8:DEEP));
   dayN.setGravity(Gravity.CENTER);
   FrameLayout.LayoutParams dnlp=new FrameLayout.LayoutParams(-2,-2);dnlp.gravity=Gravity.CENTER;
   dayF.addView(dayN,dnlp);r.addView(dayF);
   LinearLayout lt=col();lt.setPadding(dp(13),0,dp(16),0);
   lt.addView(tv(Prayer.bn(i+1)+" রমজান"+(today?" • আজ":""),16,today?GOLD:TX,true));
   lt.addView(tv(new SimpleDateFormat("EEEE, d MMMM yyyy",Locale.ENGLISH).format(c.getTime())
     +" • "+Prayer.banglaDate(c),12,MUT,false));
   r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
   cd.addView(r);
   if(i>=19&&(i+1)%2==0){LinearLayout qw=row();
    qw.addView(chip(L("আজ মাগরিবের পর ","Tonight: ")+num(i+2)+L("তম রাত — কদর হতে পারে","th night, may be Qadr"),true));
    cd.addView(qw);}
   LinearLayout times=row();
   times.addView(miniTime("সেহরি শেষ",fmtT(sehriEnd(c))),new LinearLayout.LayoutParams(0,-2,1));
   times.addView(miniTime("ফজর",fmtT(t.fajr)),new LinearLayout.LayoutParams(0,-2,1));
   times.addView(miniTime("ইফতার",fmtT(iftar(c))),new LinearLayout.LayoutParams(0,-2,1));
   times.addView(miniTime("এশা/তারাবি",fmtT(t.isha)),new LinearLayout.LayoutParams(0,-2,1));
   cd.addView(times);
   final int day=i+1;
   cd.setOnClickListener(v->dayDetail(day,c));
   page.addView(cd);}
  LinearLayout nc=card();nc.addView(tv("বিশেষ দিন",18,TX,true));
  SimpleDateFormat sdf=new SimpleDateFormat("d MMMM yyyy",Locale.ENGLISH);
  nc.addView(tv(L("শেষ ১০ রাত: ইতিকাফ ও লাইলাতুল কদর খুঁজুন (বেজোড় রাত)।","Last 10 nights: Itikaf & Laylatul Qadr (odd nights).")
   +"\n"+L("ঈদুল ফিতর (১ শাওয়াল): ","Eid al-Fitr (1 Shawwal): ")+sdf.format(hijriDate(9,1).getTime())+L(" — চাঁদ দেখার ঘোষণা অনুযায়ী ±১ দিন হতে পারে"," (±1 day by moon sighting)")
   +"\n"+L("শবে বরাত (১৫ শাবান): ","Shab-e-Barat (15 Shaban): ")+sdf.format(hijriDate(7,15).getTime())
   +"\n"+L("আশুরা (১০ মুহাররম): ","Ashura (10 Muharram): ")+sdf.format(hijriDate(0,10).getTime())
   +"\n"+L("আরাফা (৯ জিলহজ): ","Arafah (9 Dhul-Hijjah): ")+sdf.format(hijriDate(11,9).getTime())
   +"\n"+L("ঈদুল আজহা (১০ জিলহজ): ","Eid al-Adha (10 Dhul-Hijjah): ")+sdf.format(hijriDate(11,10).getTime()),15,TX,false));
  page.addView(nc);
 }
 LinearLayout miniTime(String l,String v){LinearLayout x=col();x.setGravity(Gravity.CENTER);
  TextView a=tv(l,11,MUT,false);a.setGravity(Gravity.CENTER);x.addView(a);
  TextView b=tv(v,14,TX,true);b.setGravity(Gravity.CENTER);x.addView(b);return x;}
 void dayDetail(int day,Calendar c){
  Prayer.Times t=times(c);
  dlg().setTitle(Prayer.bn(day)+" রমজান — "+locName())
   .setMessage(dateLine(c)+"\n\nসেহরি শেষ: "+fmtT(sehriEnd(c))+"\nফজর: "+fmtT(t.fajr)
    +"\nসূর্যোদয়: "+fmtT(t.sunrise)+"\nযোহর: "+fmtT(t.dhuhr)+"\nআসর: "+fmtT(t.asr)
    +"\nইফতার/মাগরিব: "+fmtT(iftar(c))+"\nসূর্যাস্ত: "+fmtT(t.maghrib)+"\nএশা/তারাবি: "+fmtT(t.isha))
   .setPositiveButton("ঠিক আছে",null)
   .show();
 }
 // ---------- IBADAH ----------
 void pageIbadah(){
  Calendar now=Calendar.getInstance();int[] hj=hijriAdj(now);
  boolean active=ramadanActive(now);
  hero(L("ইবাদত","Ibadah"),L("নবীজি (সা.)-এর জীবনী, পাঁচ স্তম্ভ, তাসবিহ, দোয়া, ৯৯ নাম, যাকাত ও কিবলা","Seerah, five pillars, tasbih, dua, 99 Names, zakat & qibla"));
  LinearLayout sc=styledCard(dark?0xFF0B3527:0xFFE9EFE0,GOLD);
  LinearLayout sr=row();sr.addView(iconCircle("book",GOLD,0xFF1C2A1A,54));
  LinearLayout sl=col();sl.setPadding(dp(14),0,dp(10),0);
  sl.addView(heading(L("নবীজি (সাল্লাল্লাহু আলাইহি ওয়াসাল্লাম)-এর জীবনী","Life of the Prophet (peace be upon him)"),18,TX));
  sl.addView(tv(L("জন্ম থেকে ওফাত পর্যন্ত — অধ্যায় অনুযায়ী A-Z full details","Birth to passing — chapter by chapter, A-Z"),13,MUT,false));
  sr.addView(sl,new LinearLayout.LayoutParams(0,-2,1));
  sr.addView(iconCircle("chevright",CARD2,ACC,36));
  sc.addView(sr);sc.setOnClickListener(v->show("seerah",true));page.addView(sc);
  LinearLayout pc5=styledCard(CARD,GOLD);
  LinearLayout pr5=row();pr5.addView(iconCircle("mosque",GOLD,0xFF1C2A1A,54));
  LinearLayout pl5=col();pl5.setPadding(dp(14),0,dp(10),0);
  pl5.addView(heading(L("ইসলামের পাঁচ স্তম্ভ","Five Pillars of Islam"),18,TX));
  pl5.addView(tv(L("কালিমা, নামাজ, রোজা, যাকাত ও হজ — tap করলেই সংক্ষিপ্ত বিবরণ","Kalima, prayer, fasting, zakat & Hajj — tap for a short summary"),13,MUT,false));
  pr5.addView(pl5,new LinearLayout.LayoutParams(0,-2,1));
  pr5.addView(iconCircle("chevright",CARD2,ACC,36));
  pc5.addView(pr5);pc5.setOnClickListener(v->show("pillars",true));page.addView(pc5);
  // real option buttons first — visible on the first screen, page never empty
  LinearLayout qc=card();qc.addView(heading(L("ইবাদতের অপশন","Ibadah options"),19,TX));
  LinearLayout g=row();
  g.addView(quick("beads","তাসবিহ","tasbih"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("dua","দোয়া","dua"),new LinearLayout.LayoutParams(0,-2,1));
  g.addView(quick("star","৯৯ নাম","names"),new LinearLayout.LayoutParams(0,-2,1));
  qc.addView(g);
  LinearLayout g2=row();
  g2.addView(quick("coin","যাকাত হিসাব","zakat"),new LinearLayout.LayoutParams(0,-2,1));
  g2.addView(quick("compass","কিবলা","qibla"),new LinearLayout.LayoutParams(0,-2,1));
  qc.addView(g2);page.addView(qc);
  if(active){
  LinearLayout fc=card();fc.addView(heading("রোজার tracker",19,TX));
  int kept=0,kaza=0;
  for(int i=1;i<=30;i++){String st=P.getString(fastKey(i),"");if(st.equals("kept"))kept++;if(st.equals("kaza"))kaza++;}
  fc.addView(tv("রেখেছেন: "+Prayer.bn(kept)+" • কাজা বাকি: "+Prayer.bn(kaza),15,GOLD,true));
  for(int i=1;i<=30;i+=5){LinearLayout r=row();
   for(int j=i;j<Math.min(i+5,31);j++){final int day=j;String st=P.getString(fastKey(day),"");
    TextView ch=chip(Prayer.bn(day)+(st.equals("kept")?" ✓":st.equals("kaza")?" কাজা":""),st.equals("kept"));
    ch.setOnClickListener(v->{int[] hh=hijriAdj(Calendar.getInstance());
     if(hh[1]==8&&day>hh[0]){toast(L("ভবিষ্যতের রোজা এখন mark করা যাবে না","Future fast cannot be marked yet"));return;}
     String cur=P.getString(fastKey(day),"");
     String nx=cur.equals("")?"kept":cur.equals("kept")?"kaza":"";
     P.edit().putString(fastKey(day),nx).apply();show("ibadah",false);});
    r.addView(ch,new LinearLayout.LayoutParams(0,-2,1));}
   fc.addView(r);}
  fc.addView(tv("দিনে tap: রেখেছি ✓ → কাজা → খালি",12,MUT,false));
  page.addView(fc);
  }else{
   LinearLayout nc=card();nc.setBackground(round(dark?0xFF0B3527:0xFFE9EFE0,26,GOLD));
   LinearLayout nr=row();nr.addView(iconCircle("moon",GOLD,0xFF1C2A1A,52));
   LinearLayout nl=col();nl.setPadding(dp(14),0,dp(24),0);
   nl.addView(heading("রমজান শুরু হতে "+Prayer.bn(Math.max(0,daysToRamadan(now)))+" দিন বাকি",18,TX));
   nl.addView(tv("রোজার tracker রমজান শুরুর ১ দিন আগে থেকে চালু হবে ইনশাআল্লাহ।",13.5f,MUT,false));
   nr.addView(nl,new LinearLayout.LayoutParams(0,-2,1));nc.addView(nr);page.addView(nc);
  }
 }
 void pageTasbih(){
  final String[][] zikr={{"সুবহানাল্লাহ","سُبْحَانَ اللَّهِ",L("মহান আল্লাহ তায়ালা পবিত্র","Glory be to Allah")},
   {"আলহামদুলিল্লাহ","الْحَمْدُ لِلَّهِ",L("সমস্ত প্রশংসা মহান আল্লাহ তায়ালার","All praise is for Allah")},
   {"আল্লাহু আকবার","اللَّهُ أَكْبَرُ",L("মহান আল্লাহ তায়ালা সবচেয়ে বড়","Allah is the Greatest")},
   {"লা ইলাহা ইল্লাল্লাহ","لَا إِلَٰهَ إِلَّا اللَّهُ",L("মহান আল্লাহ তায়ালা ছাড়া কোনো উপাস্য নেই","None worthy of worship but Allah")},
   {"আসতাগফিরুল্লাহ","أَسْتَغْفِرُ اللَّهَ",L("আমি মহান আল্লাহ তায়ালার কাছে ক্ষমা চাই","I seek Allah's forgiveness")},
   {"দরুদ শরিফ","اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ",L("হযরত মুহাম্মদ (সাল্লাল্লাহু আলাইহি ওয়াসাল্লাম)-এর প্রতি রহমত বর্ষিত হোক","Blessings upon the Prophet")},
   {"সুবহানাল্লাহি ওয়া বিহামদিহি","سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",L("মহান আল্লাহ তায়ালা পবিত্র ও প্রশংসিত","Glory and praise to Allah")},
   {"লা হাওলা ওয়ালা কুওয়াতা ইল্লা বিল্লাহ","لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",L("মহান আল্লাহ তায়ালার সাহায্য ছাড়া কোনো শক্তি নেই","No power except with Allah")}};
  hero(L("তাসবিহ","Tasbih"),L("যিকির গুনুন, লক্ষ্য পূরণ করুন ইনশাআল্লাহ","Count dhikr and reach your goal"));
  LinearLayout c=card();
  String cur=P.getString("tasbih_zikr",zikr[0][0]);String[] curZ=zikr[0];
  for(String[] z:zikr)if(z[0].equals(cur))curZ=z;
  HorizontalScrollView hs=new HorizontalScrollView(this);LinearLayout inner=row();
  for(String[] z:zikr){TextView ch=chip(z[0],z[0].equals(cur));
   ch.setOnClickListener(v->{P.edit().putString("tasbih_zikr",z[0]).apply();show("tasbih",false,true);});inner.addView(ch);}
  hs.addView(inner);c.addView(hs);
  int target=P.getInt("tasbih_target",33);
  LinearLayout trow=row();trow.addView(tv(L("লক্ষ্য: ","Target: "),14,MUT,true));
  for(int tg:new int[]{33,100,500}){TextView ch=chip(num(tg),tg==target);
   ch.setOnClickListener(v->{P.edit().putInt("tasbih_target",tg).apply();show("tasbih",false,true);});trow.addView(ch);}
  c.addView(trow);
  String today=new SimpleDateFormat("yyyyMMdd",Locale.US).format(Calendar.getInstance().getTime());
  final int[] count={P.getInt("tasbih_"+cur,0)};
  final int[] dayCount={P.getInt("tasbih_day_"+today,0)};
  TextView big=tv(num(count[0]),50,GOLD,true);big.setGravity(Gravity.CENTER);c.addView(big);
  TextView ar=tv(curZ[1],26,GOLD,false);ar.setGravity(Gravity.CENTER);if(ARAB!=null)ar.setTypeface(ARAB);c.addView(ar);
  TextView name=tv(cur,19,TX,true);name.setGravity(Gravity.CENTER);c.addView(name);
  TextView mean=tv(curZ[2],14,MUT,false);mean.setGravity(Gravity.CENTER);c.addView(mean);
  ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  pb.setMax(target);pb.setProgress(Math.min(target,count[0]%Math.max(1,target)==0&&count[0]>0?target:count[0]%target));
  pb.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));c.addView(pb);
  TextView dayTxt=tv(L("আজ মোট যিকির: ","Today's dhikr: ")+num(dayCount[0]),13.5f,MUT,false);
  dayTxt.setGravity(Gravity.CENTER);c.addView(dayTxt);
  FrameLayout tapF=new FrameLayout(this);
  GradientDrawable tapBg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{dark?0xFF2C5B44:SAGE,dark?0xFF123B2C:0xFF5F8663});
  tapBg.setShape(GradientDrawable.OVAL);tapBg.setStroke(dp(3),GOLD);
  tapF.setBackground(tapBg);tapF.setElevation(dp(6));tapF.setContentDescription(L("গুনুন","Count"));
  LinearLayout.LayoutParams tapLp=new LinearLayout.LayoutParams(dp(168),dp(168));
  tapLp.gravity=Gravity.CENTER_HORIZONTAL;tapLp.setMargins(0,dp(16),0,dp(16));tapF.setLayoutParams(tapLp);
  TextView tapTxt=tv("＋\n"+L("গুনুন","Count"),20,0xFFFFFFFF,true);tapTxt.setGravity(Gravity.CENTER);
  FrameLayout.LayoutParams ttlp=new FrameLayout.LayoutParams(-2,-2);ttlp.gravity=Gravity.CENTER;
  tapF.addView(tapTxt,ttlp);
  final String curF=cur;final int targetF=target;
  tapF.setOnClickListener(v->{count[0]++;dayCount[0]++;
   P.edit().putInt("tasbih_"+curF,count[0]).putInt("tasbih_day_"+today,dayCount[0]).apply();
   big.setText(num(count[0]));dayTxt.setText(L("আজ মোট যিকির: ","Today's dhikr: ")+num(dayCount[0]));
   pb.setProgress(count[0]%targetF==0?targetF:count[0]%targetF);
   tapF.animate().scaleX(0.94f).scaleY(0.94f).setDuration(70)
    .withEndAction(()->tapF.animate().scaleX(1f).scaleY(1f).setDuration(140).start()).start();
   try{Vibrator vb=(Vibrator)getSystemService(VIBRATOR_SERVICE);
    if(Build.VERSION.SDK_INT>=26)vb.vibrate(VibrationEffect.createOneShot(count[0]%targetF==0?160:25,VibrationEffect.DEFAULT_AMPLITUDE));
    else vb.vibrate(count[0]%targetF==0?160:25);}catch(Exception e){}
   if(count[0]%targetF==0)toast(L("লক্ষ্য পূরণ হয়েছে, আলহামদুলিল্লাহ","Target reached, Alhamdulillah"));});
  c.addView(tapF);
  Button reset=btn("Reset",false);
  reset.setOnClickListener(v->dlg().setTitle(L("Reset করবেন?","Reset?"))
   .setMessage(L("এই যিকিরের count শূন্য হবে।","This dhikr count will become zero."))
   .setPositiveButton(L("হ্যাঁ","Yes"),(d,w)->{count[0]=0;P.edit().putInt("tasbih_"+curF,0).apply();
    big.setText(num(0));pb.setProgress(0);})
   .setNegativeButton(L("না","No"),null).show());
  c.addView(reset);page.addView(c);
 }
 void pageNames(){
  hero(L("৯৯ নাম","99 Names"),L("মহান আল্লাহ তায়ালার ৯৯ নাম • আরবি ও অর্থসহ","99 Names of Allah with Arabic & meaning"));
  LinearLayout hc=card();
  EditText q=new EditText(this);q.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);q.setTypeface(SANS);q.setHint(L("নাম খুঁজুন…","Search names…"));q.setTypeface(SANS);
  q.setTextColor(TX);q.setHintTextColor(MUT);q.setBackground(round(CARD2,14,LINE));
  q.setPadding(dp(16),dp(12),dp(16),dp(12));hc.addView(q);
  LinearLayout brow=row();
  Button favB=btn(P.getBoolean("names_fav_only",false)?"★ "+L("সব দেখুন","Show all"):"☆ "+L("Favourite","Favourites"),false);
  favB.setOnClickListener(v->{P.edit().putBoolean("names_fav_only",!P.getBoolean("names_fav_only",false)).apply();show("names",false,true);});
  brow.addView(favB,new LinearLayout.LayoutParams(0,-2,1));hc.addView(brow);
  hc.addView(tv(L("সূত্র: তিরমিজি ৩৫০৭-এর প্রসিদ্ধ তালিকা","Source: the well-known list in Tirmidhi 3507"),12,MUT,false));
  page.addView(hc);
  LinearLayout box=col();page.addView(box);
  Runnable render=()->{box.removeAllViews();String query=q.getText().toString().trim();
   boolean favOnly2=P.getBoolean("names_fav_only",false);int shown=0;
   for(int i=0;i<Data.NAMES99.length;i++){String[] pp=Data.NAMES99[i].split("\\|");
    String bn=pp[0],arab=pp.length>2?pp[1]:"",mean=pp.length>2?pp[2]:pp[1];
    boolean fav=P.getBoolean("fav_name_"+i,false);
    if(favOnly2&&!fav)continue;
    if(!query.isEmpty()&&!(bn.contains(query)||arab.contains(query)||mean.contains(query)))continue;
    shown++;
    LinearLayout cd=card();LinearLayout r=row();
    r.addView(tv(num(i+1),13,GOLD,true));
    LinearLayout lt=col();lt.setPadding(dp(12),0,0,0);
    if(!arab.isEmpty()){TextView at=tv(arab,22,GOLD,false);if(ARAB!=null)at.setTypeface(ARAB);lt.addView(at);}
    lt.addView(tv(bn,16,TX,true));lt.addView(tv(mean,13.5f,MUT,false));
    r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
    TextView star=chip(fav?"★":"☆",fav);final int idx=i;
    star.setOnClickListener(v->{P.edit().putBoolean("fav_name_"+idx,!fav).apply();show("names",false,true);});
    r.addView(star);cd.addView(r);
    cd.setOnClickListener(v->{P.edit().putBoolean("fav_name_"+idx,!fav).apply();show("names",false,true);});
    box.addView(cd);}
   if(shown==0)box.addView(tv("  "+L("কিছু পাওয়া যায়নি","Nothing found"),15,MUT,false));};
  render.run();
  q.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence x,int a,int b,int c){}
   public void onTextChanged(CharSequence x,int a,int b,int c){render.run();}
   public void afterTextChanged(Editable x){}});
 }
 void pageZakat(){
  hero(L("যাকাত ও ফিতরা","Zakat & Fitra"),L("সহজ হিসাব, সঠিকভাবে আদায় করুন ইনশাআল্লাহ","Simple calculation"));
  LinearLayout c=card();
  c.addView(tv("নিসাব পরিমাণ সম্পদে ২.৫% যাকাত। সোনা ৭.৫ ভরি / রুপা ৫২.৫ ভরি নিসাব।",13,MUT,false));
  EditText cash=moneyInput("নগদ টাকা (৳)");EditText gold=moneyInput("সোনার মূল্য (৳)");
  EditText silver=moneyInput("রুপার মূল্য (৳)");EditText goods=moneyInput("ব্যবসার পণ্যের মূল্য (৳)");
  EditText debt=moneyInput("ঋণ বাদ যাবে (৳)");EditText nisab=moneyInput("নিসাবের পরিমাণ (৳) — ৫২.৫ ভরি রুপার দাম");
  c.addView(cash);c.addView(gold);c.addView(silver);c.addView(goods);c.addView(debt);c.addView(nisab);
  TextView res=tv("",17,GOLD,true);c.addView(res);
  Button calc=btn("হিসাব করুন",true);
  calc.setOnClickListener(v->{double total=num(cash)+num(gold)+num(silver)+num(goods)-num(debt);
   if(total<0)total=0;double z=total*0.025;
   double nis=num(nisab);
   if(nis>0&&total<nis)res.setText("মোট সম্পদ: ৳"+Prayer.bn(String.format(Locale.US,"%,.0f",total))
    +"\nনিসাব পূর্ণ হয়নি — যাকাত ফরজ নয়।");
   else res.setText((total<=0?"সম্পদ নেই। ":nis<=0?"নিসাবের পরিমাণ দিলে যাচাই হবে। ":"নিসাব পূর্ণ হয়েছে। ")
    +"মোট যাকাতযোগ্য: ৳"+Prayer.bn(String.format(Locale.US,"%,.0f",total))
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
 EditText moneyInput(String hint){EditText e=new EditText(this);e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);e.setHint(hint);
  e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  e.setTextColor(TX);e.setHintTextColor(MUT);e.setBackground(round(CARD2,18,LINE));e.setTypeface(SANS);
  e.setPadding(dp(18),dp(15),dp(18),dp(15));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(5),0,dp(5));
  e.setLayoutParams(lp);return e;}
 double num(EditText e){try{return Double.parseDouble(e.getText().toString());}catch(Exception x){return 0;}}
 // ---------- QURAN ----------
 java.util.List<Runnable> quranWaiters=new ArrayList<>();
 void loadQuran(Runnable done){
  if(surahs!=null){done.run();return;}
  quranWaiters.add(done);if(quranLoading)return;quranLoading=true;quranFailed=false;
  new Thread(()->{try{
   BufferedReader br=new BufferedReader(new InputStreamReader(getAssets().open("quran.txt"),"UTF-8"),65536);
   List<Surah> list=new ArrayList<>();Surah cur=null;String line;
   while((line=br.readLine())!=null){if(line.trim().isEmpty())continue;
    String[] pp=line.split("\\|",-1);
    if(pp[0].equals("S")){cur=new Surah();cur.n=Integer.parseInt(pp[1]);cur.ar=pp[2];cur.en=pp[3];
     cur.mean=pp[4];cur.type=pp[5];cur.ayahs=Integer.parseInt(pp[6]);list.add(cur);}
    else if(cur!=null&&pp.length>=5)cur.verses.add(new String[]{pp[1],pp[2],pp[3],pp[4]});}
   br.close();
   if(list.size()!=114)throw new IOException("surah count");
   for(Surah su:list)if(su.verses.size()!=su.ayahs)throw new IOException("ayah count "+su.n);
   surahs=list;quranLoading=false;
   java.util.List<Runnable> w=new ArrayList<>(quranWaiters);quranWaiters.clear();
   H.post(()->{for(Runnable r:w)r.run();});
  }catch(Exception e){quranLoading=false;quranFailed=true;quranWaiters.clear();
   H.post(()->{toast(L("কুরআন load হয়নি — আবার চেষ্টা করুন","Quran failed to load — retry"));
    if(screen.equals("quran")||screen.equals("surah"))show(screen,false,true);});}}).start();
 }
 LinearLayout quranTabs(boolean hadith){
  LinearLayout r=row();r.setPadding(dp(16),dp(6),dp(16),dp(6));
  TextView a=chip(L("কুরআন","Quran"),!hadith);a.setGravity(Gravity.CENTER);
  a.setOnClickListener(v->{if(hadith){stack.clear();show("quran",false);}});
  TextView b=chip(L("হাদিস","Hadith"),hadith);b.setGravity(Gravity.CENTER);
  b.setOnClickListener(v->{if(!hadith){stack.clear();show("hadith",false);}});
  r.addView(a,new LinearLayout.LayoutParams(0,-2,1));
  r.addView(b,new LinearLayout.LayoutParams(0,-2,1));
  return r;}
 void pageQuran(){warmAudioHost();
  // Simple and clear: tabs, search, then all 114 surahs at once.
  hero(L("কুরআন","Quran"),L("সূরা বেছে নিন — পুরো সূরা একসাথে পড়ুন ও শুনুন","Pick a surah — read & listen to the whole surah"));
  page.addView(quranTabs(false));
  EditText search=new EditText(this);search.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);search.setTypeface(SANS);
  search.setHint(L("সূরা খুঁজুন… (নাম/নম্বর)","Search surah… (name/number)"));
  if(!surahQuery.isEmpty())search.setText(surahQuery);
  search.setTextColor(TX);search.setHintTextColor(MUT);search.setBackground(round(CARD,16,LINE));
  search.setPadding(dp(16),dp(13),dp(16),dp(13));
  LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,-2);slp.setMargins(dp(16),dp(6),dp(16),dp(2));
  search.setLayoutParams(slp);page.addView(search);
  // one compact row of shortcuts — nothing blocks the list
  HorizontalScrollView fhs=new HorizontalScrollView(this);fhs.setHorizontalScrollBarEnabled(false);
  LinearLayout fr=row();fr.setPadding(dp(12),dp(2),dp(12),dp(2));
  TextView allCh=chip(L("সব সূরা","All surahs"),!favOnly&&juzFilter==0);
  allCh.setOnClickListener(v->{favOnly=false;juzFilter=0;surahQuery="";show("quran",false,true);});fr.addView(allCh);
  int last=P.getInt("quran_last_surah",0);
  if(last>0){TextView cont=chip("▶ "+L("শেষ পড়া: ","Continue: ")+Data.SURAH_BN[last-1],false);
   cont.setOnClickListener(v->{curSurah=last;show("surah",true);});fr.addView(cont);}
  int favCount=0;for(int fn=1;fn<=114;fn++)if(P.getBoolean("fav_surah_"+fn,false))favCount++;
  TextView favChip=chip("♥ "+L("Favourite","Favourite")+" ("+num(favCount)+")",favOnly);
  favChip.setOnClickListener(v->{favOnly=!favOnly;show("quran",false,true);});fr.addView(favChip);
  TextView juzCh=chip(juzFilter==0?L("পারা বেছে নিন","Choose Juz"):L("পারা ","Juz ")+num(juzFilter)+" ✕",juzFilter>0);
  juzCh.setOnClickListener(v->{if(juzFilter>0){juzFilter=0;show("quran",false,true);}else pickJuz();});fr.addView(juzCh);
  TextView dlCh=chip("⬇ "+L("Download","Downloads")+" ("+num(downloadedSurahs().size())+")",false);
  dlCh.setOnClickListener(v->show("downloads",true));fr.addView(dlCh);
  TextView plCh=chip("♪ Playlist ("+num(activePlaylistList().size())+")",false);
  plCh.setOnClickListener(v->show("playlist",true));fr.addView(plCh);
  TextView moreCh=chip(L("খতম • সম্প্রতি শোনা","Khatm • Recent"),false);
  moreCh.setOnClickListener(v->quranExtras());fr.addView(moreCh);
  if(quranFailed){TextView retry=chip(L("আবার load করুন","Retry load"),true);
   retry.setOnClickListener(v->{quranFailed=false;show("quran",false,true);});fr.addView(retry);}
  fhs.addView(fr);page.addView(fhs);
  LinearLayout listBox=col();page.addView(listBox);
  if(surahs==null){LinearLayout load=card();
   load.addView(tv(quranFailed?L("কুরআন load হয়নি — আবার চেষ্টা করুন","Quran failed to load — retry")
    :L("সূরার list আসছে…","Loading surahs…"),15,MUT,false));listBox.addView(load);}
  loadQuran(()->renderSurahList(listBox,surahQuery));
  search.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){surahQuery=s.toString();
    H.removeCallbacksAndMessages("surahSearch");
    if(surahs!=null){final String q=s.toString();
     H.postAtTime(()->{if(screen.equals("quran"))renderSurahList(listBox,q);},
      "surahSearch",android.os.SystemClock.uptimeMillis()+180);}}
   public void afterTextChanged(Editable s){}});
 }
 void pickJuz(){
  String[] items=new String[31];items[0]=L("সব পারা","All Juz");
  for(int j=1;j<=30;j++)items[j]=L("পারা ","Juz ")+num(j);
  dlg().setTitle(L("পারা বেছে নিন","Choose Juz"))
   .setItems(items,(d,w)->{juzFilter=w;show("quran",false,true);})
   .setNegativeButton(L("বন্ধ","Close"),null).show();}
 void quranExtras(){
  final Dialog[] extrasDlg={null};
  LinearLayout box=col();box.setPadding(dp(20),dp(8),dp(20),dp(8));
  // khatm plan
  int read=P.getInt("khatm_read",0);
  int[] hj2=hijriAdj(Calendar.getInstance());
  int daysLeft=hj2[1]==8?Math.max(1,ramadanLength(ramadanStart())-hj2[0]+1):Math.max(1,daysToRamadan(Calendar.getInstance())+ramadanLength(ramadanStart()));
  box.addView(heading(L("খতম plan","Khatm plan"),16,TX));
  box.addView(tv(L("৬০৪ পৃষ্ঠা • পড়েছেন ","604 pages • read ")+num(read)
   +L(" পৃষ্ঠা • দিনে "," pages • per day ")+num((int)Math.ceil((604-read)/(double)daysLeft))
   +L(" পৃষ্ঠা (বাকি "," pages (")+num(daysLeft)+L(" দিন)"," days left)"),14,MUT,false));
  LinearLayout kr=row();
  Button minus=btn("− "+L("পৃষ্ঠা","page"),false),plus=btn("＋ "+L("পৃষ্ঠা","page"),false);
  minus.setOnClickListener(v->{P.edit().putInt("khatm_read",Math.max(0,P.getInt("khatm_read",0)-1)).apply();});
  plus.setOnClickListener(v->{P.edit().putInt("khatm_read",Math.min(604,P.getInt("khatm_read",0)+1)).apply();});
  kr.addView(minus,new LinearLayout.LayoutParams(0,-2,1));kr.addView(plus,new LinearLayout.LayoutParams(0,-2,1));
  box.addView(kr);
  // recently played
  java.util.List<Integer> recent=csvInts("recent_surahs");
  if(!recent.isEmpty()){box.addView(heading(L("সম্প্রতি শোনা","Recently played"),16,TX));
   HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);
   LinearLayout rr=row();
   for(int n:recent){TextView ch=chip("▶ "+Data.SURAH_BN[n-1],n==audioSurah);
    ch.setOnClickListener(v->{if(extrasDlg[0]!=null)extrasDlg[0].dismiss();openPlayer(n,false);});rr.addView(ch);}
   hs.addView(rr);box.addView(hs);}
  // playlist
  java.util.List<Integer> pl=activePlaylistList();
  box.addView(heading(L("আমার Playlist","My Playlist")+" ("+num(pl.size())+")",16,TX));
  if(pl.isEmpty())box.addView(tv(L("সূরার page থেকে Playlist-এ যোগ করুন","Add surahs from a surah page"),13,MUT,false));
  else{StringBuilder names=new StringBuilder();
   for(int n:pl){if(names.length()>0)names.append(" • ");names.append(Data.SURAH_BN[n-1]);}
   box.addView(tv(names.toString(),13.5f,MUT,false));
   LinearLayout pr=row();
   Button playAll=btn("▶ "+L("Playlist চালান","Play playlist"),true);
   playAll.setOnClickListener(v->{if(extrasDlg[0]!=null)extrasDlg[0].dismiss();openPlayer(pl.get(0),true);});
   Button clearPl=btn(L("Playlist মুছুন","Clear"),false);
   clearPl.setOnClickListener(v->{saveActivePlaylist(new ArrayList<>());show("quran",false,true);});
   pr.addView(playAll,new LinearLayout.LayoutParams(0,-2,1.4f));
   pr.addView(clearPl,new LinearLayout.LayoutParams(0,-2,1));box.addView(pr);}
  ScrollView sv=new ScrollView(this);sv.addView(box);
  extrasDlg[0]=dlg().setTitle(L("কুরআন — আরও","Quran — more")).setView(sv)
   .setNegativeButton(L("বন্ধ","Close"),null).create();extrasDlg[0].show();}
 String normDigits(String q){StringBuilder b=new StringBuilder();
  for(char c:q.toCharArray())b.append(c>='০'&&c<='৯'?(char)('0'+c-'০'):c);return b.toString();}
 void renderSurahList(LinearLayout box,String q){
  box.removeAllViews();q=normDigits(q.trim().toLowerCase(Locale.ROOT));
  for(Surah s:surahs){
   if(juzFilter>0&&juzOf(s.n)!=juzFilter)continue;
   if(favOnly&&!P.getBoolean("fav_surah_"+s.n,false))continue;
   if(!q.isEmpty()&&!(Data.SURAH_BN[s.n-1].contains(q)||s.en.toLowerCase(Locale.ROOT).contains(q)
     ||s.mean.toLowerCase(Locale.ROOT).contains(q)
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
   lt.addView(tv(s.en+" • "+(s.type.equals("Meccan")?"মাক্কী":"মাদানী")+" • "+Prayer.bn(s.ayahs)+" আয়াত • "+L("পারা ","Juz ")+num(juzOf(s.n))
     +(isDownloaded(s.n)?"  •  ⬇ "+L("Download করা","Downloaded"):""),12,isDownloaded(s.n)?GOLD:MUT,false));
   r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
   TextView ar=tv(s.ar,19,GOLD,false);r.addView(ar);
   LinearLayout playB=iconCircle("play",GOLD,0xFF1C2A1A,46);
   playB.setContentDescription(L("তিলাওয়াত শুনুন","Listen"));
   final int playN=s.n;
   clickTree(playB,v->openPlayer(playN,false));
   r.addView(playB);playB.bringToFront();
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
  t.addView(heading(title,18,TX));t.addView(tv(subtitle,12,MUT,false));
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
  LinearLayout load=card();load.addView(tv(quranFailed?L("কুরআন load হয়নি","Quran failed to load"):L("কুরআন load হচ্ছে…","Loading Quran…"),15,MUT,false));
  if(quranFailed){Button retry=btn(L("আবার চেষ্টা করুন","Retry"),true);
   retry.setOnClickListener(v->{quranFailed=false;show("surah",false,true);});load.addView(retry);}
  box.addView(load);
  loadQuran(()->{box.removeAllViews();Surah s=surahs.get(curSurah-1);
   P.edit().putInt("quran_last_surah",s.n).apply();
   // identity card
   LinearLayout id=card();id.setPadding(dp(22),dp(20),dp(22),dp(20));
   TextView arName=tv(s.ar,27,GOLD,false);arName.setGravity(Gravity.CENTER);
   if(ARAB!=null)arName.setTypeface(ARAB);id.addView(arName);
   TextView bnName=heading("সূরা "+Data.SURAH_BN[s.n-1],20,TX);bnName.setGravity(Gravity.CENTER);id.addView(bnName);
   TextView meta=tv(s.en+" • "+s.mean+" • "+(s.type.equals("Meccan")?"মাক্কী":"মাদানী")+" • "+Prayer.bn(s.ayahs)+" আয়াত",13,MUT,false);
   meta.setGravity(Gravity.CENTER);id.addView(meta);
   LinearLayout chips=row();chips.setGravity(Gravity.CENTER);chips.setPadding(0,dp(10),0,0);
   for(TextView ch:new TextView[]{chip("সূরা "+Prayer.bn(s.n),true),
     chip(Prayer.bn(s.ayahs)+" আয়াত",false),
     chip(s.type.equals("Meccan")?"মাক্কী":"মাদানী",false)}){
    ch.setSingleLine(true);ch.setPadding(dp(6),dp(9),dp(6),dp(9));
    chips.addView(ch,new LinearLayout.LayoutParams(0,-2,1));}
   id.addView(chips);box.addView(id);
   // ---- professional audio player: clean now-playing card ----
   // One whole surah plays start to finish as a single recitation —
   // never split into pieces.
   LinearLayout pc=card();pc.setPadding(dp(16),dp(18),dp(16),dp(18));
   GradientDrawable pg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
    dark?new int[]{0xFF14532D,0xFF0B3527,0xFF2A2108}:new int[]{0xFFFFF8EA,0xFFE7EDDA,0xFFF1E3BC});
   pg.setCornerRadius(dp(30));pg.setStroke(dp(1),GOLD);pc.setBackground(pg);
   LinearLayout ph=row();
   TextView plab=tv(L("তিলাওয়াত • পুরো সূরা একসাথে","Recitation • whole surah"),12,GOLD,true);
   plab.setLetterSpacing(0.08f);ph.addView(plab,new LinearLayout.LayoutParams(0,-2,1));
   TextView live=chip(audioPlaying()&&audioSurah==s.n?"● "+L("চলছে","Playing"):"○ AUDIO",audioPlaying()&&audioSurah==s.n);
   live.setSingleLine(true);live.setPadding(dp(10),dp(7),dp(10),dp(7));ph.addView(live);pc.addView(ph);
   TextView par=tv(s.ar,32,GOLD,false);par.setGravity(Gravity.CENTER);
   if(ARAB!=null)par.setTypeface(ARAB);par.setPadding(0,dp(10),0,0);pc.addView(par);
   TextView pname=heading("সূরা "+Data.SURAH_BN[s.n-1],21,TX);pname.setGravity(Gravity.CENTER);pc.addView(pname);
   audioState=tv(reciterName(),13.5f,MUT,false);audioState.setGravity(Gravity.CENTER);pc.addView(audioState);
   TextView pmeta=tv(Prayer.bn(s.ayahs)+" আয়াত • "+L("পারা ","Juz ")+num(juzOf(s.n))
    +" • "+(s.type.equals("Meccan")?"মাক্কী":"মাদানী"),12.5f,MUT,false);
   pmeta.setGravity(Gravity.CENTER);pc.addView(pmeta);
   // waveform in an inset panel (tap to seek)
   LinearLayout waveBox=col();waveBox.setBackground(round(dark?0xFF082619:0xFFFFFFFF,20,dark?0xFF2A5B44:LINE));
   waveBox.setPadding(dp(14),dp(10),dp(14),dp(6));
   LinearLayout.LayoutParams wlp=new LinearLayout.LayoutParams(-1,-2);wlp.setMargins(0,dp(16),0,0);
   waveBox.setLayoutParams(wlp);
   waveView=new WaveView(s.n);
   waveView.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(54)));
   waveView.setOnTouchListener((v,ev)->{if(ev.getAction()==MotionEvent.ACTION_DOWN&&player!=null&&audioPrepared){
     try{int d0=player.getDuration();if(d0>0)player.seekTo((int)(d0*Math.max(0,Math.min(1,ev.getX()/Math.max(1,v.getWidth())))));}catch(Exception ignored){}}
    return true;});
   waveBox.addView(waveView);
   ayahNowTxt=tv("",12.5f,ACC,true);ayahNowTxt.setGravity(Gravity.CENTER);waveBox.addView(ayahNowTxt);
   pc.addView(waveBox);
   LinearLayout loadPill=audioLoadingPill(GOLD,dark?0xE6082619:0xE6FFFFFF,TX);
   LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(-2,-2);
   alp.gravity=Gravity.CENTER_HORIZONTAL;alp.setMargins(0,dp(10),0,0);
   loadPill.setLayoutParams(alp);pc.addView(loadPill);
   audioSeek=new SeekBar(this);audioSeek.setMax(1000);audioSeek.setProgress(0);
   audioSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
   audioSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(GOLD));
   audioSeek.setPadding(dp(6),dp(16),dp(6),dp(2));
   audioSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onProgressChanged(SeekBar sb,int pr,boolean user){
     if(user&&player!=null&&audioPrepared)try{int d0=player.getDuration();
      if(d0>0&&audioTime!=null)audioTime.setText(fmtMs((int)((long)d0*pr/1000))+" / "+fmtMs(d0)
       +"  •  −"+fmtMs(d0-(int)((long)d0*pr/1000)));}catch(Exception ignored){}}
    public void onStartTrackingTouch(SeekBar sb){audioSeeking=true;}
    public void onStopTrackingTouch(SeekBar sb){audioSeeking=false;
     if(player!=null&&audioPrepared)try{int d0=player.getDuration();
      if(d0>0)player.seekTo((int)((long)d0*sb.getProgress()/1000));}catch(Exception ignored){}}});
   pc.addView(audioSeek);
   audioTime=tv("০:০০ / ০:০০",13,MUT,true);audioTime.setGravity(Gravity.CENTER);pc.addView(audioTime);
   // transport: prev • -10s • big play/pause • +10s • next
   LinearLayout controls=row();controls.setGravity(Gravity.CENTER);controls.setPadding(0,dp(14),0,dp(4));
   LinearLayout pvB=iconCircle("prev",CARD2,ACC,48);pvB.setContentDescription(L("আগের সূরা","Previous surah"));
   pvB.setOnClickListener(v->{if(s.n>1)playSurahByNumber(s.n-1,false);});
   LinearLayout back=iconCircle("rewind",CARD2,ACC,48);back.setContentDescription(L("১০ সেকেন্ড পিছনে","Back 10 seconds"));
   back.setOnClickListener(v->seekAudio(-10000));
   Button play=btn(audioPlaying()&&audioSurah==s.n?"❚❚":"▶",true);
   play.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,32);
   LinearLayout.LayoutParams playLp=new LinearLayout.LayoutParams(dp(80),dp(80));
   playLp.setMargins(dp(6),0,dp(6),0);play.setLayoutParams(playLp);
   play.setBackground(round(GOLD,40,0));play.setElevation(dp(8));
   play.setContentDescription(L("Play / Pause","Play / Pause"));
   audioPlayIcon=play;
   play.setOnClickListener(v->openPlayer(s.n,false));
   LinearLayout fwd=iconCircle("forward",CARD2,ACC,48);fwd.setContentDescription(L("১০ সেকেন্ড সামনে","Forward 10 seconds"));
   fwd.setOnClickListener(v->seekAudio(10000));
   LinearLayout nxB=iconCircle("next",CARD2,ACC,48);nxB.setContentDescription(L("পরের সূরা","Next surah"));
   nxB.setOnClickListener(v->{if(s.n<114)playSurahByNumber(s.n+1,false);});
   controls.addView(pvB);addGapH(controls,6);controls.addView(back);
   controls.addView(play);controls.addView(fwd);addGapH(controls,6);controls.addView(nxB);
   pc.addView(controls);
   // one tidy row of player actions
   LinearLayout actions=row();actions.setPadding(0,dp(10),0,0);
   boolean fav=P.getBoolean("fav_surah_"+s.n,false);
   actions.addView(playerAction("heart",L("Favourite","Favourite"),fav,
    v->{P.edit().putBoolean("fav_surah_"+s.n,!fav).apply();
     toast(!fav?L("Favourite list-এ save হয়েছে ♥","Saved to Favourite list ♥")
               :L("Favourite list থেকে বাদ দেওয়া হয়েছে","Removed from Favourite list"));
     show("surah",false,true);}),
    new LinearLayout.LayoutParams(0,-2,1));
   actions.addView(playerAction("plus","Add playlist",inAnyPlaylist(s.n),
    v->addToPlaylistDialog(s.n)),
    new LinearLayout.LayoutParams(0,-2,1));
   actions.addView(playerAction("repeat","Repeat",P.getBoolean("audio_repeat",false),
    v->{boolean nv=!P.getBoolean("audio_repeat",false);
     P.edit().putBoolean("audio_repeat",nv).apply();
     if(player!=null)try{player.setLooping(nv);}catch(Exception ignored){}
     show("surah",false,true);}),new LinearLayout.LayoutParams(0,-2,1));
   actions.addView(playerAction("shuffle","Shuffle",P.getBoolean("audio_shuffle",false),
    v->{P.edit().putBoolean("audio_shuffle",!P.getBoolean("audio_shuffle",false)).apply();
     show("surah",false,true);}),new LinearLayout.LayoutParams(0,-2,1));
   actions.addView(playerAction("download","Download",false,v->downloadSurah(s)),
    new LinearLayout.LayoutParams(0,-2,1));
   pc.addView(actions);
   Button moreBtn=btn(L("Player option — reciter, speed, volume, sleep timer","Player options — reciter, speed, volume, sleep timer"),false);
   moreBtn.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,14);moreBtn.setPadding(dp(12),dp(10),dp(12),dp(10));
   moreBtn.setOnClickListener(v->playerOptions(s));pc.addView(moreBtn);
   Button fullBtn=btn(L("বড় player page খুলুন","Open full player page"),true);
   fullBtn.setOnClickListener(v->openPlayer(s.n,false));pc.addView(fullBtn);
   box.addView(pc);
   // surah introduction (meaning / type / juz) — no unverified shane nuzul
   LinearLayout intro=surahSection("star",L("সূরার পরিচিতি","About this surah"),L("অর্থ, ধরন ও পারা","Meaning, type & juz"),GOLD);
   intro.addView(tv(L("অর্থ: ","Meaning: ")+s.mean,15,TX,false));
   intro.addView(tv(L("ধরন: ","Type: ")+(s.type.equals("Meccan")?"মাক্কী":"মাদানী")
    +" • "+L("আয়াত: ","Ayahs: ")+num(s.ayahs)
    +" • "+L("পারা: ","Juz: ")+num(juzOf(s.n)),15,TX,false));
   box.addView(intro);
   float fs=P.getFloat("quran_font",27f);
   // whole texts, chunked TextViews for smooth scroll on long surahs
   StringBuilder arAll=new StringBuilder(),prAll=new StringBuilder(),meAll=new StringBuilder();
   java.util.List<String[]> chunks=new ArrayList<>();StringBuilder ca=new StringBuilder(),cp=new StringBuilder(),cm=new StringBuilder();
   int inChunk=0;
   for(String[] v:s.verses){int ay=Integer.parseInt(v[0]);
    String arVerse=v[1].trim();
    if(ay==1&&s.n!=1&&s.n!=9)arVerse=arVerse.replaceFirst("^بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ\\s*","");
    String aPart=arVerse+" \uFD3F"+arabicNum(ay)+"\uFD3E ";
    String pPart="("+num(ay)+") "+v[2].trim()+" ";
    String mPart="("+num(ay)+") "+v[3].trim()+" ";
    arAll.append(aPart);prAll.append(pPart);meAll.append(mPart);
    ca.append(aPart);cp.append(pPart);cm.append(mPart);inChunk++;
    if(inChunk>=15){chunks.add(new String[]{ca.toString(),cp.toString(),cm.toString()});
     ca.setLength(0);cp.setLength(0);cm.setLength(0);inChunk=0;}}
   if(inChunk>0)chunks.add(new String[]{ca.toString(),cp.toString(),cm.toString()});
   if(s.n!=1&&s.n!=9){
    LinearLayout bis=surahSection("moon",L("বিসমিল্লাহ","Bismillah"),L("শুরু করার আগে","Before beginning"),GOLD);
    TextView ba=tv("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",26,GOLD,false);ba.setGravity(Gravity.CENTER);
    if(ARAB!=null)ba.setTypeface(ARAB);bis.addView(ba);
    TextView bp=tv("বিসমিল্লাহির রাহমানির রাহীম",16,ACC,true);bp.setGravity(Gravity.CENTER);bis.addView(bp);
    TextView bm=tv(L("পরম করুণাময়, অসীম দয়ালু মহান আল্লাহ তায়ালার নামে শুরু করছি।","In the name of Allah, the Most Gracious, the Most Merciful."),15,TX,false);
    bm.setGravity(Gravity.CENTER);bis.addView(bm);box.addView(bis);}
   LinearLayout arSec=surahSection("book",L("আরবি","Arabic"),L("পুরো সূরা • আয়াত নম্বরসহ","Whole surah with ayah numbers"),GOLD);
   for(String[] ch:chunks){TextView arT=tv(ch[0].trim(),fs,TX,false);arT.setGravity(Gravity.RIGHT);
    arT.setTextDirection(View.TEXT_DIRECTION_RTL);arT.setLineSpacing(dp(8),1.35f);
    if(ARAB!=null)arT.setTypeface(ARAB);arSec.addView(arT);}
   box.addView(arSec);
   LinearLayout prSec=surahSection("dua",L("বাংলা উচ্চারণ","Bangla pronunciation"),L("পুরো সূরা • আয়াত নম্বরসহ","Whole surah with ayah numbers"),ACC);
   float subFs=Math.max(14f,fs*0.63f);
   for(String[] ch:chunks){TextView prT=tv(ch[1].trim(),subFs,ACC,false);prT.setLineSpacing(dp(5),1.3f);prSec.addView(prT);}
   box.addView(prSec);
   LinearLayout meSec=surahSection("star",L("বাংলা অর্থ ও তরজমা","Bangla meaning"),L("পুরো সূরা • আয়াত নম্বরসহ","Whole surah with ayah numbers"),SAGE);
   for(String[] ch:chunks){TextView meT=tv(ch[2].trim(),subFs,TX,false);meT.setLineSpacing(dp(5),1.3f);meSec.addView(meT);}
   // ayah bookmark
   LinearLayout bmRow=row();
   Button bmBtn=btn("🔖 "+L("আয়াত bookmark","Ayah bookmark"),false);
   int savedAyah=P.getInt("bookmark_ayah_"+s.n,0);
   bmBtn.setText(savedAyah>0?"🔖 "+L("Bookmark: আয়াত ","Bookmark: ayah ")+num(savedAyah):"🔖 "+L("আয়াত bookmark","Ayah bookmark"));
   bmBtn.setOnClickListener(v->{EditText inp=new EditText(this);inp.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);inp.setInputType(InputType.TYPE_CLASS_NUMBER);
    inp.setHint("1 - "+s.ayahs);inp.setTypeface(SANS);
    dlg().setTitle(L("কোন আয়াত bookmark করবেন?","Bookmark which ayah?")).setView(inp)
     .setPositiveButton(L("Save","Save"),(d,w)->{try{int ay=Integer.parseInt(inp.getText().toString());
       if(ay>=1&&ay<=s.ayahs){P.edit().putInt("bookmark_ayah_"+s.n,ay).putInt("quran_last_surah",s.n).apply();
        showAyah(s.n,ay);show("surah",false,true);}else toast(L("সঠিক আয়াত নম্বর দিন","Enter a valid ayah number"));
      }catch(Exception e){toast(L("সঠিক আয়াত নম্বর দিন","Enter a valid ayah number"));}})
     .setNegativeButton(L("বন্ধ","Close"),null).show();});
   bmRow.addView(bmBtn,new LinearLayout.LayoutParams(0,-2,1));meSec.addView(bmRow);
   box.addView(meSec);

   startAudioTicker();
  });
 }

 // ---------- full player page (own design, screenshot-style layout) ----------
 void refreshAudioPage(){show(screen.equals("player")?"player":"surah",false,true);}
 void openPlayer(int n,boolean fromPlaylist){
  if(n<1||n>114)return;
  curSurah=n;
  boolean same=player!=null&&audioSurah==n;
  if(!same)audioFromPlaylist=fromPlaylist;
  show("player",true);
  if(surahs==null){loadQuran(()->{if(screen.equals("player")){show("player",false,true);
    if(player==null||audioSurah!=n)toggleSurahAudio(surahs.get(n-1));}});return;}
  if(!same)toggleSurahAudio(surahs.get(n-1));
  else if(audioPrepared&&!audioPlaying())toggleSurahAudio(surahs.get(n-1));
 }
 class PlayerArtView extends View{Surah s;float frac=0;boolean playing=false;int maxDp=312;
  Bitmap artCache=null;String artCacheKey="";String artTitle=null,artSub=null;
  PlayerArtView(Surah s){super(MainActivity.this);this.s=s;}
  PlayerArtView(String title,String sub){super(MainActivity.this);artTitle=title;artSub=sub;}
  protected void onMeasure(int w,int h){
   int sw=getResources().getDisplayMetrics().widthPixels;
   int size=Math.min(dp(maxDp),sw-dp(32));setMeasuredDimension(size,size);}
  protected void onDraw(Canvas cv){
   // Static artwork is rendered once to a bitmap; each 500ms tick only
   // blits it and redraws the thin progress arc — no pattern repaint.
   String key=getWidth()+"x"+getHeight()+playerThemeId()+dark+(s!=null?s.n:artTitle);
   if(artCache==null||!key.equals(artCacheKey)){
    artCache=Bitmap.createBitmap(Math.max(1,getWidth()),Math.max(1,getHeight()),Bitmap.Config.ARGB_8888);
    drawArt(new Canvas(artCache));artCacheKey=key;}
   cv.drawBitmap(artCache,0,0,null);
   float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(getWidth(),getHeight())/2f-dp(8);
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3));p.setStrokeCap(Paint.Cap.ROUND);
   p.setColor(playerThemeColors()[3]);
   cv.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360*Math.max(0,Math.min(1,frac)),false,p);}
  void drawArt(Canvas cv){
   float W=getWidth(),Hh=getHeight(),cx=W/2,cy=Hh/2,r=Math.min(W,Hh)/2-dp(8);
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   // soft shadow + gold ring track + progress arc
   p.setColor(dark?0x66000000:0x33B9C4A8);cv.drawCircle(cx,cy+dp(7),r,p);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3));p.setStrokeCap(Paint.Cap.ROUND);
   int[] th=playerThemeColors();
   p.setColor(th[4]);cv.drawCircle(cx,cy,r,p);
   // round artwork: emerald-to-night gradient, own design
   float ir=r-dp(9);
   Path clip=new Path();clip.addCircle(cx,cy,ir,Path.Direction.CW);
   cv.save();cv.clipPath(clip);
   p.setStyle(Paint.Style.FILL);
   p.setShader(new LinearGradient(cx-ir,cy-ir,cx+ir,cy+ir,
    new int[]{th[0],th[1],th[2]},null,Shader.TileMode.CLAMP));
   cv.drawCircle(cx,cy,ir,p);p.setShader(null);
   // star pattern
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);p.setColor((th[3]&0x00FFFFFF)|0x2E000000);
   int step=dp(46);
   for(int gx=(int)(cx-ir);gx<cx+ir+step;gx+=step)for(int gy=(int)(cy-ir);gy<cy+ir+step;gy+=step){
    Path st=new Path();
    for(int i=0;i<16;i++){float rr=i%2==0?dp(19):dp(8);double a=Math.PI*i/8;
     float x=gx+(float)(rr*Math.cos(a)),y=gy+(float)(rr*Math.sin(a));
     if(i==0)st.moveTo(x,y);else st.lineTo(x,y);}
    st.close();cv.drawPath(st,p);}
   // crescent + star
   p.setStyle(Paint.Style.FILL);p.setColor(th[3]);
   Path cres=new Path();cres.addCircle(cx+ir*0.34f,cy-ir*0.52f,ir*0.20f,Path.Direction.CW);
   Path cut=new Path();cut.addCircle(cx+ir*0.44f,cy-ir*0.60f,ir*0.17f,Path.Direction.CW);
   cres.op(cut,Path.Op.DIFFERENCE);cv.drawPath(cres,p);
   Path star=new Path();
   for(int i=0;i<10;i++){float rr=i%2==0?ir*0.075f:ir*0.032f;double a=-Math.PI/2+i*Math.PI/5;
    float x=cx+ir*0.58f+(float)(rr*Math.cos(a)),y=cy-ir*0.66f+(float)(rr*Math.sin(a));
    if(i==0)star.moveTo(x,y);else star.lineTo(x,y);}
   star.close();cv.drawPath(star,p);
   // mosque silhouette along the bottom
   p.setColor((th[2]&0x00FFFFFF)|0xCC000000);
   float base=cy+ir;
   cv.drawRect(cx-ir,base-ir*0.30f,cx+ir,base,p);
   Path dome=new Path();dome.moveTo(cx-ir*0.34f,base-ir*0.30f);
   dome.cubicTo(cx-ir*0.34f,base-ir*0.62f,cx-ir*0.10f,base-ir*0.66f,cx,base-ir*0.80f);
   dome.cubicTo(cx+ir*0.10f,base-ir*0.66f,cx+ir*0.34f,base-ir*0.62f,cx+ir*0.34f,base-ir*0.30f);
   dome.close();cv.drawPath(dome,p);
   cv.drawRect(cx-ir*0.78f,base-ir*0.78f,cx-ir*0.66f,base-ir*0.30f,p);
   cv.drawRect(cx+ir*0.66f,base-ir*0.78f,cx+ir*0.78f,base-ir*0.30f,p);
   Path md1=new Path();md1.moveTo(cx-ir*0.82f,base-ir*0.78f);md1.lineTo(cx-ir*0.72f,base-ir*0.98f);
   md1.lineTo(cx-ir*0.62f,base-ir*0.78f);md1.close();cv.drawPath(md1,p);
   Path md2=new Path();md2.moveTo(cx+ir*0.62f,base-ir*0.78f);md2.lineTo(cx+ir*0.72f,base-ir*0.98f);
   md2.lineTo(cx+ir*0.82f,base-ir*0.78f);md2.close();cv.drawPath(md2,p);
   // lit windows
   p.setColor(0xFFE3C878);
   cv.drawRoundRect(cx-ir*0.055f,base-ir*0.24f,cx+ir*0.055f,base-ir*0.04f,ir*0.05f,ir*0.05f,p);
   cv.drawCircle(cx-ir*0.72f,base-ir*0.62f,ir*0.028f,p);
   cv.drawCircle(cx+ir*0.72f,base-ir*0.62f,ir*0.028f,p);
   // Arabic surah name in the middle
   Paint tp=new Paint(Paint.ANTI_ALIAS_FLAG);tp.setColor(th[5]);
   tp.setTextAlign(Paint.Align.CENTER);
   if(ARAB!=null)tp.setTypeface(ARAB);
   tp.setTextSize(Math.max(dp(26),Math.min(dp(40),(int)(ir*0.30f))));
   cv.drawText(s!=null?s.ar:artTitle,cx,cy-ir*0.02f,tp);
   tp.setColor(th[3]);if(SEMIB!=null)tp.setTypeface(SEMIB);tp.setTextSize(Math.max(dp(12),Math.min(dp(14),(int)(ir*0.105f))));
   cv.drawText(s!=null?L("সূরা ","Surah ")+num(s.n)+" • "+num(s.ayahs)+L(" আয়াত"," ayahs"):artSub,cx,cy+ir*0.16f,tp);
   cv.restore();}}
 void pagePlayer(){
  // Whole player on ONE page: no scroll needed. Artwork shrinks to the
  // space left after every control, so nothing is ever cut off.
  float dens=getResources().getDisplayMetrics().density;
  float widthDp=getResources().getDisplayMetrics().widthPixels/dens;
  float heightDp=getResources().getDisplayMetrics().heightPixels/dens;
  boolean compact=heightDp<860;
  int[] th=playerThemeColors();int pAccent=th[3],pCard=th[4],pTx=th[5],pMut=th[6];
  GradientDrawable pbg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{th[0],th[1],th[2]});page.setBackground(pbg);
  page.setPadding(dp(16),dp(6),dp(16),dp(16));
  if(surahs==null){page.addView(tv(L("কুরআন load হচ্ছে…","Loading Quran…"),15,MUT,false));
   loadQuran(()->{if(screen.equals("player"))show("player",false,true);});return;}
  final Surah s=surahs.get(curSurah-1);
  // top bar: back • label • player options
  LinearLayout top=row();
  LinearLayout bk=iconCircle("back",pCard,pAccent,42);bk.setContentDescription(L("পেছনে","Back"));
  bk.setOnClickListener(v->onBackPressed());top.addView(bk);
  TextView lab=tv(L("তিলাওয়াত","Recitation"),13,pAccent,true);lab.setGravity(Gravity.CENTER);
  lab.setLetterSpacing(0.14f);top.addView(lab,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout opt=iconCircle("gear",pCard,pAccent,42);
  opt.setContentDescription(L("Player option","Player options"));
  opt.setOnClickListener(v->playerOptions(s));top.addView(opt);
  page.addView(top);
  // Fill the page length properly (it looked small with empty space at
  // the bottom): artwork takes nearly the full width and every control
  // grows a little on roomy screens. Reserve is the measured height of
  // top bar + title + seek/time + transport + sub row + actions +
  // paddings (~452dp) plus status/nav safety, so the whole player
  // still fits ONE page with no scroll and nothing cut.
  boolean roomy=heightDp>=780;
  int playSize=roomy?92:84;
  int artDp=(int)Math.max(196,Math.min(340,Math.min(widthDp-36,heightDp-(compact?512:490))));
  FrameLayout artWrap=new FrameLayout(this);
  LinearLayout.LayoutParams awlp=new LinearLayout.LayoutParams(dp(artDp),dp(artDp));
  awlp.gravity=Gravity.CENTER_HORIZONTAL;awlp.setMargins(0,dp(roomy?14:compact?6:12),0,dp(4));
  artWrap.setLayoutParams(awlp);
  playerArt=new PlayerArtView(s);playerArt.maxDp=artDp;
  artWrap.addView(playerArt,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout loadPill=audioLoadingPill(pAccent,pCard,pTx);
  FrameLayout.LayoutParams llp=new FrameLayout.LayoutParams(-2,-2);
  llp.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;
  llp.setMargins(dp(12),0,dp(12),dp(16));
  loadPill.setLayoutParams(llp);artWrap.addView(loadPill);
  page.addView(artWrap);
  // sleep timer • title/reciter • favourite
  LinearLayout tr=row();tr.setPadding(0,dp(roomy?10:compact?2:6),0,0);
  LinearLayout slp=iconCircle("clock",sleepMinutes>0?pAccent:pCard,sleepMinutes>0?0xFF1C2A1A:pMut,46);
  slp.setContentDescription(L("Sleep timer","Sleep timer"));
  slp.setOnClickListener(v->pickSleepTimer());tr.addView(slp);
  LinearLayout tc=col();tc.setPadding(dp(8),0,dp(8),0);
  TextView ttl=heading("সূরা "+Data.SURAH_BN[s.n-1],roomy?22:20,pTx);ttl.setGravity(Gravity.CENTER);
  ttl.setMaxLines(2);tc.addView(ttl);
  audioState=tv(reciterName(),13,pMut,false);audioState.setGravity(Gravity.CENTER);
  audioState.setMaxLines(2);tc.addView(audioState);
  TextView meta=tv(s.en+" • "+num(s.ayahs)+L(" আয়াত"," ayahs")+" • "+L("পারা ","Juz ")+num(juzOf(s.n))
   +" • "+(s.type.equals("Meccan")?"মাক্কী":"মাদানী"),12,pMut,false);
  meta.setGravity(Gravity.CENTER);meta.setMaxLines(2);tc.addView(meta);
  tr.addView(tc,new LinearLayout.LayoutParams(0,-2,1));
  boolean fav=P.getBoolean("fav_surah_"+s.n,false);
  LinearLayout fv=iconCircle("heart",fav?pAccent:pCard,fav?0xFF1C2A1A:pMut,46);
  fv.setContentDescription(L("Favourite","Favourite"));
  fv.setOnClickListener(v->{P.edit().putBoolean("fav_surah_"+s.n,!fav).apply();
   toast(!fav?L("Favourite list-এ save হয়েছে ♥","Saved to Favourite list ♥")
             :L("Favourite list থেকে বাদ দেওয়া হয়েছে","Removed from Favourite list"));
   show("player",false,true);});
  tr.addView(fv);
  page.addView(tr);
  // seek bar with current / total time (thumb padding keeps it unclipped)
  audioSeek=new SeekBar(this);audioSeek.setMax(1000);audioSeek.setProgress(0);
  audioSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(pAccent));
  audioSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(pAccent));
  audioSeek.setPadding(dp(12),dp(roomy?16:compact?8:14),dp(12),dp(0));
  audioSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar sb,int pr,boolean user){
    if(user&&player!=null&&audioPrepared)try{int d0=player.getDuration();
     if(d0>0&&audioTimeCur!=null)audioTimeCur.setText(fmtMs((int)((long)d0*pr/1000)));}catch(Exception ignored){}}
   public void onStartTrackingTouch(SeekBar sb){audioSeeking=true;}
   public void onStopTrackingTouch(SeekBar sb){audioSeeking=false;
    if(player!=null&&audioPrepared)try{int d0=player.getDuration();
     if(d0>0)player.seekTo((int)((long)d0*sb.getProgress()/1000));}catch(Exception ignored){}}});
  page.addView(audioSeek);
  LinearLayout trow=row();
  audioTimeCur=tv("০:০০",13,pMut,true);audioTimeCur.setSingleLine(true);trow.addView(audioTimeCur);
  ayahNowTxt=tv("",12,pAccent,true);ayahNowTxt.setGravity(Gravity.CENTER);ayahNowTxt.setSingleLine(true);
  trow.addView(ayahNowTxt,new LinearLayout.LayoutParams(0,-2,1));
  audioTimeDur=tv("০:০০",13,pMut,true);audioTimeDur.setSingleLine(true);trow.addView(audioTimeDur);
  page.addView(trow);
  waveView=null;audioTime=null;
  // transport fits the page width: 48+6+52+6+84+6+52+6+48 = 308dp
  LinearLayout controls=row();controls.setGravity(Gravity.CENTER);controls.setPadding(0,dp(roomy?14:compact?6:12),0,0);
  boolean rep=P.getBoolean("audio_repeat",false);
  LinearLayout rp=iconCircle("repeat",rep?pAccent:pCard,rep?0xFF1C2A1A:pAccent,roomy?52:48);
  rp.setContentDescription("Repeat");
  rp.setOnClickListener(v->{boolean nv=!P.getBoolean("audio_repeat",false);
   P.edit().putBoolean("audio_repeat",nv).apply();
   if(player!=null)try{player.setLooping(nv);}catch(Exception ignored){}
   toast(nv?L("Repeat চালু","Repeat on"):L("Repeat বন্ধ","Repeat off"));show("player",false,true);});
  controls.addView(rp);addGapH(controls,6);
  LinearLayout pv=iconCircle("prev",pCard,pAccent,roomy?56:52);pv.setContentDescription(L("আগের সূরা","Previous surah"));
  pv.setOnClickListener(v->{if(s.n>1)playSurahByNumber(s.n-1,false);
   else toast(L("এটাই প্রথম সূরা","This is the first surah"));});
  controls.addView(pv);addGapH(controls,6);
  Button play=btn(audioPlaying()&&audioSurah==s.n?"❚❚":"▶",true);
  play.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,32);
  play.setPadding(0,0,0,0);play.setMinimumHeight(0);play.setMinimumWidth(0);
  LinearLayout.LayoutParams playLp=new LinearLayout.LayoutParams(dp(playSize),dp(playSize));
  play.setLayoutParams(playLp);
  play.setBackground(round(pAccent,playSize/2,0));play.setElevation(dp(9));
  play.setContentDescription(L("Play / Pause","Play / Pause"));
  audioPlayIcon=play;
  play.setOnClickListener(v->toggleSurahAudio(s));
  controls.addView(play);addGapH(controls,6);
  LinearLayout nx=iconCircle("next",pCard,pAccent,roomy?56:52);nx.setContentDescription(L("পরের সূরা","Next surah"));
  nx.setOnClickListener(v->{if(s.n<114)playSurahByNumber(s.n+1,false);
   else toast(L("এটাই শেষ সূরা","This is the last surah"));});
  controls.addView(nx);addGapH(controls,6);
  boolean sh=P.getBoolean("audio_shuffle",false);
  LinearLayout sf=iconCircle("shuffle",sh?pAccent:pCard,sh?0xFF1C2A1A:pAccent,roomy?52:48);
  sf.setContentDescription("Shuffle");
  sf.setOnClickListener(v->{boolean nv=!P.getBoolean("audio_shuffle",false);
   P.edit().putBoolean("audio_shuffle",nv).apply();
   toast(nv?L("Shuffle চালু","Shuffle on"):L("Shuffle বন্ধ","Shuffle off"));show("player",false,true);});
  controls.addView(sf);
  page.addView(controls);
  // -10s • speed • +10s
  LinearLayout sub=row();sub.setGravity(Gravity.CENTER);sub.setPadding(0,dp(roomy?12:compact?6:10),0,0);
  LinearLayout bk10=iconCircle("rewind",pCard,pAccent,roomy?52:48);
  bk10.setContentDescription(L("১০ সেকেন্ড পিছনে","Back 10 seconds"));
  bk10.setOnClickListener(v->seekAudio(-10000));sub.addView(bk10);
  TextView bkLab=tv(L("১০","10"),12,pMut,true);bkLab.setPadding(dp(4),0,0,0);sub.addView(bkLab);
  float curSp=P.getFloat("audio_speed",1f);
  TextView spChip=chip((curSp==1f?"1.0":String.valueOf(curSp))+"x",true);
  spChip.setSingleLine(true);spChip.setPadding(dp(18),dp(9),dp(18),dp(9));
  spChip.setContentDescription(L("Speed বদলান","Change speed"));
  spChip.setOnClickListener(v->{float[] speeds={0.75f,1f,1.25f,1.5f};float cur=P.getFloat("audio_speed",1f);
   float nv=1f;for(int i=0;i<speeds.length;i++)if(speeds[i]==cur)nv=speeds[(i+1)%speeds.length];
   P.edit().putFloat("audio_speed",nv).apply();
   if(player!=null&&audioPrepared)try{player.setPlaybackParams(player.getPlaybackParams().setSpeed(nv));}catch(Exception e){}
   toast("Speed "+nv+"x");show("player",false,true);});
  LinearLayout.LayoutParams spLp=new LinearLayout.LayoutParams(-2,-2);
  spLp.setMargins(dp(20),0,dp(20),0);spChip.setLayoutParams(spLp);sub.addView(spChip);
  TextView fwLab=tv(L("১০","10"),12,pMut,true);fwLab.setPadding(0,0,dp(4),0);sub.addView(fwLab);
  LinearLayout fw10=iconCircle("forward",pCard,pAccent,roomy?52:48);
  fw10.setContentDescription(L("১০ সেকেন্ড সামনে","Forward 10 seconds"));
  fw10.setOnClickListener(v->seekAudio(10000));sub.addView(fw10);
  page.addView(sub);
  // download • playlist • read surah — labels fully visible
  LinearLayout actions=row();actions.setPadding(0,dp(roomy?14:compact?6:12),0,0);
  actions.addView(playerAction("download","Download",false,pAccent,pCard,pMut,v->downloadSurah(s)),
   new LinearLayout.LayoutParams(0,-2,1));
  actions.addView(playerAction("plus","Add playlist",inAnyPlaylist(s.n),pAccent,pCard,pMut,
   v->addToPlaylistDialog(s.n)),
   new LinearLayout.LayoutParams(0,-2,1));
  actions.addView(playerAction("list",L("সব সূরা","All surahs"),false,pAccent,pCard,pMut,
   v->show("playlist",true)),new LinearLayout.LayoutParams(0,-2,1));
  actions.addView(playerAction("book",L("সূরা পড়ুন","Read surah"),false,pAccent,pCard,pMut,
   v->{curSurah=s.n;show("surah",true);}),new LinearLayout.LayoutParams(0,-2,1));
  page.addView(actions);
  startAudioTicker();
 }
 void pickSleepTimer(){
  String[] items={L("বন্ধ","Off"),num(5)+" "+L("মিনিট","min"),num(10)+" "+L("মিনিট","min"),
   num(15)+" "+L("মিনিট","min"),num(30)+" "+L("মিনিট","min"),num(60)+" "+L("মিনিট","min")};
  int[] mins={0,5,10,15,30,60};
  dlg().setTitle(L("Sleep timer","Sleep timer"))
   .setItems(items,(d,w)->{setSleepTimer(mins[w]);if(screen.equals("player"))show("player",false,true);})
   .setNegativeButton(L("বন্ধ","Close"),null).show();}
 LinearLayout playerAction(String icon,String label,boolean sel,View.OnClickListener cl){
  return playerAction(icon,label,sel,GOLD,CARD2,MUT,cl);}
 LinearLayout playerAction(String icon,String label,boolean sel,int accent,int card,int muted,View.OnClickListener cl){
  LinearLayout l=col();l.setGravity(Gravity.CENTER);l.setPadding(dp(2),dp(6),dp(2),dp(6));
  l.setContentDescription(label);
  LinearLayout ic=iconCircle(icon,sel?accent:card,sel?0xFF1C2A1A:muted,46);
  ic.setLayoutParams(new LinearLayout.LayoutParams(dp(46),dp(46)));
  LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(dp(46),dp(46));
  ilp.gravity=Gravity.CENTER_HORIZONTAL;ic.setLayoutParams(ilp);l.addView(ic);
  TextView t=tv(label,11.5f,sel?accent:muted,sel);t.setGravity(Gravity.CENTER);t.setMaxLines(2);
  t.setPadding(0,dp(4),0,0);l.addView(t);
  l.setOnClickListener(cl);return l;}
 // Equal-width option chip: text always on one line, never squeezed
 // into a tall narrow column when a row is full.
 TextView optChip(String label,boolean sel){
  TextView ch=chip(label,sel);ch.setSingleLine(true);
  ch.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,12.5f);
  ch.setPadding(dp(4),dp(9),dp(4),dp(9));ch.setMinimumHeight(dp(42));
  return ch;}
 void optRow(LinearLayout box,TextView[] chips){
  LinearLayout r=row();
  for(TextView ch:chips)r.addView(ch,new LinearLayout.LayoutParams(0,-2,1));
  box.addView(r);}
 void reopenPlayerOptions(Surah s){
  if(playerOptionsDlg!=null&&playerOptionsDlg.isShowing())playerOptionsDlg.dismiss();
  refreshAudioPage();playerOptions(s);}
 void playerOptions(Surah s){
  LinearLayout box=col();box.setPadding(dp(16),dp(6),dp(16),dp(10));
  // reciter (only verified whole-surah sources) — full-width rows
  box.addView(heading(L("Reciter","Reciter"),16,TX));
  for(String[] rc:RECITERS){
   TextView ch=optChip(rc[1],rc[0].equals(P.getString("reciter","ar.alafasy")));
   ch.setOnClickListener(v->{stopAudio();P.edit().putString("reciter",rc[0]).apply();reopenPlayerOptions(s);});
   LinearLayout r=row();r.addView(ch,new LinearLayout.LayoutParams(0,-2,1));box.addView(r);}
  // speed — 4 equal chips
  box.addView(heading(L("Speed","Speed"),16,TX));
  TextView[] speedChips=new TextView[4];float[] speeds={0.75f,1f,1.25f,1.5f};
  for(int i=0;i<speeds.length;i++){final float sp=speeds[i];
   speedChips[i]=optChip(sp+"x",P.getFloat("audio_speed",1f)==sp);
   speedChips[i].setOnClickListener(v->{P.edit().putFloat("audio_speed",sp).apply();
    if(player!=null&&audioPrepared)try{player.setPlaybackParams(player.getPlaybackParams().setSpeed(sp));}catch(Exception e){}
    reopenPlayerOptions(s);});}
  optRow(box,speedChips);
  LinearLayout anRow=row();
  TextView anChip=optChip(L("পরের সূরা নিজে চলবে","Auto next surah"),P.getBoolean("audio_autonext",true));
  anChip.setOnClickListener(v->{P.edit().putBoolean("audio_autonext",!P.getBoolean("audio_autonext",true)).apply();reopenPlayerOptions(s);});
  anRow.addView(anChip,new LinearLayout.LayoutParams(0,-2,1));box.addView(anRow);
  // volume
  box.addView(heading(L("Volume","Volume"),16,TX));
  LinearLayout volRow=row();volRow.addView(iconCircle("volume",CARD2,ACC,40));
  SeekBar vol=new SeekBar(this);vol.setMax(100);vol.setProgress(P.getInt("audio_volume",100));
  vol.setProgressTintList(android.content.res.ColorStateList.valueOf(ACC));
  vol.setThumbTintList(android.content.res.ColorStateList.valueOf(ACC));
  vol.setPadding(dp(12),dp(8),dp(12),dp(8));
  vol.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar sb,int pr,boolean user){
    P.edit().putInt("audio_volume",pr).apply();applyVolume();}
   public void onStartTrackingTouch(SeekBar sb){}
   public void onStopTrackingTouch(SeekBar sb){}});
  volRow.addView(vol,new LinearLayout.LayoutParams(0,-2,1));box.addView(volRow);
  // equalizer — 4 equal chips, Treble fully visible
  box.addView(heading("Equalizer",16,TX));
  String[] eqs={"Normal","Bass","Voice","Treble"};TextView[] eqChips=new TextView[eqs.length];
  for(int i=0;i<eqs.length;i++){final String eq=eqs[i];
   eqChips[i]=optChip(eq,eq.equals(P.getString("audio_eq","Normal")));
   eqChips[i].setOnClickListener(v->{P.edit().putString("audio_eq",eq).apply();applyEqualizer();reopenPlayerOptions(s);});}
  optRow(box,eqChips);
  // sleep timer — two rows of three, every label fully visible
  box.addView(heading(L("Sleep timer","Sleep timer"),16,TX));
  int[] sleepMins={0,5,10,15,30,60};
  for(int base=0;base<sleepMins.length;base+=3){
   TextView[] rowChips=new TextView[3];
   for(int i=0;i<3;i++){final int mm=sleepMins[base+i];
    rowChips[i]=optChip(mm==0?L("বন্ধ","Off"):num(mm)+" "+L("মিনিট","min"),sleepMinutes==mm);
    rowChips[i].setOnClickListener(v->{setSleepTimer(mm);reopenPlayerOptions(s);});}
   optRow(box,rowChips);}
  // time bookmark row, then font-size row — nothing squeezed
  box.addView(heading(L("সময় bookmark ও লেখার size","Time bookmark & text size"),16,TX));
  int bmMs=P.getInt("audio_bm_"+s.n,0);
  LinearLayout bmRow=row();
  Button bmSave=btn(L("সময় bookmark","Bookmark time"),false);
  bmSave.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,14);
  bmSave.setPadding(dp(8),dp(10),dp(8),dp(10));bmSave.setSingleLine(true);
  bmSave.setOnClickListener(v->{if(player!=null&&audioPrepared&&audioSurah==s.n){
    P.edit().putInt("audio_bm_"+s.n,player.getCurrentPosition()).apply();
    toast(L("সময় bookmark হয়েছে ✓","Time bookmarked ✓"));reopenPlayerOptions(s);}
   else toast(L("আগে তিলাওয়াত চালান","Play the recitation first"));});
  bmRow.addView(bmSave,new LinearLayout.LayoutParams(0,-2,1));
  if(bmMs>0){Button bmGo=btn("▶ "+fmtMs(bmMs),false);
   bmGo.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,14);
   bmGo.setPadding(dp(8),dp(10),dp(8),dp(10));bmGo.setSingleLine(true);
   bmGo.setOnClickListener(v->{if(player!=null&&audioPrepared&&audioSurah==s.n)player.seekTo(bmMs);
    else{P.edit().putInt("audio_resume_"+s.n,bmMs).apply();toggleSurahAudio(s);}});
   bmRow.addView(bmGo,new LinearLayout.LayoutParams(0,-2,0.8f));}
  box.addView(bmRow);
  LinearLayout fontRow=row();
  Button fminus=btn("A-",false),fplus=btn("A+",false);
  for(Button b:new Button[]{fminus,fplus}){
   b.setPadding(dp(8),dp(10),dp(8),dp(10));b.setSingleLine(true);
   fontRow.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
  fminus.setOnClickListener(v->{P.edit().putFloat("quran_font",Math.max(20f,P.getFloat("quran_font",27f)-2)).apply();reopenPlayerOptions(s);});
  fplus.setOnClickListener(v->{P.edit().putFloat("quran_font",Math.min(40f,P.getFloat("quran_font",27f)+2)).apply();reopenPlayerOptions(s);});
  box.addView(fontRow);
  ScrollView sv=new ScrollView(this);sv.setFillViewport(true);sv.addView(box);
  playerOptionsDlg=dlg().setTitle(L("Player option","Player options")).setView(sv)
   .setNegativeButton(L("বন্ধ","Close"),null).show();
  // Wide enough that every chip row fits; capped on large screens.
  if(playerOptionsDlg.getWindow()!=null){
   int w=Math.min(getResources().getDisplayMetrics().widthPixels-dp(24),dp(440));
   playerOptionsDlg.getWindow().setLayout(w,-2);}}
 String fmtMs(int ms){int sec=Math.max(0,ms/1000);int h=sec/3600,m=(sec%3600)/60,ss=sec%60;
  return h>0?num(h)+":"+(en()?(m<10?"0":"")+m:Prayer.bn2(m))+":"+(en()?(ss<10?"0":"")+ss:Prayer.bn2(ss))
   :num(m)+":"+(en()?(ss<10?"0":"")+ss:Prayer.bn2(ss));}
 boolean audioPlaying(){try{return player!=null&&audioPrepared&&player.isPlaying();}catch(Exception e){return false;}}
 void seekAudio(int delta){if(player!=null&&audioPrepared)try{
  int d=player.getDuration();player.seekTo(Math.max(0,Math.min(d,player.getCurrentPosition()+delta)));
  updateMediaSession();}catch(Exception ignored){}}
 void toggleSurahAudio(Surah s){
  if(player!=null&&audioSurah!=s.n)stopAudio();
  if(player!=null&&!audioPrepared){toast("Audio load হচ্ছে…");return;}
  if(player!=null&&audioPrepared){
   try{
    if(player.isPlaying()){player.pause();setAudioUi("▶  Play","Pause করা আছে");}
    else{player.start();setAudioUi("❚❚  Pause","তিলাওয়াত চলছে…");}
    updateMediaSession();showAudioNotification();
   }catch(Exception e){stopAudio();
    setAudioUi("▶  Play",L("Audio চলেনি — আবার Play চাপুন","Audio failed — tap Play to retry"));}
   return;}
  String rec=P.getString("reciter","ar.alafasy");
  if(!rec.equals("ar.alafasy")&&!rec.equals("ar.abdulbasitmurattal"))rec="ar.alafasy";
  audioSurah=s.n;seerahAudioIdx=-1;pushRecent(s.n);
  File cache=downloadFile(rec,s.n);
  if(cache.exists()&&cache.length()>10000)playUrl(cache.getAbsolutePath(),"সূরা "+Data.SURAH_BN[s.n-1]);
  else playUrl("https://cdn.islamic.network/quran/audio-surah/128/"+rec+"/"+s.n+".mp3","সূরা "+Data.SURAH_BN[s.n-1]);
 }
 // Small, clear loading pill: spinner + words (+ buffer %), so the
 // user can tell at once that Play was accepted and audio is coming.
 // It is driven by audioLoadingWanted, not by player!=null — the old
 // check ran before the MediaPlayer existed, so nothing ever showed
 // at the moment of the tap.
 LinearLayout audioLoadingPill(int accent,int bg,int textColor){
  LinearLayout box=row();box.setGravity(Gravity.CENTER);
  box.setPadding(dp(13),dp(7),dp(14),dp(7));
  box.setBackground(round(bg,999,accent));box.setElevation(dp(7));
  box.setContentDescription(L("তিলাওয়াত load হচ্ছে","Recitation loading"));
  audioLoading=new ProgressBar(this);audioLoading.setIndeterminate(true);
  audioLoading.setIndeterminateTintList(
   android.content.res.ColorStateList.valueOf(accent));
  box.addView(audioLoading,new LinearLayout.LayoutParams(dp(18),dp(18)));
  audioLoadingTxt=tv("",12.5f,textColor,true);
  audioLoadingTxt.setSingleLine(true);
  audioLoadingTxt.setPadding(dp(8),0,0,0);box.addView(audioLoadingTxt);
  audioLoadingBox=box;syncAudioLoading();return box;}
 void syncAudioLoading(){
  boolean show=audioLoadingWanted&&!audioPrepared;
  audioLoadingTxt.setText(
   (seerahAudioIdx>=0?L("Lecture load হচ্ছে…","Loading lecture…"):L("তিলাওয়াত load হচ্ছে…","Loading recitation…"))
   +(audioBufferPct>=0?"  "+num(audioBufferPct)+"%":""));
  if(audioLoadingBox==null)return;
  if(show&&audioLoadingBox.getVisibility()!=View.VISIBLE){
   audioLoadingBox.setVisibility(View.VISIBLE);
   audioLoadingBox.setAlpha(0f);
   audioLoadingBox.setScaleX(0.92f);audioLoadingBox.setScaleY(0.92f);
   audioLoadingBox.animate().alpha(1f).scaleX(1f).scaleY(1f)
    .setDuration(180).start();
   audioLoadingBox.announceForAccessibility(
    L("তিলাওয়াত load হচ্ছে","Recitation loading"));}
  else if(!show)audioLoadingBox.setVisibility(View.GONE);}
 void setAudioUi(String btn,String state){
  if(audioPlayIcon instanceof Button)((Button)audioPlayIcon).setText(
   btn.contains("Pause")||btn.equals("❚❚")?"❚❚"
   :btn.contains("Load")||btn.contains("…")?"…":"▶");
  syncAudioLoading();
  if(audioState!=null&&state!=null&&!state.isEmpty())audioState.setText(state);}
 void startAudioTicker(){
  if(audioTicker!=null)H.removeCallbacks(audioTicker);
  audioTicker=new Runnable(){public void run(){
   if(player!=null&&audioPrepared)try{
    int d=player.getDuration(),pos=player.getCurrentPosition();
    if(d>0){float frac=pos/(float)d;
     if(audioSeek!=null&&!audioSeeking)audioSeek.setProgress((int)(frac*1000));
     if(waveView!=null){waveView.frac=frac;waveView.invalidate();}
     if(audioTime!=null)audioTime.setText(fmtMs(pos)+" / "+fmtMs(d)+"  •  −"+fmtMs(d-pos));
     if(audioTimeCur!=null)audioTimeCur.setText(fmtMs(pos));
     if(audioTimeDur!=null)audioTimeDur.setText(fmtMs(d));
     if(miniTimeTxt!=null)miniTimeTxt.setText(fmtMs(pos)+" / "+fmtMs(d));
     if(miniProgress!=null)miniProgress.setProgress((int)(frac*1000));
     if(playerArt!=null){playerArt.frac=frac;playerArt.playing=audioPlaying();playerArt.invalidate();}
     if(ayahNowTxt!=null&&audioSurah>0&&surahs!=null){
      int ay=Math.max(1,Math.min(surahs.get(audioSurah-1).ayahs,
       (int)(frac*surahs.get(audioSurah-1).ayahs)+1));
      ayahNowTxt.setText(L("আনুমানিক আয়াত ","Approx. ayah ")+num(ay)
       +" / "+num(surahs.get(audioSurah-1).ayahs));}
     if(pos/5000!=(pos-500)/5000){
      if(audioSurah>0&&pos>3000&&P.getBoolean("audio_resume_enabled",true))
       P.edit().putInt("audio_pos_"+audioSurah,pos).apply();
      if(seerahAudioIdx>=0&&pos>3000&&P.getBoolean("audio_resume_enabled",true))
       P.edit().putInt("seerah_pos_"+seerahAudioIdx,pos).apply();
      updateMediaSession();}
    }}catch(Exception ignored){}
   if(player!=null)H.postDelayed(this,500);}};
  H.post(audioTicker);}
 // ---------- professional player helpers ----------
 class WaveView extends View{int seed;float frac=0;final float[] amps=new float[48];
  final Paint wp=new Paint(Paint.ANTI_ALIAS_FLAG);
  WaveView(int seed){super(MainActivity.this);this.seed=seed;wp.setStrokeCap(Paint.Cap.ROUND);
   java.util.Random rnd=new java.util.Random(seed*7919L);
   for(int i=0;i<48;i++)amps[i]=Math.min(1f,0.25f+0.75f*Math.abs((float)Math.sin(i*0.55+seed)*0.6f+rnd.nextFloat()*0.4f));}
  protected void onDraw(Canvas cv){Paint p=wp;
   int bars=48;float w=getWidth(),h=getHeight(),bw=w/bars;
   for(int i=0;i<bars;i++){float bh=amps[i]*h*0.92f;float x=bw*i+bw/2;
    p.setColor(i/(float)bars<=frac?GOLD:(dark?0xFF2A5B44:0xFFCBDCC4));
    p.setStrokeWidth(Math.max(3f,bw*0.45f));
    cv.drawLine(x,(h-bh)/2,x,(h+bh)/2,p);}}}
 String miniTimeText(){
  try{if(player!=null&&audioPrepared){int d=player.getDuration();
   if(d>0)return fmtMs(player.getCurrentPosition())+" / "+fmtMs(d);}}catch(Exception ignored){}
  return audioPlaying()?L("চলছে…","Playing…"):L("Pause করা আছে","Paused");}
 View miniPlayer(String scr){
  if(player==null||scr.equals("surah")||scr.equals("player")||scr.equals("seerahplayer"))return null;
  // v8.4: previous + next ALWAYS visible (wrap at the ends, never a
  // dead button), current/total time in gold under the title, and a
  // thin progress line — compact buttons so the title/time never cut.
  LinearLayout outer=col();
  outer.setBackground(round(dark?0xFF0B3527:0xFFE9EFE0,22,GOLD));
  outer.setElevation(dp(6));outer.setPadding(dp(10),dp(6),dp(6),dp(6));
  LinearLayout.LayoutParams olp=new LinearLayout.LayoutParams(-1,-2);
  olp.setMargins(dp(14),dp(4),dp(14),dp(4));outer.setLayoutParams(olp);
  LinearLayout m=row();
  boolean loading=audioLoadingWanted&&!audioPrepared;
  if(loading){ProgressBar sp=new ProgressBar(this);sp.setIndeterminate(true);
   sp.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(GOLD));
   LinearLayout.LayoutParams splp=new LinearLayout.LayoutParams(dp(18),dp(18));
   splp.setMargins(0,0,dp(8),0);sp.setLayoutParams(splp);m.addView(sp);}
  LinearLayout t=col();
  TextView miniTitle=tv(audioLabel.isEmpty()?L("তিলাওয়াত","Recitation"):audioLabel,14,TX,true);
  miniTitle.setMaxLines(1);miniTitle.setSingleLine(true);
  miniTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
  miniTitle.setIncludeFontPadding(false);t.addView(miniTitle);
  miniTimeTxt=tv(loading?(seerahAudioIdx>=0?L("Lecture load হচ্ছে…","Loading lecture…"):L("তিলাওয়াত load হচ্ছে…","Loading recitation…"))
    +(audioBufferPct>=0?"  "+num(audioBufferPct)+"%":"")
   :miniTimeText(),12.5f,GOLD,true);
  miniTimeTxt.setSingleLine(true);miniTimeTxt.setIncludeFontPadding(false);
  t.addView(miniTimeTxt);
  m.addView(t,new LinearLayout.LayoutParams(0,-2,1));
  Button pv=btn("⏮",false);
  pv.setLayoutParams(new LinearLayout.LayoutParams(dp(42),dp(46)));
  pv.setContentDescription(seerahAudioIdx>=0?L("আগের lecture","Previous lecture"):L("আগের সূরা","Previous surah"));
  pv.setOnClickListener(v->{if(seerahAudioIdx>=0)
     playSeerahByIndex(seerahAudioIdx>0?seerahAudioIdx-1:Seerah.AUDIO.length-1);
    else if(audioSurah>0)playSurahByNumber(audioSurah>1?audioSurah-1:114,audioFromPlaylist);});
  m.addView(pv);
  Button pp=btn(loading?"…":audioPlaying()?"❚❚":"▶",true);
  pp.setLayoutParams(new LinearLayout.LayoutParams(dp(50),dp(46)));
  pp.setOnClickListener(v->{toggleCurrentAudio();show(screen,false,true);});
  m.addView(pp);
  Button nx=btn("⏭",false);
  nx.setLayoutParams(new LinearLayout.LayoutParams(dp(42),dp(46)));
  nx.setContentDescription(seerahAudioIdx>=0?L("পরের lecture","Next lecture"):L("পরের সূরা","Next surah"));
  nx.setOnClickListener(v->{if(seerahAudioIdx>=0)
     playSeerahByIndex(seerahAudioIdx<Seerah.AUDIO.length-1?seerahAudioIdx+1:0);
    else if(audioSurah>0)playSurahByNumber(audioSurah<114?audioSurah+1:1,audioFromPlaylist);});
  m.addView(nx);
  Button close=btn("✕",false);close.setLayoutParams(new LinearLayout.LayoutParams(dp(38),dp(46)));
  close.setOnClickListener(v->{stopAudio();show(screen,false,true);});
  m.addView(close);
  View.OnClickListener openFull=v->{if(seerahAudioIdx>=0)openSeerahPlayer(seerahAudioIdx);else if(audioSurah>0)openPlayer(audioSurah,audioFromPlaylist);};
  clickTree(t,openFull);m.setOnClickListener(openFull);
  outer.addView(m);
  miniProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  miniProgress.setMax(1000);
  miniProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
  miniProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(LINE));
  try{if(player!=null&&audioPrepared&&player.getDuration()>0)
   miniProgress.setProgress((int)(1000L*player.getCurrentPosition()/player.getDuration()));}catch(Exception ignored){}
  LinearLayout.LayoutParams mplp=new LinearLayout.LayoutParams(-1,dp(4));
  mplp.setMargins(dp(2),dp(4),dp(4),0);miniProgress.setLayoutParams(mplp);
  outer.addView(miniProgress);
  return outer;}
 void toggleCurrentAudio(){
  if(player!=null&&!audioPrepared){stopAudio();
   if(screen.equals("player")||screen.equals("surah")||screen.equals("seerahplayer"))show(screen,false,true);return;}
  if(player==null||!audioPrepared)return;
  try{if(player.isPlaying()){player.pause();setAudioUi("▶","Pause করা আছে");}
   else{player.start();setAudioUi("❚❚","তিলাওয়াত চলছে…");}
   updateMediaSession();showAudioNotification();}catch(Exception e){stopAudio();}}
 void playSurahByNumber(int n,boolean fromPlaylist){
  if(n<1||n>114||surahs==null)return;
  audioFromPlaylist=fromPlaylist;curSurah=n;
  if(screen.equals("surah")||screen.equals("player"))show(screen,false,true);
  toggleSurahAudio(surahs.get(n-1));
  if(!screen.equals("surah")&&!screen.equals("player"))show(screen,false,true);}
 void applyVolume(){if(player!=null)try{float v=P.getInt("audio_volume",100)/100f;
  player.setVolume(v,v);}catch(Exception ignored){}}
 void applyEqualizer(){
  try{if(equalizer!=null){equalizer.release();equalizer=null;}
   if(player==null)return;
   equalizer=new android.media.audiofx.Equalizer(0,player.getAudioSessionId());
   equalizer.setEnabled(true);
   String preset=P.getString("audio_eq","Normal");
   short bands=equalizer.getNumberOfBands();
   short[] range=equalizer.getBandLevelRange();
   for(short i=0;i<bands;i++){short level=0;
    float pos=bands<=1?0.5f:i/(float)(bands-1);
    if(preset.equals("Bass"))level=(short)((1-pos)*range[1]*0.7f);
    else if(preset.equals("Treble"))level=(short)(pos*range[1]*0.7f);
    else if(preset.equals("Voice"))level=(short)((pos>0.25f&&pos<0.75f)?range[1]*0.55f:range[0]*0.3f);
    equalizer.setBandLevel(i,level);}
  }catch(Exception e){equalizer=null;}}
 void setSleepTimer(int minutes){
  sleepMinutes=minutes;
  if(sleepRunnable!=null)H.removeCallbacks(sleepRunnable);
  if(minutes<=0){toast(L("Sleep timer বন্ধ","Sleep timer off"));return;}
  sleepRunnable=()->{sleepMinutes=0;
   if(player!=null&&audioPrepared&&player.isPlaying())try{player.pause();
    setAudioUi("▶",L("Sleep timer-এ Pause হয়েছে","Paused by sleep timer"));
    updateMediaSession();showAudioNotification();}catch(Exception ignored){}
   toast(L("Sleep timer: তিলাওয়াত Pause হয়েছে","Sleep timer: paused"));};
  H.postDelayed(sleepRunnable,minutes*60000L);
  toast(L("Sleep timer: ","Sleep timer: ")+num(minutes)+L(" মিনিট"," min"));}
 void ensureMediaSession(){
  try{
   if(mediaSession==null){
    mediaSession=new android.media.session.MediaSession(this,"MyRamadanAudio");
    mediaSession.setCallback(new android.media.session.MediaSession.Callback(){
     public void onPlay(){if(player!=null&&audioPrepared&&!player.isPlaying()){
       player.start();setAudioUi("❚❚",audioArtist()+" • "+L("চলছে…","Playing…"));
       updateMediaSession();showAudioNotification();}}
     public void onPause(){if(player!=null&&audioPrepared&&player.isPlaying()){
       player.pause();setAudioUi("▶",L("Pause করা আছে","Paused"));
       updateMediaSession();showAudioNotification();}}
     public void onStop(){stopAudio();if(screen.equals("player")||screen.equals("surah")||screen.equals("seerahplayer"))show(screen,false,true);}
     public void onSkipToNext(){
      if(seerahAudioIdx>=0&&seerahAudioIdx<Seerah.AUDIO.length-1)playSeerahByIndex(seerahAudioIdx+1);
      else if(audioSurah>0&&audioSurah<114)playSurahByNumber(audioSurah+1,audioFromPlaylist);}
     public void onSkipToPrevious(){
      if(player!=null&&audioPrepared&&player.getCurrentPosition()>3000){player.seekTo(0);updateMediaSession();}
      else if(seerahAudioIdx>0)playSeerahByIndex(seerahAudioIdx-1);
      else if(audioSurah>1)playSurahByNumber(audioSurah-1,audioFromPlaylist);}
     public void onFastForward(){seekAudio(10000);}
     public void onRewind(){seekAudio(-10000);}
     public void onSeekTo(long pos){if(player!=null&&audioPrepared){
       player.seekTo((int)Math.max(0,Math.min(player.getDuration(),pos)));updateMediaSession();}}});}
   // stopAudio() deactivates the session; always reactivate or Android
   // hides the notification media controls / seek bar.
   mediaSession.setActive(true);
  }catch(Exception e){mediaSession=null;}}
 static Bitmap artBitmapCache=null; static String artBitmapKey="";
 Bitmap playerArtworkBitmap(){
  String key=playerThemeId();
  if(artBitmapCache!=null&&key.equals(artBitmapKey))return artBitmapCache;
  int[] th=playerThemeColors();int sz=512;
  Bitmap bm=Bitmap.createBitmap(sz,sz,Bitmap.Config.ARGB_8888);
  Canvas cv=new Canvas(bm);Paint pt=new Paint(Paint.ANTI_ALIAS_FLAG);
  pt.setShader(new LinearGradient(0,0,sz,sz,new int[]{th[0],th[1],th[2]},null,Shader.TileMode.CLAMP));
  cv.drawRect(0,0,sz,sz,pt);pt.setShader(null);
  pt.setColor(th[3]);
  Path cres=new Path();cres.addCircle(sz*0.46f,sz*0.44f,sz*0.24f,Path.Direction.CW);
  Path cut=new Path();cut.addCircle(sz*0.58f,sz*0.36f,sz*0.20f,Path.Direction.CW);
  cres.op(cut,Path.Op.DIFFERENCE);cv.drawPath(cres,pt);
  Path star=new Path();
  for(int i=0;i<10;i++){float rr=i%2==0?sz*0.075f:sz*0.032f;double a=-Math.PI/2+i*Math.PI/5;
   float x=sz*0.72f+(float)(rr*Math.cos(a)),y=sz*0.26f+(float)(rr*Math.sin(a));
   if(i==0)star.moveTo(x,y);else star.lineTo(x,y);}
  star.close();cv.drawPath(star,pt);
  pt.setColor((th[2]&0x00FFFFFF)|0xCC000000);
  cv.drawRect(0,sz*0.78f,sz,sz,pt);
  Path dome=new Path();dome.moveTo(sz*0.30f,sz*0.78f);
  dome.cubicTo(sz*0.30f,sz*0.58f,sz*0.42f,sz*0.54f,sz*0.50f,sz*0.44f);
  dome.cubicTo(sz*0.58f,sz*0.54f,sz*0.70f,sz*0.58f,sz*0.70f,sz*0.78f);
  dome.close();cv.drawPath(dome,pt);
  artBitmapCache=bm;artBitmapKey=key;return bm;}
 void updateMediaSession(){
  ensureMediaSession();if(mediaSession==null)return;
  try{android.media.MediaMetadata.Builder mb=new android.media.MediaMetadata.Builder()
    .putString(android.media.MediaMetadata.METADATA_KEY_TITLE,
      audioLabel.isEmpty()?L("তিলাওয়াত","Recitation"):audioLabel)
    .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST,audioArtist())
    .putString(android.media.MediaMetadata.METADATA_KEY_ALBUM,"My Ramadan")
    .putBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART,playerArtworkBitmap())
    .putBitmap(android.media.MediaMetadata.METADATA_KEY_ART,playerArtworkBitmap());
   if(player!=null&&audioPrepared)mb.putLong(android.media.MediaMetadata.METADATA_KEY_DURATION,player.getDuration());
   mediaSession.setMetadata(mb.build());
   long actions=android.media.session.PlaybackState.ACTION_PLAY
    |android.media.session.PlaybackState.ACTION_PAUSE
    |android.media.session.PlaybackState.ACTION_PLAY_PAUSE
    |android.media.session.PlaybackState.ACTION_STOP
    |android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT
    |android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS
    |android.media.session.PlaybackState.ACTION_FAST_FORWARD
    |android.media.session.PlaybackState.ACTION_REWIND
    |android.media.session.PlaybackState.ACTION_SEEK_TO;
   int state=player==null?android.media.session.PlaybackState.STATE_STOPPED
     :!audioPrepared?android.media.session.PlaybackState.STATE_BUFFERING
     :audioPlaying()?android.media.session.PlaybackState.STATE_PLAYING
     :android.media.session.PlaybackState.STATE_PAUSED;
   mediaSession.setPlaybackState(new android.media.session.PlaybackState.Builder()
    .setActions(actions)
    .setState(state,player!=null&&audioPrepared?player.getCurrentPosition():0,
      audioPlaying()?P.getFloat("audio_speed",1f):0f).build());
  }catch(Exception ignored){}}
 // ---------- AUDIO ----------
 static boolean audioHostWarmed=false;
 void warmAudioHost(){if(audioHostWarmed)return;audioHostWarmed=true;
  // Resolve the audio CDN ahead of the tap so Play starts buffering
  // immediately instead of waiting on DNS first.
  new Thread(()->{try{java.net.InetAddress.getAllByName("cdn.islamic.network");}
   catch(Exception e){audioHostWarmed=false;}}).start();}
 void playUrl(String url,String label){
  int keepSurah=audioSurah;boolean keepPl=audioFromPlaylist;int keepSeerah=seerahAudioIdx;
  stopAudio();audioSurah=keepSurah;audioFromPlaylist=keepPl;seerahAudioIdx=keepSeerah;
  audioLabel=label;audioPrepared=false;
  audioLoadingWanted=true;audioBufferPct=-1;
  setAudioUi("…  Load হচ্ছে",L("Online audio load হচ্ছে…","Loading online audio…"));
  try{
   audioMgr=(AudioManager)getSystemService(AUDIO_SERVICE);
   if(Build.VERSION.SDK_INT>=26){focusReq=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
     .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
      .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
     .setOnAudioFocusChangeListener(fc->{if(player!=null&&audioPrepared)try{
       if(fc==AudioManager.AUDIOFOCUS_LOSS||fc==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT){
        if(player.isPlaying()){player.pause();setAudioUi("▶  Play",L("Pause করা আছে","Paused"));}}
       else if(fc==AudioManager.AUDIOFOCUS_GAIN&&!player.isPlaying()){player.start();setAudioUi("❚❚  Pause",L("তিলাওয়াত চলছে…","Playing…"));}}catch(Exception ignored){}}).build();
    audioMgr.requestAudioFocus(focusReq);}
   player=new MediaPlayer();player.setAudioAttributes(new AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
   player.setWakeMode(getApplicationContext(),PowerManager.PARTIAL_WAKE_LOCK);
   java.util.Map<String,String> hdrs=new java.util.HashMap<>();
   hdrs.put("User-Agent","MyRamadan/"+VERSION+" (Android)");
   player.setDataSource(getApplicationContext(),Uri.parse(url),hdrs);
   player.setOnBufferingUpdateListener((mp,pct)->{if(!audioPrepared){
    audioBufferPct=Math.max(0,Math.min(100,pct));
    setAudioUi("…  "+num(audioBufferPct)+"%",L("Buffer হচ্ছে…","Buffering…"));}});
   player.setOnPreparedListener(mp->{if(player!=mp)return;
    audioPrepared=true;audioLoadingWanted=false;audioBufferPct=-1;
    try{mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(P.getFloat("audio_speed",1f)));}catch(Exception e){}
    applyVolume();applyEqualizer();
    // resume last position / time bookmark
    if(seerahAudioIdx>=0)try{int resume=P.getInt("seerah_resume_"+seerahAudioIdx,0);
     if(resume<=0&&P.getBoolean("audio_resume_enabled",true))
      resume=P.getInt("seerah_pos_"+seerahAudioIdx,0);
     if(!P.getBoolean("audio_resume_enabled",true))
      P.edit().remove("seerah_pos_"+seerahAudioIdx).apply();
     P.edit().remove("seerah_resume_"+seerahAudioIdx).apply();
     int d0=mp.getDuration();
     if(resume>5000&&d0>0&&resume<d0-10000){mp.seekTo(resume);
      toast(L("আগের জায়গা থেকে চলছে: ","Resuming from ")+fmtMs(resume));}}catch(Exception ignored){}
    if(audioSurah>0)try{int resume=P.getInt("audio_resume_"+audioSurah,0);
     // explicit time-bookmark jump always works; automatic resume
     // only when the user kept it on in Settings
     if(resume<=0&&P.getBoolean("audio_resume_enabled",true))
      resume=P.getInt("audio_pos_"+audioSurah,0);
     if(!P.getBoolean("audio_resume_enabled",true))
      P.edit().remove("audio_pos_"+audioSurah).apply();
     P.edit().remove("audio_resume_"+audioSurah).apply();
     int d0=mp.getDuration();
     if(resume>5000&&d0>0&&resume<d0-10000){mp.seekTo(resume);
      toast(L("আগের জায়গা থেকে চলছে: ","Resuming from ")+fmtMs(resume));}}catch(Exception ignored){}
    try{mp.setLooping(P.getBoolean("audio_repeat",false));mp.start();}
    catch(Exception e){audioPrepared=false;try{mp.release();}catch(Exception ex){}
     if(player==mp)player=null;cancelAudioNotification();
     setAudioUi("▶  Play",L("Audio চলেনি — আবার Play চাপুন","Audio failed — tap Play to retry"));
     toast(L("Audio চলেনি — আবার Play চাপুন","Audio failed — tap Play again"));return;}
    setAudioUi("❚❚",reciterName()+" • "+L("তিলাওয়াত চলছে…","Playing…"));
    startAudioTicker();updateMediaSession();showAudioNotification();});
   player.setOnCompletionListener(mp->{
    if(!audioQueue.isEmpty()){String nx=audioQueue.remove(0);int keep=duaAudioIdx;
     java.util.List<String> rest=new ArrayList<>(audioQueue);
     playUrl(nx,audioLabel);duaAudioIdx=keep;audioQueue.clear();audioQueue.addAll(rest);return;}
    duaAudioIdx=-1;
    if(seerahAudioIdx>=0){int done=seerahAudioIdx;
     P.edit().remove("seerah_pos_"+done).apply();
     if(P.getBoolean("audio_shuffle",false)){
      int nx=done;while(Seerah.AUDIO.length>1&&nx==done)nx=new java.util.Random().nextInt(Seerah.AUDIO.length);
      playSeerahByIndex(nx);return;}
     if(P.getBoolean("seerah_autonext",true)&&done<Seerah.AUDIO.length-1){
      playSeerahByIndex(done+1);return;}
     setAudioUi("▶",L("Lecture শেষ","Lecture finished"));
     if(audioSeek!=null)audioSeek.setProgress(1000);
     updateMediaSession();cancelAudioNotification();
     if(screen.equals("seerahplayer"))show("seerahplayer",false,true);
     return;}
    if(audioSurah>0)P.edit().remove("audio_pos_"+audioSurah).apply();
    // shuffle / playlist / auto-next
    if(audioSurah>0&&surahs!=null){
     if(P.getBoolean("audio_shuffle",false)){
      int nx=1+new java.util.Random().nextInt(114);
      playSurahByNumber(nx,audioFromPlaylist);return;}
     if(audioFromPlaylist){java.util.List<Integer> pl=activePlaylistList();
      int idx=pl.indexOf(audioSurah);
      if(idx>=0&&idx+1<pl.size()){playSurahByNumber(pl.get(idx+1),true);return;}}
     if(P.getBoolean("audio_autonext",true)&&audioSurah<114){
      playSurahByNumber(audioSurah+1,false);return;}}
    setAudioUi("▶",L("তিলাওয়াত শেষ","Finished"));
    if(audioSeek!=null)audioSeek.setProgress(1000);
    updateMediaSession();cancelAudioNotification();});
   player.setOnErrorListener((mp,w,e)->{audioPrepared=false;
    audioLoadingWanted=false;audioBufferPct=-1;
    try{mp.release();}catch(Exception ex){}if(player==mp)player=null;
    setAudioUi("▶  Play",L("Audio চলেনি — আবার Play চাপুন","Audio failed — tap Play to retry"));
    toast(L("Audio চলেনি — internet check করে আবার Play চাপুন","Audio failed — check internet and tap Play again"));
    cancelAudioNotification();return true;});
   final MediaPlayer loading=player;
   updateMediaSession();showAudioNotification();
   player.prepareAsync();
   H.postDelayed(()->{if(player==loading&&!audioPrepared){
     setAudioUi("…  Load হচ্ছে",L("ধীর internet — অপেক্ষা করুন বা আবার চেষ্টা করুন","Slow internet — wait or retry"));}},20000);
   H.postDelayed(()->{if(player==loading&&!audioPrepared){
     stopAudio();
     setAudioUi("▶  Play",L("Audio load হয়নি — আবার Play চাপুন","Audio did not load — tap Play to retry"));
     toast(L("Audio load হয়নি — internet check করে আবার Play চাপুন","Audio did not load — check internet and tap Play again"));}},60000);
  }catch(Exception e){if(player!=null){try{player.release();}catch(Exception ex){}player=null;}
   audioLoadingWanted=false;audioBufferPct=-1;
   setAudioUi("▶  Play",L("Audio চলেনি — আবার Play চাপুন","Audio failed — tap Play to retry"));
   toast(L("Audio চলেনি — internet check করুন","Audio failed — check internet"));}
 }
 void showAudioNotification(){try{
   if(player==null)return;
   NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
   if(Build.VERSION.SDK_INT>=26){
    NotificationChannel ch=new NotificationChannel("audio","তিলাওয়াত",NotificationManager.IMPORTANCE_LOW);
    ch.setDescription(L("সূরার তিলাওয়াত control","Surah recitation controls"));
    ch.setShowBadge(false);ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
    nm.createNotificationChannel(ch);}
   Intent open=new Intent(this,MainActivity.class);
   open.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   if(audioSurah>0)open.putExtra("open_player_surah",audioSurah);
   if(seerahAudioIdx>=0)open.putExtra("open_seerah_audio",seerahAudioIdx);
   PendingIntent pi=PendingIntent.getActivity(this,71,open,
    PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   java.util.function.Function<String,PendingIntent> act=(a)->{
    Intent i=new Intent(this,AlarmReceiver.class);i.setAction(a);
    return PendingIntent.getBroadcast(this,a.hashCode(),i,
     PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);};
   boolean playing=audioPlaying();
   String stateTxt=!audioPrepared?L("Load হচ্ছে…","Loading…")
     :playing?(seerahAudioIdx>=0?L("Lecture চলছে","Playing"):L("তিলাওয়াত চলছে","Playing")):L("Pause করা আছে","Paused");
   Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"audio"):new Notification.Builder(this);
   b.setSmallIcon(android.R.drawable.ic_media_play)
    .setLargeIcon(playerArtworkBitmap())
    .setContentTitle(audioLabel.isEmpty()?L("তিলাওয়াত","Recitation"):audioLabel)
    .setContentText(audioArtist()+" • "+stateTxt)
    .setSubText("My Ramadan")
    .setContentIntent(pi)
    .setDeleteIntent(act.apply("com.mashrafe.myramadan.STOP_AUDIO"))
    .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
    .setCategory(Notification.CATEGORY_TRANSPORT)
    .setColor(playerThemeColors()[3])
    .setVisibility(Notification.VISIBILITY_PUBLIC)
    .addAction(new Notification.Action.Builder(
      android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.ic_media_previous),
      seerahAudioIdx>=0?L("আগের lecture","Previous"):L("আগের সূরা","Previous"),act.apply("com.mashrafe.myramadan.PREV_AUDIO")).build())
    .addAction(new Notification.Action.Builder(
      android.graphics.drawable.Icon.createWithResource(this,
        playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play),
      playing?"Pause":"Play",act.apply("com.mashrafe.myramadan.PAUSE_AUDIO")).build())
    .addAction(new Notification.Action.Builder(
      android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.ic_media_next),
      seerahAudioIdx>=0?L("পরের lecture","Next"):L("পরের সূরা","Next"),act.apply("com.mashrafe.myramadan.NEXT_AUDIO")).build())
    .addAction(new Notification.Action.Builder(
      android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.ic_menu_close_clear_cancel),
      L("বন্ধ","Stop"),act.apply("com.mashrafe.myramadan.STOP_AUDIO")).build());
   ensureMediaSession();updateMediaSession();
   if(mediaSession!=null)b.setStyle(new Notification.MediaStyle()
    .setMediaSession(mediaSession.getSessionToken()).setShowActionsInCompactView(0,1,2));
   nm.notify(7101,b.build());}catch(Exception e){}}
 void cancelAudioNotification(){try{((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(7101);}catch(Exception e){}}
 public static MainActivity instance;
 void stopAudio(){cancelAudioNotification();
  if(equalizer!=null){try{equalizer.release();}catch(Exception e){}equalizer=null;}
  if(audioMgr!=null&&focusReq!=null&&Build.VERSION.SDK_INT>=26)try{audioMgr.abandonAudioFocusRequest(focusReq);}catch(Exception e){}
  if(audioTicker!=null)H.removeCallbacks(audioTicker);
  if(player!=null){try{player.stop();}catch(Exception e){}
   try{player.release();}catch(Exception e){}player=null;}
  audioPrepared=false;duaAudioIdx=-1;audioQueue.clear();audioSurah=0;audioFromPlaylist=false;seerahAudioIdx=-1;
  audioLoadingWanted=false;audioBufferPct=-1;syncAudioLoading();
  if(mediaSession!=null)try{mediaSession.setActive(false);}catch(Exception ignored){}}
 File downloadDir(){File d=new File(getFilesDir(),"downloads");if(!d.exists())d.mkdirs();return d;}
 File downloadFile(String rec,int n){
  File f=new File(downloadDir(),"surah_"+rec+"_"+n+".mp3");
  if(!f.exists()){File old=new File(getCacheDir(),"surah_"+rec+"_"+n+".mp3");
   if(old.exists()&&old.length()>10000){try{
     InputStream is=new FileInputStream(old);FileOutputStream os=new FileOutputStream(f);
     byte[] buf=new byte[16384];int r;while((r=is.read(buf))>0)os.write(buf,0,r);
     os.close();is.close();old.delete();}catch(Exception e){try{f.delete();}catch(Exception ignored){}}}}
  return f;}
 String curReciter(){String rec=P.getString("reciter","ar.alafasy");
  return (rec.equals("ar.alafasy")||rec.equals("ar.abdulbasitmurattal"))?rec:"ar.alafasy";}
 boolean isDownloaded(int n){File f=downloadFile(curReciter(),n);return f.exists()&&f.length()>10000;}
 java.util.List<Integer> downloadedSurahs(){java.util.List<Integer> out=new ArrayList<>();
  for(int n=1;n<=114;n++)if(isDownloaded(n))out.add(n);return out;}
 String fileSize(long bytes){double mb=bytes/1048576.0;
  return Prayer.bn(String.format(Locale.US,"%.1f",mb))+" MB";}
 void downloadSurah(Surah s){final String frec=curReciter();
  File cache=downloadFile(frec,s.n);
  if(cache.exists()&&cache.length()>10000){toast(L("আগেই download করা আছে ✓","Already downloaded ✓"));return;}
  TextView prog=tv(L("Download হচ্ছে… ০%","Downloading… 0%"),15,TX,true);
  prog.setPadding(dp(24),dp(16),dp(24),dp(8));
  ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  bar.setMax(100);bar.setPadding(dp(24),0,dp(24),dp(16));
  LinearLayout box=col();box.addView(prog);box.addView(bar);
  final boolean[] cancelled={false};
  Dialog dlg=dlg().setTitle("সূরা "+Data.SURAH_BN[s.n-1]).setView(box)
   .setNegativeButton(L("বাতিল","Cancel"),(d,w)->cancelled[0]=true).create();
  dlg.setCancelable(false);dlg.show();
  new Thread(()->{File tmp=new File(downloadDir(),"tmp_"+s.n+".mp3");
   try{HttpURLConnection con=(HttpURLConnection)new URL(
     "https://cdn.islamic.network/quran/audio-surah/128/"+frec+"/"+s.n+".mp3").openConnection();
    con.setConnectTimeout(15000);con.setReadTimeout(60000);
    if(con.getResponseCode()!=200)throw new IOException();
    long total=con.getContentLengthLong(),done=0;
    InputStream is=con.getInputStream();FileOutputStream os=new FileOutputStream(tmp);
    byte[] buf=new byte[16384];int n;
    while((n=is.read(buf))>0){if(cancelled[0]){os.close();is.close();tmp.delete();
      H.post(()->{try{dlg.dismiss();}catch(Exception ignored){}
       toast(L("Download বাতিল হয়েছে","Download cancelled"));});return;}
     os.write(buf,0,n);done+=n;
     if(total>0){final int pct=(int)(done*100/total);
      H.post(()->{bar.setProgress(pct);
       prog.setText(L("Download হচ্ছে… ","Downloading… ")+num(pct)+"%");});}}
    os.close();is.close();
    if(tmp.length()<=10000||!tmp.renameTo(cache))throw new IOException();
    H.post(()->{try{dlg.dismiss();}catch(Exception ignored){}
     toast(L("Download হয়েছে ✓ এখন offline চলবে","Downloaded ✓ plays offline"));
     if(screen.equals("quran")||screen.equals("downloads")||screen.equals("surah"))show(screen,false,true);});
   }catch(Exception e){try{tmp.delete();}catch(Exception ignored){}
    H.post(()->{try{dlg.dismiss();}catch(Exception ignored){}
     toast(L("Download হয়নি — internet check করুন","Download failed"));});}}).start();}
 // Dua audio: online human recitation only (Hisnul Muslim / Alafasy Quran).
 // Never AI/TTS. Empty URL = no verified human recording found yet.
 void playDua(int idx,String title){
  String url=(idx>=0&&idx<Data.DUA_AUDIO.length)?Data.DUA_AUDIO[idx]:"";
  if(url.isEmpty()){toast(L("এই দোয়ার online তিলাওয়াত এখনো পাওয়া যায়নি — উচ্চারণ পড়ে নিন ইনশাআল্লাহ",
   "No online recitation found for this dua yet"));return;}
  if(player!=null&&duaAudioIdx==idx){
   try{
    if(audioPrepared&&player.isPlaying()){player.pause();toast(L("Pause করা আছে","Paused"));}
    else if(audioPrepared){player.start();toast(L("তিলাওয়াত চলছে…","Playing…"));}
    else toast(L("Audio load হচ্ছে…","Loading audio…"));
   }catch(Exception e){stopAudio();toast(L("Audio চলেনি — আবার চাপুন","Audio failed — tap again"));}
   return;}
  String[] urls=url.split(",");
  audioSurah=0;seerahAudioIdx=-1;playUrl(urls[0],title); // playUrl->stopAudio clears queue/idx, set after
  duaAudioIdx=idx;
  audioQueue.clear();for(int i=1;i<urls.length;i++)audioQueue.add(urls[i]);
  toast(L("Online তিলাওয়াত চলছে… আবার চাপলে Pause","Online recitation playing… tap again to pause"));
 }
 // ---------- HADITH ----------
 String hadithQuery="";String hadithCat="সব";boolean hadithBmOnly=false;
 void pageHadith(){
  // Simple and clear: tabs, search, category, then the hadith list.
  hero(L("হাদিস","Hadith"),L("আরবি + বাংলা অর্থ + মান + বই","Arabic + Bangla meaning + grade + book"));
  page.addView(quranTabs(true));
  EditText q=new EditText(this);q.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);q.setTypeface(SANS);
  q.setHint(L("হাদিস খুঁজুন…","Search hadith…"));q.setTextColor(TX);q.setHintTextColor(MUT);
  q.setBackground(round(CARD,16,LINE));q.setPadding(dp(16),dp(13),dp(16),dp(13));
  if(!hadithQuery.isEmpty())q.setText(hadithQuery);
  LinearLayout.LayoutParams qlp=new LinearLayout.LayoutParams(-1,-2);qlp.setMargins(dp(16),dp(6),dp(16),dp(2));
  q.setLayoutParams(qlp);page.addView(q);
  HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);
  LinearLayout inner=row();inner.setPadding(dp(12),dp(2),dp(12),dp(2));
  int todayIdx=Math.abs(Calendar.getInstance().get(Calendar.DAY_OF_YEAR))%Hadith.ITEMS.length;
  TextView todayCh=chip("★ "+L("আজকের হাদিস","Today's Hadith"),false);
  todayCh.setOnClickListener(v->{LinearLayout b=col();b.setPadding(dp(20),dp(8),dp(20),dp(8));
   b.addView(hadithBody(todayIdx));ScrollView sv=new ScrollView(this);sv.addView(b);
   dlg().setTitle(L("আজকের হাদিস","Today's Hadith")).setView(sv)
    .setNegativeButton(L("বন্ধ","Close"),null).show();});
  inner.addView(todayCh);
  TextView bmChip=chip("🔖 "+L("Bookmark","Bookmarked"),hadithBmOnly);
  bmChip.setOnClickListener(v->{hadithBmOnly=!hadithBmOnly;show("hadith",false,true);});
  inner.addView(bmChip);
  java.util.List<String> cats=new ArrayList<>();cats.add("সব");
  for(String c:Hadith.CATS)cats.add(c);
  for(String cat:cats){TextView ch=chip(cat,cat.equals(hadithCat));
   ch.setOnClickListener(v->{hadithCat=cat;show("hadith",false,true);});inner.addView(ch);}
  hs.addView(inner);page.addView(hs);
  LinearLayout box=col();page.addView(box);
  Runnable render=()->{box.removeAllViews();
   String query=q.getText().toString().trim().toLowerCase(Locale.ROOT);int shown=0;
   for(int i=0;i<Hadith.ITEMS.length;i++){String[] h=Hadith.ITEMS[i];
    if(!hadithCat.equals("সব")&&!h[0].equals(hadithCat))continue;
    if(hadithBmOnly&&!P.getBoolean("hadith_bm_"+i,false))continue;
    if(!query.isEmpty()&&!(h[1].toLowerCase(Locale.ROOT).contains(query)
      ||h[3].toLowerCase(Locale.ROOT).contains(query)
      ||h[5].toLowerCase(Locale.ROOT).contains(query)||h[0].contains(query)))continue;
    shown++;LinearLayout cd=card();cd.addView(hadithBody(i));box.addView(cd);}
   if(shown==0)box.addView(tv("  "+L("কিছু পাওয়া যায়নি","Nothing found"),15,MUT,false));};
  render.run();
  q.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence x,int a,int b,int c){}
   public void onTextChanged(CharSequence x,int a,int b,int c){hadithQuery=x.toString();render.run();}
   public void afterTextChanged(Editable x){}});
 }
 LinearLayout hadithBody(int idx){
  String[] h=Hadith.ITEMS[idx];LinearLayout l=col();
  LinearLayout r=row();
  r.addView(heading(h[1],17,TX),new LinearLayout.LayoutParams(0,-2,1));
  boolean bm=P.getBoolean("hadith_bm_"+idx,false);
  LinearLayout bmB=iconCircle("bookmark",bm?GOLD:CARD2,bm?0xFF1C2A1A:MUT,44);
  bmB.setContentDescription("Bookmark");
  bmB.setOnClickListener(v->{P.edit().putBoolean("hadith_bm_"+idx,!bm).apply();show("hadith",false,true);});
  r.addView(bmB);l.addView(r);
  LinearLayout chips=row();chips.addView(chip(h[0],false));
  chips.addView(chip(h[4],true));chips.addView(chip(h[5],false));l.addView(chips);
  TextView ar=tv(h[2],21,GOLD,false);ar.setGravity(Gravity.RIGHT);
  ar.setTextDirection(View.TEXT_DIRECTION_RTL);ar.setLineSpacing(dp(7),1.35f);
  if(ARAB!=null)ar.setTypeface(ARAB);l.addView(ar);
  l.addView(tv(h[3],15.5f,TX,false));
  String url=h.length>6?h[6]:"";
  if(!url.isEmpty()){Button play=btn(L("▶ Audio শুনুন","▶ Listen"),true);
   play.setOnClickListener(v->{audioPlayIcon=null;audioState=null;playUrl(url,h[1]);});
   l.addView(play);}
  return l;}
 // ---------- DUA ----------
 void pageDua(){
  hero(L("দোয়া ও যিকির","Dua & Dhikr"),L("আরবি + বাংলা উচ্চারণ + অর্থ + সূত্র","Arabic + pronunciation + meaning + source"));
  LinearLayout hc=card();
  EditText q=new EditText(this);q.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);q.setTypeface(SANS);q.setHint(L("দোয়া খুঁজুন…","Search dua…"));q.setTypeface(SANS);
  q.setTextColor(TX);q.setHintTextColor(MUT);q.setBackground(round(CARD2,14,LINE));
  q.setPadding(dp(16),dp(12),dp(16),dp(12));if(!duaQuery.isEmpty())q.setText(duaQuery);hc.addView(q);
  TextView favChip=chip("★ "+L("Favourite দোয়া","Favourite duas"),P.getBoolean("dua_fav_only",false));
  favChip.setOnClickListener(v->{P.edit().putBoolean("dua_fav_only",!P.getBoolean("dua_fav_only",false)).apply();show("dua",false,true);});
  hc.addView(favChip);
  hc.addView(tv(L("তিলাওয়াত: online আসল মানুষের কণ্ঠ (Hisnul Muslim / কুরআন তিলাওয়াত) — AI দিয়ে পড়ানো হয় না ইনশাআল্লাহ।",
   "Recitation: real human voice online (Hisnul Muslim / Quran) — never AI."),12.5f,MUT,false));
  page.addView(hc);
  LinkedHashSet<String> cats=new LinkedHashSet<>();
  for(String d:Data.DUAS)cats.add(d.split("\\|")[0]);
  String sel=P.getString("dua_cat","সব");
  HorizontalScrollView hs=new HorizontalScrollView(this);LinearLayout inner=row();
  inner.setPadding(dp(10),dp(4),dp(10),dp(4));
  for(String cat:prepend("সব",cats)){TextView ch=chip(cat,cat.equals(sel));
   ch.setOnClickListener(v->{P.edit().putString("dua_cat",cat).apply();show("dua",false,true);});inner.addView(ch);}
  hs.addView(inner);page.addView(hs);
  LinearLayout box=col();page.addView(box);
  Runnable render=()->{box.removeAllViews();String query=q.getText().toString().trim();
   boolean favOnly2=P.getBoolean("dua_fav_only",false);int shown=0;
   for(int di=0;di<Data.DUAS.length;di++){String[] d=Data.DUAS[di].split("\\|");
    if(!sel.equals("সব")&&!d[0].equals(sel))continue;
    boolean fav=P.getBoolean("fav_dua_"+di,false);
    if(favOnly2&&!fav)continue;
    if(!query.isEmpty()&&!(d[1].contains(query)||d[0].contains(query)||d[3].contains(query)||d[4].contains(query)))continue;
    shown++;
    LinearLayout cd=card();LinearLayout r=row();
    TextView dtitle=heading(d[1],17,TX);dtitle.setMaxLines(2);
    r.addView(dtitle,new LinearLayout.LayoutParams(0,-2,1));
    TextView star=chip(fav?"★":"☆",fav);final int idx=di;
    star.setOnClickListener(v->{P.edit().putBoolean("fav_dua_"+idx,!fav).apply();show("dua",false,true);});
    r.addView(star);cd.addView(r);
    LinearLayout arow=row();
    arow.addView(chip(d[0],false));
    if(!Data.DUA_AUDIO[idx].isEmpty()){
     Button playB=btn(L("▶ Online তিলাওয়াত শুনুন","▶ Listen online"),true);
     playB.setOnClickListener(v->playDua(idx,d[1]));
     arow.addView(playB,new LinearLayout.LayoutParams(0,-2,1));}
    cd.addView(arow);
    TextView ar=tv(d[2],22,GOLD,false);ar.setGravity(Gravity.RIGHT);if(ARAB!=null)ar.setTypeface(ARAB);cd.addView(ar);
    cd.addView(tv(L("উচ্চারণ: ","Pronunciation: ")+d[3],15,ACC,false));
    cd.addView(tv(L("অর্থ: ","Meaning: ")+d[4],15,TX,false));
    cd.addView(tv(L("সূত্র: ","Source: ")+d[5],12,MUT,false));
    LinearLayout crow=row();
    final int[] cnt={P.getInt("dua_count_"+di,0)};
    TextView cntTxt=tv(L("পড়েছি: ","Count: ")+num(cnt[0]),13.5f,MUT,true);
    Button plus=btn("＋ "+L("একবার পড়লাম","Count one"),false);
    plus.setOnClickListener(v->{cnt[0]++;P.edit().putInt("dua_count_"+idx,cnt[0]).apply();
     cntTxt.setText(L("পড়েছি: ","Count: ")+num(cnt[0]));});
    crow.addView(cntTxt,new LinearLayout.LayoutParams(0,-2,1));
    crow.addView(plus,new LinearLayout.LayoutParams(0,-2,1));cd.addView(crow);
    box.addView(cd);}
   if(shown==0)box.addView(tv("  "+L("কিছু পাওয়া যায়নি","Nothing found"),15,MUT,false));};
  render.run();
  q.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence x,int a,int b,int c){}
   public void onTextChanged(CharSequence x,int a,int b,int c){duaQuery=x.toString();render.run();}
   public void afterTextChanged(Editable x){}});
 }
 List<String> prepend(String first,Collection<String> rest){List<String> l=new ArrayList<>();
  l.add(first);l.addAll(rest);return l;}
 // ---------- QIBLA ----------
 void pageQibla(){
  hero(L("কিবলা","Qibla"),L("কাবা শরিফের দিক ও দূরত্ব","Direction & distance to the Kaaba"));
  LinearLayout c=card();
  c.addView(tv(locName()+" থেকে কাবা শরিফের দিক • দূরত্ব প্রায় "+Prayer.bn(String.format(Locale.US,"%,.0f",Prayer.distKm(lat(),lng())))+" কিমি",14,MUT,false));
  View comp=new View(this){
   protected void onMeasure(int w,int h){int sw=getResources().getDisplayMetrics().widthPixels;int ww=Math.min(dp(320),sw-dp(64));setMeasuredDimension(ww,ww);}
   float px(float cx,float dist,double deg){return cx+(float)(dist*Math.sin(Math.toRadians(deg)));}
   float py(float cy,float dist,double deg){return cy-(float)(dist*Math.cos(Math.toRadians(deg)));}
   protected void onDraw(Canvas cv){
    float cx=getWidth()/2f,cy=getHeight()/2f,r=getWidth()/2f-dp(10);
    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    double qibla=Prayer.qibla(lat(),lng());
    double diff=Math.abs(((qibla-azimuth)%360+360)%360); if(diff>180)diff=360-diff;
    boolean aligned=diff<5;
    // soft shadow + outer gold ring (pulsing glow when aligned)
    p.setColor(0x33000000);cv.drawCircle(cx,cy+dp(4),r,p);
    if(aligned){float pulse=0.5f+0.5f*(float)Math.sin(System.currentTimeMillis()/280.0);
     p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3)+dp(4)*pulse);
     p.setColor((int)(90+110*pulse)<<24|(GOLD&0xFFFFFF));
     cv.drawCircle(cx,cy,r-dp(2),p);postInvalidateDelayed(50);}
    p.setStyle(Paint.Style.FILL);
    p.setShader(new RadialGradient(cx,cy-dp(30),r,
     dark?new int[]{0xFF1B4A38,0xFF0E3325,0xFF07241A}:new int[]{0xFFFFFFFF,0xFFF6F1E6,0xFFE9EFE0},
     null,Shader.TileMode.CLAMP));
    cv.drawCircle(cx,cy,r,p);p.setShader(null);
    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2.5f));p.setColor(GOLD);cv.drawCircle(cx,cy,r-dp(1),p);
    p.setStrokeWidth(dp(1));p.setColor(LINE);cv.drawCircle(cx,cy,r-dp(14),p);
    // degree ticks rotating with the phone (smooth azimuth)
    for(int deg=0;deg<360;deg+=5){
     double a=deg-azimuth;boolean major=deg%30==0;
     float r1=r-dp(major?26:20),r2=r-dp(15);
     p.setStrokeWidth(dp(major?2:1));p.setColor(major?GOLD:MUT);
     cv.drawLine(px(cx,r1,a),py(cy,r1,a),px(cx,r2,a),py(cy,r2,a),p);}
    // degree numbers every 30
    p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(11));
    for(int deg=0;deg<360;deg+=30){double a=deg-azimuth;p.setColor(MUT);
     cv.drawText(Prayer.bn(deg),px(cx,r-dp(40),a),py(cy,r-dp(40),a)+dp(4),p);}
    // cardinal directions
    String[] dirs={L("উত্তর","N"),L("পূর্ব","E"),L("দক্ষিণ","S"),L("পশ্চিম","W")};
    p.setTextSize(dp(17));p.setTypeface(SEMIB);
    for(int i=0;i<4;i++){double a=i*90-azimuth;
     p.setColor(i==0?0xFFE05252:TX);
     cv.drawText(dirs[i],px(cx,r-dp(64),a),py(cy,r-dp(64),a)+dp(6),p);}
    // north arrow
    double na=-azimuth;Path np=new Path();
    np.moveTo(px(cx,r-dp(16),na),py(cy,r-dp(16),na));
    np.lineTo(px(cx,r-dp(34),na-5),py(cy,r-dp(34),na-5));
    np.lineTo(px(cx,r-dp(34),na+5),py(cy,r-dp(34),na+5));np.close();
    p.setColor(0xFFE05252);cv.drawPath(np,p);
    // qibla needle: gold arrow with tail
    double q=qibla-azimuth;
    float tipX=px(cx,r-dp(58),q),tipY=py(cy,r-dp(58),q);
    p.setStrokeWidth(dp(5));p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
    p.setColor(aligned?0xFF3ECF7A:GOLD);
    cv.drawLine(px(cx,dp(18),q+180),py(cy,dp(18),q+180),tipX,tipY,p);
    Path ah=new Path();
    ah.moveTo(px(cx,r-dp(44),q),py(cy,r-dp(44),q));
    ah.lineTo(px(cx,r-dp(66),q-7),py(cy,r-dp(66),q-7));
    ah.lineTo(px(cx,r-dp(66),q+7),py(cy,r-dp(66),q+7));ah.close();
    p.setStyle(Paint.Style.FILL);cv.drawPath(ah,p);
    // Kaaba marker at the needle tip
    float kx=px(cx,r-dp(34),q),ky=py(cy,r-dp(34),q);
    RectF kb=new RectF(kx-dp(17),ky-dp(14),kx+dp(17),ky+dp(14));
    p.setColor(0xFF111111);cv.drawRoundRect(kb,dp(4),dp(4),p);
    p.setColor(GOLD);cv.drawRect(kx-dp(17),ky-dp(8),kx+dp(17),ky-dp(3),p);
    p.setColor(0xFF062E26);p.setTextSize(dp(12));p.setTypeface(SEMIB);
    // fixed phone-direction marker at the top
    Path tm=new Path();tm.moveTo(cx,dp(2));tm.lineTo(cx-dp(8),dp(16));tm.lineTo(cx+dp(8),dp(16));tm.close();
    p.setColor(aligned?0xFF3ECF7A:GOLD);cv.drawPath(tm,p);
    // centre hub
    p.setColor(GOLD);cv.drawCircle(cx,cy,dp(11),p);
    p.setColor(dark?0xFF07241A:0xFFFFFFFF);cv.drawCircle(cx,cy,dp(5),p);
    p.setTypeface(SANS);}};
  LinearLayout rw=row();rw.setGravity(Gravity.CENTER);rw.addView(comp);c.addView(rw);
  compassView=comp;
  comp.setAlpha(0f);comp.setScaleX(0.92f);comp.setScaleY(0.92f);
  comp.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(550)
   .setInterpolator(new OvershootInterpolator(1.2f)).start();
  compassTxt=tv(compassText(),17,GOLD,true);compassTxt.setGravity(Gravity.CENTER);c.addView(compassTxt);
  c.addView(tv("Phone সমতল ধরে আস্তে ঘুরান। সোনালি তীর কাবার দিকে। কাছের মসজিদ খুঁজতে map ব্যবহার করুন।",13,MUT,false));
  Button map=btn("কাছের মসজিদ (Map)",true);
  map.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,
    Uri.parse("geo:"+lat()+","+lng()+"?q=mosque")));}catch(Exception e){toast("Map app নেই");}});
  c.addView(map);page.addView(c);
 }
 LinearLayout styledCard(int bg,int stroke){
  LinearLayout c=card();c.setBackground(round(bg,28,stroke));c.setElevation(dp(5));
  c.setPadding(dp(14),dp(12),dp(14),dp(12));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(16),dp(6),dp(16),dp(6));c.setLayoutParams(lp);return c;}
 LinearLayout statTile(String icon,String value,String label,String sub){
  LinearLayout c=col();c.setBackground(round(CARD,24,LINE));c.setElevation(dp(3));
  c.setPadding(dp(16),dp(15),dp(16),dp(15));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
  lp.setMargins(dp(5),dp(5),dp(5),dp(5));c.setLayoutParams(lp);
  c.addView(iconCircle(icon,dark?0xFF1B4332:0xFFF1E8CF,GOLD,44));
  TextView v=heading(value,19,TX);v.setPadding(0,dp(9),0,0);c.addView(v);
  c.addView(tv(label,14,TX,true));c.addView(tv(sub,11.5f,MUT,false));return c;}
 // v8.4: every option is its OWN bordered card with a gap around it,
 // so each option is clearly separate — never one merged list.
 LinearLayout settingRow(String icon,String title,String sub,View right,View.OnClickListener cl){
  LinearLayout r=row();
  r.setBackground(round(dark?0xFF0A2B20:0xFFFFFDF7,18,LINE));
  r.setPadding(dp(12),dp(10),dp(12),dp(10));r.setElevation(dp(2));
  LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,-2);
  rlp.setMargins(0,dp(4),0,dp(4));r.setLayoutParams(rlp);
  r.addView(iconCircle(icon,dark?0xFF1B4332:0xFFF1E8CF,GOLD,42,22));
  LinearLayout t=col();t.setPadding(dp(12),0,dp(8),0);
  TextView ttl=tv(title,15,TX,true);ttl.setIncludeFontPadding(false);t.addView(ttl);
  if(sub!=null&&!sub.isEmpty()){TextView sb=tv(sub,12.5f,MUT,false);
   sb.setIncludeFontPadding(false);t.addView(sb);}
  r.addView(t,new LinearLayout.LayoutParams(0,-2,1));
  if(right!=null)r.addView(right);
  else if(cl!=null){TextView ch=tv("›",22,GOLD,true);ch.setIncludeFontPadding(false);r.addView(ch);}
  if(cl!=null)r.setOnClickListener(cl);
  else if(right instanceof Switch)r.setOnClickListener(v->((Switch)right).toggle());
  r.setMinimumHeight(dp(62));return r;}
 // Rows are separate cards now; a divider is just breathing space.
 void addDivider(LinearLayout c){View d=new View(this);
  d.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(2)));c.addView(d);}
 Switch styledSwitch(String key,boolean def){
  Switch sw=new Switch(this);sw.setChecked(P.getBoolean(key,def));sw.setTypeface(SANS);
  int[][] states={{android.R.attr.state_checked},{}};
  sw.setThumbTintList(new android.content.res.ColorStateList(states,new int[]{GOLD,MUT}));
  sw.setTrackTintList(new android.content.res.ColorStateList(states,new int[]{SAGE,LINE}));
  sw.setOnCheckedChangeListener((v,ch)->{P.edit().putBoolean(key,ch).apply();scheduleAll(this);});
  return sw;}
 // ---------- NOTIFICATIONS (top bar bell; single place) ----------
 void pageNotifications(){
  hero(L("Notification","Notifications"),L("শুধু রমজানে সেহরি ও ইফতার reminder","Sehri & Iftar reminders in Ramadan only"));
  LinearLayout c=styledCard(CARD,LINE);
  c.addView(settingHead("bell",L("Reminder","Reminders")));
  c.addView(settingRow("bell",L("Notification","Notification"),L("শুধু রমজানে সেহরি ও ইফতার","Sehri & Iftar in Ramadan only"),styledSwitch("notif_on",true),null));
  addDivider(c);
  c.addView(settingRow("moon","সেহরি reminder","সেহরি শেষের ৩০ মিনিট আগে",styledSwitch("rem_sehri",true),null));
  addDivider(c);
  c.addView(settingRow("sunset","ইফতার reminder","ইফতারের ১০ মিনিট আগে",styledSwitch("rem_iftar",true),null));
  boolean notifOk=Build.VERSION.SDK_INT<33||checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED;
  AlarmManager amgr=(AlarmManager)getSystemService(ALARM_SERVICE);
  boolean exactOk=Build.VERSION.SDK_INT<31||amgr.canScheduleExactAlarms();
  addDivider(c);
  c.addView(settingRow("bell",L("Notification permission","Notification permission"),
   notifOk?L("চালু আছে ✓","Allowed ✓"):L("বন্ধ — reminder আসবে না, tap করে চালু করুন","Off — tap to allow"),null,
   notifOk?null:v->{if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},5);}));
  addDivider(c);
  c.addView(settingRow("clock",L("Exact alarm permission","Exact alarm permission"),
   exactOk?L("চালু আছে ✓","Allowed ✓"):L("বন্ধ — সময়মতো reminder নাও আসতে পারে, tap করুন","Off — tap to allow"),null,
   exactOk?null:v->{try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
     Uri.parse("package:"+getPackageName())));}catch(Exception e){toast(L("Settings খোলা যায়নি","Cannot open settings"));}}));
  page.addView(c);
  LinearLayout info=styledCard(CARD2,LINE);
  info.addView(tv(L("নামাজের notification নেই। রমজান শুরুর ১ দিন আগে থেকে সেহরি ও ইফতার reminder আসবে ইনশাআল্লাহ।",
   "No prayer notifications. Sehri & Iftar reminders start one day before Ramadan."),14,TX,false));
  page.addView(info);
 }
 @Override public void onRequestPermissionsResult(int req,String[] perms,int[] res){
  super.onRequestPermissionsResult(req,perms,res);
  if(req==6){boolean ok=false;for(int r:res)if(r==PackageManager.PERMISSION_GRANTED)ok=true;
   if(ok)useGps();else toast(L("Location permission দেওয়া হয়নি","Location permission denied"));}
  if(req==5)show(screen,false,true);}
 @Override protected void onActivityResult(int req,int res,Intent data){
  super.onActivityResult(req,res,data);
  if(res!=RESULT_OK||data==null||data.getData()==null)return;
  Uri u=data.getData();
  if(req==42){try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){}
   pendingPhoto=u.toString();toast(L("ছবি বেছে নেওয়া হয়েছে — Save চাপুন","Photo chosen — tap Save"));}
  else if(req==43){exportBackup(u);}
  else if(req==44){importBackup(u);}
  else if(req==45){
   String want=P.getString("backup_pending_kind","");
   String got=BackupManager.detectKind(u);
   if(!want.isEmpty()&&!want.equals(got)){
    toast(want.equals("drive")
     ?L("এটা Google Drive-এর folder নয় — backup set হয়নি। আবার Drive বেছে My Drive-এর ভিতরের folder নিন","Not a Google Drive folder — backup not set. Pick a folder inside My Drive")
     :L("এটা File Manager-এর folder নয় — backup set হয়নি","Not a File Manager folder — backup not set"));
    show("settings",false,true);return;}
   try{getContentResolver().takePersistableUriPermission(u,
     Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(Exception e){}
   BackupManager.setFolder(this,u);
   if(!BackupManager.hasPersistedPermission(this)){
    P.edit().putBoolean("backup_permission_lost",true).apply();
    show("settings",false,true);
    toast(L("Folder permission রাখা যায়নি — আবার বেছে নিন","Folder permission could not be kept — pick again"));
   }else{
    show("settings",false,true);
    toast(L("Backup folder set হয়েছে ✓ এখনই প্রথম backup হচ্ছে…","Backup folder set ✓ first backup running…"));
    new Thread(()->{boolean ok=BackupManager.writeBackup(getApplicationContext());
     BackupManager.schedule(getApplicationContext());
     H.post(()->{if(screen.equals("settings"))show("settings",false,true);
      toast(ok?L("প্রথম backup হয়েছে ✓","First backup done ✓")
             :L("Backup হয়নি — folder permission check করুন","Backup failed — check folder permission"));});}).start();
   }}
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
  LinearLayout c=styledCard(CARD,LINE);
  c.addView(settingHead("theme",L("১. চেহারা ও ভাষা","1. Appearance & language")));
  LinearLayout previews=row();
  String theme=P.getString("theme","dark");
  String[][] themes={{"dark","Dark","0xFF06231B","0xFFF3EBD8","moon"},{"mid","Mid","0xFF18382B","0xFFF3EBD8","moon"},{"light","Light","0xFFF6F1E6","0xFF17352B","sun"},{"system","System","0xFF7A9B7E","0xFFFFFFFF","gear"}};
  for(String[] o:themes){
   LinearLayout tile=col();tile.setGravity(Gravity.CENTER);
   boolean sel=o[0].equals(theme);
   tile.setBackground(round(sel?CARD2:BG,22,sel?GOLD:LINE));tile.setPadding(dp(10),dp(12),dp(10),dp(11));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
   lp.setMargins(dp(4),dp(4),dp(4),dp(4));tile.setLayoutParams(lp);
   FrameLayout swatch=new FrameLayout(this);
   swatch.setBackground(round((int)Long.parseLong(o[2].substring(2),16),16,GOLD));
   swatch.setLayoutParams(new LinearLayout.LayoutParams(dp(58),dp(42)));
   Icon mi=new Icon(o[4],(int)Long.parseLong(o[3].substring(2),16));
   FrameLayout.LayoutParams ilp=new FrameLayout.LayoutParams(dp(24),dp(24));ilp.gravity=Gravity.CENTER;
   swatch.addView(mi,ilp);tile.addView(swatch);
   TextView lab=tv((sel?"✓ ":"")+o[1],14,sel?GOLD:TX,true);lab.setGravity(Gravity.CENTER);tile.addView(lab);
   tile.setOnClickListener(v->{P.edit().putString("theme",o[0]).apply();applyTheme();
    root.setBackgroundColor(BG);show("settings",false,true);});
   previews.addView(tile);}
  c.addView(previews);
  c.addView(settingHead("language",L("ভাষা / Language","Language")));
  LinearLayout lr2=row();
  lr2.setBackground(round(dark?0xFF0A2B20:0xFFFFFDF7,18,LINE));
  lr2.setPadding(dp(8),dp(6),dp(8),dp(6));
  LinearLayout.LayoutParams lr2lp=new LinearLayout.LayoutParams(-1,-2);
  lr2lp.setMargins(0,dp(4),0,dp(4));lr2.setLayoutParams(lr2lp);
  for(String[] o:new String[][]{{"bn","বাংলা"},{"en","English"}}){
   TextView ch=chip(o[1],o[0].equals(P.getString("lang","bn")));ch.setGravity(Gravity.CENTER);
   ch.setOnClickListener(v->{P.edit().putString("lang",o[0]).apply();show("settings",false,true);});
   lr2.addView(ch,new LinearLayout.LayoutParams(0,-2,1));}
  c.addView(lr2);page.addView(c);

  // premium player theme picker
  LinearLayout cP=styledCard(CARD,LINE);
  cP.addView(settingHead("palette",L("২. Player","2. Player")));
  cP.addView(tv(L("Full player-এর রং বেছে নিন — সঙ্গে সঙ্গে বদলে যাবে ইনশাআল্লাহ।",
   "Pick the full player colours — applies at once."),12.5f,MUT,false));
  String[][] pThemes={{"emerald","সবুজ সোনালি","Emerald Gold"},
   {"midnight","মধ্যরাত নীল","Midnight Blue"},
   {"royal","রাজকীয় বেগুনি","Royal Purple"},
   {"ivory","আইভরি সবুজ","Ivory Sage"}};
  for(int base=0;base<pThemes.length;base+=2){
   LinearLayout prow=row();
   for(int i=base;i<base+2;i++){final String[] o=pThemes[i];
    boolean sel=o[0].equals(playerThemeId());
    LinearLayout tile=col();tile.setGravity(Gravity.CENTER);
    tile.setBackground(round(sel?CARD2:BG,22,sel?GOLD:LINE));
    tile.setPadding(dp(10),dp(12),dp(10),dp(11));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
    lp.setMargins(dp(4),dp(4),dp(4),dp(4));tile.setLayoutParams(lp);
    String keep=P.getString("player_theme","emerald");
    P.edit().putString("player_theme",o[0]).apply();int[] tc=playerThemeColors();
    P.edit().putString("player_theme",keep).apply();
    FrameLayout swatch=new FrameLayout(this);
    GradientDrawable sg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
     new int[]{tc[0],tc[1],tc[2]});sg.setCornerRadius(dp(16));sg.setStroke(dp(1),tc[3]);
    swatch.setBackground(sg);
    swatch.setLayoutParams(new LinearLayout.LayoutParams(dp(72),dp(44)));
    Icon mi=new Icon("moon",tc[3]);
    FrameLayout.LayoutParams ilp=new FrameLayout.LayoutParams(dp(24),dp(24));ilp.gravity=Gravity.CENTER;
    swatch.addView(mi,ilp);tile.addView(swatch);
    TextView lab=tv((sel?"✓ ":"")+L(o[1],o[2]),13.5f,sel?GOLD:TX,true);
    lab.setGravity(Gravity.CENTER);lab.setMaxLines(2);tile.addView(lab);
    tile.setContentDescription(L(o[1],o[2]));
    tile.setOnClickListener(v->{P.edit().putString("player_theme",o[0]).apply();
     toast(L("Player theme বদলেছে ✓","Player theme changed ✓"));show("settings",false,true);});
    prow.addView(tile);}
   cP.addView(prow);}
  addDivider(cP);
  cP.addView(settingRow("play",L("আগের জায়গা থেকে play","Resume from last position"),
   L("চালু থাকলে সূরা আগের জায়গা থেকে চলবে; বন্ধ থাকলে শুরু থেকে",
     "On: surah resumes where you left off. Off: starts from the beginning"),
   styledSwitch("audio_resume_enabled",true),null));
  page.addView(cP);
  // location & reminders
  LinearLayout cL=styledCard(CARD,LINE);
  cL.addView(settingHead("pin",L("৩. Location","3. Location")));
  cL.addView(settingRow("pin",locName(),"সেহরি, ইফতার ও নামাজ এই জায়গা অনুযায়ী",null,v->show("location",true)));
  page.addView(cL);
  // time adjustment
  LinearLayout ct=styledCard(CARD,LINE);
  ct.addView(settingHead("clock",L("৪. সময় ঠিক করা","4. Adjust times")));
  ct.addView(tv(L("নিজের মসজিদের সঙ্গে মেলাতে বদলান। সেহরি শেষ ফজরের পরে ও ইফতার সূর্যাস্তের আগে যাবে না। Karachi পদ্ধতি, হানাফি আসর।",
   "Adjust to your mosque. Sehri never after Fajr, Iftar never before sunset. Karachi method, Hanafi Asr."),12.5f,MUT,false));
  LinearLayout hrow=row();
  hrow.setBackground(round(dark?0xFF0A2B20:0xFFFFFDF7,18,LINE));
  hrow.setPadding(dp(12),dp(8),dp(8),dp(8));
  LinearLayout.LayoutParams hrlp=new LinearLayout.LayoutParams(-1,-2);
  hrlp.setMargins(0,dp(4),0,dp(4));hrow.setLayoutParams(hrlp);
  hrow.addView(tv(L("হিজরি তারিখ (বাংলাদেশের চাঁদ)","Hijri date (Bangladesh moon)"),15,TX,true),
   new LinearLayout.LayoutParams(0,-2,1));
  for(int offv:new int[]{-1,0,1}){TextView ch=chip(offv==0?"0":(offv>0?"+1":"−1"),P.getInt("hijri_off",0)==offv);
   ch.setOnClickListener(v->{P.edit().putInt("hijri_off",offv).apply();scheduleAll(this);show("settings",false,true);});
   hrow.addView(ch);}
  ct.addView(hrow);
  for(String[] o:new String[][]{{"sehri","সেহরি শেষ"},{"iftar","ইফতার"}}){
   LinearLayout r=row();
   r.setBackground(round(dark?0xFF0A2B20:0xFFFFFDF7,18,LINE));
   r.setPadding(dp(12),dp(6),dp(8),dp(6));
   LinearLayout.LayoutParams rlp2=new LinearLayout.LayoutParams(-1,-2);
   rlp2.setMargins(0,dp(4),0,dp(4));r.setLayoutParams(rlp2);
   r.addView(tv(o[1],15,TX,true),new LinearLayout.LayoutParams(0,-2,1));
   Button m=btn("−",false),pp=btn("＋",false);
   m.setLayoutParams(new LinearLayout.LayoutParams(dp(56),-2));
   pp.setLayoutParams(new LinearLayout.LayoutParams(dp(56),-2));
   TextView val=tv(Prayer.bn(P.getInt("off_"+o[0],0))+" মিনিট",15,GOLD,true);
   val.setGravity(Gravity.CENTER);val.setMinWidth(dp(86));
   m.setOnClickListener(v->{P.edit().putInt("off_"+o[0],Math.max(-30,P.getInt("off_"+o[0],0)-1)).apply();scheduleAll(this);show("settings",false,true);});
   pp.setOnClickListener(v->{P.edit().putInt("off_"+o[0],Math.min(30,P.getInt("off_"+o[0],0)+1)).apply();scheduleAll(this);show("settings",false,true);});
   r.addView(m);r.addView(val);r.addView(pp);ct.addView(r);}
  page.addView(ct);
  // backup (new system v5.1) + update
  LinearLayout c2=styledCard(CARD,LINE);
  c2.addView(settingHead("folder",L("৫. Backup","5. Backup")));
  boolean hasFolder=BackupManager.hasFolder(this);
  boolean permLost=BackupManager.permissionLost(this);
  long lastOk=BackupManager.lastOk(this);
  String kindLabel=BackupManager.kind(this).equals("drive")?"Google Drive":"File Manager";
  String folderName=hasFolder?P.getString("backup_folder_name",""):"";
  String statusLine=!hasFolder
   ?L("Backup folder বেছে নেওয়া হয়নি","No backup folder chosen")
   :L("Backup folder: ","Backup folder: ")+kindLabel+(folderName.isEmpty()?"":" • "+folderName);
  LinearLayout statusBox=col();
  statusBox.setBackground(round(dark?0xFF0A2B20:0xFFFFFDF7,18,GOLD));
  statusBox.setPadding(dp(14),dp(10),dp(14),dp(10));
  LinearLayout.LayoutParams sblp=new LinearLayout.LayoutParams(-1,-2);
  sblp.setMargins(0,dp(4),0,dp(4));statusBox.setLayoutParams(sblp);
  TextView st=tv(statusLine,14.5f,hasFolder&&!permLost?ACC:GOLD,true);
  st.setPadding(0,dp(2),0,dp(2));statusBox.addView(st);
  String lastLine=lastOk>0
   ?L("শেষ backup: ","Last backup: ")+fmtBackupTime(lastOk)
   :L("শেষ backup: এখনো হয়নি","Last backup: not yet");
  TextView lt2=tv(lastLine,14.5f,TX,true);
  lt2.setPadding(0,dp(2),0,dp(2));statusBox.addView(lt2);
  TextView nextLine=tv(hasFolder
   ?L("Auto backup: প্রতিদিন রাত ৯:০০টা (Asia/Dhaka), app বন্ধ থাকলেও। Notification আসবে না।",
       "Auto backup: daily 9:00 pm (Asia/Dhaka), even when the app is closed. No notification.")
   :L("Folder বেছে নিলে প্রতিদিন রাত ৯:০০টায় (Asia/Dhaka) নিজে নিজে backup হবে, app বন্ধ থাকলেও। একবার permission দিলেই হবে।",
       "Pick a folder once: daily 9:00 pm (Asia/Dhaka) auto backup, even when closed. One-time permission."),
   12.5f,MUT,false);
  nextLine.setPadding(0,dp(2),0,dp(2));statusBox.addView(nextLine);c2.addView(statusBox);
  if(permLost){
   TextView warn=tv(L("সতর্কতা: backup folder-এর permission হারিয়ে গেছে। Change Folder দিয়ে folder আবার বেছে নিন, নাহলে auto backup হবে না।",
    "Warning: backup folder permission is lost. Pick the folder again with Change Folder, otherwise auto backup will not run."),
    13.5f,0xFFE08A8A,true);
   warn.setBackground(round(dark?0xFF3A1F1F:0xFFF7E3E3,16,0xFFE08A8A));
   warn.setPadding(dp(14),dp(11),dp(14),dp(11));
   LinearLayout.LayoutParams wlp=new LinearLayout.LayoutParams(-1,-2);
   wlp.setMargins(0,dp(4),0,dp(4));warn.setLayoutParams(wlp);c2.addView(warn);
  }
  String status=P.getString("backup_last_status","");
  if(hasFolder&&!permLost&&(status.equals("failed")||status.equals("verify_failed"))){
   TextView warn2=tv(L("শেষ backup চেষ্টা সফল হয়নি। Refresh চাপুন; আগের ভালো backup অক্ষত আছে।",
    "The last backup attempt failed. Tap Refresh; the previous good backup is intact."),13.5f,GOLD,true);
   warn2.setPadding(dp(4),dp(4),dp(4),dp(4));statusBox.addView(warn2);
  }
  c2.addView(settingRow("folder",hasFolder?L("Change Folder","Change Folder"):L("Backup Folder বেছে নিন","Choose Backup Folder"),
   L("File Manager অথবা Google Drive","File Manager or Google Drive"),null,v->chooseBackupFolder()));
  addDivider(c2);
  c2.addView(settingRow("refresh",L("এখনই Backup (Refresh)","Back up now (Refresh)"),
   hasFolder?L("Permission check করে এখনই backup করুন","Check permission and back up now")
            :L("আগে backup folder বেছে নিন","Choose a backup folder first"),null,v->refreshBackup()));
  addDivider(c2);
  c2.addView(settingRow("download",L("Restore — ফিরিয়ে আনুন","Restore"),
   hasFolder?L("Backup folder থেকে হিসাব ফিরিয়ে আনুন","Restore data from the backup folder")
            :L("আগে backup folder বেছে নিন","Choose a backup folder first"),null,v->restoreFromFolder()));
  addDivider(c2);
  c2.addView(settingRow("upload",L("Backup Export — file-এ save","Backup Export"),L("সব হিসাব file-এ save করুন","Save all data to a file"),null,v->{
   Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");
   i.putExtra(Intent.EXTRA_TITLE,"my-ramadan-backup.json");startActivityForResult(i,43);}));
  addDivider(c2);
  c2.addView(settingRow("list",L("Backup Import — file থেকে আনুন","Backup Import"),L("আগের backup file ফিরিয়ে আনুন","Restore from a backup file"),null,v->{
   Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");startActivityForResult(i,44);}));
  page.addView(c2);
  // Update — its own tidy card, separate from Backup
  LinearLayout cU=styledCard(CARD,LINE);
  cU.addView(settingHead("refresh",L("৬. Update","6. Update")));
  cU.addView(settingRow("search",L("Update আছে কিনা দেখুন","Check for update"),"My Ramadan v"+VERSION+"",null,v->checkUpdate(true)));
  addDivider(cU);
  cU.addView(settingRow("refresh",L("নিজে নিজে Update খোঁজা","Auto update check"),L("App খুললে নতুন version খুঁজবে","Check on open"),styledSwitch("auto_update",true),null));
  page.addView(cU);
  // more
  LinearLayout menu=styledCard(CARD,LINE);
  menu.addView(settingHead("grid",L("৭. আরও","7. More")));
  menu.addView(settingRow("shield",L("Privacy — গোপনীয়তা","Privacy"),L("আপনার তথ্য শুধু আপনার ফোনে","Your data stays on your phone"),null,v->show("privacy",true)));
  addDivider(menu);
  menu.addView(settingRow("star",L("সব Feature","All Features"),L("সব সুবিধা এক জায়গায়","Every feature in one place"),null,v->show("features",true)));
  addDivider(menu);
  menu.addView(settingRow("person",L("Developer Info","Developer Info"),L("Developer ও বাকি app","Developer & other apps"),null,v->show("developer",true)));
  addDivider(menu);
  menu.addView(settingRow("mail",L("সমস্যা জানান (Bug Report)","Bug Report"),L("Email-এ সমস্যা জানান","Report a problem by email"),null,v->{
   String body="App: My Ramadan v"+VERSION+"\nPhone: "+Build.MANUFACTURER+" "+Build.MODEL
    +"\nAndroid: "+Build.VERSION.RELEASE+"\n\nসমস্যা লিখুন:\n";
   Intent i=new Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:whyitworks.science@gmail.com?subject="
    +Uri.encode("My Ramadan Bug Report")+"&body="+Uri.encode(body)));
   try{startActivity(i);}catch(Exception e){toast("Email app নেই");}}));
  page.addView(menu);
 }

 // ---------- SEERAH LECTURE PLAYER (same system as the Quran player) ----------
 String audioArtist(){return seerahAudioIdx>=0
  ?L("শাইখ সাইফুদ্দিন বেলাল মাদানি","Sheikh Saifuddin Belal Madani"):reciterName();}
 File seerahFile(int idx){return new File(downloadDir(),"seerah_"+idx+".mp3");}
 boolean isSeerahDownloaded(int idx){File f=seerahFile(idx);return f.exists()&&f.length()>10000;}
 void openSeerahPlayer(int idx){
  if(idx<0||idx>=Seerah.AUDIO.length)return;
  curSeerahAudio=idx;
  boolean same=player!=null&&seerahAudioIdx==idx;
  show("seerahplayer",true);
  if(!same)toggleSeerahAudio(idx);
  else if(audioPrepared&&!audioPlaying())toggleSeerahAudio(idx);
 }
 void playSeerahByIndex(int idx){
  if(idx<0||idx>=Seerah.AUDIO.length)return;
  curSeerahAudio=idx;
  if(screen.equals("seerahplayer"))show("seerahplayer",false,true);
  toggleSeerahAudio(idx);
  if(!screen.equals("seerahplayer"))show(screen,false,true);
 }
 void toggleSeerahAudio(int idx){
  if(idx<0||idx>=Seerah.AUDIO.length)return;
  if(player!=null&&seerahAudioIdx!=idx)stopAudio();
  if(player!=null&&seerahAudioIdx==idx&&!audioPrepared){toast(L("Lecture load হচ্ছে…","Loading lecture…"));return;}
  if(player!=null&&seerahAudioIdx==idx&&audioPrepared){
   try{
    if(player.isPlaying()){player.pause();setAudioUi("▶",L("Pause করা আছে","Paused"));}
    else{player.start();setAudioUi("❚❚",audioArtist()+" • "+L("চলছে…","Playing…"));}
    updateMediaSession();showAudioNotification();
    if(screen.equals("seerahplayer")||screen.equals("seerah"))show(screen,false,true);
   }catch(Exception e){stopAudio();
    setAudioUi("▶",L("Audio চলেনি — আবার Play চাপুন","Audio failed — tap Play to retry"));
    if(screen.equals("seerahplayer"))show("seerahplayer",false,true);}
   return;}
  audioSurah=0;audioFromPlaylist=false;seerahAudioIdx=idx;curSeerahAudio=idx;
  File cache=seerahFile(idx);
  if(cache.exists()&&cache.length()>10000)playUrl(cache.getAbsolutePath(),Seerah.AUDIO[idx][0]);
  else playUrl(Seerah.AUDIO[idx][2],Seerah.AUDIO[idx][0]);
 }
 void seerahListDialog(boolean favOnly){
  LinearLayout box=col();box.setPadding(dp(8),dp(4),dp(8),dp(8));
  int shown=0;
  for(int i=0;i<Seerah.AUDIO.length;i++){final int idx=i;
   if(favOnly&&!P.getBoolean("fav_seerah_"+idx,false))continue;
   shown++;
   boolean cur=player!=null&&seerahAudioIdx==idx;
   LinearLayout r=row();r.setPadding(dp(8),dp(10),dp(8),dp(10));
   r.addView(iconCircle(cur&&audioPlaying()?"pause":"play",cur?GOLD:CARD2,cur?0xFF1C2A1A:ACC,40));
   LinearLayout lt=col();lt.setPadding(dp(10),0,dp(6),0);
   lt.addView(tv(num(idx+1)+". "+Seerah.AUDIO[idx][0],14.5f,TX,true));
   lt.addView(tv(cur?(audioPlaying()?L("● চলছে","● Playing"):L("Pause করা আছে","Paused"))
     :isSeerahDownloaded(idx)?L("⬇ Download করা","⬇ Downloaded")
     :L("শাইখ সাইফুদ্দিন বেলাল মাদানি","Sheikh Saifuddin Belal Madani"),12,MUT,false));
   r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
   if(P.getBoolean("fav_seerah_"+idx,false))r.addView(iconCircle("heart",GOLD,0xFF1C2A1A,30));
   r.setContentDescription(Seerah.AUDIO[idx][0]);
   box.addView(r);
   if(idx<Seerah.AUDIO.length-1)addDivider(box);
   r.setOnClickListener(v->{if(playerOptionsDlg!=null&&playerOptionsDlg.isShowing())playerOptionsDlg.dismiss();
    openSeerahPlayer(idx);});
  }
  if(shown==0)box.addView(tv(L("এখনো কোনো lecture Favourite করা হয়নি। Player-এর ♥ চাপলেই এখানে আসবে।",
    "No favourite lectures yet. Tap ♥ in the player to add one."),14,MUT,false));
  ScrollView sv=new ScrollView(this);sv.addView(box);
  playerOptionsDlg=dlg().setTitle(favOnly?L("♥ Favourite lecture","♥ Favourite lectures")
    :L("সব সীরাত lecture","All Seerah lectures")).setView(sv)
   .setNegativeButton(L("বন্ধ","Close"),null).show();
 }
 void downloadSeerah(int idx){
  File cache=seerahFile(idx);
  if(cache.exists()&&cache.length()>10000){toast(L("আগেই download করা আছে ✓","Already downloaded ✓"));return;}
  TextView prog=tv(L("Download হচ্ছে… ০%","Downloading… 0%"),15,TX,true);
  prog.setPadding(dp(24),dp(16),dp(24),dp(8));
  ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  bar.setMax(100);bar.setPadding(dp(24),0,dp(24),dp(16));
  LinearLayout box=col();box.addView(prog);box.addView(bar);
  final boolean[] cancelled={false};
  Dialog dlg=dlg().setTitle(Seerah.AUDIO[idx][0]).setView(box)
   .setNegativeButton(L("বাতিল","Cancel"),(d,w)->cancelled[0]=true).create();
  dlg.setCancelable(false);dlg.show();
  new Thread(()->{File tmp=new File(downloadDir(),"tmp_seerah_"+idx+".mp3");
   try{HttpURLConnection con=(HttpURLConnection)new URL(Seerah.AUDIO[idx][2]).openConnection();
    con.setConnectTimeout(15000);con.setReadTimeout(60000);
    con.setRequestProperty("User-Agent","MyRamadan/"+VERSION+" (Android)");
    if(con.getResponseCode()!=200)throw new IOException();
    long total=con.getContentLengthLong(),done=0;
    InputStream is=con.getInputStream();FileOutputStream os=new FileOutputStream(tmp);
    byte[] buf=new byte[16384];int n;
    while((n=is.read(buf))>0){if(cancelled[0]){os.close();is.close();tmp.delete();
      H.post(()->{try{dlg.dismiss();}catch(Exception ignored){}
       toast(L("Download বাতিল হয়েছে","Download cancelled"));});return;}
     os.write(buf,0,n);done+=n;
     if(total>0){final int pct=(int)(done*100/total);
      H.post(()->{bar.setProgress(pct);
       prog.setText(L("Download হচ্ছে… ","Downloading… ")+num(pct)+"%");});}}
    os.close();is.close();
    if(tmp.length()<=10000||!tmp.renameTo(cache))throw new IOException();
    H.post(()->{try{dlg.dismiss();}catch(Exception ignored){}
     toast(L("Download হয়েছে ✓ এখন offline চলবে","Downloaded ✓ plays offline"));
     if(screen.equals("seerahplayer")||screen.equals("seerah"))show(screen,false,true);});
   }catch(Exception e){try{tmp.delete();}catch(Exception ignored){}
    H.post(()->{try{dlg.dismiss();}catch(Exception ignored){}
     toast(L("Download হয়নি — internet check করুন","Download failed"));});}}).start();
 }
 void reopenSeerahOptions(int idx){
  if(playerOptionsDlg!=null&&playerOptionsDlg.isShowing())playerOptionsDlg.dismiss();
  show("seerahplayer",false,true);seerahPlayerOptions(idx);}
 void seerahPlayerOptions(int idx){
  LinearLayout box=col();box.setPadding(dp(16),dp(6),dp(16),dp(10));
  box.addView(heading(L("Speed","Speed"),16,TX));
  TextView[] speedChips=new TextView[4];float[] speeds={0.75f,1f,1.25f,1.5f};
  for(int i=0;i<speeds.length;i++){final float sp=speeds[i];
   speedChips[i]=optChip(sp+"x",P.getFloat("audio_speed",1f)==sp);
   speedChips[i].setOnClickListener(v->{P.edit().putFloat("audio_speed",sp).apply();
    if(player!=null&&audioPrepared)try{player.setPlaybackParams(player.getPlaybackParams().setSpeed(sp));}catch(Exception e){}
    reopenSeerahOptions(idx);});}
  optRow(box,speedChips);
  LinearLayout anRow=row();
  TextView anChip=optChip(L("পরের lecture নিজে চলবে","Auto next lecture"),P.getBoolean("seerah_autonext",true));
  anChip.setOnClickListener(v->{P.edit().putBoolean("seerah_autonext",!P.getBoolean("seerah_autonext",true)).apply();reopenSeerahOptions(idx);});
  anRow.addView(anChip,new LinearLayout.LayoutParams(0,-2,1));box.addView(anRow);
  box.addView(heading(L("Volume","Volume"),16,TX));
  LinearLayout volRow=row();volRow.addView(iconCircle("volume",CARD2,ACC,40));
  SeekBar vol=new SeekBar(this);vol.setMax(100);vol.setProgress(P.getInt("audio_volume",100));
  vol.setProgressTintList(android.content.res.ColorStateList.valueOf(ACC));
  vol.setThumbTintList(android.content.res.ColorStateList.valueOf(ACC));
  vol.setPadding(dp(12),dp(8),dp(12),dp(8));
  vol.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar sb,int pr,boolean user){
    P.edit().putInt("audio_volume",pr).apply();applyVolume();}
   public void onStartTrackingTouch(SeekBar sb){}
   public void onStopTrackingTouch(SeekBar sb){}});
  volRow.addView(vol,new LinearLayout.LayoutParams(0,-2,1));box.addView(volRow);
  box.addView(heading("Equalizer",16,TX));
  String[] eqs={"Normal","Bass","Voice","Treble"};TextView[] eqChips=new TextView[eqs.length];
  for(int i=0;i<eqs.length;i++){final String eq=eqs[i];
   eqChips[i]=optChip(eq,eq.equals(P.getString("audio_eq","Normal")));
   eqChips[i].setOnClickListener(v->{P.edit().putString("audio_eq",eq).apply();applyEqualizer();reopenSeerahOptions(idx);});}
  optRow(box,eqChips);
  box.addView(heading(L("Sleep timer","Sleep timer"),16,TX));
  int[] sleepMins={0,5,10,15,30,60};
  for(int base=0;base<sleepMins.length;base+=3){
   TextView[] rowChips=new TextView[3];
   for(int i=0;i<3;i++){final int mm=sleepMins[base+i];
    rowChips[i]=optChip(mm==0?L("বন্ধ","Off"):num(mm)+" "+L("মিনিট","min"),sleepMinutes==mm);
    rowChips[i].setOnClickListener(v->{setSleepTimer(mm);reopenSeerahOptions(idx);});}
   optRow(box,rowChips);}
  box.addView(heading(L("সময় bookmark","Time bookmark"),16,TX));
  int bmMs=P.getInt("seerah_bm_"+idx,0);
  LinearLayout bmRow=row();
  Button bmSave=btn(L("সময় bookmark","Bookmark time"),false);
  bmSave.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,14);
  bmSave.setPadding(dp(8),dp(10),dp(8),dp(10));bmSave.setSingleLine(true);
  bmSave.setOnClickListener(v->{if(player!=null&&audioPrepared&&seerahAudioIdx==idx){
    P.edit().putInt("seerah_bm_"+idx,player.getCurrentPosition()).apply();
    toast(L("সময় bookmark হয়েছে ✓","Time bookmarked ✓"));reopenSeerahOptions(idx);}
   else toast(L("আগে lecture চালান","Play the lecture first"));});
  bmRow.addView(bmSave,new LinearLayout.LayoutParams(0,-2,1));
  if(bmMs>0){Button bmGo=btn("▶ "+fmtMs(bmMs),false);
   bmGo.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,14);
   bmGo.setPadding(dp(8),dp(10),dp(8),dp(10));bmGo.setSingleLine(true);
   bmGo.setOnClickListener(v->{if(player!=null&&audioPrepared&&seerahAudioIdx==idx)player.seekTo(bmMs);
    else{P.edit().putInt("seerah_resume_"+idx,bmMs).apply();
     if(playerOptionsDlg!=null&&playerOptionsDlg.isShowing())playerOptionsDlg.dismiss();
     openSeerahPlayer(idx);}});
   bmRow.addView(bmGo,new LinearLayout.LayoutParams(0,-2,0.8f));}
  box.addView(bmRow);
  ScrollView sv=new ScrollView(this);sv.setFillViewport(true);sv.addView(box);
  playerOptionsDlg=dlg().setTitle(L("Player option","Player options")).setView(sv)
   .setNegativeButton(L("বন্ধ","Close"),null).show();
  if(playerOptionsDlg.getWindow()!=null){
   int w=Math.min(getResources().getDisplayMetrics().widthPixels-dp(24),dp(440));
   playerOptionsDlg.getWindow().setLayout(w,-2);}}
 void pageSeerahPlayer(){
  // Same one-page layout as the Quran player: artwork, title, seek,
  // transport, -10/speed/+10, then four clear actions. Nothing extra.
  float dens=getResources().getDisplayMetrics().density;
  float widthDp=getResources().getDisplayMetrics().widthPixels/dens;
  float heightDp=getResources().getDisplayMetrics().heightPixels/dens;
  boolean compact=heightDp<860;
  int[] th=playerThemeColors();int pAccent=th[3],pCard=th[4],pTx=th[5],pMut=th[6];
  GradientDrawable pbg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{th[0],th[1],th[2]});page.setBackground(pbg);
  page.setPadding(dp(16),dp(6),dp(16),dp(16));
  final int idx=Math.max(0,Math.min(Seerah.AUDIO.length-1,curSeerahAudio));
  String[] a=Seerah.AUDIO[idx];
  LinearLayout top=row();
  LinearLayout bk=iconCircle("back",pCard,pAccent,42);bk.setContentDescription(L("পেছনে","Back"));
  bk.setOnClickListener(v->onBackPressed());top.addView(bk);
  TextView lab=tv(L("সীরাত lecture","Seerah lecture"),13,pAccent,true);lab.setGravity(Gravity.CENTER);
  lab.setLetterSpacing(0.14f);top.addView(lab,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout opt=iconCircle("gear",pCard,pAccent,42);
  opt.setContentDescription(L("Player option","Player options"));
  opt.setOnClickListener(v->seerahPlayerOptions(idx));top.addView(opt);
  page.addView(top);
  boolean roomy=heightDp>=780;
  int playSize=roomy?92:84;
  int artDp=(int)Math.max(196,Math.min(340,Math.min(widthDp-36,heightDp-(compact?512:490))));
  FrameLayout artWrap=new FrameLayout(this);
  LinearLayout.LayoutParams awlp=new LinearLayout.LayoutParams(dp(artDp),dp(artDp));
  awlp.gravity=Gravity.CENTER_HORIZONTAL;awlp.setMargins(0,dp(roomy?14:compact?6:12),0,dp(4));
  artWrap.setLayoutParams(awlp);
  playerArt=new PlayerArtView(L("সীরাত","Seerah"),
   L("Lecture ","Lecture ")+num(idx+1)+" / "+num(Seerah.AUDIO.length));
  playerArt.maxDp=artDp;
  artWrap.addView(playerArt,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout loadPill=audioLoadingPill(pAccent,pCard,pTx);
  FrameLayout.LayoutParams llp=new FrameLayout.LayoutParams(-2,-2);
  llp.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;
  llp.setMargins(dp(12),0,dp(12),dp(16));
  loadPill.setLayoutParams(llp);artWrap.addView(loadPill);
  page.addView(artWrap);
  LinearLayout tr=row();tr.setPadding(0,dp(roomy?10:compact?2:6),0,0);
  LinearLayout slp=iconCircle("clock",sleepMinutes>0?pAccent:pCard,sleepMinutes>0?0xFF1C2A1A:pMut,46);
  slp.setContentDescription(L("Sleep timer","Sleep timer"));
  slp.setOnClickListener(v->{pickSleepTimerSeerah(idx);});tr.addView(slp);
  LinearLayout tc=col();tc.setPadding(dp(8),0,dp(8),0);
  TextView ttl=heading(a[0],roomy?21:19,pTx);ttl.setGravity(Gravity.CENTER);
  ttl.setMaxLines(2);tc.addView(ttl);
  audioState=tv(L("শাইখ সাইফুদ্দিন বেলাল মাদানি","Sheikh Saifuddin Belal Madani"),13,pMut,false);
  audioState.setGravity(Gravity.CENTER);audioState.setMaxLines(1);
  audioState.setEllipsize(android.text.TextUtils.TruncateAt.END);tc.addView(audioState);
  TextView meta=tv(L("Lecture ","Lecture ")+num(idx+1)+" / "+num(Seerah.AUDIO.length)
   +(isSeerahDownloaded(idx)?" • "+L("⬇ Download করা","⬇ Downloaded"):""),12,pMut,false);
  meta.setGravity(Gravity.CENTER);meta.setMaxLines(1);tc.addView(meta);
  tr.addView(tc,new LinearLayout.LayoutParams(0,-2,1));
  boolean fav=P.getBoolean("fav_seerah_"+idx,false);
  LinearLayout fv=iconCircle("heart",fav?pAccent:pCard,fav?0xFF1C2A1A:pMut,46);
  fv.setContentDescription(L("Favourite","Favourite"));
  fv.setOnClickListener(v->{P.edit().putBoolean("fav_seerah_"+idx,!fav).apply();
   toast(!fav?L("Favourite list-এ save হয়েছে ♥","Saved to Favourite list ♥")
             :L("Favourite list থেকে বাদ দেওয়া হয়েছে","Removed from Favourite list"));
   show("seerahplayer",false,true);});
  tr.addView(fv);
  page.addView(tr);
  audioSeek=new SeekBar(this);audioSeek.setMax(1000);audioSeek.setProgress(0);
  audioSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(pAccent));
  audioSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(pAccent));
  audioSeek.setPadding(dp(12),dp(roomy?16:compact?8:14),dp(12),dp(0));
  audioSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar sb,int pr,boolean user){
    if(user&&player!=null&&audioPrepared)try{int d0=player.getDuration();
     if(d0>0&&audioTimeCur!=null)audioTimeCur.setText(fmtMs((int)((long)d0*pr/1000)));}catch(Exception ignored){}}
   public void onStartTrackingTouch(SeekBar sb){audioSeeking=true;}
   public void onStopTrackingTouch(SeekBar sb){audioSeeking=false;
    if(player!=null&&audioPrepared)try{int d0=player.getDuration();
     if(d0>0)player.seekTo((int)((long)d0*sb.getProgress()/1000));}catch(Exception ignored){}}});
  page.addView(audioSeek);
  LinearLayout trow=row();
  audioTimeCur=tv("০:০০",13,pMut,true);audioTimeCur.setSingleLine(true);trow.addView(audioTimeCur);
  ayahNowTxt=tv(L("Lecture ","Lecture ")+num(idx+1)+" / "+num(Seerah.AUDIO.length),12,pAccent,true);
  ayahNowTxt.setGravity(Gravity.CENTER);ayahNowTxt.setSingleLine(true);
  trow.addView(ayahNowTxt,new LinearLayout.LayoutParams(0,-2,1));
  audioTimeDur=tv("০:০০",13,pMut,true);audioTimeDur.setSingleLine(true);trow.addView(audioTimeDur);
  page.addView(trow);
  waveView=null;audioTime=null;
  LinearLayout controls=row();controls.setGravity(Gravity.CENTER);
  controls.setPadding(0,dp(roomy?14:compact?6:12),0,0);
  boolean rep=P.getBoolean("audio_repeat",false);
  LinearLayout rp=iconCircle("repeat",rep?pAccent:pCard,rep?0xFF1C2A1A:pAccent,roomy?52:48);
  rp.setContentDescription("Repeat");
  rp.setOnClickListener(v->{boolean nv=!P.getBoolean("audio_repeat",false);
   P.edit().putBoolean("audio_repeat",nv).apply();
   if(player!=null)try{player.setLooping(nv);}catch(Exception ignored){}
   toast(nv?L("Repeat চালু","Repeat on"):L("Repeat বন্ধ","Repeat off"));
   show("seerahplayer",false,true);});
  controls.addView(rp);addGapH(controls,6);
  LinearLayout pv=iconCircle("prev",pCard,pAccent,roomy?56:52);
  pv.setContentDescription(L("আগের lecture","Previous lecture"));
  pv.setOnClickListener(v->{if(idx>0)playSeerahByIndex(idx-1);
   else toast(L("এটাই প্রথম lecture","This is the first lecture"));});
  controls.addView(pv);addGapH(controls,6);
  Button play=btn(audioPlaying()&&seerahAudioIdx==idx?"❚❚":"▶",true);
  play.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,32);
  play.setPadding(0,0,0,0);play.setMinimumHeight(0);play.setMinimumWidth(0);
  play.setLayoutParams(new LinearLayout.LayoutParams(dp(playSize),dp(playSize)));
  play.setBackground(round(pAccent,playSize/2,0));play.setElevation(dp(9));
  play.setContentDescription(L("Play / Pause","Play / Pause"));
  audioPlayIcon=play;
  play.setOnClickListener(v->toggleSeerahAudio(idx));
  controls.addView(play);addGapH(controls,6);
  LinearLayout nx=iconCircle("next",pCard,pAccent,roomy?56:52);
  nx.setContentDescription(L("পরের lecture","Next lecture"));
  nx.setOnClickListener(v->{if(idx<Seerah.AUDIO.length-1)playSeerahByIndex(idx+1);
   else toast(L("এটাই শেষ lecture","This is the last lecture"));});
  controls.addView(nx);addGapH(controls,6);
  boolean sh=P.getBoolean("audio_shuffle",false);
  LinearLayout sf=iconCircle("shuffle",sh?pAccent:pCard,sh?0xFF1C2A1A:pAccent,roomy?52:48);
  sf.setContentDescription("Shuffle");
  sf.setOnClickListener(v->{boolean nv=!P.getBoolean("audio_shuffle",false);
   P.edit().putBoolean("audio_shuffle",nv).apply();
   toast(nv?L("Shuffle চালু","Shuffle on"):L("Shuffle বন্ধ","Shuffle off"));
   show("seerahplayer",false,true);});
  controls.addView(sf);
  page.addView(controls);
  LinearLayout sub=row();sub.setGravity(Gravity.CENTER);
  sub.setPadding(0,dp(roomy?12:compact?6:10),0,0);
  LinearLayout bk10=iconCircle("rewind",pCard,pAccent,roomy?52:48);
  bk10.setContentDescription(L("১০ সেকেন্ড পিছনে","Back 10 seconds"));
  bk10.setOnClickListener(v->seekAudio(-10000));sub.addView(bk10);
  TextView bkLab=tv(L("১০","10"),12,pMut,true);bkLab.setPadding(dp(4),0,0,0);sub.addView(bkLab);
  float curSp=P.getFloat("audio_speed",1f);
  TextView spChip=chip((curSp==1f?"1.0":String.valueOf(curSp))+"x",true);
  spChip.setSingleLine(true);spChip.setPadding(dp(18),dp(9),dp(18),dp(9));
  spChip.setContentDescription(L("Speed বদলান","Change speed"));
  spChip.setOnClickListener(v->{float[] speeds={0.75f,1f,1.25f,1.5f};float cur=P.getFloat("audio_speed",1f);
   float nv=1f;for(int i=0;i<speeds.length;i++)if(speeds[i]==cur)nv=speeds[(i+1)%speeds.length];
   P.edit().putFloat("audio_speed",nv).apply();
   if(player!=null&&audioPrepared)try{player.setPlaybackParams(player.getPlaybackParams().setSpeed(nv));}catch(Exception e){}
   toast("Speed "+nv+"x");show("seerahplayer",false,true);});
  LinearLayout.LayoutParams spLp=new LinearLayout.LayoutParams(-2,-2);
  spLp.setMargins(dp(20),0,dp(20),0);spChip.setLayoutParams(spLp);sub.addView(spChip);
  TextView fwLab=tv(L("১০","10"),12,pMut,true);fwLab.setPadding(0,0,dp(4),0);sub.addView(fwLab);
  LinearLayout fw10=iconCircle("forward",pCard,pAccent,roomy?52:48);
  fw10.setContentDescription(L("১০ সেকেন্ড সামনে","Forward 10 seconds"));
  fw10.setOnClickListener(v->seekAudio(10000));sub.addView(fw10);
  page.addView(sub);
  LinearLayout actions=row();actions.setPadding(0,dp(roomy?14:compact?6:12),0,0);
  actions.addView(playerAction("download","Download",isSeerahDownloaded(idx),pAccent,pCard,pMut,
   v->downloadSeerah(idx)),new LinearLayout.LayoutParams(0,-2,1));
  actions.addView(playerAction("list",L("সব lecture","All lectures"),false,pAccent,pCard,pMut,
   v->seerahListDialog(false)),new LinearLayout.LayoutParams(0,-2,1));
  actions.addView(playerAction("heart",L("Favourite","Favourite"),fav,pAccent,pCard,pMut,
   v->seerahListDialog(true)),new LinearLayout.LayoutParams(0,-2,1));
  actions.addView(playerAction("book",L("জীবনী পড়ুন","Read Seerah"),false,pAccent,pCard,pMut,
   v->show("seerah",true)),new LinearLayout.LayoutParams(0,-2,1));
  page.addView(actions);
  startAudioTicker();
 }
 void pickSleepTimerSeerah(int idx){
  String[] items={L("বন্ধ","Off"),num(5)+" "+L("মিনিট","min"),num(10)+" "+L("মিনিট","min"),
   num(15)+" "+L("মিনিট","min"),num(30)+" "+L("মিনিট","min"),num(60)+" "+L("মিনিট","min")};
  int[] mins={0,5,10,15,30,60};
  dlg().setTitle(L("Sleep timer","Sleep timer"))
   .setItems(items,(d,w)->{setSleepTimer(mins[w]);
    if(screen.equals("seerahplayer"))show("seerahplayer",false,true);})
   .setNegativeButton(L("বন্ধ","Close"),null).show();}

 // ---------- SEERAH (Prophet's biography, A-Z by chapter) ----------
 void pageSeerah(){
  hero(L("নবীজি (সা.)-এর জীবনী","Seerah of the Prophet"),
   L("হযরত মুহাম্মদ (সাল্লাল্লাহু আলাইহি ওয়াসাল্লাম) — জন্ম থেকে ওফাত, অধ্যায় অনুযায়ী",
     "Muhammad (peace be upon him) — birth to passing, chapter by chapter"));
  // Real human Bangla lectures (no AI voice) — tap to listen like a surah
  LinearLayout ac=styledCard(dark?0xFF0B3527:0xFFE9EFE0,GOLD);
  ac.addView(heading(L("শুনুন — সীরাত lecture (আসল মানুষের কণ্ঠ)","Listen — Seerah lectures (real human voice)"),17,TX));
  ac.addView(tv(L("বক্তা: শাইখ সাইফুদ্দিন বেলাল মাদানি। যেকোনোটায় tap করলেই সূরার মতো বড় player খুলবে — seek, আগের/পরের, speed, download সব ওখানে।",
   "Speaker: Sheikh Saifuddin Belal Madani. Tap any lecture for the full player — seek, previous/next, speed and download, just like a surah."),12.5f,MUT,false));
  for(int i=0;i<Seerah.AUDIO.length;i++){final int idx=i;String[] a=Seerah.AUDIO[i];
   boolean cur=player!=null&&seerahAudioIdx==idx;
   LinearLayout ar=row();ar.setPadding(dp(2),dp(9),dp(2),dp(9));
   ar.addView(iconCircle(cur&&audioPlaying()?"pause":"play",cur?GOLD:CARD2,cur?0xFF1C2A1A:ACC,44));
   LinearLayout at=col();at.setPadding(dp(12),0,dp(8),0);
   at.addView(tv(num(idx+1)+". "+a[0],15,TX,true));
   at.addView(tv(cur?(audioPlaying()?L("● চলছে","● Playing"):L("Pause করা আছে","Paused"))
    :isSeerahDownloaded(idx)?L("⬇ Download করা — offline চলবে","⬇ Downloaded — plays offline")
    :L("শাইখ সাইফুদ্দিন বেলাল মাদানি","Sheikh Saifuddin Belal Madani"),12.5f,cur?GOLD:MUT,false));
   ar.addView(at,new LinearLayout.LayoutParams(0,-2,1));
   if(P.getBoolean("fav_seerah_"+idx,false))ar.addView(iconCircle("heart",GOLD,0xFF1C2A1A,32));
   ar.addView(iconCircle("chevright",CARD2,ACC,32));
   ar.setContentDescription(a[0]);
   ar.setOnClickListener(v->openSeerahPlayer(idx));
   ac.addView(ar);
   if(idx<Seerah.AUDIO.length-1)addDivider(ac);}
  page.addView(ac);
  // Date-by-date timeline of the major events
  LinearLayout tc=styledCard(CARD,LINE);
  tc.addView(heading(L("তারিখ অনুযায়ী সব বড় ঘটনা","All major events by date"),17,TX));
  tc.addView(tv(L("জন্ম থেকে ওফাত পর্যন্ত ধারাবাহিকভাবে — বিস্তারিত নিচের অধ্যায়গুলোতে।",
   "In order, birth to passing — details in the chapters below."),12.5f,MUT,false));
  for(String[] ev:Seerah.TIMELINE){
   LinearLayout er=row();er.setPadding(dp(2),dp(6),dp(2),dp(6));
   TextView dt=tv(ev[0],12.5f,GOLD,true);dt.setMinWidth(dp(118));er.addView(dt);
   er.addView(tv(ev[1],13.5f,TX,false),new LinearLayout.LayoutParams(0,-2,1));
   tc.addView(er);}
  page.addView(tc);
  LinearLayout ch=styledCard(dark?0xFF0B3527:0xFFE9EFE0,GOLD);
  ch.addView(heading(L("অধ্যায় অনুযায়ী full details","Full details chapter by chapter"),17,TX));
  ch.addView(tv(L("প্রতিটা অধ্যায়ে ঘটনা ধরে ধরে বিস্তারিত বিবরণ।","Every chapter walks through its events in detail."),12.5f,MUT,false));
  page.addView(ch);
  for(int i=0;i<Seerah.CHAPTERS.length;i++){final int idx=i;
   LinearLayout cd=card();LinearLayout r=row();
   FrameLayout numF=new FrameLayout(this);
   numF.setBackground(round(dark?0xFF2C5B44:0xFFDCE6D2,23,GOLD));
   numF.setLayoutParams(new LinearLayout.LayoutParams(dp(46),dp(46)));
   TextView num=tv(num(i+1),15,dark?0xFFF3EBD8:DEEP,true);num.setGravity(Gravity.CENTER);
   FrameLayout.LayoutParams nlp=new FrameLayout.LayoutParams(-2,-2);nlp.gravity=Gravity.CENTER;
   numF.addView(num,nlp);r.addView(numF);
   LinearLayout lt=col();lt.setPadding(dp(12),0,dp(8),0);
   lt.addView(tv(Seerah.CHAPTERS[i][0],16.5f,TX,true));
   lt.addView(tv(Seerah.CHAPTERS[i][1],12.5f,MUT,false));
   r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
   r.addView(iconCircle("chevright",CARD2,ACC,34));
   cd.addView(r);
   cd.setOnClickListener(v->{seerahIdx=idx;show("seerahch",true);});
   page.addView(cd);}
  LinearLayout src=styledCard(CARD2,LINE);
  src.addView(tv(Seerah.SOURCE,13,MUT,false));page.addView(src);
 }
 void pageSeerahChapter(){
  int idx=Math.max(0,Math.min(Seerah.CHAPTERS.length-1,seerahIdx));
  hero(num(idx+1)+". "+Seerah.CHAPTERS[idx][0],Seerah.CHAPTERS[idx][1]);
  LinearLayout c=styledCard(CARD,LINE);
  for(String para:Seerah.CHAPTERS[idx][2].split("\n\n")){
   TextView t=tv(para,16,TX,false);t.setLineSpacing(dp(6),1.35f);
   t.setPadding(0,dp(5),0,dp(5));c.addView(t);}
  if(idx<Seerah.DETAIL.length&&!Seerah.DETAIL[idx].isEmpty()){
   TextView dh=tv(L("ঘটনা ধরে ধরে বিস্তারিত","Event by event in detail"),17,GOLD,true);
   dh.setPadding(0,dp(12),0,dp(2));c.addView(dh);
   for(String para:Seerah.DETAIL[idx].split("\n\n")){
    TextView t=tv(para,16,TX,false);t.setLineSpacing(dp(6),1.35f);
    t.setPadding(0,dp(5),0,dp(5));c.addView(t);}}
  if(idx<Seerah.DETAIL2.length&&!Seerah.DETAIL2[idx].isEmpty()){
   TextView dh2=tv(L("আরও বিস্তারিত ঘটনা","More events in detail"),17,GOLD,true);
   dh2.setPadding(0,dp(12),0,dp(2));c.addView(dh2);
   for(String para:Seerah.DETAIL2[idx].split("\n\n")){
    TextView t=tv(para,16,TX,false);t.setLineSpacing(dp(6),1.35f);
    t.setPadding(0,dp(5),0,dp(5));c.addView(t);}}
  page.addView(c);
  LinearLayout nav=row();nav.setPadding(dp(14),dp(4),dp(14),dp(4));
  if(idx>0){Button prev=btn("‹ "+L("আগের অধ্যায়","Previous"),false);
   prev.setOnClickListener(v->{seerahIdx=idx-1;show("seerahch",false);});
   nav.addView(prev,new LinearLayout.LayoutParams(0,-2,1));}
  if(idx<Seerah.CHAPTERS.length-1){Button next=btn(L("পরের অধ্যায়","Next")+" ›",true);
   next.setOnClickListener(v->{seerahIdx=idx+1;show("seerahch",false);});
   nav.addView(next,new LinearLayout.LayoutParams(0,-2,1));}
  page.addView(nav);
  LinearLayout src=styledCard(CARD2,LINE);
  src.addView(tv(Seerah.SOURCE,13,MUT,false));page.addView(src);
 }
 // ---------- FIVE PILLARS ----------
 void pagePillars(){
  hero(L("ইসলামের পাঁচ স্তম্ভ","Five Pillars of Islam"),
   L("tap করলেই সংক্ষিপ্ত বিবরণ","Tap any pillar for a short summary"));
  for(int i=0;i<Seerah.PILLARS.length;i++){final int idx=i;
   LinearLayout cd=styledCard(CARD,GOLD);LinearLayout r=row();
   r.addView(iconCircle(Seerah.PILLARS[i][0],GOLD,0xFF1C2A1A,54));
   LinearLayout lt=col();lt.setPadding(dp(14),0,dp(8),0);
   lt.addView(heading(num(i+1)+". "+Seerah.PILLARS[i][1],18,TX));
   lt.addView(tv(Seerah.PILLARS[i][2],13,MUT,false));
   r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
   r.addView(iconCircle("chevright",CARD2,ACC,34));
   cd.addView(r);
   cd.setOnClickListener(v->{pillarIdx=idx;show("pillar",true);});
   page.addView(cd);}
 }
 void pagePillar(){
  int idx=Math.max(0,Math.min(Seerah.PILLARS.length-1,pillarIdx));
  hero(Seerah.PILLARS[idx][1],Seerah.PILLARS[idx][2]);
  LinearLayout c=styledCard(CARD,LINE);
  LinearLayout hr=row();hr.setGravity(Gravity.CENTER);
  hr.addView(iconCircle(Seerah.PILLARS[idx][0],GOLD,0xFF1C2A1A,64));
  c.addView(hr);
  for(String para:Seerah.PILLARS[idx][3].split("\n\n")){
   TextView t=tv(para,16,TX,false);t.setLineSpacing(dp(6),1.35f);
   t.setPadding(0,dp(6),0,dp(2));c.addView(t);}
  if(idx==3){Button z=btn(L("যাকাত হিসাব করুন","Calculate zakat"),true);
   z.setOnClickListener(v->show("zakat",true));c.addView(z);}
  page.addView(c);
 }
 // ---------- DOWNLOADS & PLAYLIST ----------
 LinearLayout surahRow(int n,String sub,View.OnClickListener rowClick,
     String actIcon,View.OnClickListener actClick){
  LinearLayout cd=card();LinearLayout r=row();
  FrameLayout numF=new FrameLayout(this);
  numF.setBackground(round(dark?0xFF2C5B44:0xFFDCE6D2,23,0));
  numF.setLayoutParams(new LinearLayout.LayoutParams(dp(46),dp(46)));
  TextView num=tv(num(n),15,dark?0xFFF3EBD8:DEEP,true);num.setGravity(Gravity.CENTER);
  FrameLayout.LayoutParams nlp=new FrameLayout.LayoutParams(-2,-2);nlp.gravity=Gravity.CENTER;
  numF.addView(num,nlp);r.addView(numF);
  LinearLayout lt=col();lt.setPadding(dp(12),0,dp(6),0);
  lt.addView(tv(L("সূরা ","Surah ")+Data.SURAH_BN[n-1],16.5f,TX,true));
  lt.addView(tv(sub,12.5f,MUT,false));
  r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout playB=iconCircle("play",GOLD,0xFF1C2A1A,46);
  playB.setContentDescription(L("তিলাওয়াত শুনুন","Listen"));
  clickTree(playB,v->openPlayer(n,screen.equals("playlist")));
  r.addView(playB);
  if(actIcon!=null){addGapH(r,8);
   LinearLayout act=iconCircle(actIcon,CARD2,ACC,46);
   clickTree(act,actClick);r.addView(act);}
  cd.addView(r);
  if(rowClick!=null)cd.setOnClickListener(rowClick);
  return cd;}
 void pageDownloads(){
  java.util.List<Integer> dl=downloadedSurahs();
  long total=0;for(int n:dl)total+=downloadFile(curReciter(),n).length();
  hero(L("Download করা সূরা","Downloaded Surahs"),
   dl.isEmpty()?L("এখনো কোনো সূরা download করা হয়নি","No surah downloaded yet")
    :num(dl.size())+L("টি সূরা • মোট "," surahs • total ")+fileSize(total)
     +L(" • offline চলবে ইনশাআল্লাহ"," • plays offline"));
  if(dl.isEmpty()){
   LinearLayout c=styledCard(CARD,LINE);
   c.addView(tv(L("সূরার page বা player থেকে Download চাপলেই সূরা এখানে আসবে। Download করা সূরা internet ছাড়াই চলবে।",
    "Tap Download on a surah page or in the player and it will appear here. Downloaded surahs play without internet."),15,TX,false));
   Button go=btn(L("কুরআন page-এ যান","Go to Quran"),true);
   go.setOnClickListener(v->show("quran",true));c.addView(go);page.addView(c);return;}
  LinearLayout acts=row();acts.setPadding(dp(14),dp(2),dp(14),dp(2));
  Button playAll=btn("▶ "+L("সব চালান","Play all"),true);
  playAll.setOnClickListener(v->openPlayer(dl.get(0),false));
  acts.addView(playAll,new LinearLayout.LayoutParams(0,-2,1));
  page.addView(acts);
  for(int n:dl){final int fn=n;
   page.addView(surahRow(n,reciterName()+" • "+fileSize(downloadFile(curReciter(),n).length())
     +" • "+L("offline চলবে","offline"),
    v->{curSurah=fn;show("surah",true);},
    "trash",v->dlg().setTitle(L("Download মুছবেন?","Delete download?"))
     .setMessage(L("সূরা ","Surah ")+Data.SURAH_BN[fn-1]
      +L(" phone থেকে মুছে যাবে। পরে আবার download করা যাবে।"," will be removed from the phone. You can download it again later."))
     .setPositiveButton(L("হ্যাঁ, মুছুন","Yes, delete"),(d,w)->{
       downloadFile(curReciter(),fn).delete();show("downloads",false,true);
       toast(L("Download মুছে গেছে","Download deleted"));})
     .setNegativeButton(L("না","No"),null).show()));}
 }
 void pagePlaylist(){
  ensurePlaylists();
  java.util.List<Integer> pl=activePlaylistList();
  hero("Playlist",playlistName(activePlaylist())+" • "
   +(pl.isEmpty()?L("খালি","empty")
   :num(pl.size())+L("টি সূরা পরপর চলবে ইনশাআল্লাহ"," surahs will play one after another")));
  // all playlists: tap to open, plus create a new one
  LinearLayout allc=styledCard(CARD,LINE);
  allc.addView(heading(L("সব Playlist","All playlists"),17,TX));
  for(int i=0;i<playlistCount();i++){final int idx=i;boolean act=idx==activePlaylist();
   LinearLayout r=row();r.setPadding(dp(2),dp(9),dp(2),dp(9));
   r.addView(iconCircle("list",act?GOLD:CARD2,act?0xFF1C2A1A:ACC,42));
   LinearLayout t=col();t.setPadding(dp(12),0,dp(8),0);
   t.addView(tv(playlistName(i)+(act?" ✓":""),15.5f,TX,true));
   t.addView(tv(num(playlistList(i).size())+L("টি সূরা"," surahs"),12.5f,MUT,false));
   r.addView(t,new LinearLayout.LayoutParams(0,-2,1));
   r.addView(tv("›",20,MUT,false));
   r.setOnClickListener(v->{P.edit().putInt("playlist_active",idx).apply();
    show("playlist",false,true);});
   allc.addView(r);}
  EditText newName=new EditText(this);
  newName.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);newName.setTypeface(SANS);
  newName.setHint(L("নতুন Playlist-এর নাম লিখুন…","New playlist name…"));
  newName.setTextColor(TX);newName.setHintTextColor(MUT);
  allc.addView(newName);
  Button mkPl=btn("＋ "+L("নতুন Playlist যোগ করুন","Add new playlist"),true);
  mkPl.setOnClickListener(v->{int idx=createPlaylist(newName.getText().toString());
   toast(L("নতুন Playlist হয়েছে ✓ ","New playlist created ✓ ")+playlistName(idx));
   show("playlist",false,true);});
  allc.addView(mkPl);
  page.addView(allc);
  if(pl.isEmpty()){
   LinearLayout c=styledCard(CARD,LINE);
   c.addView(tv(L("Player-এর + Add playlist থেকে এই Playlist-এ সূরা save করুন, অথবা নিচের list থেকে + চাপুন।",
    "Tap the Playlist button on a surah page or in the player to add surahs here."),15,TX,false));
   Button go=btn(L("কুরআন page-এ যান","Go to Quran"),true);
   go.setOnClickListener(v->show("quran",true));c.addView(go);page.addView(c);}
  if(!pl.isEmpty()){
  LinearLayout acts=row();acts.setPadding(dp(14),dp(2),dp(14),dp(2));
  Button playAll=btn("▶ "+L("Playlist চালান","Play playlist"),true);
  playAll.setOnClickListener(v->openPlayer(pl.get(0),true));
  acts.addView(playAll,new LinearLayout.LayoutParams(0,-2,1.4f));
  Button clear=btn(L("সব মুছুন","Clear all"),false);
  clear.setOnClickListener(v->dlg().setTitle(L("Playlist মুছবেন?","Clear playlist?"))
   .setPositiveButton(L("হ্যাঁ","Yes"),(d,w)->{saveActivePlaylist(new ArrayList<>());
     show("playlist",false,true);})
   .setNegativeButton(L("না","No"),null).show());
  acts.addView(clear,new LinearLayout.LayoutParams(0,-2,1));
  page.addView(acts);
  for(int i=0;i<pl.size();i++){final int fn=pl.get(i);
   page.addView(surahRow(fn,num(i+1)+L(" নম্বরে চলবে"," in queue")
     +(isDownloaded(fn)?" • ⬇ "+L("Download করা","Downloaded"):""),
    v->{curSurah=fn;show("surah",true);},
    "x",v->{java.util.List<Integer> cur=activePlaylistList();
      cur.remove((Integer)fn);saveActivePlaylist(cur);
      show("playlist",false,true);
      toast(L("Playlist থেকে বাদ","Removed from playlist"));}));}
  }
  // All 114 surahs serial-wise: tap + to add, tap again to remove.
  LinearLayout ah=styledCard(dark?0xFF0B3527:0xFFE9EFE0,GOLD);
  ah.addView(heading(L("সব সূরা — serial অনুযায়ী","All surahs — serial order"),18,TX));
  ah.addView(tv(L("+ চাপলেই Playlist-এ যোগ হবে, আবার চাপলে বাদ যাবে।",
   "Tap + to add to the playlist, tap again to remove."),13,MUT,false));
  page.addView(ah);
  java.util.List<Integer> curPl=activePlaylistList();
  for(int n=1;n<=114;n++){final int fn=n;boolean inPl=curPl.contains(n);
   page.addView(surahRow(n,(inPl?L("Playlist-এ আছে ✓","In playlist ✓")
     :L("Playlist-এ যোগ করতে + চাপুন","Tap + to add to playlist"))
     +(isDownloaded(n)?" • ⬇ "+L("Download করা","Downloaded"):""),
    v->{curSurah=fn;show("surah",true);},
    inPl?"check":"plus",
    v->{java.util.List<Integer> cur=activePlaylistList();
     if(cur.contains(fn)){cur.remove((Integer)fn);
      toast(L("Playlist থেকে বাদ","Removed from playlist"));}
     else{cur.add(fn);toast(L("Playlist-এ যোগ হয়েছে ✓","Added to playlist ✓"));}
     saveActivePlaylist(cur);show("playlist",false,true);}));}
 }
 void pagePrivacy(){
  hero(L("Privacy","Privacy"),L("আপনার তথ্য, আপনার নিয়ন্ত্রণে","Your data, under your control"));
  LinearLayout heroC=styledCard(dark?0xFF0B3527:0xFFE9EFE0,GOLD);
  LinearLayout hr=row();hr.addView(iconCircle("shield",GOLD,0xFF1C2A1A,56));
  LinearLayout ht=col();ht.setPadding(dp(14),0,0,0);
  ht.addView(heading("কোনো account লাগে না",18,TX));
  ht.addView(tv("রোজার হিসাব ও সব setting শুধু এই ফোনেই থাকে ইনশাআল্লাহ।",13.5f,MUT,false));
  hr.addView(ht,new LinearLayout.LayoutParams(0,-2,1));heroC.addView(hr);page.addView(heroC);
  String[][] items={
   {"pin","Location","GPS বা বেছে নেওয়া জেলা শুধু সেহরি, ইফতার ও নামাজের সময় হিসাবের জন্য।"},
   {"book","কুরআন ও দোয়ার audio","তিলাওয়াত শুনলে online আসল মানুষের কণ্ঠ load হয় (AI নয়); না শুনলে internet লাগে না।"},
   {"bell","Notification","শুধু রমজানে সেহরি ও ইফতার reminder আপনার ফোনেই তৈরি হয়।"},
   {"download","Backup","আপনার বেছে নেওয়া File Manager বা Google Drive folder-এ প্রতিদিন রাত ৯টায় auto backup হয়। Google Drive বেছে নিলে backup file আপনার Drive-এ যাবে।"},
   {"star","Update","নতুন version আছে কিনা GitHub-এ check হয়; Update Now চাপলেই download হয়।"}};
  LinearLayout c=styledCard(CARD,LINE);
  for(int i=0;i<items.length;i++){
   c.addView(settingRow(items[i][0],items[i][1],items[i][2],null,null));
   if(i<items.length-1)addDivider(c);}
  page.addView(c);
  LinearLayout note=styledCard(CARD2,LINE);
  note.addView(heading("আপনি চাইলে মুছতে পারবেন",17,TX));
  note.addView(tv("App uninstall করলে ফোনের সব হিসাব মুছে যাবে। Backup file রাখলে পরে আবার ফিরিয়ে আনা যাবে।",13.5f,MUT,false));
  Button settings=btn(L("সেটিংসে ফিরুন","Back to settings"),false);
  settings.setOnClickListener(v->show("settings",false,false,true));note.addView(settings);
  Button wipe=btn(L("সব তথ্য মুছুন","Delete all my data"),true);
  wipe.setOnClickListener(v->dlg().setTitle(L("সব তথ্য মুছবেন?","Delete all data?"))
   .setMessage(L("রোজা ও সব setting মুছে যাবে।","Name, photo, fasting and settings will be deleted."))
   .setPositiveButton(L("হ্যাঁ, মুছুন","Yes, delete"),(d,w)->{BackupManager.clearFolder(this);P.edit().clear().apply();applyTheme();
    stack.clear();show("home",false);toast(L("সব তথ্য মুছে গেছে","All data deleted"));})
   .setNegativeButton(L("না","No"),null).show());
  note.addView(wipe);
  page.addView(note);
 }
 // Section header = its own gold-tinted band, clearly above its options.
 LinearLayout settingHead(String icon,String title){
  LinearLayout r=row();
  r.setBackground(round(dark?0xFF1B4332:0xFFF1E3BC,18,GOLD));
  r.setPadding(dp(12),dp(9),dp(12),dp(9));
  LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,-2);
  rlp.setMargins(0,dp(2),0,dp(6));r.setLayoutParams(rlp);
  r.addView(iconCircle(icon,GOLD,0xFF1C2A1A,38,20));
  TextView ht=heading(title,17,TX);ht.setPadding(dp(12),0,0,0);
  ht.setIncludeFontPadding(false);
  r.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  return r;}
 String fmtBackupTime(long ms){
  SimpleDateFormat f=new SimpleDateFormat("dd MMM yyyy, hh:mm a",Locale.ENGLISH);
  f.setTimeZone(TimeZone.getTimeZone("Asia/Dhaka"));
  String t=f.format(new Date(ms));
  if(en())return t+" (Asia/Dhaka)";
  StringBuilder b=new StringBuilder();
  for(char ch:t.toCharArray())b.append(ch>='0'&&ch<='9'?(char)('০'+ch-'0'):ch);
  return b.toString().replace("AM","am").replace("PM","pm");
 }
 void chooseBackupFolder(){
  dlg().setTitle(L("Backup folder কোথায় রাখবেন?","Where should backups go?"))
   .setMessage(L("একবার বেছে নিলেই হবে। প্রতিদিন রাত ৯:০০টায় (Asia/Dhaka) নিজে নিজে backup হবে।",
    "Choose once. Auto backup runs daily at 9:00 pm (Asia/Dhaka)."))
   .setPositiveButton("File Manager",(d,w)->openFolderPicker(false))
   .setNegativeButton("Google Drive",(d,w)->openFolderPicker(true))
   .setNeutralButton(L("বাতিল","Cancel"),null).show();
 }
 void openFolderPicker(boolean drive){
  P.edit().putString("backup_pending_kind",drive?"drive":"file").apply();
  if(drive)toast(L("Google Drive খুলছে — My Drive-এর ভিতরে folder বেছে নিন","Opening Google Drive — pick a folder inside My Drive"));
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
  i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION
   |Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
  if(Build.VERSION.SDK_INT>=26){
   Uri initial=drive?driveInitialUri()
    :android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:");
   if(initial!=null)i.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,initial);}
  try{startActivityForResult(i,45);}
  catch(Exception e){toast(L("Folder picker খোলা যায়নি","Folder picker unavailable"));}
 }
 Uri driveInitialUri(){
  String[] auths={"com.google.android.apps.docs.storage","com.google.android.apps.docs.storage.legacy"};
  for(String auth:auths){android.database.Cursor cur=null;
   try{cur=getContentResolver().query(android.provider.DocumentsContract.buildRootsUri(auth),
     new String[]{android.provider.DocumentsContract.Root.COLUMN_DOCUMENT_ID},null,null,null);
    if(cur!=null&&cur.moveToFirst()){String docId=cur.getString(0);
     if(docId!=null&&!docId.isEmpty())
      return android.provider.DocumentsContract.buildDocumentUri(auth,docId);}}
   catch(Exception ignored){}
   finally{if(cur!=null)cur.close();}}
  return android.provider.DocumentsContract.buildDocumentUri("com.google.android.apps.docs.storage","root");}
 void refreshBackup(){
  if(!BackupManager.hasFolder(this)){chooseBackupFolder();return;}
  if(BackupManager.permissionLost(this)){
   P.edit().putBoolean("backup_permission_lost",true).apply();
   show("settings",false,true);
   toast(L("Folder permission হারিয়ে গেছে — Change Folder দিয়ে আবার বেছে নিন","Folder permission lost — pick again with Change Folder"));
   return;
  }
  toast(L("Backup হচ্ছে…","Backing up…"));
  new Thread(()->{boolean ok=BackupManager.writeBackup(getApplicationContext());
   BackupManager.schedule(getApplicationContext());
   H.post(()->{if(screen.equals("settings"))show("settings",false,true);
    toast(ok?L("Backup হয়েছে ✓","Backup done ✓")
           :L("Backup হয়নি — আগের ভালো backup অক্ষত আছে","Backup failed — previous good backup is intact"));});}).start();
 }
 void restoreFromFolder(){
  if(!BackupManager.hasFolder(this)){chooseBackupFolder();return;}
  toast(L("Backup check হচ্ছে…","Checking backup…"));
  new Thread(()->{
   try{String json=BackupManager.readBackupFromFolder(getApplicationContext());
    BackupManager.Parsed parsed=BackupManager.validate(json);
    String when=parsed.root.optString("date","");
    long at=parsed.root.optLong("exported_at",0);
    String whenTxt=at>0?fmtBackupTime(at):when;
    String ver=parsed.root.optString("version","");
    H.post(()->dlg().setTitle(L("Backup restore করবেন?","Restore backup?"))
     .setMessage(L("Backup-এর সময়: ","Backup time: ")+whenTxt
      +(ver.isEmpty()?"":"\nVersion: v"+ver)
      +L("\n\nবর্তমান সব হিসাব backup-এর হিসাব দিয়ে বদলে যাবে।","\n\nCurrent data will be replaced by the backup."))
     .setPositiveButton(L("হ্যাঁ, restore","Yes, restore"),(d,w)->applyRestoreUi(json))
     .setNegativeButton(L("না","No"),null).show());
   }catch(Exception e){
    H.post(()->{
     if("permission".equals(e.getMessage())){
      if(screen.equals("settings"))show("settings",false,true);
      toast(L("Folder permission হারিয়ে গেছে — Change Folder দিয়ে আবার বেছে নিন","Folder permission lost — pick again with Change Folder"));
     }else if("not found".equals(e.getMessage())){
      toast(L("Backup folder-এ এখনো backup file নেই — Refresh চাপুন","No backup file yet — tap Refresh"));
     }else{
      dlg().setTitle(L("Backup পড়া যায়নি","Could not read backup"))
       .setMessage(L("Backup file নষ্ট বা সঠিক My Ramadan backup নয়। বর্তমান হিসাব বদলায়নি, চিন্তা নেই।",
        "The backup file is corrupt or not a My Ramadan backup. Your current data is unchanged."))
       .setPositiveButton(L("ঠিক আছে","OK"),null).show();
     }});
   }
  }).start();
 }
 void applyRestoreUi(String json){
  new Thread(()->{
   try{BackupManager.applyRestore(getApplicationContext(),json);
    H.post(()->{applyTheme();scheduleAll(this);BackupManager.schedule(this);
     show("settings",false,true);toast(L("Backup restore হয়েছে ✓","Backup restored ✓"));});
   }catch(Exception e){
    H.post(()->dlg().setTitle(L("Restore হয়নি","Restore failed"))
     .setMessage(L("Backup file সঠিক নয়। বর্তমান হিসাব অক্ষত আছে।","The backup file is not valid. Your current data is intact."))
     .setPositiveButton(L("ঠিক আছে","OK"),null).show());
   }
  }).start();
 }
 String backupJson()throws Exception{return BackupManager.buildJson(this);}
 void exportBackup(Uri u){new Thread(()->{
   try{String json=BackupManager.buildJson(getApplicationContext());
    OutputStream os=getContentResolver().openOutputStream(u,"wt");
    if(os==null)throw new IOException("open");
    os.write(json.getBytes("UTF-8"));os.close();
    H.post(()->toast(L("Backup save হয়েছে ✓","Backup saved ✓")));
   }catch(Exception e){H.post(()->toast(L("Backup হয়নি","Backup failed")));}}).start();}
 void importBackup(Uri u){
  new Thread(()->{
   try{String json=BackupManager.readUri(getApplicationContext(),u);
    BackupManager.Parsed parsed=BackupManager.validate(json);
    long at=parsed.root.optLong("exported_at",0);
    String whenTxt=at>0?fmtBackupTime(at):parsed.root.optString("date","");
    H.post(()->dlg().setTitle(L("Backup restore করবেন?","Restore backup?"))
     .setMessage((whenTxt.isEmpty()?"":L("Backup-এর সময়: ","Backup time: ")+whenTxt+"\n\n")
      +L("বর্তমান সব হিসাব backup-এর হিসাব দিয়ে বদলে যাবে।","Current data will be replaced by the backup."))
     .setPositiveButton(L("হ্যাঁ, restore","Yes, restore"),(d,w)->applyRestoreUi(json))
     .setNegativeButton(L("না","No"),null).show());
   }catch(Exception e){
    H.post(()->dlg().setTitle(L("Backup পড়া যায়নি","Could not read backup"))
     .setMessage(L("Backup file নষ্ট বা সঠিক My Ramadan backup নয়। বর্তমান হিসাব বদলায়নি।",
      "The backup file is corrupt or not a My Ramadan backup. Your current data is unchanged."))
     .setPositiveButton(L("ঠিক আছে","OK"),null).show());
   }
  }).start();
 }
 // ---------- LOCATION ----------
 void pageLocation(){
  hero(L("Location","Location"),"সেহরি, ইফতার, নামাজ, সূর্যোদয়, সূর্যাস্ত — সব এই জায়গা অনুযায়ী বদলাবে ইনশাআল্লাহ");
  LinearLayout hc=card();
  Button gps=btn("◎ GPS দিয়ে আমার location",true);
  gps.setOnClickListener(v->useGps());hc.addView(gps);page.addView(hc);
  EditText search=new EditText(this);search.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);search.setTypeface(SANS);search.setHint("জেলা খুঁজুন…");
  search.setTextColor(TX);search.setHintTextColor(MUT);search.setBackground(round(CARD,14,LINE));
  search.setPadding(dp(16),dp(12),dp(16),dp(12));
  LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,-2);slp.setMargins(dp(14),dp(6),dp(14),dp(6));
  search.setLayoutParams(slp);page.addView(search);
  LinearLayout box=col();page.addView(box);
  Runnable render=()->{box.removeAllViews();String q=search.getText().toString().trim();
   for(String s:Data.PLACES){String[] p=s.split("\\|");
    String eng=p.length>3?p[3]:"";
    if(!q.isEmpty()&&!(p[0].contains(q)||eng.toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT))))continue;
    LinearLayout cd=card();LinearLayout r=row();r.addView(new Icon("pin",ACC));
    r.addView(tv("  "+p[0]+(eng.isEmpty()?"":"  •  "+eng),16,TX,p[0].equals(locName())),new LinearLayout.LayoutParams(0,-2,1));
    if(p[0].equals(locName()))r.addView(new Icon("check",GOLD));
    cd.addView(r);
    cd.setOnClickListener(v->{String tzv=(p[0].equals("মক্কা")||p[0].equals("মদিনা"))?"3.0":"";
     P.edit().putString("loc",p[0]).putString("lat",p[1]).putString("lng",p[2]).putString("loc_tz",tzv).apply();
     scheduleAll(this);toast(p[0]+" set হয়েছে ✓");stack.clear();show("home",false);});
    box.addView(cd);}};
  render.run();
  search.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){render.run();}
   public void afterTextChanged(Editable s){}});
 }
 int gpsToken=0;
 void useGps(){
  boolean fine=checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
  boolean coarse=checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;
  if(!fine&&!coarse){
   requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,
    android.Manifest.permission.ACCESS_COARSE_LOCATION},6);return;}
  LocationManager lm=(LocationManager)getSystemService(LOCATION_SERVICE);
  toast(L("GPS location নেওয়া হচ্ছে…","Getting GPS location…"));
  final int token=++gpsToken;final boolean[] done={false};
  LocationListener listener=new LocationListener(){
   public void onLocationChanged(Location loc){
    if(done[0]||token!=gpsToken)return;done[0]=true;
    try{lm.removeUpdates(this);}catch(Exception e){}
    P.edit().putString("loc",L("আমার location","My location")).putString("lat",String.valueOf(loc.getLatitude()))
     .putString("lng",String.valueOf(loc.getLongitude())).putString("loc_tz","").apply();
    scheduleAll(MainActivity.this);toast(L("GPS location set ✓","GPS location set ✓"));
    stack.clear();show("home",false);}
   public void onStatusChanged(String p,int s,Bundle b){}
   public void onProviderEnabled(String p){}
   public void onProviderDisabled(String p){}};
  try{
   Location best=null;
   for(String prov:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER}){
    try{Location last=lm.getLastKnownLocation(prov);
     if(last!=null&&(best==null||last.getTime()>best.getTime()))best=last;}catch(Exception e){}}
   if(best!=null&&System.currentTimeMillis()-best.getTime()<600000)listener.onLocationChanged(best);
   else{
    boolean any=false;
    for(String prov:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER}){
     try{if(lm.isProviderEnabled(prov)){lm.requestLocationUpdates(prov,0,0,listener,Looper.getMainLooper());any=true;}}catch(Exception e){}}
    if(!any)toast(L("GPS বন্ধ আছে — location চালু করুন","GPS is off — turn on location"));
    H.postDelayed(()->{if(!done[0]&&token==gpsToken){done[0]=true;
      try{lm.removeUpdates(listener);}catch(Exception e){}
      toast(L("GPS পাওয়া যায়নি — জেলা বেছে নিন","GPS unavailable — pick a district"));}},15000);}
  }catch(Exception e){toast(L("GPS পাওয়া যায়নি","GPS unavailable"));}
 }
 // ---------- SEARCH / FEATURES / DEVELOPER ----------
 // ---------- MENU: main sections expand to sub-sections ----------
 void pageMenu(){
  hero("Menu",L("Main section-এ tap করুন — sub-section খুলবে","Tap a main section to open its sub-sections"));
  menuSection("ramadan","moon",L("রমজান","Ramadan"),new String[][]{
   {"clock",L("Timer","Timer"),"home"},
   {"calendar",L("ক্যালেন্ডার","Calendar"),"calendar"},
   {"beads",L("ইবাদত ও রোজার tracker","Ibadah & fasting tracker"),"ibadah"}});
  menuSection("quran","book",L("কুরআন ও হাদিস","Quran & Hadith"),new String[][]{
   {"book",L("কুরআন — সব ১১৪ সূরা","Quran — all 114 surahs"),"quran"},
   {"bookmark",L("হাদিস","Hadith"),"hadith"},
   {"star",L("Favourite সূরা","Favourite surahs"),"quranfav"},
   {"download",L("Download করা সূরা","Downloaded surahs"),"downloads"},
   {"list","Playlist","playlist"},
   {"clock",L("খতম • সম্প্রতি শোনা","Khatm • Recent"),"quranmore"}});
  menuSection("ibadah","dua",L("ইবাদত","Ibadah"),new String[][]{
   {"book",L("নবীজি (সা.)-এর জীবনী","Seerah of the Prophet (peace be upon him)"),"seerah"},
   {"mosque",L("ইসলামের পাঁচ স্তম্ভ","Five Pillars of Islam"),"pillars"},
   {"beads",L("তাসবিহ","Tasbih"),"tasbih"},
   {"dua",L("দোয়া","Dua"),"dua"},
   {"star",L("৯৯ নাম","99 Names"),"names"},
   {"coin",L("যাকাত হিসাব","Zakat calculator"),"zakat"},
   {"compass",L("কিবলা","Qibla"),"qibla"}});
  menuSection("settings","gear",L("Settings ও আরও","Settings & more"),new String[][]{
   {"gear",L("সেটিংস","Settings"),"settings"},
   {"bell","Notification","notifications"},
   {"pin",L("Location","Location"),"location"},
   {"search",L("খুঁজুন / Search","Search"),"search"},
   {"star",L("সব Feature","All features"),"features"},
   {"shield","Privacy","privacy"},
   {"person","Developer Info","developer"}});
 }
 void menuSection(String key,String icon,String title,String[][] subs){
  boolean open=key.equals(menuOpen);
  LinearLayout c=card();c.setPadding(dp(18),dp(14),dp(18),dp(14));
  LinearLayout head=row();
  head.addView(iconCircle(icon,open?GOLD:CARD2,open?0xFF1C2A1A:ACC,48));
  TextView t=heading(title,18,TX);t.setPadding(dp(12),0,0,0);
  head.addView(t,new LinearLayout.LayoutParams(0,-2,1));
  head.addView(iconCircle(open?"chevdown":"chevright",CARD2,MUT,36));
  head.setContentDescription(title);
  head.setOnClickListener(v->{menuOpen=open?"":key;show("menu",false,true);});
  c.addView(head);
  if(open){
   View div=new View(this);div.setBackgroundColor(LINE);
   LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(-1,dp(1));
   dlp.setMargins(0,dp(12),0,dp(4));div.setLayoutParams(dlp);c.addView(div);
   for(String[] sub:subs){
    LinearLayout r=row();r.setPadding(dp(6),dp(10),dp(6),dp(10));
    r.addView(iconCircle(sub[0],CARD2,ACC,42));
    TextView lt=tv(sub[1],15.5f,TX,false);lt.setPadding(dp(12),0,0,0);
    r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
    r.addView(iconCircle("chevright",CARD2,MUT,32));
    r.setContentDescription(sub[1]);
    final String target=sub[2];
    r.setOnClickListener(v->{
     if(target.equals("quranfav")){favOnly=true;juzFilter=0;show("quran",true);}
     else if(target.equals("quranmore")){show("quran",true);quranExtras();}
     else if(target.equals("home")){stack.clear();show("home",false);}
     else show(target,true);});
    c.addView(r);}}
  page.addView(c);}
 void pageSearch(){
  hero(L("খুঁজুন","Search"),L("সূরা, দোয়া ও feature খুঁজুন","Find surahs, duas & features"));
  LinearLayout hc=card();
  EditText q=new EditText(this);q.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15);q.setTypeface(SANS);q.setHint(L("সূরা, দোয়া, feature…","Surah, dua, feature…"));q.setTypeface(SANS);
  q.setTextColor(TX);q.setHintTextColor(MUT);q.setBackground(round(CARD2,12,LINE));
  q.setPadding(dp(14),dp(12),dp(14),dp(12));if(!searchQuery.isEmpty())q.setText(searchQuery);
  hc.addView(q);page.addView(hc);
  LinearLayout box=col();page.addView(box);
  String[][] feats={{L("ক্যালেন্ডার","Calendar"),"calendar"},{L("ইবাদত","Ibadah"),"ibadah"},
   {L("কুরআন","Quran"),"quran"},{L("হাদিস","Hadith"),"hadith"},{L("দোয়া","Dua"),"dua"},{L("তাসবিহ","Tasbih"),"tasbih"},
   {L("৯৯ নাম","99 Names"),"names"},{L("কিবলা","Qibla"),"qibla"},{L("যাকাত","Zakat"),"zakat"},
   {L("নবীজি (সা.)-এর জীবনী","Seerah"),"seerah"},{L("ইসলামের পাঁচ স্তম্ভ","Five Pillars"),"pillars"},
   {L("Download করা সূরা","Downloads"),"downloads"},{"Playlist","playlist"},
   {L("সেটিংস","Settings"),"settings"},{L("Notification","Notifications"),"notifications"},{L("Privacy","Privacy"),"privacy"},
   {L("Location","Location"),"location"},{L("সব Feature","All Features"),"features"}};
  Runnable render=()->{box.removeAllViews();String query=normDigits(q.getText().toString().trim());
   if(query.isEmpty()){box.addView(tv("  "+L("সূরা, দোয়া বা feature-এর নাম লিখুন","Type a surah, dua or feature"),15,MUT,false));return;}
   for(String[] f:feats)if(f[0].toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))){
    LinearLayout cd=card();cd.addView(tv(f[0],16,TX,true));
    cd.setOnClickListener(v->show(f[1],true));box.addView(cd);}
   for(int i=0;i<114;i++)if(Data.SURAH_BN[i].contains(query)||String.valueOf(i+1).equals(query)){
    LinearLayout cd=card();cd.addView(tv(L("সূরা ","Surah ")+Data.SURAH_BN[i]+" ("+num(i+1)+")",16,TX,true));
    final int n=i+1;cd.setOnClickListener(v->{curSurah=n;show("surah",true);});box.addView(cd);}
   for(String[] h:Hadith.ITEMS)if(h[1].contains(query)||h[3].contains(query)||h[0].contains(query)){
    LinearLayout cd=card();cd.addView(tv(h[1]+" — "+h[0],16,TX,true));
    cd.addView(tv(h[5]+" • "+h[4],13,MUT,false));
    cd.setOnClickListener(v->{hadithCat=h[0];show("hadith",true);});box.addView(cd);}
   for(String ds:Data.DUAS){String[] d=ds.split("\\|");
    if(d[1].contains(query)||d[0].contains(query)||d[3].contains(query)||d[4].contains(query)){
     LinearLayout cd=card();cd.addView(tv(d[1]+" — "+d[0],16,TX,true));
     cd.addView(tv(d[3],13,ACC,false));
     cd.setOnClickListener(v->{P.edit().putString("dua_cat",d[0]).apply();show("dua",true);});
     box.addView(cd);}}
   if(box.getChildCount()==0)box.addView(tv("  "+L("কিছু পাওয়া যায়নি","Nothing found"),15,MUT,false));};
  render.run();
  q.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence x,int a,int b,int c){}
   public void onTextChanged(CharSequence x,int a,int b,int c){searchQuery=x.toString();render.run();}
   public void afterTextChanged(Editable x){}});
 }
 void pageFeatures(){
  hero(L("সব Feature","All Features"),"My Ramadan-এর সব সুবিধা এক জায়গায়");
  LinearLayout c=card();
  String[] f={"সেহরি-ইফতার countdown (ইফতারের পর সেহরির বাকি সময়)","৫ ওয়াক্ত নামাজ + সূর্যোদয়/সূর্যাস্ত",
   "Location অনুযায়ী সব সময় (৬৪ জেলা + GPS)","বাংলা, হিজরি ও ইংরেজি তারিখ",
   "৩০ দিনের রমজান ক্যালেন্ডার","কুরআন ও হাদিস section, হাদিস search ও bookmark","কাজা রোজার হিসাব",
   "পুরো সূরা একসাথে: আরবি + বাংলা উচ্চারণ + অর্থ ও তরজমা","Online পুরো সূরার তিলাওয়াত",
   "খতম plan ও Continue","বিভিন্ন category-র দোয়া: আরবি + উচ্চারণ + অর্থ + সূত্র, online আসল তিলাওয়াত (AI নয়)",
   "ডিজিটাল তাসবিহ","মহান আল্লাহ তায়ালার ৯৯ নাম অর্থসহ","কিবলা কম্পাস ও কাছের মসজিদ",
   "যাকাত ও ফিতরা হিসাব","সেহরি ও ইফতার reminder (শুধু রমজানে)","Dark / Light / System mode",
   "Backup: File Manager / Google Drive, রাত ৯টায় auto, Refresh/Restore","Update popup ও app-এর ভিতরে download/install","Developer Info ও বাকি app","English / বাংলা ভাষা","Mid theme","Favourite সূরা, দোয়া ও ৯৯ নাম","আয়াত bookmark ও Continue","Professional audio player: বড় play/pause, waveform, seek, volume, equalizer, sleep timer, mini player, notification media control, background play","Player Premium Theme (Settings থেকে বেছে নেওয়া যায়): সবুজ সোনালি, মধ্যরাত নীল, রাজকীয় বেগুনি, আইভরি সবুজ","আগের জায়গা থেকে play হবে কিনা Settings থেকে বেছে নেওয়া যায়","শেষ backup সময় ও permission সতর্কতা","Playlist, shuffle, auto next, সম্প্রতি শোনা, সময় bookmark, আগের জায়গা থেকে resume","পারা অনুযায়ী সূরা ভাগ ও সূরার পরিচিতি","নিচে Profile-এর জায়গায় Settings; উপরে Notification icon","নবীজি (সাল্লাল্লাহু আলাইহি ওয়াসাল্লাম)-এর জীবনী — জন্ম থেকে ওফাত, অধ্যায় অনুযায়ী A-Z","ইসলামের পাঁচ স্তম্ভ — tap করলেই সংক্ষিপ্ত বিবরণ","রমজান ক্যালেন্ডার তিন ভাগে: রহমত, মাগফিরাত ও নাজাতের ১০ দিন করে","Download করা সূরার list ও Playlist page — offline তিলাওয়াত"};
  for(int i=0;i<f.length;i++){LinearLayout r=row();r.setPadding(dp(2),dp(7),dp(2),dp(7));
   r.addView(new Icon("check",ACC));
   r.addView(tv("  "+Prayer.bn(i+1)+". "+f[i],15,TX,false),new LinearLayout.LayoutParams(0,-2,1));
   c.addView(r);}
  page.addView(c);
 }
 void pageDeveloper(){
  hero(L("Developer Info","Developer Info"),L("আমার বাকি appসমূহ","My other apps"));
  LinearLayout c=card();
  LinearLayout r=row();
  ImageView im=new ImageView(this);im.setImageResource(R.drawable.developer);
  im.setLayoutParams(new LinearLayout.LayoutParams(dp(84),dp(84)));im.setScaleType(ImageView.ScaleType.CENTER_CROP);
  r.addView(im);
  LinearLayout lt=col();lt.setPadding(dp(14),0,0,0);
  lt.addView(tv("DESIGNED & DEVELOPED BY",11,GOLD,true));
  lt.addView(tv("Md. Mashrafe Fardoush",19,TX,true));
  lt.addView(tv("My Ramadan v"+VERSION+" • ©2027",13,MUT,false));
  r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));c.addView(r);
  page.addView(c);
  LinearLayout hc=card();hc.addView(heading(L("আমার বাকি app","My other apps"),18,TX));page.addView(hc);
  String[][] apps={
   {"1","My Strength Builder","খারাপ অভ্যাস ছাড়তে সাহায্য করে","promo_strength_builder","https://github.com/Mashrafe0274/my-strength-builder-updates/releases/latest/download/My-Strength-Builder.apk","Open Now"},
   {"2","My Step Counter","প্রতিদিনের হাঁটা ও স্বাস্থ্য গোনে","promo_step_counter","https://github.com/Mashrafe0274/MyStepCounter/releases/latest/download/MyStepCounter.apk","Open Now"},
   {"3","My Expense","আয়-খরচের হিসাব রাখে","promo_expense","https://github.com/Mashrafe0274/MyExpense/releases/latest/download/MyExpense.apk","Open Now"},
   {"4","My Social Tracker","সব social follower এক জায়গায়","promo_social_tracker","https://github.com/Mashrafe0274/MySocialTracker/releases/latest/download/MySocialTracker.apk","Open Now"},
   {"5","My Gaming App","মজার game খেলে জেতো","promo_gaming_app","https://github.com/Mashrafe0274/MyGamingApp/releases/latest/download/MyGamingApp.apk","Play Now"},
   {"6","My GK Master","সাধারণ জ্ঞান শেখো ও quiz দাও","promo_gk_master","https://github.com/Mashrafe0274/MyGKMaster/releases/latest/download/MyGKMaster.apk","Open Now"},
   {"7","My Weather App","আবহাওয়া ও দুর্যোগের সতর্কতা","promo_weather","https://github.com/Mashrafe0274/MyWeatherApp/releases/latest/download/MyWeatherApp.apk","Open Now"},
   {"8","My Calculator Pro","হিসাব ও দরকারি tool একসাথে","promo_calculator_pro","https://github.com/Mashrafe0274/MyCalculatorPro/releases/latest/download/MyCalculatorPro.apk","Open Now"},
   {"10","My Show Downloader","প্রিয় show শোনো ও download করো","promo_show_downloader","https://github.com/Mashrafe0274/MyDownloader/releases/latest/download/MyDownloader.apk","Open Now"}};
  for(int i=0;i<apps.length;i+=2){LinearLayout rowL=row();rowL.setPadding(dp(14),0,dp(14),0);
   for(int j=i;j<Math.min(i+2,apps.length);j++){String[] a=apps[j];
    LinearLayout cd=col();cd.setBackground(round(CARD,16,LINE));cd.setPadding(dp(12),dp(12),dp(12),dp(12));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
    cd.setLayoutParams(lp);
    ImageView logo=new ImageView(this);
    int res=getResources().getIdentifier(a[3],"drawable",getPackageName());
    if(res!=0)logo.setImageResource(res);
    logo.setLayoutParams(new LinearLayout.LayoutParams(dp(56),dp(56)));
    logo.setBackground(round(CARD2,16,LINE));logo.setClipToOutline(true);
    FrameLayout logoWrap=new FrameLayout(this);logoWrap.addView(logo);
    TextView badge=tv(a[0],11,0xFF1C2A1A,true);badge.setGravity(Gravity.CENTER);
    badge.setBackground(round(GOLD,11,0));
    FrameLayout.LayoutParams blp=new FrameLayout.LayoutParams(dp(26),dp(22));
    blp.gravity=Gravity.TOP|Gravity.RIGHT;logoWrap.addView(badge,blp);cd.addView(logoWrap);
    TextView nmTv=tv(a[1],15,TX,true);nmTv.setMinLines(2);cd.addView(nmTv);TextView tgTv=tv(a[2],12,MUT,false);tgTv.setMinLines(2);cd.addView(tgTv);
    cd.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(a[4])));}
     catch(Exception e){toast(L("Link খোলা যায়নি","Could not open link"));}});
    Button open=btn(a[5],true);
    open.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(a[4])));}
     catch(Exception e){toast(L("Link খোলা যায়নি","Could not open link"));}});
    cd.addView(open);rowL.addView(cd);}
   if(apps.length%2==1&&i==apps.length-1){View filler=new View(this);
    LinearLayout.LayoutParams flp=new LinearLayout.LayoutParams(0,1,1);flp.setMargins(dp(4),0,dp(4),0);
    filler.setLayoutParams(flp);rowL.addView(filler);}
   page.addView(rowL);}
 }
 // ---------- ALARMS / UPDATE ----------
 public static void scheduleAll(Context ctx){
  try{SharedPreferences P=ctx.getSharedPreferences("ramadan",Context.MODE_PRIVATE);
   double lat=Double.parseDouble(P.getString("lat","23.8103"));
   double lng=Double.parseDouble(P.getString("lng","90.4125"));
   String tzv=P.getString("loc_tz","");
   double tz=tzv.isEmpty()?TimeZone.getDefault().getOffset(System.currentTimeMillis())/3600000.0:Double.parseDouble(tzv);
   AlarmManager am=(AlarmManager)ctx.getSystemService(Context.ALARM_SERVICE);
   for(int code0=100;code0<180;code0++){Intent ci=new Intent(ctx,AlarmReceiver.class);
    PendingIntent cpi=PendingIntent.getBroadcast(ctx,code0,ci,
     PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);
    if(cpi!=null){am.cancel(cpi);cpi.cancel();}}
   Calendar now=Calendar.getInstance();
   List<Object[]> alarms=new ArrayList<>();
   for(int d=0;d<7;d++){Calendar c=(Calendar)now.clone();c.add(Calendar.DAY_OF_MONTH,d);
    Prayer.Times t=Prayer.calc(c,lat,lng,tz);
    if(Double.isNaN(t.fajr)||Double.isNaN(t.maghrib))continue;
    double sehri=Math.min(t.fajr-1/60.0,t.fajr-5/60.0+P.getInt("off_sehri",0)/60.0);
    double ift=Math.max(t.maghrib,t.maghrib+P.getInt("off_iftar",0)/60.0);
    int[] hjA=Prayer.hijri(c,P.getInt("hijri_off",0));
    Calendar prev=(Calendar)c.clone();prev.add(Calendar.DAY_OF_MONTH,1);
    boolean ramWindow=P.getBoolean("notif_on",true)&&(hjA[1]==8||Prayer.hijri(prev,P.getInt("hijri_off",0))[1]==8);
    if(ramWindow&&P.getBoolean("rem_sehri",true))alarms.add(new Object[]{c,sehri-0.5,"সেহরির সময় হচ্ছে 🌙","সেহরি শেষ হতে ৩০ মিনিট বাকি ইনশাআল্লাহ"});
    if(ramWindow&&P.getBoolean("rem_iftar",true)){alarms.add(new Object[]{c,ift-10/60.0,"ইফতারের সময় হচ্ছে 🌙","ইফতারের ১০ মিনিট বাকি — দোয়া করুন ইনশাআল্লাহ"});
     alarms.add(new Object[]{c,ift,"ইফতারের সময় হয়েছে 🌙","বিসমিল্লাহ বলে ইফতার করুন ইনশাআল্লাহ"});}
    if(ramWindow&&P.getBoolean("rem_sehri",true))alarms.add(new Object[]{c,sehri,"সেহরি শেষ 🌙","সেহরির সময় শেষ ইনশাআল্লাহ"});
    // No prayer notifications: only Sehri/Iftar, and only in Ramadan
    // (ramWindow above, incl. the day before Ramadan starts).
   }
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
  if(!manual&&System.currentTimeMillis()<P.getLong("update_snooze_until",0))return;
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
    if(a.optString("name","").equals("MyRamadan.apk"))url=a.optString("browser_download_url");}
   final String fUrl=url,fTag=tag,fLog=changelog;
   if(compareVer(tag,cur)>0&&!fUrl.isEmpty()){
    H.post(()->showUpdatePopup(fTag,fLog,fUrl));
   }else if(compareVer(tag,cur)>0&&manual)H.post(()->toast(L("Update file পাওয়া যায়নি","Update file not found")));
   else if(manual)H.post(()->toast(L("সর্বশেষ version-ই আছে ✓","You have the latest version ✓")));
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
  ht.addView(heading("নতুন update এসেছে",19,TX));
  ht.addView(tv("My Ramadan Version "+version,13.5f,GOLD,true));
  hr.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  sheet.addView(hr);
  addGap(sheet,14);
  sheet.addView(tv("What Is New In This Version",15,ACC,true));
  ScrollView sv=new ScrollView(this);
  LinearLayout.LayoutParams svlp=new LinearLayout.LayoutParams(-1,
   changelog!=null&&changelog.length()>420?dp(230):-2);
  svlp.setMargins(0,dp(8),0,dp(8));sv.setLayoutParams(svlp);
  TextView log=tv(changelog==null||changelog.trim().isEmpty()
    ?L("এই version-এর পরিবর্তনের তালিকা পাওয়া যায়নি।","No changelog available for this version."):changelog.trim(),15,TX,false);
  log.setLineSpacing(dp(5),1.25f);sv.addView(log);sheet.addView(sv);
  LinearLayout btns=row();
  Button cancel=btn("Cancel",false);
  cancel.setOnClickListener(v->{P.edit().putLong("update_snooze_until",System.currentTimeMillis()+86400000L).apply();
   dismissSheet(dlg,sheet);});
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
    if(dy>0&&!sv.canScrollVertically(-1))sheet.setTranslationY(dy);
    return dy>dp(12)&&!sv.canScrollVertically(-1);}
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
 int parseInt(String s){try{String n=s.split("[-+]")[0].replaceAll("[^0-9]","");
   return n.isEmpty()?0:Integer.parseInt(n);}catch(Exception e){return 0;}}
 void downloadInstall(String url){
  if(Build.VERSION.SDK_INT>=26&&!getPackageManager().canRequestPackageInstalls()){
   dlg().setTitle(L("Install permission লাগবে","Install permission needed"))
    .setMessage(L("App-এর ভিতর থেকে update install করতে permission চালু করুন।","Allow install permission to update from the app."))
    .setPositiveButton(L("Settings খুলুন","Open settings"),(d,w)->{try{startActivity(new Intent(
      android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));
     }catch(Exception e){toast(L("Settings খোলা যায়নি","Cannot open settings"));}})
    .setNegativeButton("Cancel",null).show();return;}
  downloadCancelled=false;
  Dialog dlg=new Dialog(this);downloadDlg=dlg;dlg.setCancelable(true);
  LinearLayout l=col();l.setBackground(round(CARD,26,LINE));
  l.setPadding(dp(26),dp(24),dp(26),dp(24));
  l.addView(heading(L("Update download হচ্ছে","Downloading update"),19,TX));
  TextView st=tv(L("অপেক্ষা করুন ইনশাআল্লাহ…","Please wait…"),13.5f,MUT,false);l.addView(st);
  addGap(l,14);
  ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  pb.setMax(100);pb.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));l.addView(pb);
  TextView pct=tv("০%",15,GOLD,true);pct.setGravity(Gravity.CENTER);l.addView(pct);
  Button cancel=btn("Cancel",false);
  cancel.setOnClickListener(v->{downloadCancelled=true;dlg.dismiss();toast(L("Download বন্ধ করা হয়েছে","Download cancelled"));});
  l.addView(cancel);
  dlg.setOnCancelListener(d->downloadCancelled=true);
  dlg.setContentView(l);
  if(dlg.getWindow()!=null)dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
  dlg.show();
  new Thread(()->{HttpURLConnection con=null;try{
   File f=new File(getCacheDir(),"MyRamadan.apk");
   con=(HttpURLConnection)new URL(url).openConnection();
   con.setInstanceFollowRedirects(true);con.setConnectTimeout(15000);con.setReadTimeout(30000);
   if(con.getResponseCode()!=200)throw new IOException("HTTP "+con.getResponseCode());
   long total=con.getContentLengthLong();
   InputStream is=con.getInputStream();FileOutputStream os=new FileOutputStream(f);
   byte[] buf=new byte[8192];int n;long got=0;
   while((n=is.read(buf))>0){if(downloadCancelled){os.close();is.close();con.disconnect();return;}
    os.write(buf,0,n);got+=n;final long g2=got;
    H.post(()->{if(total>0){int pc=(int)(g2*100/total);pb.setProgress(pc);pct.setText(num(pc)+"%");}
     else pct.setText(String.format(Locale.US,"%.1f MB",g2/1048576.0));});}
   os.close();is.close();
   if(total>0&&got!=total)throw new IOException("size mismatch");
   android.content.pm.PackageInfo pi=getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(),0);
   if(pi==null||!getPackageName().equals(pi.packageName))throw new IOException("wrong package");
   if(pi.versionCode<=getPackageManager().getPackageInfo(getPackageName(),0).versionCode)
    throw new IOException("not newer");
   H.post(()->{if(downloadCancelled)return;dlg.dismiss();
    Intent i=new Intent(Intent.ACTION_VIEW);
    i.setDataAndType(ShareProvider.uriFor(this,f),"application/vnd.android.package-archive");
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
    try{startActivity(i);}catch(Exception e){toast(L("Install খোলা যায়নি","Could not open installer"));}});
  }catch(Exception e){if(!downloadCancelled)H.post(()->{dlg.dismiss();
    toast(L("Download হয়নি — internet check করুন","Download failed — check internet"));});}
   finally{if(con!=null)con.disconnect();}}).start();
 }
}
