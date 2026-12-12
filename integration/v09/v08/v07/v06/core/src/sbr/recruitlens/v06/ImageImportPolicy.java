package sbr.recruitlens.v06;
import java.nio.charset.StandardCharsets;
/** File signature routing and bounded decoded image dimensions. */
public final class ImageImportPolicy {
 public static final int MAX_IMAGES=200, HEADER_BYTES=64;
 public static final long MAX_IMAGE_BYTES=256L*1024*1024, MAX_BATCH_BYTES=2L*1024*1024*1024;
 public enum Kind {PDF,PNG,JPEG,WEBP,HEIF,UNKNOWN}
 private ImageImportPolicy(){}
 private static boolean at(byte[] b,int n,int offset,String s){
  byte[] a=s.getBytes(StandardCharsets.US_ASCII);if(offset<0||offset+a.length>n)return false;
  for(int i=0;i<a.length;i++)if(b[offset+i]!=a[i])return false;return true;
 }
 public static Kind detect(byte[] b,int n){
  if(b==null||n<0||n>b.length)return Kind.UNKNOWN;
  if(at(b,n,0,"%PDF-"))return Kind.PDF;
  if(n>=8&&(b[0]&255)==137&&at(b,n,1,"PNG")&&b[4]==13&&b[5]==10&&b[6]==26&&b[7]==10)return Kind.PNG;
  if(n>=3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255)return Kind.JPEG;
  if(at(b,n,0,"RIFF")&&at(b,n,8,"WEBP"))return Kind.WEBP;
  if(at(b,n,4,"ftyp")){
   // Reject AVIF and unknown ISO-BMFF containers, even if generic mif1 compatible.
   if(at(b,n,8,"avif")||at(b,n,8,"avis"))return Kind.UNKNOWN;
   for(int pos=8;pos+4<=n;pos+=4){
    if(pos==12)continue;
    for(String brand:new String[]{"heic","heix","hevc","hevx","heim","heis","mif1","msf1"})
     if(at(b,n,pos,brand))return Kind.HEIF;
   }
  }
  return Kind.UNKNOWN;
 }
 public static boolean image(Kind k){return k==Kind.PNG||k==Kind.JPEG||k==Kind.WEBP||k==Kind.HEIF;}
 public static int[] targetSize(int width,int height,boolean quality){
  if(width<1||height<1)throw new IllegalArgumentException("Invalid image dimensions");
  long budget=quality?RenderBudget.MAX_PIXELS:3_500_000L;
  double scale=Math.min(1.0,Math.min(4096.0/Math.max(width,height),Math.sqrt(budget/((double)width*height))));
  int w=Math.max(1,(int)Math.floor(width*scale)),h=Math.max(1,(int)Math.floor(height*scale));
  if((long)w*h>budget)throw new IllegalArgumentException("Image pixel budget exceeded");
  return new int[]{w,h};
 }
 public static long addBytes(long file,long total,int read){
  if(file<0||total<0||read<0||file>MAX_IMAGE_BYTES-read||total>MAX_BATCH_BYTES-read)throw new IllegalArgumentException("Image import size limit exceeded");
  return total+read;
 }
}
