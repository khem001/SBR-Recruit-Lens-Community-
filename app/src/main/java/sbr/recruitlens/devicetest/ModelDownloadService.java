package sbr.recruitlens.devicetest;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import java.io.*;
import java.net.*;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
/** Explicit user-started transfer; no Activity, model inference, or document access. */
public final class ModelDownloadService extends Service {
 private static final String CHANNEL="model-downloads", PAUSE="sbr.recruitlens.PAUSE", START="sbr.recruitlens.DOWNLOAD";
 static final String OPEN_DOWNLOADS="sbr.recruitlens.OPEN_DOWNLOADS";
 private static final int NOTICE=3201;
 private static final AtomicBoolean ACTIVE=new AtomicBoolean();
 private static final ExecutorService WORKER=Executors.newSingleThreadExecutor();
 private static final Handler MAIN=new Handler(Looper.getMainLooper());
 private static volatile Runnable listener;
 private static volatile Snapshot state=new Snapshot("","",0,0,0,false);
 private final AtomicBoolean stop=new AtomicBoolean();
 private volatile boolean timedOut;private boolean started;
 private PowerManager.WakeLock lock;
 private long lastUpdate,lastBytes,lastSpeedTime,rate;
 static final class Snapshot {
  final String id,message;final long done,total,speed;final boolean active;
  Snapshot(String i,String m,long d,long t,long s,boolean a){id=i;message=m;done=d;total=t;speed=s;active=a;}
  int percent(){return total>0?(int)Math.min(100,100*done/total):0;}
  String display(){return message+(total>0?String.format(Locale.ROOT," · %d%% · %.2f / %.2f GB",percent(),done/1e9,total/1e9):"")+(active&&speed>0&&done<total?String.format(Locale.ROOT," · %.1f MB/s · เหลือประมาณ %d นาที",speed/1e6,Math.max(1,(total-done)/speed/60)):"");}
 }
 static boolean active(){return ACTIVE.get();}
 static Snapshot snapshot(){return state;}
 static void observe(Runnable r){listener=r;}
 static void unobserve(Runnable r){if(listener==r)listener=null;}
 static void recover(Context c){if(!active()&&state.id.isEmpty()){String id=c.getSharedPreferences("model-download",0).getString("pending","");if(!id.isEmpty())state=new Snapshot(id,"ดาวน์โหลดค้าง · กดดาวน์โหลดต่อ",0,0,0,false);}}
 private static void publish(Snapshot s){state=s;MAIN.post(()->{Runnable r=listener;if(r!=null)r.run();});}
 static String title(String id){switch(id){case "mnn-model":return "Qwen3 1.7B";case "mnn-model-vision":return "Qwen3-VL 2B";case "trial-glm":return "GLM-OCR";case "trial-qwen35":return "Qwen3.5 2B";case "trial-qwen35_4b":return "Qwen3.5 4B";case "gemma":return "Gemma 4 E4B";case "typhoon":return "Typhoon OCR V2";default:return "";}}
 static boolean start(Context c,String id){
  if(title(id).isEmpty()||!ACTIVE.compareAndSet(false,true))return false;
  publish(new Snapshot(id,"กำลังเตรียมดาวน์โหลด",0,0,0,true));
  try{c.startForegroundService(new Intent(c,ModelDownloadService.class).setAction(START).putExtra("id",id));return true;}
  catch(RuntimeException e){ACTIVE.set(false);publish(new Snapshot(id,"เริ่มดาวน์โหลดไม่ได้ · ลองใหม่",0,0,0,false));return false;}
 }
 static void pause(Context c){if(active())try{c.startService(new Intent(c,ModelDownloadService.class).setAction(PAUSE));}catch(RuntimeException ignored){}}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i!=null&&PAUSE.equals(i.getAction())){if(!started&&!active())stopSelf();else {stop.set(true);Snapshot old=state;showProgress(new Snapshot(old.id,"กำลังพักดาวน์โหลด",old.done,old.total,0,true));}return START_NOT_STICKY;}if(started)return START_NOT_STICKY;started=true;
  String id=i==null?"":i.getStringExtra("id");if(id==null||title(id).isEmpty()){ACTIVE.set(false);stopSelf();return START_NOT_STICKY;}
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel(CHANNEL,"ดาวน์โหลดโมเดล",NotificationManager.IMPORTANCE_LOW));
  try{if(Build.VERSION.SDK_INT>=29)startForeground(NOTICE,notification(state),ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);else startForeground(NOTICE,notification(state));}
  catch(RuntimeException e){ACTIVE.set(false);publish(new Snapshot(id,"Android ไม่อนุญาตให้เริ่มดาวน์โหลด",0,0,0,false));stopSelf();return START_NOT_STICKY;}
  getSharedPreferences("model-download",0).edit().putString("pending",id).commit();
  lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"RecruitLens:ModelDownload");lock.acquire(6*60*60*1000L);
  WORKER.execute(()->runTransfer(id));return START_NOT_STICKY;
 }
 private Notification notification(Snapshot s){
  PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).setAction(OPEN_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  PendingIntent halt=PendingIntent.getService(this,1,new Intent(this,ModelDownloadService.class).setAction(PAUSE),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_model_transfer).setColor(0xff7046d9).setContentTitle("ดาวน์โหลดโมเดล · "+title(s.id)).setContentText(s.display()).setStyle(new Notification.BigTextStyle().bigText(s.display())).setContentIntent(open).setOnlyAlertOnce(true).setShowWhen(false).setCategory(Notification.CATEGORY_PROGRESS).setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(s.active).setAutoCancel(!s.active);
  if(Build.VERSION.SDK_INT>=31&&s.active)b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
  if(s.active){b.setProgress(100,s.percent(),s.total<=0);if(!stop.get())b.addAction(android.R.drawable.ic_media_pause,"พัก",halt);}else b.addAction(android.R.drawable.ic_menu_view,"เปิดคลังโมเดล",open);
  return b.build();
 }
 private void showProgress(Snapshot s){publish(s);MAIN.post(()->{if(active()&&!timedOut&&state==s)try{getSystemService(NotificationManager.class).notify(NOTICE,notification(s));}catch(SecurityException ignored){}});}
 private void update(String id,String phase,long done,long total){
  if(stop.get())return;
  boolean verifying="verify".equals(phase);if(verifying&&state.total>0){done=state.done;total=state.total;}
  long now=SystemClock.elapsedRealtime();if(now-lastUpdate<1000&&!(done==total&&state.done!=total)&&!(verifying&&!state.message.equals("ตรวจความถูกต้อง")))return;
  if(lastSpeedTime!=0&&now>lastSpeedTime&&done>=lastBytes&&!"verify".equals(phase))rate=(done-lastBytes)*1000/Math.max(1,now-lastSpeedTime);else rate=0;
  lastBytes=done;lastSpeedTime=now;lastUpdate=now;
  showProgress(new Snapshot(id,verifying?"ตรวจความถูกต้อง":"กำลังดาวน์โหลด",done,total,verifying?0:rate,true));
 }
 private void transfer(String id,File root)throws Exception{
  OfficialModelDownload.Progress progress=(n,d,t)->update(id,n,d,t);
  switch(id){
   case "mnn-model":OfficialModelDownload.install(new File(root,id),stop,progress);break;
   case "mnn-model-vision":OfficialModelDownload.install(new File(root,id),stop,progress,true);break;
   case "trial-glm":OfficialModelDownload.installTrial(new File(root,id),OfficialModelDownload.Trial.GLM,stop,progress);break;
   case "trial-qwen35":OfficialModelDownload.installTrial(new File(root,id),OfficialModelDownload.Trial.QWEN35,stop,progress);break;
   case "trial-qwen35_4b":OfficialModelDownload.installTrial(new File(root,id),OfficialModelDownload.Trial.QWEN35_4B,stop,progress);break;
   case "gemma":GemmaModel.install(root,stop,progress);break;
   case "typhoon":TyphoonLocal.install(root,stop,progress);break;
   default:throw new IOException("Invalid model");
  }
 }
 private static boolean temporary(Exception e){String m=e.getMessage();return e instanceof SocketTimeoutException||e instanceof SocketException||e instanceof UnknownHostException||(m!=null&&m.matches("(?s).*(HTTP (429|5[0-9]{2})|Incomplete download).*"));}
 private void runTransfer(String id){
  boolean complete=false;String message="ดาวน์โหลดค้าง · ทำต่อได้";
  try{
   File root=new File(getNoBackupFilesDir(),"device-test");
   for(int n=0;;n++){
    try{transfer(id,root);complete=true;message="ดาวน์โหลดเสร็จ · พร้อมทดสอบ";break;}
    catch(Exception e){if(stop.get()||!temporary(e)||n>=3)throw e;showProgress(new Snapshot(id,"เครือข่ายสะดุด · กำลังลองใหม่",state.done,state.total,0,true));for(int tick=0;tick<Math.min(30,5*(1<<n));tick++){OfficialModelDownload.cancel(stop);Thread.sleep(1000);}}
   }
  }catch(Exception|LinkageError e){String reason=e.getMessage();message=stop.get()?"พักแล้ว · ดาวน์โหลดต่อได้":reason!=null&&(reason.contains("storage")||reason.contains("disk space"))?"พื้นที่ไม่เพียงพอ · ดาวน์โหลดต่อได้":"ดาวน์โหลดไม่สำเร็จ · ลองใหม่ได้"; }
  finally{
   if(complete)getSharedPreferences("model-download",0).edit().remove("pending").commit();
   final boolean finished=complete;final String text=message;Snapshot old=state;
   MAIN.post(()->{if(lock!=null&&lock.isHeld())lock.release();if(!timedOut){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}ACTIVE.set(false);Snapshot result=new Snapshot(id,text,finished?old.total:old.done,old.total,0,false);publish(result);try{getSystemService(NotificationManager.class).notify(NOTICE,notification(result));}catch(SecurityException ignored){}});
  }
 }
 @Override public void onTimeout(int startId,int fgsType){timedOut=true;stop.set(true);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 @Override public void onDestroy(){stop.set(true);super.onDestroy();}
}
