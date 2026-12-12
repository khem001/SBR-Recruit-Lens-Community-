package sbr.recruitlens.devicetest;
final class ModelChoice {
 static final String AUTO="auto", OFF="off", GEMMA="gemma", Q4="trial-qwen35_4b", Q2="trial-qwen35", VISION="mnn-model-vision", GLM="trial-glm", TEXT="mnn-model", EXTRA="mnn-model-analysis";
 static final String[] VISUAL={AUTO,OFF,Q4,Q2,VISION,GLM};
 static final String[] WORDS={AUTO,OFF,Q4,EXTRA,TEXT,GEMMA};
 static String valid(String choice,boolean visual){for(String id:visual?VISUAL:WORDS)if(id.equals(choice))return id;return OFF;}
 static boolean allows(String choice,String id,boolean visual){String value=valid(choice,visual);if(OFF.equals(id)||AUTO.equals(id))return false;boolean allowed=false;for(String candidate:visual?VISUAL:WORDS)if(candidate.equals(id))allowed=true;return allowed&&(AUTO.equals(value)?!GEMMA.equals(id):value.equals(id));}
 private ModelChoice(){}
}
