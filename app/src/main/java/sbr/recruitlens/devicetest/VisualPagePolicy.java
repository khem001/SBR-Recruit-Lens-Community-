package sbr.recruitlens.devicetest;
/** Conservative routing: portfolio and standalone images always retain visual review.
 * Only dense native PDF text can bypass resume vision; OCR fallback is selective.
 */
final class VisualPagePolicy {
 static boolean needsImage(String record,boolean portfolio,boolean image,boolean ocr){
  if(record==null||record.contains("\n\n--- REVIEW ---\n"))return true;
  int split=record.indexOf('\n');if(split<0)return true;
  String kind=record.substring(0,split).trim();
  if(!ocr&&(portfolio||image))return true;
  if(!"TEXT".equals(kind))return true;
  int letters=0;for(int i=split+1;i<record.length();){int cp=record.codePointAt(i);if(Character.isLetterOrDigit(cp))letters++;i+=Character.charCount(cp);}
  return letters<350;
 }
}
