package sbr.recruitlens.devicetest;
public class TestEvidenceWindow{
 public static void main(String[] args){String text="ก😀".repeat(4000);java.util.List<String> parts=EvidenceWindow.split(text);int end=0;for(String p:parts){int at=text.indexOf(p,Math.max(0,end-161));if(at<0||at>end||p.length()>EvidenceWindow.LIMIT||Character.isLowSurrogate(p.charAt(0))||Character.isHighSurrogate(p.charAt(p.length()-1)))throw new AssertionError();end=at+p.length();}if(end!=text.length()||!EvidenceWindow.validQuote("abcdefgh","abcdefgh")||EvidenceWindow.validQuote("abcdefgh","invented"))throw new AssertionError();for(String p:EvidenceWindow.split(text,800))if(p.length()+1200>EvidenceWindow.PROMPT_LIMIT)throw new AssertionError("Prompt overflow");System.out.println("EvidenceWindow PASS");}
}
