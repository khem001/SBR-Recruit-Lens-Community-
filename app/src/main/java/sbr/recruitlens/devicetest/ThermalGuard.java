package sbr.recruitlens.devicetest;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
/** Pause automatic work at severe thermal status, resume below moderate. */
final class ThermalGuard {
 private static boolean paused;
 private ThermalGuard(){}
 static synchronized boolean allow(Context context){
  if(Build.VERSION.SDK_INT<29)return true;
  try{PowerManager pm=(PowerManager)context.getSystemService(Context.POWER_SERVICE);if(pm==null)return true;
   int level=pm.getCurrentThermalStatus();
   if(level>=PowerManager.THERMAL_STATUS_SEVERE)paused=true;
   else if(level<=PowerManager.THERMAL_STATUS_LIGHT)paused=false;
   return !paused;
  }catch(RuntimeException ignored){return true;}
 }
}
