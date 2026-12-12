package sbr.recruitlens.v06;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
/** Non-destructive diagnostics. The normalized preview is not authoritative evidence. */
public final class TextQuality {
 private static final Pattern SPLIT_AM=Pattern.compile("([\\u0E01-\\u0E2E][\\u0E48-\\u0E4B]?)[ \\t]+\\u0E32");
 private static final Pattern DECOMPOSED_AM=Pattern.compile("\\u0E4D([\\u0E48-\\u0E4B]?)\\u0E32");
 private static final Pattern REPEAT=Pattern.compile("([0-9A-Za-z\\u0E01-\\u0E2E])\\1{7,}");
 private static final Pattern DIGIT_RUN=Pattern.compile("[0-9]{18,}");
 private static final Pattern GLYPH=Pattern.compile("[\\uFFFD\\uE000-\\uF8FF\\u25A1\\u2610-\\u2612]");
 private static final Pattern FORM=Pattern.compile("[._…]{8,}");
 private static final Pattern BAD_GLYPH=Pattern.compile("[\\uFFFD\\uE000-\\uF8FF]");
 private static final Pattern CONFIDENCE=Pattern.compile("^OCR confidence: [0-9]{1,3}/100 \\(estimate; verify against source\\)\\r?\\n");
 private TextQuality(){}
 /** OCR metadata is not document text. */
 public static String body(String raw,String source){if(raw==null)return "";return "OCR".equals(source)?CONFIDENCE.matcher(raw).replaceFirst(""):raw;}
 /** Layout marks and Thai spacing alone must not trigger full-page OCR. */
 public static boolean needsFallback(String raw){return raw!=null&&(BAD_GLYPH.matcher(raw).find()||REPEAT.matcher(raw).find()||hasNoise(raw));}
 private static boolean hasNoise(String raw){for(String line:raw.split("\\r?\\n"))if(noiseLine(line))return true;return false;}
 /** Only flag long, standalone low-diversity lines; keep identifiers and mixed text intact. */
 public static boolean noiseLine(String line){
  String s=line.trim();if(s.length()<24||!s.matches("[A-Za-z0-9]+"))return false;
  long distinct=s.toLowerCase(Locale.ROOT).chars().distinct().count();
  return distinct<=3&&s.length()>=24;
 }
 /** Reject OCR metadata-only and all-noise pages, without deleting raw evidence. */
 public static boolean hasReadableContent(String raw){
  if(raw==null)return false;
  for(String line:raw.split("\\r?\\n"))if(!noiseLine(line)&&line.codePoints().anyMatch(Character::isLetterOrDigit))return true;
  return false;
 }
 public static String display(String raw,String source){
  String t=preview(body(raw,source));if(!"OCR".equals(source))return t;
  StringJoiner b=new StringJoiner("\n");for(String line:t.split("\\n",-1)){
   b.add(noiseLine(line)?"[ข้อความ OCR ผิดปกติ — ตรวจภาพต้นฉบับ]":line);
  }return b.toString();
 }
 /** UI-only: preserve recognized checkboxes, label unknown glyphs without inferring checked state. */
 public static String formDisplay(String raw,String source){
  String t=display(raw,source);
  t=t.replaceAll("(?m)^([ \\t]*)[\\uFFFD\\uE000-\\uF8FF](?=[ \\t]*[\\p{L}])","$1[สัญลักษณ์ไม่ชัด] ");
  t=t.replaceAll("[\\uFFFD\\uE000-\\uF8FF]","[สัญลักษณ์ไม่ชัด]");
  // Do not collapse numeric identifiers or underscore-based links; only long dotted form leaders.
  return t.replaceAll("\\.{8,}","……");
 }
 public static String preview(String raw){if(raw==null)return "";String s=Normalizer.normalize(raw,Normalizer.Form.NFC);s=DECOMPOSED_AM.matcher(s).replaceAll("$1\u0E33");return SPLIT_AM.matcher(s).replaceAll("$1\u0E33");}
 public static List<String> flags(String raw){List<String> f=new ArrayList<>();if(raw==null||raw.trim().isEmpty()){f.add("EMPTY");return f;}if(SPLIT_AM.matcher(raw).find()||DECOMPOSED_AM.matcher(raw).find())f.add("THAI_SPACING");if(GLYPH.matcher(raw).find())f.add("CHECK_GLYPHS");if(REPEAT.matcher(raw).find()||DIGIT_RUN.matcher(raw).find()||hasNoise(raw))f.add("SUSPICIOUS_RUN");if(FORM.matcher(raw).find())f.add("FORM_LAYOUT");return f;}
 public static boolean needsReview(String raw){return !flags(raw).isEmpty();}
 public static String review(String raw,String source){return "REVIEW FLAGS: "+String.join(", ",flags(raw))+"\nSOURCE: "+source+"\nNORMALIZED PREVIEW (verify against original)\n"+preview(raw);}
}
