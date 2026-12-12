package sbr.recruitlens.v07;
import org.json.*;import java.util.*;
/** Converts bounded Google values response to explicit column preview. */
public final class AndroidSheetReader {
 public static List<List<String>> parse(String json,SheetRange range)throws JSONException{
  JSONObject obj=new JSONObject(json);if(!"ROWS".equals(obj.optString("majorDimension","ROWS")))throw new JSONException("Unexpected dimension");JSONArray values=obj.optJSONArray("values");List<List<String>> rows=new ArrayList<>();if(values==null){if(obj.has("values"))throw new JSONException("Invalid values");return rows;}
  if(values.length()>range.lastRow-range.firstRow+1)throw new JSONException("Unexpected rows");
  for(int i=0;i<values.length();i++){JSONArray a=values.getJSONArray(i);if(a.length()>range.lastCol-range.firstCol+1)throw new JSONException("Unexpected columns");List<String> row=new ArrayList<>();for(int j=0;j<a.length();j++){Object v=a.get(j);if(v==JSONObject.NULL)row.add("");else if(v instanceof String||v instanceof Number||v instanceof Boolean)row.add(v.toString());else throw new JSONException("Unexpected cell type");}rows.add(Collections.unmodifiableList(row));}return Collections.unmodifiableList(rows);
 }
}
