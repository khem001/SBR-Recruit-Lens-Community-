package sbr.recruitlens.devicetest;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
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

/** Authorized tabs, sequential full sweeps, foreground-only sync, no persisted access token. */
final class GoogleConnectPanel {
 static final int REQUEST=81;
 private final Activity activity;
 private final GoogleResponseSync sync;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final ExecutorService executor=Executors.newSingleThreadExecutor();
 private final TextView status,queueStatus;private final Button retry;private String lastSource="";
 private final EditText link,tab,resumeHeader,portfolioHeader,positionHeader,identityHeader;private final CheckBox attachments,wifiOnly;private final android.content.SharedPreferences settings;private volatile boolean wifiRequired=true;
 interface AttachmentHandler {void ready(GoogleResponseSync sync,String source,String token,BooleanSupplier cancelled,int downloads,int processing);}
 private final AttachmentHandler receiver;private final BooleanSupplier canAuthorize;private final Runnable inboxChanged;
 private final Button start,advancedToggle,viewAnswers;private boolean mappingReview;private AlertDialog mappingDialog;
 interface MappingAi {void suggest(List<String> headers,java.util.function.Consumer<FormMapping.Role[]> done);}
 private final MappingAi mappingAi;private final LinearLayout configuration,advanced;
 private volatile boolean foreground,enabled,closed;private volatile boolean running,authorizing;private boolean downloadEnabled;private volatile long epoch;private long delay=ConnectPolicy.ACTIVE_MS;private String resumeColumn="",portfolioColumn="",positionColumn="",identityColumn="";
 private String token="",id="",sheetTab="";private List<String> sheetTabs=Collections.emptyList(),sheetIds=Collections.emptyList();private int tabIndex=0;private final Set<String> deferredMappings=new HashSet<>();
 GoogleConnectPanel(Activity a,LinearLayout parent,File root,AttachmentHandler receiver,BooleanSupplier canAuthorize,MappingAi mappingAi,Runnable inboxChanged){
  this.inboxChanged=inboxChanged;
  this.mappingAi=mappingAi;
  activity=a;sync=new GoogleResponseSync(root);this.receiver=receiver;this.canAuthorize=canAuthorize;settings=a.getSharedPreferences("google-source",Activity.MODE_PRIVATE);
  status=new TextView(a);WorkspaceUi.status(status);status.setText("ยังไม่ได้เชื่อมต่อ");parent.addView(status);
  configuration=new LinearLayout(a);configuration.setOrientation(LinearLayout.VERTICAL);parent.addView(configuration);
  link=new EditText(a);link.setHint("ลิงก์ Google Sheets (หนึ่งบรรทัดต่อไฟล์; ลิงก์ | ชื่อแท็บ ได้)");link.setSingleLine(false);link.setMaxLines(5);link.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);link.setText(settings.getString("link",""));WorkspaceUi.field(link);WorkspaceUi.add(configuration,link);
  tab=new EditText(a);tab.setHint("ชื่อแท็บในชีต (หลายแท็บ: หนึ่งชื่อต่อบรรทัด)");tab.setSingleLine(false);tab.setMaxLines(5);tab.setText(settings.getString("tab","การตอบแบบฟอร์ม 1"));WorkspaceUi.field(tab);WorkspaceUi.add(configuration,tab);
  attachments=new CheckBox(a);attachments.setText("นำเข้าไฟล์แนบ");attachments.setChecked(settings.getBoolean("attachments",false));WorkspaceUi.check(attachments);WorkspaceUi.add(configuration,attachments);
  advancedToggle=new Button(a);advancedToggle.setAllCaps(false);advancedToggle.setText("ขั้นสูง ▾");style(advancedToggle,false);WorkspaceUi.add(configuration,advancedToggle);advanced=new LinearLayout(a);advanced.setOrientation(LinearLayout.VERTICAL);advanced.setVisibility(View.GONE);configuration.addView(advanced);advancedToggle.setOnClickListener(v->{boolean open=advanced.getVisibility()!=View.VISIBLE;advanced.setVisibility(open?View.VISIBLE:View.GONE);advancedToggle.setText(open?"ขั้นสูง ▴":"ขั้นสูง ▾");});
  resumeHeader=new EditText(a);resumeHeader.setSingleLine(true);resumeHeader.setHint("ชื่อคอลัมน์ Resume (เว้นว่างได้)");resumeHeader.setText(settings.getString("resume",""));WorkspaceUi.field(resumeHeader);WorkspaceUi.add(advanced,resumeHeader);
  portfolioHeader=new EditText(a);portfolioHeader.setSingleLine(true);portfolioHeader.setHint("ชื่อคอลัมน์ Portfolio (เว้นว่างได้)");portfolioHeader.setText(settings.getString("portfolio",""));WorkspaceUi.field(portfolioHeader);WorkspaceUi.add(advanced,portfolioHeader);
  positionHeader=new EditText(a);positionHeader.setSingleLine(true);positionHeader.setHint("หัวคอลัมน์ตำแหน่งงาน (เว้นว่างได้)");positionHeader.setText(settings.getString("position",""));WorkspaceUi.field(positionHeader);WorkspaceUi.add(advanced,positionHeader);
  identityHeader=new EditText(a);identityHeader.setSingleLine(true);identityHeader.setHint("หัวคอลัมน์ ID รายการที่ไม่ซ้ำ (ไม่บังคับ)");identityHeader.setText(settings.getString("identity",""));WorkspaceUi.field(identityHeader);WorkspaceUi.add(advanced,identityHeader);
  int attachmentVisibility=attachments.isChecked()?View.VISIBLE:View.GONE;resumeHeader.setVisibility(attachmentVisibility);portfolioHeader.setVisibility(attachmentVisibility);positionHeader.setVisibility(attachmentVisibility);identityHeader.setVisibility(attachmentVisibility);attachments.setOnCheckedChangeListener((v,on)->{resumeHeader.setVisibility(on?View.VISIBLE:View.GONE);portfolioHeader.setVisibility(on?View.VISIBLE:View.GONE);positionHeader.setVisibility(on?View.VISIBLE:View.GONE);identityHeader.setVisibility(on?View.VISIBLE:View.GONE);});
  wifiOnly=new CheckBox(a);wifiOnly.setText("ซิงก์และดาวน์โหลดผ่าน Wi-Fi เท่านั้น");wifiOnly.setChecked(settings.getBoolean("wifi",true));WorkspaceUi.check(wifiOnly);WorkspaceUi.add(advanced,wifiOnly);
  start=new Button(a);start.setAllCaps(false);start.setText("เชื่อมต่อ Google");style(start,true);WorkspaceUi.add(parent,start);
  queueStatus=new TextView(a);WorkspaceUi.status(queueStatus);queueStatus.setText("");queueStatus.setVisibility(View.GONE);parent.addView(queueStatus);retry=new Button(a);retry.setAllCaps(false);retry.setText("ลองใหม่");style(retry,false);retry.setEnabled(false);retry.setVisibility(View.GONE);WorkspaceUi.add(parent,retry);retry.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("ลองไฟล์ที่ไม่สำเร็จอีกครั้ง?").setMessage("ตรวจสิทธิ์และไฟล์ที่ต้นทางก่อน ระบบจะลองใหม่เฉพาะแหล่งข้อมูลที่เชื่อมอยู่ ไม่ลบรายงานหรือไฟล์ที่นำเข้าแล้ว").setNegativeButton("ยกเลิก",null).setPositiveButton("ลองใหม่",(d,w)->retryFiles()).show());
  viewAnswers=new Button(a);viewAnswers.setText("ดูคำตอบจากฟอร์ม");style(viewAnswers,false);WorkspaceUi.add(parent,viewAnswers);viewAnswers.setOnClickListener(v->showAnswers());
  renderControls();start.setOnClickListener(v->{if(enabled){disconnect("ไม่ได้เชื่อมต่อ");return;}new AlertDialog.Builder(a).setTitle("อนุญาตอ่านชีตทดสอบ").setMessage("เลือกบัญชีที่ได้รับอนุญาต ใช้เฉพาะชีตข้อมูลจำลอง ระบบจะเก็บสำเนาแถวในเครื่อง อ่านอย่างเดียว ไม่เปิดแชร์สาธารณะ ไม่ส่งข้อมูลไป AI ภายนอก หากเลือกดาวน์โหลดไฟล์แนบ จะขอสิทธิ์ Drive แบบอ่านอย่างเดียวเพิ่มเติม ตรวจการจับคู่หัวข้อก่อนเริ่มนำเข้า และอ่านไฟล์จากคอลัมน์ที่ยืนยันเท่านั้น ช่อง ID ใช้เฉพาะรหัสรายการที่ไม่ซ้ำและไม่เปลี่ยนตลอดอายุรายการ หากไม่แน่ใจให้เว้นว่าง ไม่ใช้ชื่อหรืออีเมลแทน ID").setNegativeButton("ยกเลิก",null).setPositiveButton("อนุญาต",(d,w)->authorize()).show();});
 }
 private void style(Button b,boolean primary){WorkspaceUi.button(b,primary);}
 private void authorize(){
  if(closed||running||authorizing)return;if(!canAuthorize.getAsBoolean()){status.setText("รอให้งานในเครื่องหยุดก่อนเชื่อมต่อ");return;}
  try{List<SyncSources.Source> sources=SyncSources.parse(link.getText().toString(),tab.getText().toString(),GoogleResponseSync::sheetId);sheetIds=new ArrayList<>();sheetTabs=new ArrayList<>();for(SyncSources.Source source:sources){sheetIds.add(source.id);sheetTabs.add(source.tab);}tabIndex=0;id=sheetIds.get(0);sheetTab=sheetTabs.get(0);deferredMappings.clear();}
  catch(Exception e){status.setText("ตรวจลิงก์และชื่อแท็บก่อน");return;}
  downloadEnabled=attachments.isChecked();resumeColumn=resumeHeader.getText().toString().trim();portfolioColumn=portfolioHeader.getText().toString().trim();positionColumn=positionHeader.getText().toString().trim();identityColumn=identityHeader.getText().toString().trim();if(downloadEnabled&&(resumeColumn.length()>200||portfolioColumn.length()>200||positionColumn.length()>200||identityColumn.length()>200)){status.setText("ระบุหัวคอลัมน์ไฟล์แนบ");return;}
  wifiRequired=wifiOnly.isChecked();settings.edit().putString("link",link.getText().toString().trim()).putString("tab",tab.getText().toString().trim()).putString("resume",resumeColumn).putString("portfolio",portfolioColumn).putString("position",positionColumn).putString("identity",identityColumn).putBoolean("wifi",wifiRequired).putBoolean("attachments",downloadEnabled).apply();authorizing=true;renderControls();status.setText("กำลังขอสิทธิ์ Google…");long requestEpoch=++epoch;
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
  token=access;authorizing=false;enabled=true;delay=ConnectPolicy.ACTIVE_MS;renderControls();status.setText("กำลังตรวจข้อมูล…");schedule(0);
 }
 private final Runnable tick=this::poll;
 private void schedule(long ms){handler.removeCallbacks(tick);if(!mappingReview&&ConnectPolicy.canPoll(foreground,enabled,closed,running))handler.postDelayed(tick,ms);}
 private void poll(){
  if(mappingReview||!ConnectPolicy.canPoll(foreground,enabled,closed,running))return;
  if(!networkAllowed()){setStatus(wifiRequired?"รอ Wi-Fi":"รอเครือข่าย");schedule(ConnectPolicy.IDLE_MS);return;}
  running=true;long current=epoch;String access=token,source=id,name=sheetTab;
  executor.execute(()->{
   GoogleResponseSync.Result result=null;Exception error=null;GoogleResponseSync.QueueSummary queue=null;
   try{result=sync.sync(source,name,access,downloadEnabled,resumeColumn,portfolioColumn,positionColumn,identityColumn,()->ConnectPolicy.cancelled(epoch,current,foreground,enabled,closed,networkAllowed()));if(downloadEnabled&&result.mappingValid)queue=sync.queueSummary(result.source);}catch(Exception e){error=e;}
   final GoogleResponseSync.Result completed=result;final Exception failure=error;final GoogleResponseSync.QueueSummary summary=queue;
   handler.post(()->{
    running=false;if(closed)return;renderControls();if(!enabled)return;if(current!=epoch){schedule(0);return;}
    if(failure instanceof GoogleResponseSync.HttpFailure){int code=((GoogleResponseSync.HttpFailure)failure).code;
     if(code!=401&&ConnectPolicy.requiresUser(code)&&sheetTabs.size()>1){setStatus("ข้ามแท็บ "+name+" · HTTP "+code+" · ตรวจสิทธิ์หรือลิงก์");advanceSource();schedule(tabIndex==0?ConnectPolicy.IDLE_MS:ConnectPolicy.ACTIVE_MS);return;}
     if(ConnectPolicy.requiresUser(code)){disconnect("เข้าถึงชีตไม่ได้ (HTTP "+code+") · ตรวจสิทธิ์ ลิงก์ หรืออนุญาตอีกครั้ง");return;}
    }
    if(failure!=null){delay=ConnectPolicy.backoff(delay);setStatus("เชื่อมต่อสะดุด · "+name+" · ลองใหม่อัตโนมัติ");if(sheetTabs.size()>1){advanceSource();if(tabIndex!=0)delay=ConnectPolicy.ACTIVE_MS;}}
    else{if(!completed.mappingValid){if(deferredMappings.contains(completed.source)&&sheetTabs.size()>1){skipMapping("รอยืนยันหัวข้อ · "+name);return;}if(foreground)reviewMapping(completed);return;}lastSource=completed.source;retryNeeded=summary!=null&&summary.retryable>0;if(summary!=null)setQueue(summary.text);renderControls();delay=ConnectPolicy.nextDelay(completed.more,completed.added,completed.downloadable,completed.processable);setStatus("เชื่อมต่อแล้ว · "+name+" · "+(completed.more?"กำลังอ่านข้อมูลต่อ":"ตรวจข้อมูลรอบล่าสุดเสร็จ")+"\nพบ "+completed.rows+" รายการในช่วงนี้ · ใหม่ "+completed.added+(completed.capped?" · จำกัด 20,000 แถว":"")+(downloadEnabled?(completed.mappingValid?" · รอไฟล์ "+completed.queued:" · ตรวจชื่อคอลัมน์ไฟล์แนบในรายละเอียดการนำเข้า"):""));if(!completed.more&&foreground)inboxChanged.run();if(downloadEnabled&&completed.mappingValid&&completed.queued>0&&foreground)receiver.ready(sync,completed.source,access,()->ConnectPolicy.cancelled(epoch,current,foreground,enabled,closed,networkAllowed()),completed.downloadable,completed.processable);if(!completed.more&&sheetTabs.size()>1){advanceSource();if(tabIndex!=0)delay=ConnectPolicy.ACTIVE_MS;}}
    schedule(delay);
   });
  });
 }
 private void skipMapping(String message){setStatus(message);renderControls();advanceSource();schedule(tabIndex==0?ConnectPolicy.IDLE_MS:ConnectPolicy.ACTIVE_MS);}
 private void advanceSource(){tabIndex=(tabIndex+1)%sheetTabs.size();id=sheetIds.get(tabIndex);sheetTab=sheetTabs.get(tabIndex);}
 private void reviewMapping(GoogleResponseSync.Result result){
  if(mappingReview||closed||!enabled)return;
  if(result.headers.isEmpty()){if(sheetTabs.size()>1){skipMapping("ไม่พบหัวข้อ · "+sheetTab);return;}disconnect("ไม่พบหัวข้อแถวแรกของชีต");return;}
  mappingReview=true;setStatus("ตรวจการจับคู่หัวข้อก่อนนำเข้า");renderControls();
  final List<String> headers=new ArrayList<>(result.headers);final FormMapping.Role[] proposal=FormMapping.withHints(headers,resumeColumn,portfolioColumn,positionColumn,identityColumn);
  final LinearLayout form=new LinearLayout(activity);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(24,12,24,12);
  TextView info=new TextView(activity);info.setText("ตรวจหัวข้อจากชีตจริง · เก็บคำตอบทุกข้อไว้\nคะแนนฟอร์มไม่ใช่คะแนน JD · รหัสใบสมัครต้องเป็นรหัสถาวร");form.addView(info);
  Button ai=new Button(activity);ai.setText("ให้ Local AI เสนอการจับคู่");style(ai,false);WorkspaceUi.add(form,ai);
  Spinner[] selects=new Spinner[headers.size()];
  for(int i=0;i<headers.size();i++){TextView name=new TextView(activity);name.setText((i+1)+". "+headers.get(i));form.addView(name);Spinner select=new Spinner(activity);ArrayAdapter<String> adapter=new ArrayAdapter<>(activity,android.R.layout.simple_spinner_item,FormMapping.LABELS);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);select.setAdapter(adapter);select.setSelection(proposal[i].ordinal());form.addView(select);selects[i]=select;}
  ScrollView scroll=new ScrollView(activity);scroll.addView(form);
  AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("จับคู่ข้อมูล Google Forms").setView(scroll).setNegativeButton("ยกเลิก",null).setPositiveButton("ยืนยันและนำเข้า",null).create();mappingDialog=dialog;
  dialog.setOnDismissListener(x->{if(mappingDialog==dialog){mappingDialog=null;mappingReview=false;if(enabled&&!closed){if(sheetTabs.size()>1){deferredMappings.add(result.source);skipMapping("ข้ามแท็บที่ยังไม่ได้ยืนยัน · "+sheetTab);}else disconnect("ยังไม่ได้ยืนยันหัวข้อ · เชื่อมต่อใหม่เมื่อต้องการ");}}});
  dialog.show();
  ai.setOnClickListener(v->{if(!canAuthorize.getAsBoolean()){info.setText("รอให้งานในเครื่องเสร็จก่อน");return;}ai.setEnabled(false);info.setText("Local AI กำลังอ่านเฉพาะหัวคอลัมน์…");mappingAi.suggest(headers,roles->{if(mappingDialog!=dialog||!dialog.isShowing())return;ai.setEnabled(true);if(!FormMapping.valid(headers,roles)){info.setText("AI ยังเสนอไม่ได้ · ใช้คำแนะนำเดิมหรือเลือกเอง");return;}for(int i=0;i<roles.length;i++)selects[i].setSelection(roles[i].ordinal());info.setText("AI เสนอแล้ว · ตรวจและยืนยันก่อนใช้");});});
  dialog.getButton(-1).setOnClickListener(v->{FormMapping.Role[] roles=new FormMapping.Role[selects.length];for(int i=0;i<roles.length;i++)roles[i]=FormMapping.Role.values()[selects[i].getSelectedItemPosition()];if(!FormMapping.valid(headers,roles)){info.setText("ประเภทหลักต้องไม่ซ้ำ และคะแนนฟอร์มไม่ใช่ข้อมูลประเภทอื่น");return;}if(downloadEnabled&&FormMapping.index(roles,FormMapping.Role.RESUME)<0&&FormMapping.index(roles,FormMapping.Role.PORTFOLIO)<0){info.setText("เลือกคอลัมน์ไฟล์แนบ หรือปิดนำเข้าไฟล์แนบแล้วเชื่อมใหม่");return;}
   dialog.getButton(-1).setEnabled(false);ai.setEnabled(false);
   executor.execute(()->{boolean ok=false;try{sync.approveMapping(result.source,headers,roles);ok=true;}catch(Exception ignored){}final boolean saved=ok;handler.post(()->{if(mappingDialog!=dialog||closed||!enabled)return;if(!saved){info.setText("บันทึกไม่ได้ · ลองอีกครั้ง");dialog.getButton(-1).setEnabled(true);ai.setEnabled(true);return;}mappingDialog=null;mappingReview=false;dialog.dismiss();setStatus("ยืนยันหัวข้อแล้ว · กำลังนำเข้า");schedule(0);});});
  });
 }
 private void showAnswers(){
  if(lastSource.isEmpty()||closed)return;String source=lastSource;long current=epoch;viewAnswers.setEnabled(false);
  executor.execute(()->{List<GoogleResponseSync.FormAnswer> list=Collections.emptyList();try{list=sync.recentAnswers(source);}catch(Exception ignored){}final List<GoogleResponseSync.FormAnswer> rows=list;handler.post(()->{if(closed||epoch!=current||!foreground)return;viewAnswers.setEnabled(true);if(rows.isEmpty()){setStatus("ยังไม่มีคำตอบที่นำเข้า");return;}String[] names=new String[rows.size()];for(int i=0;i<names.length;i++)names[i]=rows.get(i).title;new AlertDialog.Builder(activity).setTitle("คำตอบล่าสุด (สำเนาในเครื่อง)").setItems(names,(d,w)->new AlertDialog.Builder(activity).setTitle(rows.get(w).title).setMessage(rows.get(w).body).setPositiveButton("ปิด",null).show()).setNegativeButton("ปิด",null).show();});});
 }
 private void retryFiles(){if(!enabled||running||!downloadEnabled||!retryNeeded||lastSource.isEmpty())return;retry.setEnabled(false);running=true;long current=epoch;String source=lastSource;executor.execute(()->{int count=-1;try{count=sync.retryFailed(source);}catch(Exception ignored){}final int n=count;handler.post(()->{running=false;if(closed)return;renderControls();if(!enabled)return;if(epoch!=current){schedule(0);return;}if(n>=0)retryNeeded=false;setQueue(n<0?"ลองใหม่ไม่สำเร็จ":"นำกลับเข้าคิว "+n+" ไฟล์");renderControls();schedule(0);});});}
 private boolean networkAllowed(){android.net.ConnectivityManager cm=(android.net.ConnectivityManager)activity.getSystemService(Activity.CONNECTIVITY_SERVICE);if(cm==null)return false;android.net.NetworkCapabilities cap=cm.getNetworkCapabilities(cm.getActiveNetwork());return cap!=null&&cap.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)&&(!wifiRequired||cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI));}
 boolean isBusy(){return enabled||running||authorizing;}
 void resume(){foreground=true;schedule(0);}
 void pause(){foreground=false;if(enabled)epoch++;handler.removeCallbacks(tick);}
 void stopAuto(){disconnect("พักการซิงก์และดาวน์โหลด · เปิดใหม่เมื่อต้องการ");}
 void close(){closed=true;enabled=false;if(mappingDialog!=null){AlertDialog d=mappingDialog;mappingDialog=null;d.dismiss();}mappingReview=false;token="";epoch++;handler.removeCallbacksAndMessages(null);executor.shutdownNow();}
 private boolean retryNeeded;
 private void setStatus(String message){if(!message.contentEquals(status.getText()))status.setText(message);}
 private void setQueue(String message){if(!message.contentEquals(queueStatus.getText()))queueStatus.setText(message);}
 private void renderControls(){
  boolean edit=!enabled&&!authorizing;
  configuration.setVisibility(edit?View.VISIBLE:View.GONE);
  String action=enabled?"ตัดการเชื่อมต่อ":"เชื่อมต่อ Google";if(!action.contentEquals(start.getText())){start.setText(action);style(start,!enabled);}start.setEnabled(!authorizing&&(enabled||!running));
  queueStatus.setVisibility(enabled&&downloadEnabled?View.VISIBLE:View.GONE);
  viewAnswers.setVisibility(enabled&&!lastSource.isEmpty()?View.VISIBLE:View.GONE);viewAnswers.setEnabled(enabled&&!lastSource.isEmpty());
  retry.setVisibility(enabled&&downloadEnabled&&retryNeeded?View.VISIBLE:View.GONE);
  retry.setEnabled(enabled&&!running&&retryNeeded&&!lastSource.isEmpty());
  for(View v:new View[]{link,tab,attachments,resumeHeader,portfolioHeader,positionHeader,identityHeader,wifiOnly,advancedToggle})v.setEnabled(edit);
 }
 private void disconnect(String message){
  enabled=false;authorizing=false;epoch++;token="";if(mappingDialog!=null){AlertDialog d=mappingDialog;mappingDialog=null;d.dismiss();}mappingReview=false;lastSource="";retryNeeded=false;handler.removeCallbacks(tick);
  setQueue("");renderControls();setStatus(message);
 }
}
