package sbr.recruitlens.devicetest;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;
import okhttp3.*;
import org.json.*;

/** Read-only synthetic Sheets response inbox, independent of native processing. */
final class GoogleResponseSync {
 static final String SCOPE="https://www.googleapis.com/auth/spreadsheets.readonly", DRIVE_SCOPE="https://www.googleapis.com/auth/drive.readonly";
 private static final int LIMIT=sbr.recruitlens.v06.SheetSweep.PAGE, MAX_BYTES=2*1024*1024;
 private final sbr.recruitlens.v06.SheetSweep sweep=new sbr.recruitlens.v06.SheetSweep();private String sweepSource="",sweepHeader="";
 private static final Pattern SHEET=Pattern.compile("https://docs\\.google\\.com/spreadsheets/d/([A-Za-z0-9_-]{10,160})(?:/[^\\s]*)?");
 static String sheetId(String input)throws IOException{
  Matcher m=SHEET.matcher(input.trim());if(!m.matches())throw new IOException("Use a Google Sheets URL");
  return m.group(1);
 }
 static final class Result{
  final int rows,added,queued,downloadable,processable;final boolean capped,mappingValid,more;final int first,last;final List<String> headers;final String source;
  Result(int r,int a,boolean c,List<String> h,int q,boolean m,String s,int d,int p,boolean more,int first,int last){rows=r;added=a;capped=c;headers=h;queued=q;mappingValid=m;source=s;downloadable=d;processable=p;this.more=more;this.first=first;this.last=last;}
 }
 static final class HttpFailure extends IOException{
  final int code;HttpFailure(int c){super("Google API HTTP "+c);code=c;}
 }
 private final File root;
 private final OkHttpClient http=new OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).connectTimeout(10,TimeUnit.SECONDS).callTimeout(20,TimeUnit.SECONDS).build();
 GoogleResponseSync(File root){this.root=root;}
 Result sync(String id,String tab,String token,boolean attachments,String resumeHeader,String portfolioHeader,String positionHeader,String identityHeader,java.util.function.BooleanSupplier cancelled)throws Exception{
  if(!id.matches("[A-Za-z0-9_-]{10,160}")||tab.isEmpty()||tab.length()>100||token==null||token.isEmpty())throw new IOException("Invalid source or authorization");
  String source=sha(id+"\n"+tab);
  if(!source.equals(sweepSource)){sweep.reset();sweepSource=source;sweepHeader="";}
  HttpUrl base=new HttpUrl.Builder().scheme("https").host("sheets.googleapis.com").addPathSegments("v4/spreadsheets").addPathSegment(id).build();
  JSONObject metadata=fetchJson(base.newBuilder().addQueryParameter("fields","sheets(properties(title,gridProperties(rowCount,columnCount)) )".replace(" ","")).build(),token);
  JSONArray sheets=metadata.getJSONArray("sheets");int grid=-1,columns=0;
  for(int i=0;i<sheets.length();i++){JSONObject props=sheets.getJSONObject(i).getJSONObject("properties");if(tab.equals(props.optString("title"))){JSONObject g=props.optJSONObject("gridProperties");if(g!=null){grid=g.optInt("rowCount",-1);columns=g.optInt("columnCount",0);}break;}}
  if(grid<1||columns<1)throw new HttpFailure(404);
  if(sweep.start()>grid)sweep.reset();
  int first=sweep.start(),last=sweep.end(grid);
  String prefix="'"+tab.replace("'","''")+"'!",col=columnName(Math.min(columns,52));
  HttpUrl.Builder req=base.newBuilder().addQueryParameter("ranges",prefix+"A1:"+col+"1").addQueryParameter("fields","sheets(properties(title),data(startRow,startColumn,rowData(values(formattedValue,hyperlink,textFormatRuns(format(link(uri)),startIndex),userEnteredFormat(textFormat(link(uri)))))))");
  if(last>=first)req.addQueryParameter("ranges",prefix+"A"+first+":"+col+last);
  JSONObject page=fetchJson(req.build(),token);
  JSONArray header=new JSONArray(),values=new JSONArray();Map<Integer,Map<Integer,String>> links=new HashMap<>();
  JSONArray pageSheets=page.getJSONArray("sheets");int width=Math.min(columns,52);
  for(int a=0;a<pageSheets.length();a++){JSONObject sheet=pageSheets.getJSONObject(a);if(!tab.equals(sheet.getJSONObject("properties").optString("title")))continue;JSONArray blocks=sheet.optJSONArray("data");if(blocks==null)continue;
   for(int b=0;b<blocks.length();b++){JSONObject block=blocks.getJSONObject(b);if(block.optInt("startColumn",0)!=0)throw new IOException("Unexpected grid column");int start=block.optInt("startRow",0)+1;JSONArray rows=block.optJSONArray("rowData");if(rows==null)continue;
    if(start!=1&&start!=first)throw new IOException("Unexpected grid row");
    for(int i=0;i<rows.length();i++){int rowNumber=start+i;if(start==1&&i>0)throw new IOException("Unexpected header range");if(rowNumber!=1&&(rowNumber<first||rowNumber>last))throw new IOException("Unexpected page range");
     JSONArray cells=rows.getJSONObject(i).optJSONArray("values"),row=new JSONArray();int n=cells==null?0:cells.length();if(n>width)throw new IOException("Unexpected grid width");
     for(int j=0;j<n;j++){JSONObject cell=cells.getJSONObject(j);row.put(cell.optString("formattedValue",""));if(rowNumber!=1&&attachments){String urls=cellLinks(cell);if(!urls.isEmpty())links.computeIfAbsent(j,k->new HashMap<>()).put(rowNumber-first,urls);}}
     while(row.length()>0&&row.optString(row.length()-1,"").isEmpty())row.remove(row.length()-1);
     if(rowNumber==1)header=row;else values.put(rowNumber-first,row);
    }
   }
  }
  if(values.length()>LIMIT)throw new IOException("Unexpected sheet page size");
  List<String> headers=new ArrayList<>();for(int i=0;i<header.length();i++)headers.add(header.optString(i,""));
  String head=header.toString();
  if(first>2&&!head.equals(sweepHeader)){sweep.reset();throw new IOException("Sheet header changed; restart sweep");}
  FormMapping.Role[] mapping=approvedMapping(source,headers);
  if(mapping==null){sweep.reset();return new Result(0,0,sweep.capped(grid),headers,0,false,source,0,0,false,first,last);}
  int resume=FormMapping.index(mapping,FormMapping.Role.RESUME),portfolio=FormMapping.index(mapping,FormMapping.Role.PORTFOLIO),position=FormMapping.index(mapping,FormMapping.Role.POSITION),identity=FormMapping.index(mapping,FormMapping.Role.RESPONSE_ID);
  boolean mappingValid=true;String identityName=identity<0?"":headers.get(identity);
  if(cancelled.getAsBoolean())throw new InterruptedIOException("Cancelled");
  if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cannot create inbox");
  int inserted=0,seen=0,queued=0,downloadable=0,processable=0;Map<String,Integer> repeats=sweep.copyCounts();
  try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(new File(root,"responses.sqlite"),null)){
   db.execSQL("CREATE TABLE IF NOT EXISTS snapshots(source TEXT NOT NULL,row_hash TEXT NOT NULL,header_json TEXT NOT NULL,row_json TEXT NOT NULL,created INTEGER NOT NULL,PRIMARY KEY(source,row_hash))");
   createQueue(db);RecruitmentStore.schema(db);db.beginTransaction();
   try{
    RecruitmentStore.begin(db,source,first);int nameIndex=FormMapping.index(mapping,FormMapping.Role.NAME);
    for(int i=0;i<values.length();i++){
     if(cancelled.getAsBoolean())throw new InterruptedIOException("Cancelled");JSONArray row=values.optJSONArray(i);if(row==null)continue;boolean blank=true;for(int j=0;j<row.length();j++)if(!row.optString(j,"").trim().isEmpty()){blank=false;break;}if(blank)continue;
     seen++;String json=row.toString();String resumeCell=resume<0?"":row.optString(resume,"")+"\n"+links.getOrDefault(resume,Collections.emptyMap()).getOrDefault(i,""),portfolioCell=portfolio<0?"":row.optString(portfolio,"")+"\n"+links.getOrDefault(portfolio,Collections.emptyMap()).getOrDefault(i,"");String hash=sha(head+"\n"+json+(attachments&&mappingValid?"\n"+resumeCell+"\n"+portfolioCell:""));int occurrence=repeats.merge(hash,1,Integer::sum);
     ContentValues v=new ContentValues();v.put("source",source);v.put("row_hash",hash+":"+occurrence);v.put("header_json",head);v.put("row_json",json);v.put("created",System.currentTimeMillis());
     if(db.insertWithOnConflict("snapshots",null,v,SQLiteDatabase.CONFLICT_IGNORE)>=0)inserted++;
     RecruitmentStore.stage(db,source,first+i,hash+":"+occurrence,nameIndex<0?"":row.optString(nameIndex,"").trim(),position<0?"":row.optString(position,"").trim(),!resumeCell.trim().isEmpty(),!portfolioCell.trim().isEmpty());
     {ContentValues pos=new ContentValues();pos.put("source",source);pos.put("row_key",hash+":"+occurrence);String name=position<0?"":row.optString(position,"").trim();pos.put("position",name.length()<=200?name:"");db.insertWithOnConflict("row_positions",null,pos,SQLiteDatabase.CONFLICT_REPLACE);String external=identity<0?"":row.optString(identity,"").trim();String stable=external.isEmpty()||external.length()>200?"":sha(identityName+"\n"+external+"\n"+name);if(attachments&&resume>=0)queueCell(db,source,hash+":"+occurrence,stable,"Resume",resumeCell);if(attachments&&portfolio>=0)queueCell(db,source,hash+":"+occurrence,stable,"Portfolio",portfolioCell);}
    }
    if(cancelled.getAsBoolean())throw new InterruptedIOException("Cancelled");if(!sweep.more(last,grid))RecruitmentStore.publish(db,source);queued=countPending(db,source);downloadable=countEligible(db,source,"queued");processable=countEligible(db,source,"downloaded");db.setTransactionSuccessful();
   }finally{db.endTransaction();}
  }
  boolean more=sweep.more(last,grid);sweep.commit(last,grid,repeats);sweepHeader=head;
  return new Result(seen,inserted,sweep.capped(grid),headers,queued,mappingValid,source,downloadable,processable,more,first,last);
 }
 /** Only configured attachment columns are later queued; never evaluate formula source. */
 private static String cellLinks(JSONObject cell)throws JSONException{
  LinkedHashSet<String> urls=new LinkedHashSet<>();urls.add(cell.optString("hyperlink",""));
  JSONObject format=cell.optJSONObject("userEnteredFormat");if(format!=null)addFormatLink(urls,format.optJSONObject("textFormat"));
  JSONArray runs=cell.optJSONArray("textFormatRuns");if(runs!=null)for(int j=0;j<Math.min(100,runs.length());j++)addFormatLink(urls,runs.getJSONObject(j).optJSONObject("format"));
  urls.remove("");String joined=String.join("\n",urls);return joined.length()<=32768?joined:"";
 }
 private static void addFormatLink(Set<String> urls,JSONObject format){if(format!=null){JSONObject link=format.optJSONObject("link");if(link!=null)urls.add(link.optString("uri",""));}}
 private static String columnName(int n){StringBuilder b=new StringBuilder();while(n>0){n--;b.append((char)('A'+n%26));n/=26;}return b.reverse().toString();}
 private JSONObject fetchJson(HttpUrl url,String token)throws Exception{
  Request request=new Request.Builder().url(url).header("Authorization","Bearer "+token).header("Accept","application/json").get().build();
  try(Response response=http.newCall(request).execute()){
   if(!response.isSuccessful())throw new HttpFailure(response.code());ResponseBody body=response.body();if(body==null)throw new IOException("Empty response");
   if(body.contentLength()>MAX_BYTES)throw new IOException("Response exceeds page limit");
   ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=body.byteStream()){byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1){if(n>MAX_BYTES-out.size())throw new IOException("Response exceeds page limit");out.write(buf,0,n);}}
   return new JSONObject(out.toString("UTF-8"));
  }
 }
 static final class Attachment {
  final String key,source,fileId,role,batchId; final int attempts;
  Attachment(String k,String s,String f,String r,String b,int a){key=k;source=s;fileId=f;role=r;batchId=b;attempts=a;}
 }
 private static String headerJson(List<String> h){return new JSONArray(h).toString();}
 private static void createMappings(SQLiteDatabase db){db.execSQL("CREATE TABLE IF NOT EXISTS form_mappings (source TEXT NOT NULL,header_json TEXT NOT NULL,roles_json TEXT NOT NULL,approved_at INTEGER NOT NULL,PRIMARY KEY(source,header_json))");}
 FormMapping.Role[] approvedMapping(String source,List<String> headers)throws Exception{
  try(SQLiteDatabase db=openQueue()){createMappings(db);try(Cursor c=db.query("form_mappings",new String[]{"roles_json"},"source=? AND header_json=?",new String[]{source,headerJson(headers)},null,null,null)){
   if(!c.moveToFirst())return null;JSONArray j=new JSONArray(c.getString(0));FormMapping.Role[] r=new FormMapping.Role[j.length()];for(int i=0;i<r.length;i++)r[i]=FormMapping.Role.valueOf(j.getString(i));return FormMapping.valid(headers,r)?r:null;
  }}
 }
 void approveMapping(String source,List<String> headers,FormMapping.Role[] roles)throws Exception{
  if(!source.matches("[a-f0-9]{64}")||!FormMapping.valid(headers,roles))throw new IOException("Invalid mapping");
  JSONArray j=new JSONArray();for(FormMapping.Role r:roles)j.put(r.name());
  try(SQLiteDatabase db=openQueue()){createMappings(db);ContentValues v=new ContentValues();v.put("source",source);v.put("header_json",headerJson(headers));v.put("roles_json",j.toString());v.put("approved_at",System.currentTimeMillis());if(db.insertWithOnConflict("form_mappings",null,v,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IOException("Cannot save mapping");}
 }
 static final class FormAnswer{final String title,body;FormAnswer(String t,String b){title=t;body=b;}}
 List<FormAnswer> recentAnswers(String source)throws Exception{
  ArrayList<FormAnswer> out=new ArrayList<>();
  try(SQLiteDatabase db=openQueue()){db.execSQL("CREATE TABLE IF NOT EXISTS snapshots(source TEXT NOT NULL,row_hash TEXT NOT NULL,header_json TEXT NOT NULL,row_json TEXT NOT NULL,created INTEGER NOT NULL,PRIMARY KEY(source,row_hash))");try(Cursor c=db.query("snapshots",new String[]{"header_json","row_json","created"},"source=?",new String[]{source},null,null,"created DESC,row_hash","20")){
   while(c.moveToNext()){JSONArray head=new JSONArray(c.getString(0)),row=new JSONArray(c.getString(1));StringBuilder b=new StringBuilder();String title="ใบสมัคร "+(out.size()+1);List<String> headers=new ArrayList<>();for(int n=0;n<head.length();n++)headers.add(head.optString(n,""));FormMapping.Role[] roles=null;createMappings(db);try(Cursor map=db.query("form_mappings",new String[]{"roles_json"},"source=? AND header_json=?",new String[]{source,head.toString()},null,null,null)){if(map.moveToFirst()){JSONArray arr=new JSONArray(map.getString(0));FormMapping.Role[] candidate=new FormMapping.Role[arr.length()];for(int n=0;n<candidate.length;n++)candidate[n]=FormMapping.Role.valueOf(arr.getString(n));if(FormMapping.valid(headers,candidate))roles=candidate;}}
    for(int i=0;i<head.length();i++){String q=head.optString(i,""),v=row.optString(i,"");if(q.isEmpty())continue;FormMapping.Role hint=roles==null?FormMapping.hint(q):roles[i];if(hint==FormMapping.Role.NAME&&!v.isEmpty())title=v.substring(0,Math.min(v.length(),120));b.append(q).append(hint==FormMapping.Role.FORM_SCORE?" (คะแนนจากฟอร์ม ไม่ใช่คะแนน JD)":"").append("\n").append(v.isEmpty()?"—":v.substring(0,Math.min(v.length(),4000))).append("\n\n");}
    out.add(new FormAnswer(title,b.toString()));
   }
  }}return out;
 }
 private static void createQueue(SQLiteDatabase db){
  db.execSQL("CREATE TABLE IF NOT EXISTS attachment_snapshots (attachment_key TEXT NOT NULL,source TEXT NOT NULL,row_key TEXT NOT NULL,PRIMARY KEY(attachment_key,source,row_key))");
  db.execSQL("CREATE TABLE IF NOT EXISTS row_positions (source TEXT NOT NULL,row_key TEXT NOT NULL,position TEXT NOT NULL,PRIMARY KEY(source,row_key))");
  db.execSQL("CREATE TABLE IF NOT EXISTS attachments (attachment_key TEXT PRIMARY KEY,source TEXT NOT NULL,row_key TEXT NOT NULL,file_id TEXT NOT NULL,role TEXT NOT NULL,batch_id TEXT NOT NULL,state TEXT NOT NULL,attempts INTEGER NOT NULL DEFAULT 0,retry_at INTEGER NOT NULL DEFAULT 0,created INTEGER NOT NULL)");
 }
 private void queueCell(SQLiteDatabase db,String source,String row,String stable,String role,String cell)throws Exception{
  for(String file:sbr.recruitlens.v06.DriveAttachmentLinks.ids(cell)){
   String key=sha(source+"\n"+(stable.isEmpty()?row:"stable-v1:"+stable)+"\n"+role+"\n"+file);
   ContentValues v=new ContentValues();v.put("attachment_key",key);v.put("source",source);v.put("row_key",row);v.put("file_id",file);v.put("role",role);v.put("batch_id",key.substring(0,32));v.put("state","queued");v.put("created",System.currentTimeMillis());
   db.insertWithOnConflict("attachments",null,v,SQLiteDatabase.CONFLICT_IGNORE);
   ContentValues relation=new ContentValues();relation.put("attachment_key",key);relation.put("source",source);relation.put("row_key",row);db.insertWithOnConflict("attachment_snapshots",null,relation,SQLiteDatabase.CONFLICT_IGNORE);
  }
 }
 private static int countPending(SQLiteDatabase db,String source){try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM attachments WHERE source=? AND state IN ('queued','downloaded') AND EXISTS(SELECT 1 FROM attachment_snapshots l JOIN applications_current c ON c.source=l.source AND c.row_key=l.row_key WHERE l.attachment_key=attachments.attachment_key)",new String[]{source})){return c.moveToFirst()?c.getInt(0):0;}}
 private static int countEligible(SQLiteDatabase db,String source,String state){try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM attachments WHERE source=? AND state=? AND retry_at<=? AND EXISTS(SELECT 1 FROM attachment_snapshots l JOIN applications_current c ON c.source=l.source AND c.row_key=l.row_key WHERE l.attachment_key=attachments.attachment_key)",new String[]{source,state,Long.toString(System.currentTimeMillis())})){return c.moveToFirst()?c.getInt(0):0;}}
 private SQLiteDatabase openQueue()throws IOException{
  if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cannot create inbox");
  SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(new File(root,"responses.sqlite"),null);createQueue(db);RecruitmentStore.schema(db);return db;
 }
 Attachment next(String source)throws IOException{return nextState(source,"queued");}
 Attachment nextDownloaded(String source)throws IOException{return nextState(source,"downloaded");}
 private Attachment nextState(String source,String state)throws IOException{
  try(SQLiteDatabase db=openQueue();Cursor c=db.query("attachments",new String[]{"attachment_key","source","file_id","role","batch_id","attempts"},"source=? AND state=? AND retry_at<=? AND EXISTS(SELECT 1 FROM attachment_snapshots l JOIN applications_current c ON c.source=l.source AND c.row_key=l.row_key WHERE l.attachment_key=attachments.attachment_key)",new String[]{source,state,Long.toString(System.currentTimeMillis())},null,null,"created, attachment_key","1")){
   return c.moveToFirst()?new Attachment(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getInt(5)):null;
  }
 }
 List<Attachment> queuedDownloads(String source,int limit)throws IOException{
  ArrayList<Attachment> out=new ArrayList<>();
  try(SQLiteDatabase db=openQueue();Cursor c=db.query("attachments",new String[]{"attachment_key","source","file_id","role","batch_id","attempts"},"source=? AND state='queued' AND retry_at<=? AND EXISTS(SELECT 1 FROM attachment_snapshots l JOIN applications_current c ON c.source=l.source AND c.row_key=l.row_key WHERE l.attachment_key=attachments.attachment_key)",new String[]{source,Long.toString(System.currentTimeMillis())},null,null,"created, attachment_key",Integer.toString(Math.max(1,Math.min(3,limit))))){
   while(c.moveToNext())out.add(new Attachment(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getInt(5)));
  }return out;
 }
 String positionFor(Attachment a)throws IOException{
  try(SQLiteDatabase db=openQueue();Cursor c=db.rawQuery("SELECT p.position FROM attachments a JOIN row_positions p ON p.source=a.source AND p.row_key=a.row_key WHERE a.attachment_key=?",new String[]{a.key})){return c.moveToFirst()?c.getString(0):"";}
 }
 void finish(Attachment a,String state)throws IOException{
  if(!Arrays.asList("downloaded","imported","missing","denied","unsupported","failed").contains(state))throw new IOException("Invalid attachment status");
  try(SQLiteDatabase db=openQueue()){ContentValues v=new ContentValues();v.put("state",state);v.put("retry_at",0);if("downloaded".equals(state))v.put("attempts",0);db.update("attachments",v,"attachment_key=?",new String[]{a.key});}
 }
 void requeueDownload(Attachment a)throws IOException{
  try(SQLiteDatabase db=openQueue()){ContentValues v=new ContentValues();v.put("state","queued");v.put("attempts",0);v.put("retry_at",0);db.update("attachments",v,"attachment_key=? AND state='downloaded'",new String[]{a.key});}
 }
 void retry(Attachment a)throws IOException{retry(a,"queued");}
 void retryProcessing(Attachment a)throws IOException{retry(a,"downloaded");}
 private void retry(Attachment a,String state)throws IOException{
  try(SQLiteDatabase db=openQueue()){ContentValues v=new ContentValues();int attempts=a.attempts+1;v.put("attempts",attempts);v.put("state",attempts>=5?"failed":state);v.put("retry_at",System.currentTimeMillis()+Math.min(300000L,5000L*(1L<<Math.min(6,attempts))));db.update("attachments",v,"attachment_key=?",new String[]{a.key});}
 }
 int retryFailed(String source)throws IOException{
  if(source==null||!source.matches("[a-f0-9]{64}"))throw new IOException("Invalid source");
  try(SQLiteDatabase db=openQueue()){ContentValues v=new ContentValues();v.put("state","queued");v.put("attempts",0);v.put("retry_at",0);
   return db.update("attachments",v,"source=? AND state IN ('failed','denied','missing')",new String[]{source});
  }
 }
 static final class QueueSummary{final String text;final int retryable;QueueSummary(String text,int retryable){this.text=text;this.retryable=retryable;}}
 QueueSummary queueSummary(String source)throws IOException{
  try(SQLiteDatabase db=openQueue();Cursor c=db.rawQuery("SELECT state,COUNT(*) FROM attachments WHERE source=? AND EXISTS(SELECT 1 FROM attachment_snapshots l JOIN applications_current c ON c.source=l.source AND c.row_key=l.row_key WHERE l.attachment_key=attachments.attachment_key) GROUP BY state",new String[]{source})){
   Map<String,Integer> states=new HashMap<>();while(c.moveToNext())states.put(c.getString(0),c.getInt(1));
   int retryable=states.getOrDefault("missing",0)+states.getOrDefault("denied",0)+states.getOrDefault("failed",0);return new QueueSummary("รอดาวน์โหลด "+states.getOrDefault("queued",0)+" · รออ่าน "+states.getOrDefault("downloaded",0)+" · นำเข้าแล้ว "+states.getOrDefault("imported",0)+(retryable>0?" · ลองใหม่ "+retryable:"")+(states.getOrDefault("unsupported",0)>0?" · ไม่รองรับ "+states.get("unsupported"):""),retryable);
  }
 }
 private static String sha(String value)throws Exception{
  byte[] hash=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder();for(byte b:hash)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();
 }
}
