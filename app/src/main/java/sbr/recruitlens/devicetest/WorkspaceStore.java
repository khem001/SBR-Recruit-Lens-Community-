package sbr.recruitlens.devicetest;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;

/** Durable batch catalog. Original files stay outside the database. */
final class WorkspaceStore implements AutoCloseable {
 static final String LEGACY="legacy";
 static final class Entry {
  final String id,job,title; final long created;
  Entry(String id,String job,String title,long created){this.id=id;this.job=job;this.title=title;this.created=created;}
 }
 private final SQLiteDatabase db;
 WorkspaceStore(File root)throws IOException{
  if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cannot create workspace");
  db=SQLiteDatabase.openOrCreateDatabase(new File(root,"workspace.sqlite"),null);
  db.execSQL("CREATE TABLE IF NOT EXISTS batches (id TEXT PRIMARY KEY, job TEXT NOT NULL, title TEXT NOT NULL, created INTEGER NOT NULL)");
 }
 static boolean valid(String id){return LEGACY.equals(id)||(id!=null&&id.matches("[a-f0-9]{32}"));}
 static File directory(File root,String id)throws IOException{
  if(!valid(id))throw new IOException("Invalid workspace id");
  return LEGACY.equals(id)?new File(root,"workflow"):new File(new File(root,"batches"),id);
 }
 static String newId(){return UUID.randomUUID().toString().replace("-","");}
 void add(String id,String job,String title)throws IOException{
  if(!valid(id)||job==null||job.isEmpty()||title==null||title.isEmpty())throw new IOException("Invalid batch");
  ContentValues v=new ContentValues();v.put("id",id);v.put("job",job);v.put("title",title.substring(0,Math.min(title.length(),240)));v.put("created",System.currentTimeMillis());
  if(db.insertWithOnConflict("batches",null,v,SQLiteDatabase.CONFLICT_IGNORE)<0&&get(id)==null)throw new IOException("Cannot save batch");
 }
 Entry get(String id){try(Cursor c=db.query("batches",new String[]{"id","job","title","created"},"id=?",new String[]{id},null,null,null)){return c.moveToFirst()?entry(c):null;}}
 List<Entry> all(){ArrayList<Entry> rows=new ArrayList<>();try(Cursor c=db.query("batches",new String[]{"id","job","title","created"},null,null,null,null,"created DESC, id")){while(c.moveToNext())rows.add(entry(c));}return rows;}
 private static Entry entry(Cursor c){return new Entry(c.getString(0),c.getString(1),c.getString(2),c.getLong(3));}
 void remove(String id){db.delete("batches","id=?",new String[]{id});}
 @Override public void close(){db.close();}
}
