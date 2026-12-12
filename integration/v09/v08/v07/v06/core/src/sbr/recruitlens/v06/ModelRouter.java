package sbr.recruitlens.v06;
/** Deterministic document routing, no applicant evaluation. */
public final class ModelRouter {
 public enum Route { TEXT_EVIDENCE, VISUAL_REVIEW, SOURCE_REVIEW }
 private ModelRouter(){}
 public static Route route(String kind,String record){
  if(record==null)return Route.SOURCE_REVIEW;
  int review=record.indexOf("\n\n--- REVIEW ---\n");
  String primary=review>=0?record.substring(0,review):record;
  int split=primary.indexOf('\n');
  if(split<0)return Route.SOURCE_REVIEW;
  String source=primary.substring(0,split);
  if(!"TEXT".equals(source)&&!"OCR".equals(source))return Route.SOURCE_REVIEW;
  String body=TextQuality.body(primary.substring(split+1),source);
  boolean visual="PDF".equals(kind)||"IMAGE".equals(kind);
  boolean readable=TextQuality.hasReadableContent(body);
  if(visual&&(!readable||TextQuality.needsReview(body)))return Route.VISUAL_REVIEW;
  return readable?Route.TEXT_EVIDENCE:Route.SOURCE_REVIEW;
 }
 public static String engine(String kind,boolean forceOcr){
  if("IMAGE".equals(kind))return "Tesseract";
  if("PDF".equals(kind))return forceOcr?"Tesseract":"PDF Text / Tesseract";
  return "Document Text";
 }
 /** Optional secondary vision must have been checked on the device. */
 public static boolean canUseVision(Route route,boolean consent,boolean tested,boolean installed){
  return route==Route.VISUAL_REVIEW&&consent&&tested&&installed;
 }
}
