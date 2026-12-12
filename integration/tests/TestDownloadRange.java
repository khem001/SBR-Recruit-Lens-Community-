import sbr.recruitlens.v06.DownloadRange;
public class TestDownloadRange {
 public static void main(String[] args){
  if(!DownloadRange.canAppend(206,"bytes 100-999/1000",100,1000))throw new AssertionError();
  for(String s:new String[]{"bytes 0-999/1000","bytes 100-998/1000","bytes 100-999/1001","bytes 100-999/*","bytes 999999999999999999999-999/1000"})if(DownloadRange.canAppend(206,s,100,1000))throw new AssertionError(s);
  if(DownloadRange.canAppend(200,"bytes 100-999/1000",100,1000)||DownloadRange.canAppend(206,null,100,1000))throw new AssertionError();
  System.out.println("Download range PASS");
 }
}
