package sbr.recruitlens.devicetest;
public class TestSyncSources {
 public static void main(String[] args)throws Exception{
  var rows=SyncSources.parse("a | One\nb | Two\na | One","Default",s->s);
  if(rows.size()!=2||!rows.get(1).tab.equals("Two"))throw new AssertionError();
  if(SyncSources.parse("a\nb","One\nTwo",s->s).size()!=4)throw new AssertionError();
 }
}
