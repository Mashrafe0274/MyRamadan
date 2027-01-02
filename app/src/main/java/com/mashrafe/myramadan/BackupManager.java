package com.mashrafe.myramadan;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import org.json.JSONObject;

/**
 * Backup system: one SAF folder chosen once (File Manager or Google
 * Drive), persistable permission, automatic backup every day at 9:00 pm
 * Asia/Dhaka even when the app is closed (AlarmManager + AlarmReceiver,
 * no notification), Change Folder / Refresh / Restore, clear
 * last-backup time, and a visible warning if the folder permission is
 * lost.
 *
 * Single-file overwrite (v6.4): the folder holds ONE backup file
 * (my-ramadan-backup.json). Every backup (manual Refresh and the daily
 * 9:00 pm auto backup) overwrites that same file in place -- no new
 * timestamped file is created and nothing is deleted, so Google Drive
 * does not raise a fresh upload notification every time. Inside the
 * file are two slots, one JSON object per line: the previous good
 * backup first, then the new backup, then a header line. Each slot
 * carries its own SHA-256 checksum and is fully validated before it is
 * written. The previous-good line is written and flushed first, so if
 * the write is cut short while the new slot is being written, the
 * previous good slot is still complete and restore-able. After writing,
 * the file is read back and verified; on any write/verify failure the
 * previous good backup is rewritten into the same file (rollback) and
 * last-ok is left untouched.
 *
 * Migration: backups written by older versions as timestamped files
 * (my-ramadan-backup-YYYYMMDD-HHMMSS.json) are still read for Restore,
 * and the newest valid one becomes the previous-good slot of the
 * single file. Only after the first verified single-file write are the
 * old timestamped files removed, leaving exactly one backup file.
 *
 * Restore validates the whole backup BEFORE touching current data, so a
 * corrupt backup can never wipe data or cause a crash loop. Backup-folder
 * keys and the profile photo URI are never exported/restored: the folder
 * permission does not travel with the file.
 */
public class BackupManager {
 static final String FILE_NAME="my-ramadan-backup.json";
 static final String ACTION_AUTO="com.mashrafe.myramadan.AUTO_BACKUP";
 static final int ALARM_CODE=9001;
 static final int MAX_BYTES=12_000_000;
 private static final Object LOCK=new Object();

 static SharedPreferences prefs(Context c){return c.getSharedPreferences("ramadan",Context.MODE_PRIVATE);}

 /** Migrate the old auto_backup_folder key into the new keys, once. */
 static void migrate(Context c){
  try{SharedPreferences p=prefs(c);
   if(p.getString("backup_folder_uri","").isEmpty()){
    String old=p.getString("auto_backup_folder","");
    if(old!=null&&!old.isEmpty()){
     p.edit().putString("backup_folder_uri",old)
      .putString("backup_folder_kind",detectKind(Uri.parse(old)))
      .putLong("backup_last_ok",p.getLong("auto_backup_last",0)).apply();
    }
   }
  }catch(Exception ignored){}
 }

 static String folderUri(Context c){String s=prefs(c).getString("backup_folder_uri","");return s==null?"":s;}
 static boolean hasFolder(Context c){return !folderUri(c).isEmpty();}
 static String kind(Context c){return prefs(c).getString("backup_folder_kind","file");}
 static long lastOk(Context c){return prefs(c).getLong("backup_last_ok",0);}
 static boolean permissionLost(Context c){
  if(!hasFolder(c))return false;
  return prefs(c).getBoolean("backup_permission_lost",false)||!hasPersistedPermission(c);
 }

 static String detectKind(Uri u){
  try{String a=u.getAuthority()==null?"":u.getAuthority().toLowerCase(Locale.US);
   if(a.contains("docs")||a.contains("drive"))return "drive";
  }catch(Exception ignored){}
  return "file";
 }

 static boolean hasPersistedPermission(Context c){
  try{Uri want=Uri.parse(folderUri(c));
   for(UriPermission up:c.getContentResolver().getPersistedUriPermissions()){
    if(up.getUri().equals(want)&&up.isReadPermission()&&up.isWritePermission())return true;
   }
  }catch(Exception ignored){}
  return false;
 }

