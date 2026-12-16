package sbr.recruitlens.devicetest;
final class ModelChoice {
 static final String AUTO="auto", OFF="off", GEMMA="gemma", Q4="trial-qwen35_4b", Q2="trial-qwen35", VISION="mnn-model-vision", GLM="trial-glm", TEXT="mnn-model", EXTRA="mnn-model-analysis";
 static final String[] OCR={OFF,AUTO,GLM};
 static final String[] VISUAL={AUTO,OFF,Q4,Q2,VISION};
 static final String[] WORDS={AUTO,OFF,Q4,EXTRA,TEXT,GEMMA};
 static String valid(String choice,boolean visual){for(String id:visual?VISUAL:WORDS)if(id.equals(choice))return id;return OFF;}
 static boolean allows(String choice,String id,boolean visual){String value=valid(choice,visual);if(OFF.equals(id)||AUTO.equals(id))return false;boolean allowed=false;for(String candidate:visual?VISUAL:WORDS)if(candidate.equals(id))allowed=true;return allowed&&(AUTO.equals(value)?!GEMMA.equals(id):value.equals(id));}
 static String validOcr(String choice){for(String id:OCR)if(id.equals(choice))return id;return OFF;}
 static boolean allowsOcr(String choice,String id){return GLM.equals(id)&&(AUTO.equals(validOcr(choice))||GLM.equals(validOcr(choice)));}
 static String migrateVision(String old){return GLM.equals(old)?OFF:valid(old,true);}
 static String migrateOcr(String old){return GLM.equals(old)?GLM:OFF;}
 private ModelChoice(){}
}
