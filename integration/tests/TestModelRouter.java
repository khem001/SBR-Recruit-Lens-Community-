import sbr.recruitlens.v06.ModelRouter;
public class TestModelRouter {
 static void check(boolean b){if(!b)throw new AssertionError("router");}
 public static void main(String[] args){
  check(ModelRouter.route("DOCX","TEXT\nExperience in event production and project management")==ModelRouter.Route.TEXT_EVIDENCE);
  check(ModelRouter.route("PDF","OCR\n")==ModelRouter.Route.VISUAL_REVIEW);
  check(ModelRouter.route("TXT","TEXT\n")==ModelRouter.Route.SOURCE_REVIEW);
  check(ModelRouter.route("PDF","broken")==ModelRouter.Route.SOURCE_REVIEW);
  check(!ModelRouter.canUseVision(ModelRouter.Route.VISUAL_REVIEW,true,false,true));
  check(!ModelRouter.canUseVision(ModelRouter.Route.TEXT_EVIDENCE,true,true,true));
  check(ModelRouter.canUseVision(ModelRouter.Route.VISUAL_REVIEW,true,true,true));
  check("PDF Text / Tesseract".equals(ModelRouter.engine("PDF",false)));
  System.out.println("Model router PASS");
 }
}
