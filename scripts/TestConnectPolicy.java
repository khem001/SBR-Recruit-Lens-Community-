package sbr.recruitlens.devicetest;
public final class TestConnectPolicy{
 static void check(boolean x){if(!x)throw new AssertionError();}
 public static void main(String[] args){
  check(ConnectPolicy.canPoll(true,true,false,false));check(!ConnectPolicy.canPoll(true,true,false,true));check(!ConnectPolicy.canPoll(false,true,false,false));check(!ConnectPolicy.canPoll(true,false,false,false));check(!ConnectPolicy.canPoll(true,true,true,false));
  check(!ConnectPolicy.cancelled(1,1,true,true,false,true));check(ConnectPolicy.cancelled(2,1,true,true,false,true));check(ConnectPolicy.cancelled(1,1,false,true,false,true));check(ConnectPolicy.cancelled(1,1,true,true,false,false));check(ConnectPolicy.cancelled(1,1,true,false,false,true));
  for(int c:new int[]{400,401,403,404})check(ConnectPolicy.requiresUser(c));for(int c:new int[]{408,429,500,503})check(!ConnectPolicy.requiresUser(c));
  check(ConnectPolicy.nextDelay(false,0,0,0)==120000);check(ConnectPolicy.nextDelay(true,0,0,0)==5000);check(ConnectPolicy.nextDelay(false,0,1,0)==5000);check(ConnectPolicy.nextDelay(false,0,0,1)==5000);check(ConnectPolicy.backoff(5000)==10000);check(ConnectPolicy.backoff(90000)==120000);check(ConnectPolicy.backoff(Long.MAX_VALUE)==120000);
  System.out.println("Connect policy PASS");
 }
}
