package sbr.recruitlens.devicetest;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import org.json.*;
/** A completed sheet sweep publishes a current application index; immutable snapshots and queue are retained. */
final class RecruitmentStore implements AutoCloseable {
 static final String[] STATES={"วิเคราะห์หลักฐานแล้ว","อ่านเอกสารครบ","รออ่าน / ดาวน์โหลด","ต้องตรวจสอบ"};
 static final String ALL="";
 static void schema(SQLiteDatabase db){
  db.execSQL("CREATE TABLE IF NOT EXISTS applications_stage(source TEXT NOT NULL,row_number INTEGER NOT NULL,row_key TEXT NOT NULL,name TEXT NOT NULL,position TEXT NOT NULL,resume_expected INTEGER NOT NULL,portfolio_expected INTEGER NOT NULL,PRIMARY KEY(source,row_number))");
  db.execSQL("CREATE TABLE IF NOT EXISTS applications_current(source TEXT NOT NULL,row_number INTEGER NOT NULL,row_key TEXT NOT NULL,name TEXT NOT NULL,position TEXT NOT NULL,resume_expected INTEGER NOT NULL,portfolio_expected INTEGER NOT NULL,PRIMARY KEY(source,row_number))");
  db.execSQL("CREATE INDEX IF NOT EXISTS app_current_snapshot ON applications_current(source,row_key)");
  db.execSQL("CREATE INDEX IF NOT EXISTS app_attachment_row ON attachment_snapshots(source,row_key)");
  db.execSQL("CREATE TABLE IF NOT EXISTS application_evidence(source TEXT NOT NULL,row_key TEXT NOT NULL,document_revision TEXT NOT NULL,rubric_version TEXT NOT NULL,body TEXT NOT NULL,created INTEGER NOT NULL,PRIMARY KEY(source,row_key,document_revision,rubric_version))");
  db.execSQL("CREATE TABLE IF NOT EXISTS application_reviews(id INTEGER PRIMARY KEY AUTOINCREMENT,source TEXT NOT NULL,row_key TEXT NOT NULL,document_revision TEXT NOT NULL,rubric_version TEXT NOT NULL,rubric TEXT NOT NULL,scores TEXT NOT NULL,notes TEXT NOT NULL,total INTEGER NOT NULL,created INTEGER NOT NULL)");
  db.execSQL("CREATE INDEX IF NOT EXISTS app_review_lookup ON application_reviews(source,row_key,rubric_version,document_revision,id)");
 }
 static void begin(SQLiteDatabase db,String source,int first){schema(db);if(first==2)db.delete("applications_stage","source=?",new String[]{source});}
 static void stage(SQLiteDatabase db,String source,int row,String key,String name,String position,boolean resume,boolean portfolio){
  ContentValues v=new ContentValues();v.put("source",source);v.put("row_number",row);v.put("row_key",key);v.put("name",name.substring(0,Math.min(name.length(),200)));v.put("position",position.substring(0,Math.min(position.length(),200)));v.put("resume_expected",resume?1:0);v.put("portfolio_expected",portfolio?1:0);
  if(db.insertWithOnConflict("applications_stage",null,v,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IllegalStateException("Cannot stage application");
 }
 static void publish(SQLiteDatabase db,String source){db.delete("applications_current","source=?",new String[]{source});db.execSQL("INSERT INTO applications_current SELECT * FROM applications_stage WHERE source=?",new Object[]{source});db.delete("applications_stage","source=?",new String[]{source});}
 private final SQLiteDatabase db;
 RecruitmentStore(File root)throws IOException{File dir=new File(root,"response-inbox");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot open inbox");db=SQLiteDatabase.openOrCreateDatabase(new File(dir,"responses.sqlite"),null);db.execSQL("CREATE TABLE IF NOT EXISTS snapshots(source TEXT NOT NULL,row_hash TEXT NOT NULL,header_json TEXT NOT NULL,row_json TEXT NOT NULL,created INTEGER NOT NULL,PRIMARY KEY(source,row_hash))");db.execSQL("CREATE TABLE IF NOT EXISTS attachment_snapshots (attachment_key TEXT NOT NULL,source TEXT NOT NULL,row_key TEXT NOT NULL,PRIMARY KEY(attachment_key,source,row_key))");db.execSQL("CREATE TABLE IF NOT EXISTS attachments (attachment_key TEXT PRIMARY KEY,source TEXT NOT NULL,row_key TEXT NOT NULL,file_id TEXT NOT NULL,role TEXT NOT NULL,batch_id TEXT NOT NULL,state TEXT NOT NULL,attempts INTEGER NOT NULL DEFAULT 0,retry_at INTEGER NOT NULL DEFAULT 0,created INTEGER NOT NULL)");schema(db);}
 static final class Entry{
  final String source,key,name,position;final int number,state;final boolean resume,portfolio;
  Entry(String s,String k,int n,String name,String pos,boolean r,boolean p,int state){source=s;key=k;number=n;this.name=name;position=pos;resume=r;portfolio=p;this.state=state;}
  String title(){return name.isEmpty()?"ใบสมัครแถว "+number:name;}
  String display(){return title()+" · "+(position.isEmpty()?"ไม่ระบุตำแหน่ง":position)+" · "+STATES[state];}
 }
 // Only file queue states and saved evidence count, not a guessed evaluation or number of files.
 static final String ROWS="SELECT c.source,c.row_key,c.row_number,c.name,c.position,c.resume_expected,c.portfolio_expected,COUNT(a.attachment_key),SUM(CASE WHEN a.state='imported' THEN 1 ELSE 0 END),SUM(CASE WHEN a.state IN ('missing','denied','unsupported','failed') THEN 1 ELSE 0 END),SUM(CASE WHEN a.role='Resume' THEN 1 ELSE 0 END),SUM(CASE WHEN a.role='Portfolio' THEN 1 ELSE 0 END),EXISTS(SELECT 1 FROM application_evidence e WHERE e.source=c.source AND e.row_key=c.row_key) FROM applications_current c LEFT JOIN attachment_snapshots l ON l.source=c.source AND l.row_key=c.row_key LEFT JOIN attachments a ON a.attachment_key=l.attachment_key GROUP BY c.source,c.row_number";
 List<Entry> rows(){ArrayList<Entry> out=new ArrayList<>();try(Cursor c=db.rawQuery(ROWS+" ORDER BY c.source,c.row_number DESC",null)){while(c.moveToNext()){int count=c.getInt(7),done=c.getInt(8),fail=c.getInt(9);boolean r=c.getInt(5)!=0,p=c.getInt(6)!=0;int state=fail>0||!r||c.getInt(10)==0||(p&&c.getInt(11)==0)?3:done<count?2:c.getInt(12)!=0?0:1;out.add(new Entry(c.getString(0),c.getString(1),c.getInt(2),c.getString(3),c.getString(4),r,p,state));}}return out;}
 static final class AttachmentRef{final String batch,role,state;AttachmentRef(String b,String r,String s){batch=b;role=r;state=s;}}
 List<AttachmentRef> attachments(Entry e){ArrayList<AttachmentRef> out=new ArrayList<>();try(Cursor c=db.rawQuery("SELECT a.batch_id,a.role,a.state FROM attachment_snapshots l JOIN attachments a ON a.attachment_key=l.attachment_key WHERE l.source=? AND l.row_key=? ORDER BY a.role,a.batch_id",new String[]{e.source,e.key})){while(c.moveToNext())out.add(new AttachmentRef(c.getString(0),c.getString(1),c.getString(2)));}return out;}
 static String revision(List<AttachmentRef> files){StringBuilder b=new StringBuilder();for(AttachmentRef f:files)b.append(f.batch).append(':').append(f.role).append(':').append(f.state).append('\n');return ReviewRubric.hash(b.toString());}
 String answers(Entry e,boolean evidenceOnly)throws Exception{try(Cursor c=db.rawQuery("SELECT header_json,row_json FROM snapshots WHERE source=? AND row_hash=?",new String[]{e.source,e.key})){if(!c.moveToFirst())throw new IOException("Snapshot missing");JSONArray h=new JSONArray(c.getString(0)),r=new JSONArray(c.getString(1));FormMapping.Role[] roles=null;try(Cursor map=db.rawQuery("SELECT roles_json FROM form_mappings WHERE source=? AND header_json=?",new String[]{e.source,h.toString()})){if(map.moveToFirst()){JSONArray x=new JSONArray(map.getString(0));roles=new FormMapping.Role[x.length()];for(int i=0;i<x.length();i++)roles[i]=FormMapping.Role.valueOf(x.getString(i));}}
   StringBuilder out=new StringBuilder();for(int i=0;i<h.length();i++){String q=h.optString(i,""),v=r.optString(i,"");FormMapping.Role role=roles!=null&&i<roles.length?roles[i]:FormMapping.hint(q);if(q.isEmpty()||v.isEmpty())continue;if(evidenceOnly&&(role!=FormMapping.Role.OTHER||FormMapping.hint(q)!=FormMapping.Role.OTHER))continue;out.append("ฟอร์ม ข้อ ").append(i+1).append(": ").append(q).append(role==FormMapping.Role.FORM_SCORE?" (คะแนนฟอร์ม ไม่ใช้คำนวณ JD)":"").append('\n').append(v).append("\n\n");}return out.toString();}}
 String evidence(Entry e,String revision,String version){try(Cursor c=db.rawQuery("SELECT body FROM application_evidence WHERE source=? AND row_key=? AND document_revision=? AND rubric_version=?",new String[]{e.source,e.key,revision,version})){return c.moveToFirst()?c.getString(0):"";}}
 void saveEvidence(Entry e,String revision,String version,String text){ContentValues v=new ContentValues();v.put("source",e.source);v.put("row_key",e.key);v.put("document_revision",revision);v.put("rubric_version",version);v.put("body",text);v.put("created",System.currentTimeMillis());if(db.insertWithOnConflict("application_evidence",null,v,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IllegalStateException("Cannot save evidence");}
 void saveReview(Entry e,String revision,ReviewRubric rubric,int[] scores,String[] notes)throws Exception{
  int total=rubric.total(scores,notes);JSONArray s=new JSONArray(),n=new JSONArray();for(int i=0;i<5;i++){s.put(scores[i]);n.put(notes[i]);}
  db.beginTransaction();try{try(Cursor cur=db.rawQuery("SELECT 1 FROM applications_current WHERE source=? AND row_number=? AND row_key=?",new String[]{e.source,Integer.toString(e.number),e.key})){if(!cur.moveToFirst())throw new IOException("Application changed");}
   if(!revision.equals(revision(attachments(e))))throw new IOException("Attachments changed");
   ContentValues v=new ContentValues();v.put("source",e.source);v.put("row_key",e.key);v.put("document_revision",revision);v.put("rubric_version",rubric.version);v.put("rubric",rubric.describe());v.put("scores",s.toString());v.put("notes",n.toString());v.put("total",total);v.put("created",System.currentTimeMillis());if(db.insertOrThrow("application_reviews",null,v)<0)throw new IOException("Cannot save review");db.setTransactionSuccessful();
  }finally{db.endTransaction();}
 }
 String reviews(Entry e,String revision,String version)throws Exception{StringBuilder b=new StringBuilder();try(Cursor c=db.rawQuery("SELECT rubric,scores,notes,total,document_revision,rubric_version,created FROM application_reviews WHERE source=? AND row_key=? ORDER BY id DESC LIMIT 10",new String[]{e.source,e.key})){while(c.moveToNext()){boolean active=revision.equals(c.getString(4))&&version.equals(c.getString(5));b.append(active?"ผลที่ใช้เกณฑ์ปัจจุบัน":"ประวัติ — เกณฑ์หรือไฟล์ต่างจากปัจจุบัน").append(" · ").append(c.getInt(3)).append("/100 · ").append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.ROOT).format(new Date(c.getLong(6)))).append('\n').append(c.getString(0));JSONArray s=new JSONArray(c.getString(1)),n=new JSONArray(c.getString(2));for(int i=0;i<5;i++)b.append(ReviewRubric.GROUPS[i]).append(": ").append(s.getInt(i)).append(" · ").append(n.optString(i,"")).append('\n');b.append('\n');}}return b.toString();}
 @Override public void close(){db.close();}
}
