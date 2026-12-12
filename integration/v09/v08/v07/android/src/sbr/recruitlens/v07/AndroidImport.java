package sbr.recruitlens.v07;
import android.content.*;import android.database.Cursor;import android.net.Uri;import android.provider.OpenableColumns;import android.os.Looper;import java.io.*;
/** Wire into existing Activity result callback. Call copy from a worker, not UI thread. */
public final class AndroidImport {
 public static Intent picker(){return new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/pdf").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);}
 public static PdfImportStore store(Context context)throws IOException{return new PdfImportStore(new File(context.getNoBackupFilesDir(),"recruit_imports").toPath());}
 public static PdfImportStore.Result copy(Context context,Uri uri,PdfImportStore store,PdfImportStore.Cancel cancel,PdfImportStore.Progress progress)throws IOException{
  if(Looper.myLooper()==Looper.getMainLooper())throw new IllegalStateException("Run import on worker");if(uri==null||!"content".equals(uri.getScheme()))throw new IllegalArgumentException("Content URI required");
  ContentResolver resolver=context.getContentResolver();long size=-1;try(Cursor c=resolver.query(uri,new String[]{OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()&&!c.isNull(0))size=c.getLong(0);}
  try(InputStream in=resolver.openInputStream(uri)){if(in==null)throw new IOException("Cannot open selected file");return store.copy(in,size,cancel,progress);}
 }
}