 static String folderDisplayName(Context c){
  try{Uri tree=Uri.parse(folderUri(c));
   Uri doc=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
   Cursor cur=c.getContentResolver().query(doc,
    new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null);
   if(cur!=null){try{if(cur.moveToFirst()&&!cur.isNull(0))return cur.getString(0);}finally{cur.close();}}
  }catch(Exception ignored){}
  return "";
 }

 static void setFolder(Context c,Uri tree){
  SharedPreferences p=prefs(c);
  String old=p.getString("backup_folder_uri","");
  // Release the previous folder's persisted permission (one folder only).
  if(old!=null&&!old.isEmpty()&&!old.equals(tree.toString())){
   try{c.getContentResolver().releasePersistableUriPermission(Uri.parse(old),
    Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(Exception ignored){}
  }
  p.edit().putString("backup_folder_uri",tree.toString())
   .putString("backup_folder_kind",detectKind(tree))
   .putString("auto_backup_folder",tree.toString())
   .putBoolean("backup_permission_lost",false)
   .putString("backup_folder_name","")
   .putString("backup_last_status","").apply();
  schedule(c);
  // Cache the display name off the UI thread (Drive queries can be slow).
  final Context app=c.getApplicationContext();
  new Thread(()->{try{String n=folderDisplayName(app);
   if(n!=null&&!n.isEmpty())prefs(app).edit().putString("backup_folder_name",n).apply();
  }catch(Exception ignored){}}).start();
 }

 static void clearFolder(Context c){
  try{String old=folderUri(c);
   if(!old.isEmpty())c.getContentResolver().releasePersistableUriPermission(Uri.parse(old),
    Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
  }catch(Exception ignored){}
  prefs(c).edit().remove("backup_folder_uri").remove("backup_folder_kind").remove("backup_folder_name")
   .remove("auto_backup_folder").remove("backup_last_ok")
   .remove("backup_last_status").remove("backup_permission_lost").apply();
  schedule(c);
 }

 // ---------- schedule: daily 9:00 pm Asia/Dhaka ----------
 static long nextNinePmDhaka(){
  TimeZone tz=TimeZone.getTimeZone("Asia/Dhaka");
  Calendar cal=Calendar.getInstance(tz);
  cal.set(Calendar.HOUR_OF_DAY,21);cal.set(Calendar.MINUTE,0);
  cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
  if(cal.getTimeInMillis()<=System.currentTimeMillis()+30_000L)cal.add(Calendar.DAY_OF_MONTH,1);
  return cal.getTimeInMillis();
 }
 static long lastNinePmDhaka(){
  TimeZone tz=TimeZone.getTimeZone("Asia/Dhaka");
  Calendar cal=Calendar.getInstance(tz);
  cal.set(Calendar.HOUR_OF_DAY,21);cal.set(Calendar.MINUTE,0);
  cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
  if(cal.getTimeInMillis()>System.currentTimeMillis())cal.add(Calendar.DAY_OF_MONTH,-1);
  return cal.getTimeInMillis();
 }

 static void schedule(Context c){
  try{AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
   if(am==null)return;
   Intent i=new Intent(c,AlarmReceiver.class);i.setAction(ACTION_AUTO);
   PendingIntent pi=PendingIntent.getBroadcast(c,ALARM_CODE,i,
    PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   if(!hasFolder(c)){am.cancel(pi);return;}
   long when=nextNinePmDhaka();
   boolean exact=Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms();
   try{
    if(exact)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);
    else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);
   }catch(Exception e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);}
  }catch(Exception ignored){}
 }

 /** Phone off / app killed at 9 pm: catch up once on next open/boot. */
 static void maybeCatchUp(Context c){
  try{
   if(!hasFolder(c)||permissionLost(c))return;
   if(lastOk(c)>=lastNinePmDhaka())return;
   long lastAttempt=prefs(c).getLong("backup_last_attempt",0);
   if(System.currentTimeMillis()-lastAttempt<3600_000L)return;
   final Context app=c.getApplicationContext();
   new Thread(()->{writeBackup(app);schedule(app);}).start();
  }catch(Exception ignored){}
 }

 // ---------- JSON build / validate ----------
 static boolean isTransientKey(String k){
  return k.equals("profile_photo")||k.equals("update_snooze_until")
   ||k.startsWith("backup_")||k.startsWith("auto_backup_");
 }

 static String sha256(String s)throws Exception{
  byte[] d=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
  StringBuilder b=new StringBuilder();
  for(byte x:d)b.append(String.format(Locale.US,"%02x",x));
  return b.toString();
 }

 static String buildJson(Context c)throws Exception{
  SharedPreferences p=prefs(c);
  JSONObject data=new JSONObject();
  for(Map.Entry<String,?> e:p.getAll().entrySet()){
   String k=e.getKey();Object v=e.getValue();
   if(isTransientKey(k)||v==null)continue;
   JSONObject o=new JSONObject();
   if(v instanceof Boolean){o.put("t","b");o.put("v",String.valueOf(v));}
   else if(v instanceof Integer){o.put("t","i");o.put("v",String.valueOf(v));}
   else if(v instanceof Long){o.put("t","l");o.put("v",String.valueOf(v));}
   else if(v instanceof Float){o.put("t","f");o.put("v",String.valueOf(v));}
   else{o.put("t","s");o.put("v",String.valueOf(v));}
   data.put(k,o);
  }
  JSONObject root=new JSONObject();
  root.put("app","My Ramadan");
  root.put("version",MainActivity.VERSION);
  root.put("format",2);
  root.put("date",new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US).format(new Date()));
  root.put("exported_at",System.currentTimeMillis());
  root.put("data",data);
  root.put("checksum",sha256(data.toString()));
  String json=root.toString();
  validate(json); // never write a backup we could not restore
  return json;
 }

