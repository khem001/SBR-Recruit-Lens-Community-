package sbr.recruitlens.devicetest;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import android.content.SharedPreferences;
import sbr.recruitlens.v06.LibraryArchive;
import sbr.recruitlens.v10.LocalWorkflow;

/** Restore into an empty library only. A verified private stage is a roll-forward journal. */
final class LibraryRestore {
 private static final String PENDING="restore-pending-v1";
 private static final String[] FOLDERS={"batches","workflow","jd-library"};
 static boolean pending(File root){return new File(root,PENDING).isDirectory();}
 private static Properties props(File file)throws IOException{
  if(!file.isFile()||file.length()>8L*1024*1024)throw new IOException("Invalid library metadata");
  Properties p=new Properties();try(InputStream in=new FileInputStream(file)){p.load(in);}return p;
 }
 private static void check(BooleanSupplier stop)throws IOException{if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");}
 private static boolean empty(File dir)throws IOException{
  if(!dir.exists())return true;
  String[] names=dir.list();if(names==null)throw new IOException("Invalid library directory");
  return names.length==0;
 }
 static void requireEmpty(File root,SharedPreferences prefs)throws IOException{
  if(pending(root)||prefs.contains("job")||prefs.contains("workspaceId"))throw new IOException("Restore requires an empty library");
  for(String name:FOLDERS)if(!empty(new File(root,name)))throw new IOException("Restore requires an empty document and JD library");
  if(!empty(new File(root,"google-ready"))||!empty(new File(root,"google-partial"))||new File(root,"response-inbox").exists())throw new IOException("Restore requires no existing Google inbox or transfers");
  try(WorkspaceStore db=new WorkspaceStore(root)){if(!db.all().isEmpty())throw new IOException("Restore requires an empty catalog");}
 }
 static void prepare(File root,SharedPreferences prefs,InputStream input,String scope,BooleanSupplier stop)throws Exception{
  requireEmpty(root,prefs);Path stage=Files.createTempDirectory(root.toPath(),"restore-stage-");boolean published=false;
  try{
   LibraryArchive.verify(input,stage,stop);File folder=stage.toFile();
   Properties catalog=props(new File(folder,"catalog.properties")),selection=props(new File(folder,"selection.properties"));
   int count=Integer.parseInt(catalog.getProperty("count","-1")),mode=Integer.parseInt(selection.getProperty("mode","-1"));
   if(count<0||count>10000||mode<0||mode>2||!selection.getProperty("config","").matches("[a-f0-9]{64}"))throw new IOException("Invalid library settings");
   Set<String> ids=new HashSet<>();Map<String,String> jobs=new HashMap<>();
   try(WorkspaceStore db=new WorkspaceStore(folder)){
    for(int i=0;i<count;i++){
     check(stop);String id=catalog.getProperty(i+".id",""),job=catalog.getProperty(i+".job",""),title=catalog.getProperty(i+".title","");
     if(!WorkspaceStore.valid(id)||!ids.add(id)||title.isEmpty()||title.length()>240)throw new IOException("Invalid catalog entry");
     File dir=WorkspaceStore.directory(folder,id);if(!dir.isDirectory())throw new IOException("Original workspace missing");
     if(DocumentBatch.JOB.equals(job)){DocumentBatch b=DocumentBatch.load(dir);b.verifyOriginals(stop);}
     else if(ImageBatch.JOB.equals(job)){ImageBatch b=ImageBatch.load(dir);b.verifyOriginals(stop);}
     else if(job.matches("[a-f0-9]{64}")){LocalWorkflow f=new LocalWorkflow(dir.toPath(),path->{throw new IOException("Parser not used during restore");});f.verifiedPdf(scope,job,stop);}
     else throw new IOException("Unknown workspace type");
     jobs.put(id,job);db.add(id,job,title);
    }
   }
   File batches=new File(folder,"batches");File[] batchDirs=batches.listFiles();
   if(batchDirs!=null)for(File d:batchDirs)if(!d.isDirectory()||!ids.contains(d.getName()))throw new IOException("Unregistered batch in archive");
   if(new File(folder,"workflow").exists()&&!ids.contains(WorkspaceStore.LEGACY))throw new IOException("Unregistered legacy workspace");
   File[] jdDirs=new File(folder,"jd-library").listFiles();
   if(jdDirs!=null)for(File d:jdDirs){
    check(stop);if(!d.isDirectory()||!d.getName().matches("[a-f0-9]{64}"))throw new IOException("Invalid JD folder");
    DocumentBatch b=DocumentBatch.load(d);if(b.items.size()!=1||!b.items.get(0).sha.equals(d.getName()))throw new IOException("Invalid JD identity");b.verifyOriginals(stop);
    Properties info=props(new File(d,"info.properties"));if(info.getProperty("title","").isEmpty()||!new File(d,"source.txt").isFile())throw new IOException("Incomplete JD");
    if("true".equals(info.getProperty("approved")))new sbr.recruitlens.v06.JdEvidence(info.getProperty("terms",""));
   }
   String id=selection.getProperty("workspaceId",""),job=selection.getProperty("job","");
   if(id.isEmpty()!=job.isEmpty()||(!id.isEmpty()&&!job.equals(jobs.get(id))))throw new IOException("Invalid selected workspace");
   check(stop);requireEmpty(root,prefs);
   Files.move(stage,new File(root,PENDING).toPath(),StandardCopyOption.ATOMIC_MOVE);published=true;
  }finally{if(!published)erase(stage);}
 }
 /** No cancellation after publication begins: complete the same verified stage on restart. */
 static void recover(File root,SharedPreferences prefs)throws Exception{
  File stage=new File(root,PENDING);if(!stage.isDirectory())return;
  Properties selection=props(new File(stage,"selection.properties"));
  for(String name:FOLDERS){
   Path from=new File(stage,name).toPath(),to=new File(root,name).toPath();
   if(!Files.exists(from))continue;
   if(Files.exists(to)){if(!empty(to.toFile()))throw new IOException("Restore target conflict: "+name);Files.delete(to);}
   Files.move(from,to,StandardCopyOption.ATOMIC_MOVE);
  }
  Path db=new File(stage,"workspace.sqlite").toPath(),target=new File(root,"workspace.sqlite").toPath();
  if(Files.exists(db)){if(new File(root,"workspace.sqlite-wal").exists()||new File(root,"workspace.sqlite-journal").exists())throw new IOException("Catalog is in use");Files.move(db,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
  if(!Files.isRegularFile(target))throw new IOException("Restored catalog missing");
  SharedPreferences.Editor editor=prefs.edit().putInt("mode",Integer.parseInt(selection.getProperty("mode"))).remove("glmVerified").putBoolean("glmAssist",false);
  String id=selection.getProperty("workspaceId",""),job=selection.getProperty("job","");
  if(id.isEmpty())editor.remove("workspaceId").remove("job");else editor.putString("workspaceId",id).putString("job",job);
  if(!editor.commit())throw new IOException("Restore selection not saved");
  // Remove the journal atomically before deleting its now-unused metadata.
  Path finished=Files.createTempDirectory(root.toPath(),"restore-done-");Files.delete(finished);Files.move(stage.toPath(),finished,StandardCopyOption.ATOMIC_MOVE);erase(finished);
 }
 static void cleanup(File root)throws IOException{
  if(!root.isDirectory())return;
  for(String glob:new String[]{"restore-stage-*","restore-done-*"})try(DirectoryStream<Path> files=Files.newDirectoryStream(root.toPath(),glob)){for(Path p:files)erase(p);}
 }
 private static void erase(Path p)throws IOException{
  if(!Files.exists(p,LinkOption.NOFOLLOW_LINKS))return;if(Files.isSymbolicLink(p))throw new IOException("Unexpected symbolic link");
  if(Files.isDirectory(p)){try(DirectoryStream<Path> paths=Files.newDirectoryStream(p)){for(Path child:paths)erase(child);}}Files.delete(p);
 }
}
