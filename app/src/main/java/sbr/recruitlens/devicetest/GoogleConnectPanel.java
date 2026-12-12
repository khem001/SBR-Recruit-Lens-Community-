package sbr.recruitlens.devicetest;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.*;
import com.google.android.gms.auth.api.identity.*;
import com.google.android.gms.common.api.Scope;
import java.io.File;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Single authorized source, explicit foreground-only sync, no persisted access token. */
final class GoogleConnectPanel {
 static final int REQUEST=81;
 private final Activity activity;
 private final GoogleResponseSync sync;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final ExecutorService executor=Executors.newSingleThreadExecutor();
 private final TextView status,queueStatus;private final Button retry;private String lastSource="";
 private final EditText link,tab,resumeHeader,portfolioHeader,positionHeader,identityHeader;private final CheckBox attachments,wifiOnly;private final Spinner frequency;private final android.content.SharedPreferences settings;private volatile boolean wifiRequired=true;private long activeDelay=5000;
 interface AttachmentHandler {void ready(GoogleResponseSync sync,String source,String token,BooleanSupplier cancelled,int downloads,int processing);}
 private final AttachmentHandler receiver;private final BooleanSupplier canAuthorize;
 private final Button start,stop,advancedToggle;private final LinearLayout configuration,advanced;
 private volatile boolean foreground,enabled,closed;private volatile boolean running,authorizing;private boolean downloadEnabled;private volatile long epoch;private long delay=5000;private String resumeColumn="",portfolioColumn="",positionColumn="",identityColumn="";
 private String token="",id="",sheetTab="";
 GoogleConnectPanel(Activity a,LinearLayout parent,File root,AttachmentHandler receiver,BooleanSupplier canAuthorize){
  activity=a;sync=new GoogleResponseSync(root);this.receiver=receiver;this.canAuthorize=canAuthorize;settings=a.getSharedPreferences("google-source",Activity.MODE_PRIVATE);
  status=new TextView(a);status.setTextColor(0xff6b6279);status.setText("ยังไม่ได้เชื่อมต่อ Google · ใช้กับข้อมูลทดสอบเท่านั้น");status.setPadding(0,8,0,12);parent.addView(status);
  configuration=new LinearLayout(a);configuration.setOrientation(LinearLayout.VERTICAL);parent.addView(configuration);TextView intro=new TextView(a);intro.setText("ระบุชีตและแท็บ แล้วเชื่อมต่อบัญชีที่มีสิทธิ์อ่าน");intro.setTextColor(0xff6b6279);configuration.addView(intro);
  link=new EditText(a);link.setHint("ลิงก์ Google Sheets ตอบกลับ");link.setSingleLine(true);link.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);link.setText(settings.getString("link",""));configuration.addView(link);
  tab=new EditText(a);tab.setHint("ชื่อแท็บในชีต");tab.setSingleLine(true);tab.setText(settings.getString("tab","การตอบแบบฟอร์ม 1"));configuration.addView(tab);
  attachments=new CheckBox(a);attachments.setText("นำเข้า Resume / Portfolio จากชีตด้วย");attachments.setChecked(false);configuration.addView(attachments);
  advancedToggle=new Button(a);advancedToggle.setAllCaps(false);advancedToggle.setText("รายละเอียดการนำเข้า ▾");style(advancedToggle,false);configuration.addView(advancedToggle);advanced=new LinearLayout(a);advanced.setOrientation(LinearLayout.VERTICAL);advanced.setVisibility(View.GONE);configuration.addView(advanced);advancedToggle.setOnClickListener(v->{boolean open=advanced.getVisibility()!=View.VISIBLE;advanced.setVisibility(open?View.VISIBLE:View.GONE);advancedToggle.setText(open?"รายละเอียดการนำเข้า ▴":"รายละเอียดการนำเข้า ▾");});
  resumeHeader=new EditText(a);resumeHeader.setSingleLine(true);resumeHeader.setHint("ชื่อคอลัมน์ Resume (เว้นว่างได้)");resumeHeader.setText(settings.getString("resume","แนบ Resume"));advanced.addView(resumeHeader);
  portfolioHeader=new EditText(a);portfolioHeader.setSingleLine(true);portfolioHeader.setHint("ชื่อคอลัมน์ Portfolio (เว้นว่างได้)");portfolioHeader.setText(settings.getString("portfolio","แนบ Portfoilo (ถ้ามี)"));advanced.addView(portfolioHeader);
  positionHeader=new EditText(a);positionHeader.setSingleLine(true);positionHeader.setHint("หัวคอลัมน์ตำแหน่งงาน (เว้นว่างได้)");positionHeader.setText(settings.getString("position","ตำแหน่งงานที่ท่านสนใจ"));advanced.addView(positionHeader);
  identityHeader=new EditText(a);identityHeader.setSingleLine(true);identityHeader.setHint("หัวคอลัมน์ ID รายการที่ไม่ซ้ำ (ไม่บังคับ)");identityHeader.setText(settings.getString("identity",""));advanced.addView(identityHeader);
  resumeHeader.setVisibility(View.GONE);portfolioHeader.setVisibility(View.GONE);positionHeader.setVisibility(View.GONE);identityHeader.setVisibility(View.GONE);attachments.setOnCheckedChangeListener((v,on)->{resumeHeader.setVisibility(on?View.VISIBLE:View.GONE);portfolioHeader.setVisibility(on?View.VISIBLE:View.GONE);positionHeader.setVisibility(on?View.VISIBLE:View.GONE);identityHeader.setVisibility(on?View.VISIBLE:View.GONE);});
  wifiOnly=new CheckBox(a);wifiOnly.setText("ซิงก์และดาวน์โหลดผ่าน Wi-Fi เท่านั้น");wifiOnly.setChecked(settings.getBoolean("wifi",true));advanced.addView(wifiOnly);
  frequency=new Spinner(a);ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,new String[]{"ทุก 3 วินาที","ทุก 5 วินาที (แนะนำ)","ทุก 10 วินาที","ทุก 30 วินาที","ทุก 60 วินาที"});adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);frequency.setAdapter(adapter);frequency.setSelection(Math.max(0,Math.min(4,settings.getInt("frequency",1))));advanced.addView(frequency);
  start=new Button(a);start.setAllCaps(false);start.setText("เชื่อมต่อ Google");style(start,true);parent.addView(start);
  stop=new Button(a);stop.setAllCaps(false);stop.setText("หยุดการเชื่อมต่อ");style(stop,false);stop.setEnabled(false);stop.setVisibility(View.GONE);parent.addView(stop);
  queueStatus=new TextView(a);queueStatus.setTextColor(0xff6b6279);queueStatus.setText("คิวไฟล์แนบจะแสดงเมื่อเชื่อมต่อ");queueStatus.setVisibility(View.GONE);parent.addView(queueStatus);retry=new Button(a);retry.setAllCaps(false);retry.setText("ลองไฟล์ที่ไม่สำเร็จใหม่");style(retry,false);retry.setEnabled(false);retry.setVisibility(View.GONE);parent.addView(retry);retry.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("ลองไฟล์ที่ไม่สำเร็จอีกครั้ง?").setMessage("ตรวจสิทธิ์และไฟล์ที่ต้นทางก่อน ระบบจะลองใหม่เฉพาะแหล่งข้อมูลที่เชื่อมอยู่ ไม่ลบรายงานหรือไฟล์ที่นำเข้าแล้ว").setNegativeButton("ยกเลิก",null).setPositiveButton("ลองใหม่",(d,w)->retryFiles()).show());
  start.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("อนุญาตอ่านชีตทดสอบ").setMessage("เลือกบัญชีที่ได้รับอนุญาต ใช้เฉพาะชีตข้อมูลจำลอง ระบบจะเก็บสำเนาแถวในเครื่อง อ่านอย่างเดียว ไม่เปิดแชร์สาธารณะ ไม่ส่งข้อมูลไป AI ภายนอก หากเลือกดาวน์โหลดไฟล์แนบ จะขอสิทธิ์ Drive แบบอ่านอย่างเดียวเพิ่มเติม และอ่านไฟล์จากคอลัมน์ที่ระบุเท่านั้น ช่อง ID ใช้เฉพาะรหัสรายการที่ไม่ซ้ำและไม่เปลี่ยนตลอดอายุรายการ หากไม่แน่ใจให้เว้นว่าง ไม่ใช้ชื่อหรืออีเมลแทน ID").setNegativeButton("ยกเลิก",null).setPositiveButton("อนุญาต",(d,w)->authorize()).show());
  stop.setOnClickListener(v->disconnect("หยุดซิงก์แล้ว · สำเนาข้อมูลเดิมยังอยู่ในเครื่อง"));
 }
 private void style(Button b,boolean primary){float density=activity.getResources().getDisplayMetrics().density;b.setMinHeight((int)(48*density));b.setTextColor(primary?0xffffffff:0xff302444);android.graphics.drawable.GradientDrawable normal=new android.graphics.drawable.GradientDrawable();normal.setColor(primary?0xff7046d9:0xffeee7ff);normal.setCornerRadius(10*density);android.graphics.drawable.GradientDrawable disabled=new android.graphics.drawable.GradientDrawable();disabled.setColor(0xffb4a9c5);disabled.setCornerRadius(10*density);android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();states.addState(new int[]{-android.R.attr.state_enabled},disabled);states.addState(new int[]{},normal);b.setBackground(states);}
 private void authorize(){
  if(closed||running||authorizing)return;if(!canAuthorize.getAsBoolean()){status.setText("รอให้งานในเครื่องหยุดก่อนเชื่อมต่อ");return;}
  try{id=GoogleResponseSync.sheetId(link.getText().toString());sheetTab=tab.getText().toString().trim();if(sheetTab.isEmpty()||sheetTab.length()>100)throw new IllegalArgumentException();}
  catch(Exception e){status.setText("ตรวจลิงก์และชื่อแท็บก่อน");return;}
  downloadEnabled=attachments.isChecked();resumeColumn=resumeHeader.getText().toString().trim();portfolioColumn=portfolioHeader.getText().toString().trim();positionColumn=positionHeader.getText().toString().trim();identityColumn=identityHeader.getText().toString().trim();if(downloadEnabled&&((resumeColumn.isEmpty()&&portfolioColumn.isEmpty())||resumeColumn.length()>200||portfolioColumn.length()>200||positionColumn.length()>200||identityColumn.length()>200)){status.setText("ระบุหัวคอลัมน์ไฟล์แนบ");return;}
  wifiRequired=wifiOnly.isChecked();activeDelay=new long[]{3000,5000,10000,30000,60000}[frequency.getSelectedItemPosition()];settings.edit().putString("link",link.getText().toString().trim()).putString("tab",sheetTab).putString("resume",resumeColumn).putString("portfolio",portfolioColumn).putString("position",positionColumn).putString("identity",identityColumn).putBoolean("wifi",wifiRequired).putInt("frequency",frequency.getSelectedItemPosition()).apply();authorizing=true;start.setEnabled(false);status.setText("กำลังขอสิทธิ์ Google…");long requestEpoch=++epoch;
  List<Scope> scopes=new ArrayList<>();scopes.add(new Scope(GoogleResponseSync.SCOPE));if(downloadEnabled)scopes.add(new Scope(GoogleResponseSync.DRIVE_SCOPE));
  AuthorizationRequest request=AuthorizationRequest.builder().setRequestedScopes(scopes).build();
  Identity.getAuthorizationClient(activity).authorize(request).addOnSuccessListener(result->{
   if(closed||epoch!=requestEpoch)return;
   try{
    if(result.hasResolution()){
     if(result.getPendingIntent()==null)throw new IllegalStateException();
     activity.startIntentSenderForResult(result.getPendingIntent().getIntentSender(),REQUEST,null,0,0,0);
    }else accept(result);
   }catch(Exception e){disconnect("เปิดการอนุญาตไม่ได้ · ตรวจการตั้งค่า OAuth");}
  }).addOnFailureListener(e->{if(!closed&&epoch==requestEpoch)disconnect("อนุญาตไม่สำเร็จ · ตรวจบัญชีและ OAuth ของแอป");});
 }
 void onActivityResult(int resultCode,Intent data){
  if(closed||!authorizing)return;
  if(resultCode!=Activity.RESULT_OK||data==null){disconnect("ยกเลิกการอนุญาต");return;}
  try{accept(Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data));}
  catch(Exception e){disconnect("รับสิทธิ์ไม่สำเร็จ");}
 }
 private void accept(AuthorizationResult result){
  String access=result.getAccessToken();if(access==null||access.isEmpty()){disconnect("ไม่มีสิทธิ์อ่านชีต");return;}
  token=access;authorizing=false;enabled=true;delay=activeDelay;start.setEnabled(false);start.setVisibility(View.GONE);stop.setEnabled(true);stop.setVisibility(View.VISIBLE);configuration.setVisibility(View.GONE);queueStatus.setVisibility(View.VISIBLE);link.setEnabled(false);tab.setEnabled(false);attachments.setEnabled(false);resumeHeader.setEnabled(false);portfolioHeader.setEnabled(false);positionHeader.setEnabled(false);identityHeader.setEnabled(false);wifiOnly.setEnabled(false);frequency.setEnabled(false);status.setText("อนุญาตแล้ว · กำลังตรวจข้อมูล");schedule(0);
 }
 private final Runnable tick=this::poll;
 private void schedule(long ms){handler.removeCallbacks(tick);if(foreground&&enabled&&!closed)handler.postDelayed(tick,ms);}
 private void poll(){
  if(!foreground||!enabled||closed||running)return;
  if(!networkAllowed()){status.setText("พักซิงก์ · รอ Wi-Fi");schedule(5000);return;}
  running=true;long current=epoch;String access=token,source=id,name=sheetTab;
  executor.execute(()->{
   GoogleResponseSync.Result result=null;Exception error=null;String queue="";
   try{result=sync.sync(source,name,access,downloadEnabled,resumeColumn,portfolioColumn,positionColumn,identityColumn,()->closed||!enabled||!foreground||epoch!=current||!networkAllowed());if(downloadEnabled)queue=sync.queueSummary(result.source);}catch(Exception e){error=e;}
   final GoogleResponseSync.Result completed=result;final Exception failure=error;final String summary=queue;
   handler.post(()->{
    running=false;if(closed||!enabled)return;if(current!=epoch){schedule(0);return;}
    if(failure instanceof GoogleResponseSync.HttpFailure){int code=((GoogleResponseSync.HttpFailure)failure).code;
     if(code==401||code==403||code==404||code==400){disconnect("เข้าถึงชีตไม่ได้ (HTTP "+code+") · ตรวจสิทธิ์ ลิงก์ หรืออนุญาตอีกครั้ง");return;}
    }
    if(failure!=null){delay=Math.min(120000,Math.max(10000,delay*2));delay=Math.min(120000,delay+java.util.concurrent.ThreadLocalRandom.current().nextInt(1000));status.setText("ซิงก์ไม่สำเร็จ · ลองอีกครั้งใน "+delay/1000+" วินาที");}
    else{lastSource=completed.source;queueStatus.setText(downloadEnabled?summary:"อ่านเฉพาะข้อมูลตอบกลับ");retry.setEnabled(downloadEnabled&&!lastSource.isEmpty());retry.setVisibility(downloadEnabled?View.VISIBLE:View.GONE);delay=!completed.more&&completed.added==0&&completed.queued==0?Math.max(30000,activeDelay):Math.max(downloadEnabled?5000:3000,activeDelay);status.setText("เชื่อมต่อแล้ว · "+(completed.more?"กำลังอ่านข้อมูลต่อ":"ตรวจข้อมูลรอบล่าสุดเสร็จ")+"\nพบ "+completed.rows+" รายการในช่วงนี้ · ใหม่ "+completed.added+(completed.capped?" · จำกัด 20,000 แถว":"")+(downloadEnabled?(completed.mappingValid?" · รอไฟล์ "+completed.queued:" · ตรวจชื่อคอลัมน์ไฟล์แนบในรายละเอียดการนำเข้า"):""));if(downloadEnabled&&!completed.mappingValid){disconnect("ชื่อคอลัมน์ไฟล์แนบไม่ตรงกับชีต · ตรวจรายละเอียดแล้วเชื่อมต่อใหม่");advanced.setVisibility(View.VISIBLE);advancedToggle.setText("รายละเอียดการนำเข้า ▴");return;}if(downloadEnabled&&completed.mappingValid&&completed.queued>0&&foreground)receiver.ready(sync,completed.source,access,()->closed||!enabled||!foreground||epoch!=current||!networkAllowed(),completed.downloadable,completed.processable);}
    schedule(delay);
   });
  });
 }
 private void retryFiles(){if(!enabled||running||!downloadEnabled||lastSource.isEmpty())return;retry.setEnabled(false);running=true;long current=epoch;String source=lastSource;executor.execute(()->{int count=-1;try{count=sync.retryFailed(source);}catch(Exception ignored){}final int n=count;handler.post(()->{running=false;if(closed||!enabled)return;if(epoch!=current){retry.setEnabled(downloadEnabled&&!lastSource.isEmpty());schedule(0);return;}queueStatus.setText(n<0?"ลองใหม่ไม่สำเร็จ":"นำกลับเข้าคิว "+n+" ไฟล์");retry.setEnabled(true);schedule(0);});});}
 private boolean networkAllowed(){if(!wifiRequired)return true;android.net.ConnectivityManager cm=(android.net.ConnectivityManager)activity.getSystemService(Activity.CONNECTIVITY_SERVICE);if(cm==null)return false;android.net.NetworkCapabilities cap=cm.getNetworkCapabilities(cm.getActiveNetwork());return cap!=null&&cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);}
 boolean isBusy(){return enabled||running||authorizing;}
 void resume(){foreground=true;schedule(0);}
 void pause(){foreground=false;if(enabled)epoch++;handler.removeCallbacks(tick);}
 void stopAuto(){disconnect("พักการซิงก์และดาวน์โหลด · เปิดใหม่เมื่อต้องการ");}
 void close(){closed=true;enabled=false;token="";epoch++;handler.removeCallbacksAndMessages(null);executor.shutdownNow();}
 private void disconnect(String message){enabled=false;authorizing=false;epoch++;token="";handler.removeCallbacks(tick);start.setEnabled(!running);start.setVisibility(View.VISIBLE);configuration.setVisibility(View.VISIBLE);stop.setEnabled(false);stop.setVisibility(View.GONE);retry.setEnabled(false);retry.setVisibility(View.GONE);lastSource="";queueStatus.setText("คิวเดิมยังอยู่ในเครื่อง");queueStatus.setVisibility(View.VISIBLE);link.setEnabled(true);tab.setEnabled(true);attachments.setEnabled(true);resumeHeader.setEnabled(true);portfolioHeader.setEnabled(true);positionHeader.setEnabled(true);identityHeader.setEnabled(true);wifiOnly.setEnabled(true);frequency.setEnabled(true);status.setText(message);if(running)handler.postDelayed(new Runnable(){public void run(){if(closed||enabled||authorizing)return;if(running)handler.postDelayed(this,500);else start.setEnabled(true);}},500);}
}