 static class Parsed{
  JSONObject root; List<Object[]> entries=new ArrayList<>(); // key, typed value
 }

 /**
  * Full validation. Throws on anything corrupt; touches no data.
  * Accepts a plain single backup (old format / export file) and the
  * two-slot single file: for the two-slot file the newest slot that
  * passes full validation (checksum included) is used, so a torn write
  * that damaged the newest slot still restores the previous good slot.
  */
 static Parsed validate(String json)throws Exception{
  return validateSingle(newestValidSlot(json));
 }

 /** Validate one plain backup JSON object. Throws on anything corrupt. */
 static Parsed validateSingle(String json)throws Exception{
  if(json==null||json.trim().isEmpty())throw new Exception("empty");
  if(json.length()>MAX_BYTES)throw new Exception("too large");
  JSONObject root=new JSONObject(json);
  if(root.has("app")&&!"My Ramadan".equals(root.optString("app")))throw new Exception("wrong app");
  if(!root.has("data")||!(root.opt("data") instanceof JSONObject))throw new Exception("no data");
  JSONObject data=root.getJSONObject("data");
  String sum=root.optString("checksum","");
  if(!sum.isEmpty()&&!sum.equals(sha256(data.toString())))throw new Exception("checksum");
  if(data.length()==0||data.length()>5000)throw new Exception("entry count");
  Parsed out=new Parsed();out.root=root;
  Iterator<String> it=data.keys();
  while(it.hasNext()){
   String k=it.next();
   if(isTransientKey(k))continue;
   if(k.length()>80||!k.matches("[A-Za-z0-9_.-]+")||k.contains(".."))throw new Exception("bad key");
   Object raw=data.opt(k);
   Object value;
   if(raw instanceof JSONObject){
    JSONObject o=(JSONObject)raw;
    String t=o.optString("t","s"),val=o.optString("v","");
    if(val.length()>200_000)throw new Exception("value too large");
    if(t.equals("b")){
     if(!val.equals("true")&&!val.equals("false"))throw new Exception("bad boolean");
     value=Boolean.parseBoolean(val);
    }else if(t.equals("i"))value=Integer.parseInt(val);
    else if(t.equals("l"))value=Long.parseLong(val);
    else if(t.equals("f")){
     float f=Float.parseFloat(val);
     if(Float.isNaN(f)||Float.isInfinite(f))throw new Exception("bad float");
     value=f;
    }else if(t.equals("s"))value=val;
    else throw new Exception("bad type");
   }else if(raw instanceof Boolean||raw instanceof Integer) value=raw;
   else if(raw instanceof Number) value=((Number)raw).longValue();
   else value=String.valueOf(raw);
   out.entries.add(new Object[]{k,value});
  }
  if(out.entries.isEmpty())throw new Exception("no usable entries");
  return out;
 }


