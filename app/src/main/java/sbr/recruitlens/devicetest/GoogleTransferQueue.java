package sbr.recruitlens.devicetest;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Independent, bounded transfers. Only verified, atomically published directories reach OCR. */
final class GoogleTransferQueue {
 interface Config {String get() throws Exception;}
 private static final ExecutorService DISPATCH=Executors.newSingleThreadExecutor();
 private static final ExecutorService DOWNLOADS=Executors.newFixedThreadPool(3);
 private static final AtomicBoolean ACTIVE=new AtomicBoolean();
 static boolean isBusy(){return ACTIVE.get();}
 static File ready(File root,String id)throws IOException{
  if(id==null||!id.matches("[a-f0-9]{32}"))throw new IOException("Invalid transfer ID");
  return new File(new File(root,"google-ready"),id);
 }
 static void kick(File root,GoogleResponseSync inbox,String source,String token,Config config,BooleanSupplier cancelled,int limit,Runnable changed){
  if(cancelled.getAsBoolean()||!ACTIVE.compareAndSet(false,true))return;
  DISPATCH.execute(()->{
   try{
    if(cancelled.getAsBoolean())return;
    String cfg=config.get();
    List<Future<?>> futures=new ArrayList<>();
    for(GoogleResponseSync.Attachment a:inbox.queuedDownloads(source,limit)){
     if(cancelled.getAsBoolean())break;
     futures.add(DOWNLOADS.submit(()->transfer(root,inbox,a,token,cfg,cancelled)));
    }
    for(Future<?> f:futures)try{f.get();}catch(ExecutionException ignored){}
   }catch(Exception ignored){
    // Leave persisted jobs queued when configuration/storage is temporarily unavailable.
   }finally{ACTIVE.set(false);changed.run();}
  });
 }
 private static void transfer(File root,GoogleResponseSync inbox,GoogleResponseSync.Attachment a,String token,String cfg,BooleanSupplier cancelled){
  Path stage=null;File partial=null;
  try{
   if(cancelled.getAsBoolean())return;
   File target=ready(root,a.batchId);partial=new File(new File(root,"google-partial"),a.batchId);
   boolean registered;try(WorkspaceStore db=new WorkspaceStore(root)){registered=db.get(a.batchId)!=null;}
   if(registered&&WorkspaceStore.directory(root,a.batchId).isDirectory()){DocumentBatch.load(WorkspaceStore.directory(root,a.batchId));inbox.finish(a,"downloaded");erase(partial.toPath());return;}
   if(target.isDirectory()){DocumentBatch.load(target);inbox.finish(a,"downloaded");erase(partial.toPath());return;}
   Files.createDirectories(target.getParentFile().toPath());
   // Three concurrent streams must leave a larger shared storage reserve.
   if(root.getUsableSpace()<1536L*1024*1024)throw new IOException("Insufficient storage reserve");
   stage=Files.createTempDirectory(target.getParentFile().toPath(),"transfer-");
   AuthorizedDriveImport.download(stage.toFile(),partial,a.fileId,token,cfg,()->cancelled.getAsBoolean()||root.getUsableSpace()<1024L*1024*1024);
   if(cancelled.getAsBoolean())return;
   Files.move(stage,target.toPath(),StandardCopyOption.ATOMIC_MOVE);
   stage=null;inbox.finish(a,"downloaded");erase(partial.toPath());
  }catch(GoogleResponseSync.HttpFailure e){
   if(!cancelled.getAsBoolean())try{if(e.code==404||e.code==403){inbox.finish(a,e.code==404?"missing":"denied");if(partial!=null)erase(partial.toPath());}else inbox.retry(a);}catch(IOException ignored){}
  }catch(AuthorizedDriveImport.Unsupported e){
   if(!cancelled.getAsBoolean())try{inbox.finish(a,"unsupported");if(partial!=null)erase(partial.toPath());}catch(IOException ignored){}
  }catch(Exception e){if(!cancelled.getAsBoolean())try{inbox.retry(a);}catch(IOException ignored){}}
  finally{if(stage!=null)try{erase(stage);}catch(IOException ignored){}}
 }
 static void cleanupInterrupted(File root)throws IOException{
  if(!ACTIVE.compareAndSet(false,true))return;
  try{Path dir=new File(root,"google-ready").toPath();if(!Files.isDirectory(dir))return;
   try(DirectoryStream<Path> entries=Files.newDirectoryStream(dir,"transfer-*")){for(Path path:entries)if(Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS))erase(path);}
  }finally{ACTIVE.set(false);}
 }
 private static void erase(Path p)throws IOException{
  if(!Files.exists(p,LinkOption.NOFOLLOW_LINKS))return;
  if(Files.isSymbolicLink(p))throw new IOException("Unexpected symbolic link");
  if(Files.isDirectory(p)){try(DirectoryStream<Path> children=Files.newDirectoryStream(p)){for(Path c:children)erase(c);}}
  Files.delete(p);
 }
}
