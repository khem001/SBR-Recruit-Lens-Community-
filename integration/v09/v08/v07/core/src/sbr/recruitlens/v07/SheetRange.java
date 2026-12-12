package sbr.recruitlens.v07;
/** Explicit range; no whole-sheet or unlimited range requests. */
public final class SheetRange {
 public final int firstRow,lastRow,firstCol,lastCol; public final String a1;
 public SheetRange(String tab,int firstRow,int lastRow,int firstCol,int lastCol){
  if(tab==null||tab.trim().isEmpty()||tab.length()>100||tab.chars().anyMatch(c->c<32)||firstRow<1||lastRow<firstRow||lastRow>10000000||lastRow-firstRow>=500||firstCol<1||lastCol<firstCol||lastCol>18278||lastCol-firstCol>=40)throw new IllegalArgumentException("Range must cover 1–500 rows and 1–40 columns");
  this.firstRow=firstRow;this.lastRow=lastRow;this.firstCol=firstCol;this.lastCol=lastCol;
  a1="'"+tab.replace("'","''")+"'!"+column(firstCol)+firstRow+":"+column(lastCol)+lastRow;
 }
 private static String column(int n){String s="";while(n>0){n--;s=(char)('A'+n%26)+s;n/=26;}return s;}
}