 // ---------- two-slot single file ----------
 /**
  * Build the single-file content: previous-good slot line first, new
  * slot line second, header line last. JSONObject.toString() never
  * emits a raw newline, so each slot stays on exactly one line and a
  * torn write can only damage the line being written.
  */
 static String buildContainer(String prevSlot,String newSlot,long generation)throws Exception{
  JSONObject header=new JSONObject();
  header.put("app","My Ramadan");header.put("format",3);
  header.put("kind","two-slot");header.put("generation",generation);
  StringBuilder b=new StringBuilder();
  b.append(prevSlot==null?"{\"empty\":true}":prevSlot).append('\n');
  b.append(newSlot).append('\n');
  b.append(header.toString()).append('\n');
  String content=b.toString();
  // Never write a container we could not restore the new slot from.
  if(!containsValidSlot(content,slotChecksum(newSlot)))
   throw new Exception("container check");
  return content;
 }

 static String slotChecksum(String slotJson){
  try{return new JSONObject(slotJson).optString("checksum","");}
  catch(Exception e){return "";}
 }
 static long slotExportedAt(String slotJson){
  try{return new JSONObject(slotJson).optLong("exported_at",0);}
  catch(Exception e){return 0;}
 }

 /** All fully-valid slot JSONs inside {@code content} (may be empty). */
 static java.util.List<String> validSlots(String content){
  java.util.List<String> out=new ArrayList<>();
  if(content==null||content.trim().isEmpty()||content.length()>MAX_BYTES)return out;
  // Plain single backup (old format / export / import), even if it was
  // pretty-printed across lines: it is its own only slot.
  try{
   JSONObject whole=new JSONObject(content);
   if(whole.has("data")){validateSingle(content);out.add(content);return out;}
  }catch(Exception ignored){/* fall through to the two-slot line scan */}
  for(String line:content.split("\n")){
   String t=line.trim();
   if(t.isEmpty()||!t.startsWith("{"))continue;
   try{
    JSONObject o=new JSONObject(t);
    if(!o.has("data"))continue; // header / empty marker
    validateSingle(t);           // full check incl. checksum
    out.add(t);
   }catch(Exception ignored){/* torn or corrupt slot: skip it */}
  }
  return out;
 }

 static boolean containsValidSlot(String content,String checksum){
  if(checksum==null||checksum.isEmpty())return false;
  for(String slot:validSlots(content))
   if(checksum.equals(slotChecksum(slot)))return true;
  return false;
 }

 /**
  * Return the newest fully-valid slot JSON inside {@code content}.
  * Throws only when no valid slot exists at all.
  */
 static String newestValidSlot(String content)throws Exception{
  String best=null;long bestAt=-1;
  for(String slot:validSlots(content)){
   long at=slotExportedAt(slot);
   if(at>=bestAt){bestAt=at;best=slot;}
  }
  if(best==null)throw new Exception("no valid slot");
  return best;
 }

 static long containerGeneration(String content){
  try{
   for(String line:content.split("\n")){
    String t=line.trim();
    if(t.startsWith("{")){
     JSONObject o=new JSONObject(t);
     if(o.optInt("format",0)==3)return o.optLong("generation",0);
    }
   }
  }catch(Exception ignored){}
  return 0;
 }

