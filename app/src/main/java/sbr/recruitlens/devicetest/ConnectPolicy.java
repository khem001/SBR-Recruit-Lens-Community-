package sbr.recruitlens.devicetest;
/** One scheduler policy for the authorized foreground Google session. */
final class ConnectPolicy {
 static final long ACTIVE_MS=5000, IDLE_MS=120000, MAX_MS=120000;
 private ConnectPolicy(){}
 static boolean canPoll(boolean foreground,boolean enabled,boolean closed,boolean running){return foreground&&enabled&&!closed&&!running;}
 static boolean cancelled(long epoch,long captured,boolean foreground,boolean enabled,boolean closed,boolean network){return epoch!=captured||!foreground||!enabled||closed||!network;}
 static boolean requiresUser(int code){return code==400||code==401||code==403||code==404;}
 static long nextDelay(boolean more,int added,int downloadable,int processable){return more||added>0||downloadable>0||processable>0?ACTIVE_MS:IDLE_MS;}
 static long backoff(long previous){return Math.min(MAX_MS,Math.max(10000,Math.min(MAX_MS,Math.max(0,previous))*2));}
}
