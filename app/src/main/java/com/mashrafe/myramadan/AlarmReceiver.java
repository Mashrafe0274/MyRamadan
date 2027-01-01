package com.mashrafe.myramadan;
import android.app.*;import android.content.*;import android.os.Build;
public class AlarmReceiver extends BroadcastReceiver{
 public void onReceive(Context c,Intent i){
  if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())){ MainActivity.scheduleAll(c); return; }
  String title=i.getStringExtra("title"); if(title==null)title="My Ramadan";
  String body=i.getStringExtra("body"); if(body==null)body="";
  NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
  if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(new NotificationChannel("ramadan","রমজান ও নামাজ",NotificationManager.IMPORTANCE_HIGH));
  Intent open=new Intent(c,MainActivity.class); open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  PendingIntent pi=PendingIntent.getActivity(c,7,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,"ramadan"):new Notification.Builder(c);
  b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body)
   .setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true)
   .setDefaults(Notification.DEFAULT_ALL);
  nm.notify((int)(System.currentTimeMillis()%100000),b.build());
  MainActivity.scheduleAll(c);
 }
}