 /** Apply a validated backup. Preserves folder, photo and update state. */
 static void applyRestore(Context c,String json)throws Exception{
  Parsed parsed=validate(json);
  SharedPreferences p=prefs(c);
  Map<String,Object> snapshot=new HashMap<>();
  for(Map.Entry<String,?> e:p.getAll().entrySet())snapshot.put(e.getKey(),e.getValue());
  try{
   SharedPreferences.Editor ed=p.edit();ed.clear();
   for(Object[] e:parsed.entries){
    String k=(String)e[0];Object v=e[1];
    if(v instanceof Boolean)ed.putBoolean(k,(Boolean)v);
    else if(v instanceof Integer)ed.putInt(k,(Integer)v);
    else if(v instanceof Long)ed.putLong(k,(Long)v);
    else if(v instanceof Float)ed.putFloat(k,(Float)v);
    else ed.putString(k,String.valueOf(v));
   }
   // Preserve device-local state that must survive a restore.
   for(String k:new String[]{"profile_photo","backup_folder_uri","backup_folder_kind","backup_folder_name",
      "backup_last_ok","backup_last_status","backup_permission_lost",
      "auto_backup_folder","auto_backup_last","update_snooze_until"}){
    Object v=snapshot.get(k);
    if(v instanceof String)ed.putString(k,(String)v);
    else if(v instanceof Long)ed.putLong(k,(Long)v);
    else if(v instanceof Boolean)ed.putBoolean(k,(Boolean)v);
   }
   if(!ed.commit())throw new Exception("commit failed");
   sanitize(c);
  }catch(Exception ex){
   // Roll back to the pre-restore snapshot; never leave half-applied data.
   try{SharedPreferences.Editor ed=p.edit();ed.clear();
    for(Map.Entry<String,Object> e:snapshot.entrySet()){
     Object v=e.getValue();
     if(v instanceof Boolean)ed.putBoolean(e.getKey(),(Boolean)v);
     else if(v instanceof Integer)ed.putInt(e.getKey(),(Integer)v);
     else if(v instanceof Long)ed.putLong(e.getKey(),(Long)v);
     else if(v instanceof Float)ed.putFloat(e.getKey(),(Float)v);
     else if(v!=null)ed.putString(e.getKey(),String.valueOf(v));
    }
    ed.commit();
   }catch(Exception ignored){}
   throw ex;
  }
 }

 static void sanitize(Context c){
  SharedPreferences p=prefs(c);
  SharedPreferences.Editor fix=p.edit();
  try{double la=Double.parseDouble(p.getString("lat","23.8103"));
   if(la<-90||la>90||Double.isNaN(la))fix.putString("lat","23.8103");
  }catch(Exception e){fix.putString("lat","23.8103");}
  try{double ln=Double.parseDouble(p.getString("lng","90.4125"));
   if(ln<-180||ln>180||Double.isNaN(ln))fix.putString("lng","90.4125");
  }catch(Exception e){fix.putString("lng","90.4125");}
  String theme=p.getString("theme","dark");
  if(!theme.equals("dark")&&!theme.equals("mid")&&!theme.equals("light")&&!theme.equals("system"))
   fix.putString("theme","dark");
  String lang=p.getString("lang","bn");
  if(!lang.equals("bn")&&!lang.equals("en"))fix.putString("lang","bn");
  int hijri=p.getInt("hijri_off",0);
  if(hijri<-1||hijri>1)fix.putInt("hijri_off",0);
  for(String k:new String[]{"off_sehri","off_iftar"}){
   int v=p.getInt(k,0);if(v<-30||v>30)fix.putInt(k,Math.max(-30,Math.min(30,v)));
  }
  int ls=p.getInt("quran_last_surah",0);if(ls<0||ls>114)fix.putInt("quran_last_surah",0);
  int kh=p.getInt("khatm_read",0);if(kh<0||kh>604)fix.putInt("khatm_read",0);
  float qf=p.getFloat("quran_font",27f);if(qf<20||qf>40||Float.isNaN(qf))fix.putFloat("quran_font",27f);
  fix.apply();
 }

 // ---------- SAF file access ----------
 static final String FILE_PREFIX="my-ramadan-backup-";
 static java.util.List<Object[]> listBackupFiles(Context c,Uri tree){
  java.util.List<Object[]> out=new ArrayList<>();
  Cursor cur=null;
  try{String treeId=DocumentsContract.getTreeDocumentId(tree);
   Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,treeId);
   cur=c.getContentResolver().query(children,new String[]{
    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
    DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null);
   if(cur!=null)while(cur.moveToNext()){
    String name=cur.getString(1);
    if(name!=null&&(name.equals(FILE_NAME)||(name.startsWith(FILE_PREFIX)&&name.endsWith(".json"))))
     out.add(new Object[]{name,DocumentsContract.buildDocumentUriUsingTree(tree,cur.getString(0))});
   }
  }catch(Exception ignored){}
  finally{if(cur!=null)cur.close();}
  // the single backup file first; legacy timestamped files newest first
  out.sort((a,b2)->{
   String x=(String)a[0],y=(String)b2[0];
   if(x.equals(FILE_NAME)&&!y.equals(FILE_NAME))return -1;
   if(y.equals(FILE_NAME)&&!x.equals(FILE_NAME))return 1;
   return y.compareTo(x);});
  return out;
 }
 static Uri findBackupFile(Context c,Uri tree){
  java.util.List<Object[]> files=listBackupFiles(c,tree);
  return files.isEmpty()?null:(Uri)files.get(0)[1];
 }

