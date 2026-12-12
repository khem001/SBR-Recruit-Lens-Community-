package sbr.recruitlens.devicetest;
final class AiDiagnostics {
 static boolean matches(String text,String expected){return text!=null&&text.trim().equals(expected);}
 // Only for the fixed 2+3 benchmark, not a general mathematical evaluator.
 static boolean correctMath(String text){
  if(text==null||repeated(text))return false;
  String s=text.trim();
  return s.matches("5|(?:2\\s*\\+\\s*3\\s*=\\s*5)(?:\\s+(?:คำตอบคือ|Answer:)\\s*5)?|(?:คำตอบคือ|Answer:)\\s*5");
 }
 static String displayText(String text){return text==null?"":text.trim().replaceAll("(?:\\r?\\n[ \\t]*){3,}","\n\n");}
 static boolean repeated(String text){if(text==null)return false;int prev=-1,run=0;for(int i=0;i<text.length();){int cp=text.codePointAt(i);i+=Character.charCount(cp);run=cp==prev?run+1:1;prev=cp;if(run>=12&&!Character.isWhitespace(cp))return true;}return false;}
}
