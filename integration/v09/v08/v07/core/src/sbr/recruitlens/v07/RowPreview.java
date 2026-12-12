package sbr.recruitlens.v07;
import java.util.*;
/** Explicit mapping by column index (relative to requested range); no automatic candidate linking. */
public final class RowPreview {
 public final int row;public final String label;public final GoogleLink resume,portfolio;public final String issue;
 private RowPreview(int row,String label,GoogleLink r,GoogleLink p,String issue){this.row=row;this.label=label;resume=r;portfolio=p;this.issue=issue;}
 public static List<RowPreview> map(List<List<String>> rows,SheetRange range,boolean header,int name,int resume,int portfolio){
  int cols=range.lastCol-range.firstCol+1;if(rows.size()>range.lastRow-range.firstRow+1||name<0||name>=cols||resume< -1||resume>=cols||portfolio< -1||portfolio>=cols||(resume<0&&portfolio<0)||name==resume||name==portfolio||(resume>=0&&resume==portfolio))throw new IllegalArgumentException("Invalid mapping");
  List<RowPreview> out=new ArrayList<>();for(int i=header?1:0;i<rows.size();i++){List<String> cells=rows.get(i);if(cells.size()>cols)throw new IllegalArgumentException("Unexpected columns");String n=cell(cells,name),r=cell(cells,resume),p=cell(cells,portfolio);if(n.isEmpty()&&r.isEmpty()&&p.isEmpty())continue;GoogleLink rl=null,pl=null;String issue="";
   if(n.isEmpty())issue="Missing name; ";try{rl=pdfLink(r);}catch(IllegalArgumentException e){issue+="Resume link unsupported; ";}try{pl=pdfLink(p);}catch(IllegalArgumentException e){issue+="Portfolio link unsupported; ";}if(rl==null&&pl==null)issue+="No usable document link; ";out.add(new RowPreview(range.firstRow+i,n,rl,pl,issue));}return Collections.unmodifiableList(out);
 }
 private static String cell(List<String> c,int i){return i<0||i>=c.size()||c.get(i)==null?"":c.get(i).trim();}
 private static GoogleLink pdfLink(String s){if(s.isEmpty())return null;GoogleLink l=GoogleLink.parse(s);if(l.kind==GoogleLink.Kind.SHEET)throw new IllegalArgumentException();return l;}
}