 static String readUri(Context c,Uri u)throws Exception{
  InputStream is=c.getContentResolver().openInputStream(u);
  if(is==null)throw new Exception("cannot open");
  try{ByteArrayOutputStream bo=new ByteArrayOutputStream();
   byte[] buf=new byte[8192];int n;
   while((n=is.read(buf))>0){
    bo.write(buf,0,n);
    if(bo.size()>MAX_BYTES)throw new Exception("too large");
   }
   return bo.toString("UTF-8");
  }finally{is.close();}
 }

 static void writeUri(Context c,Uri u,String content)throws Exception{
  OutputStream os=c.getContentResolver().openOutputStream(u,"wt");
  if(os==null)throw new Exception("cannot open for write");
  try{os.write(content.getBytes(StandardCharsets.UTF_8));os.flush();}
  finally{os.close();}
 }

 static String readBackupFromFolder(Context c)throws Exception{
  if(!hasFolder(c))throw new Exception("no folder");
  if(permissionLost(c)){
   prefs(c).edit().putBoolean("backup_permission_lost",true).apply();
   throw new Exception("permission");
  }
  java.util.List<Object[]> files=listBackupFiles(c,Uri.parse(folderUri(c)));
  if(files.isEmpty())throw new Exception("not found");
  // Single file first, then legacy timestamped files newest first
  // (migration): the first file holding a valid slot wins, so a
  // corrupt single file never hides a good old backup.
  for(Object[] f:files){
   try{
    String content=readUri(c,(Uri)f[1]);
    validate(content); // newest valid slot, checksum checked
    return content;
   }catch(Exception ignored){}
  }
  throw new Exception("corrupt");
 }

 /**
  * Overwrite the single backup file with the previous good slot plus
  * the new slot. The previous-good line is written and flushed first,
  * so a write cut short mid-way still leaves it complete.
  */
 static void writeContainer(Context c,Uri file,String content)throws Exception{
  OutputStream os=c.getContentResolver().openOutputStream(file,"wt");
  if(os==null)throw new Exception("cannot open for write");
  try{
   String[] lines=content.split("\n",-1);
   for(int i=0;i<lines.length;i++){
    if(lines[i].isEmpty()&&i==lines.length-1)break;
    os.write((lines[i]+"\n").getBytes(StandardCharsets.UTF_8));
    os.flush();
   }
  }finally{os.close();}
 }

 /**
  * Read the file back (with retries: Drive's provider can answer with
  * stale content for a moment) and confirm a valid slot with exactly
  * the checksum we meant to write is present.
  */
 static boolean verifyWritten(Context c,Uri file,String wantChecksum){
  for(int attempt=0;attempt<5;attempt++){
   try{
    if(attempt>0)Thread.sleep(1000L*attempt);
    String back=readUri(c,file);
    if(containsValidSlot(back,wantChecksum))return true;
   }catch(Exception ignored){}
  }
  return false;
 }

 /**
  * Best-effort rollback after a failed write/verify: put the previous
  * good backup back into the same single file. With no previous good
  * backup, a file created by this very attempt is removed again so no
  * corrupt file is left behind; legacy timestamped files are never
  * touched here.
  */
 static void rollback(Context c,Uri file,String prevSlot,boolean createdHere){
  if(file==null)return;
  try{
   if(prevSlot!=null){
    writeContainer(c,file,buildContainer(prevSlot,prevSlot,0));
   }else if(createdHere){
    try{DocumentsContract.deleteDocument(c.getContentResolver(),file);}
    catch(Exception ignored){}
   }
  }catch(Exception ignored){}
 }

