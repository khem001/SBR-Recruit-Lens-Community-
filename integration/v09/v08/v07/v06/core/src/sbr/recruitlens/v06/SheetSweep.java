package sbr.recruitlens.v06;
import java.util.*;
/** Bounded full-sheet sweep; advance only after durable page commit. */
public final class SheetSweep {
 public static final int PAGE=500, MAX_ROWS=20000;
 private int next=2;
 private final Map<String,Integer> occurrences=new HashMap<>();
 public int start(){return next;}
 public int end(int grid){if(grid<next)return next-1;return Math.min(Math.min(grid,MAX_ROWS+1),next+PAGE-1);}
 public Map<String,Integer> copyCounts(){return new HashMap<>(occurrences);}
 public boolean more(int end,int grid){return end<Math.min(grid,MAX_ROWS+1);}
 public boolean capped(int grid){return grid>MAX_ROWS+1;}
 public void commit(int end,int grid,Map<String,Integer> counts){if(end<next-1||end>Math.min(grid,MAX_ROWS+1))throw new IllegalArgumentException("Invalid range");if(more(end,grid)){next=end+1;occurrences.clear();occurrences.putAll(counts);}else reset();}
 public void reset(){next=2;occurrences.clear();}
}
