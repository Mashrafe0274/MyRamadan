package com.mashrafe.myramadan;
import android.app.*;import android.content.*;import android.os.Build;
import java.util.Objects;

/**
 * Sehri/Iftar alarm notifications (Ramadan only; no prayer alerts),
 * plus rescheduling after events
 * that invalidate AlarmManager registrations or the local clock:
 * boot, timezone change, manual time set, date change, app update.
 * (The matching intent-filter actions are declared in AndroidManifest.xml;
 * these are protected system broadcasts, so exported="false" still
 * receives them. ACTION_DATE_CHANGED cannot be manifest-declared and is
 * handled here only if delivered explicitly — TIME_SET/TIMEZONE_CHANGED
 * cover the realistic clock changes.)
 */
public class AlarmReceiver extends BroadcastReceiver{
 public static final String CHANNEL_ID="ramadan";
 // MainActivity.scheduleAll may pass a stable per-alarm id under this extra;
 // when absent a unique id is derived below.
 public static final String EXTRA_NOTIF_ID="notif_id";

 public void onReceive(Context c,Intent i){
  String action=i==null?null:i.getAction();
  if(action!=null&&action.startsWith("com.mashrafe.myramadan.")&&action.endsWith("_AUDIO")){
   try{MainActivity m=MainActivity.instance;
    if(m!=null){
     if(action.endsWith("STOP_AUDIO")){m.stopAudio();
      if(m.screen.equals("player")||m.screen.equals("surah")||m.screen.equals("seerahplayer"))m.show(m.screen,false,true);}
     else if(action.endsWith("PAUSE_AUDIO"))m.toggleCurrentAudio();
     else if(action.endsWith("NEXT_AUDIO")){
      if(m.seerahAudioIdx>=0&&m.seerahAudioIdx<Seerah.AUDIO.length-1)m.playSeerahByIndex(m.seerahAudioIdx+1);
      else if(m.audioSurah>0&&m.audioSurah<114)m.playSurahByNumber(m.audioSurah+1,m.audioFromPlaylist);}
     else if(action.endsWith("PREV_AUDIO")){
      if(m.player!=null&&m.audioPrepared&&m.player.getCurrentPosition()>3000){
       m.player.seekTo(0);m.updateMediaSession();}
      else if(m.seerahAudioIdx>0)m.playSeerahByIndex(m.seerahAudioIdx-1);
      else if(m.audioSurah>1)m.playSurahByNumber(m.audioSurah-1,m.audioFromPlaylist);}
    }}catch(Exception ignored){}
   return;}
  if(BackupManager.ACTION_AUTO.equals(action)){
   // Daily 9:00 pm Asia/Dhaka auto backup. No notification, ever.
   final PendingResult result=goAsync();
   final Context app=c.getApplicationContext();
   new Thread(()->{
    try{BackupManager.migrate(app);BackupManager.writeBackup(app);}
    catch(Exception ignored){}
    finally{
     try{BackupManager.schedule(app);}catch(Exception ignored){}
     try{result.finish();}catch(Exception ignored){}
    }
   }).start();
   return;
  }
  if(isRescheduleAction(action)){
   try{ MainActivity.scheduleAll(c); }catch(Exception ignored){}
   try{ BackupManager.migrate(c);BackupManager.schedule(c);BackupManager.maybeCatchUp(c); }catch(Exception ignored){}
   return;
  }
  String title=i==null?null:i.getStringExtra("title");
  if(title==null||title.trim().isEmpty()) title="My Ramadan";
  String body=i==null?null:i.getStringExtra("body");
  if(body==null) body="";
  try{
   NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
   if(nm!=null){
    ensureChannel(c,nm);
    int notifId=notificationId(i,title,body);
    Intent open=new Intent(c,MainActivity.class);
    open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
    open.putExtra("title",title); open.putExtra("body",body); open.putExtra(EXTRA_NOTIF_ID,notifId);
    // Unique request code per notification: taps never reuse another
    // alarm's PendingIntent/extras.
    PendingIntent pi=PendingIntent.getActivity(c,notifId,open,
     PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder b=Build.VERSION.SDK_INT>=26
     ?new Notification.Builder(c,CHANNEL_ID):new Notification.Builder(c);
    b.setSmallIcon(R.mipmap.ic_launcher).setContentTitle(title).setContentText(body)
     .setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true)
     .setCategory(Notification.CATEGORY_ALARM)
     .setVisibility(Notification.VISIBILITY_PUBLIC)
     .setPriority(Notification.PRIORITY_HIGH)
     .setWhen(System.currentTimeMillis()).setShowWhen(true)
     .setDefaults(Notification.DEFAULT_ALL)
     .setVibrate(new long[]{0,250,150,250});
    nm.notify(notifId,b.build());
   }
  }catch(Exception ignored){
   // A notification failure (e.g. permission revoked) must not stop the
   // rolling reschedule below, or all future alarms would be lost.
  }finally{
   try{ MainActivity.scheduleAll(c); }catch(Exception ignored){}
  }
 }

 static boolean isRescheduleAction(String action){
  return Intent.ACTION_BOOT_COMPLETED.equals(action)
   ||"android.intent.action.QUICKBOOT_POWERON".equals(action)
   ||Intent.ACTION_TIMEZONE_CHANGED.equals(action)
   ||Intent.ACTION_TIME_CHANGED.equals(action) // "android.intent.action.TIME_SET"
   ||Intent.ACTION_DATE_CHANGED.equals(action)
   ||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
 }

 /**
  * Unique notification id per alarm occurrence. The old
  * currentTimeMillis()%100000 collided/replaced unrelated notifications.
  * An explicit id extra wins; otherwise title+body+minute distinguishes
  * different prayers in the same minute and the same prayer on later days,
  * while a duplicate delivery of the same alarm replaces itself.
  */
 static int notificationId(Intent i,String title,String body){
  if(i!=null){
   int explicit=i.getIntExtra(EXTRA_NOTIF_ID,0);
   if(explicit==0) explicit=i.getIntExtra("id",0);
   if(explicit==0) explicit=i.getIntExtra("code",0);
   if(explicit!=0) return explicit;
  }
  long minute=System.currentTimeMillis()/60000L;
  return 1000+Math.floorMod(Objects.hash(title,body,minute),1000000);
 }

 /** Create/refresh the notification channel (id unchanged: existing user
  *  channel settings are preserved; only name/description can update). */
 public static void ensureChannel(Context c){
  NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
  if(nm!=null) ensureChannel(c,nm);
 }
 static void ensureChannel(Context c,NotificationManager nm){
  if(Build.VERSION.SDK_INT<26) return;
  NotificationChannel ch=new NotificationChannel(
   CHANNEL_ID,"রমজান",NotificationManager.IMPORTANCE_HIGH);
  ch.setDescription("রমজানে সেহরি ও ইফতারের reminder");
  ch.enableVibration(true);
  ch.setVibrationPattern(new long[]{0,250,150,250});
  ch.enableLights(true);
  ch.setShowBadge(true);
  ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
  nm.createNotificationChannel(ch);
 }
}