 /**
  * Write the backup now into the ONE backup file, overwriting it in
  * place. No timestamped file is created and (after the one-time
  * migration cleanup) nothing is deleted, so Drive stays quiet.
  * Returns true only after read-back verification. On failure the
  * previous good backup is restored into the same file and last-ok is
  * untouched. No notification is ever posted.
  */
 static boolean writeBackup(Context c){
  synchronized(LOCK){
   SharedPreferences p=prefs(c);
   Uri file=null;boolean createdHere=false;boolean writeStarted=false;
   String prevSlot=null;
   try{
    p.edit().putLong("backup_last_attempt",System.currentTimeMillis()).apply();
    if(!hasFolder(c)){p.edit().putString("backup_last_status","no_folder").apply();return false;}
    if(permissionLost(c)){
     p.edit().putBoolean("backup_permission_lost",true)
      .putString("backup_last_status","permission").apply();
     return false;
    }
    Uri tree=Uri.parse(folderUri(c));
    // New data is built and fully validated BEFORE the file is touched.
    String newSlot=buildJson(c);
    java.util.List<Object[]> files=listBackupFiles(c,tree);
    // Find the single file (Drive can hold same-name duplicates: keep
    // the one with the newest valid slot, extras are migration cleanup)
    // and the previous good slot, from the single file if possible,
    // else from the newest valid legacy timestamped backup.
    java.util.List<Object[]> singles=new ArrayList<>();
    java.util.List<Object[]> legacy=new ArrayList<>();
    for(Object[] f:files){
     if(FILE_NAME.equals(f[0]))singles.add(f);else legacy.add(f);
    }
    long prevAt=-1,generation=0;
    for(Object[] f:singles){
     try{
      String content=readUri(c,(Uri)f[1]);
      String slot=newestValidSlot(content);
      long at=slotExportedAt(slot);
      if(at>=prevAt){prevAt=at;prevSlot=slot;file=(Uri)f[1];
       generation=containerGeneration(content);}
     }catch(Exception ignored){}
    }
    if(file==null&&!singles.isEmpty())file=(Uri)singles.get(0)[1];
    if(prevSlot==null){
     for(Object[] f:legacy){
      try{
       String slot=newestValidSlot(readUri(c,(Uri)f[1]));
       long at=slotExportedAt(slot);
       if(at>=prevAt){prevAt=at;prevSlot=slot;}
       break; // legacy list is newest first; first valid one wins
      }catch(Exception ignored){}
     }
    }
    String content=buildContainer(prevSlot,newSlot,generation+1);
    if(file==null){
     String treeId=DocumentsContract.getTreeDocumentId(tree);
     Uri dir=DocumentsContract.buildDocumentUriUsingTree(tree,treeId);
     file=DocumentsContract.createDocument(c.getContentResolver(),dir,
      "application/json",FILE_NAME);
     if(file==null)throw new Exception("create failed");
     createdHere=true;
    }
    writeStarted=true;
    writeContainer(c,file,content);
    if(!verifyWritten(c,file,slotChecksum(newSlot))){
     rollback(c,file,prevSlot,createdHere);
     p.edit().putString("backup_last_status","verify_failed").apply();
     return false;
    }
    // Verified. One-time migration cleanup only: remove legacy
    // timestamped files and same-name duplicates so exactly one
    // backup file remains. Later backups create/delete nothing.
    for(Object[] f:legacy){
     try{DocumentsContract.deleteDocument(c.getContentResolver(),(Uri)f[1]);}
     catch(Exception ignored){}
    }
    for(Object[] f:singles){
     if(!f[1].equals(file)){
      try{DocumentsContract.deleteDocument(c.getContentResolver(),(Uri)f[1]);}
      catch(Exception ignored){}
     }
    }
    long now=System.currentTimeMillis();
    p.edit().putLong("backup_last_ok",now).putLong("auto_backup_last",now)
     .putString("backup_last_status","ok").putBoolean("backup_permission_lost",false).apply();
    return true;
   }catch(SecurityException e){
    if(writeStarted)rollback(c,file,prevSlot,createdHere);
    p.edit().putBoolean("backup_permission_lost",true)
     .putString("backup_last_status","permission").apply();
    return false;
   }catch(Exception e){
    // A write that failed half-way must not lose the previous good
    // backup: rewrite it into the same file before reporting failure.
    if(writeStarted)rollback(c,file,prevSlot,createdHere);
    p.edit().putString("backup_last_status","failed").apply();
    return false;
   }
  }
 }
}
