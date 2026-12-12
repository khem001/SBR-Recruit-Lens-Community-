import sbr.recruitlens.v06.*;
import java.nio.charset.StandardCharsets;
public final class TestRC9 {
 static int n;static void ok(boolean b){if(!b)throw new AssertionError("RC9 assertion "+n);n++;}
 static ImageImportPolicy.Kind kind(String s){byte[] b=s.getBytes(StandardCharsets.US_ASCII);return ImageImportPolicy.detect(b,b.length);}
 public static void main(String[] args){
  ok(kind("%PDF-1.7")==ImageImportPolicy.Kind.PDF);
  byte[] png={(byte)137,80,78,71,13,10,26,10};
  ok(ImageImportPolicy.detect(png,png.length)==ImageImportPolicy.Kind.PNG);
  byte[] jpg={(byte)255,(byte)216,(byte)255,0};
  ok(ImageImportPolicy.detect(jpg,jpg.length)==ImageImportPolicy.Kind.JPEG);
  ok(kind("RIFF0000WEBP")==ImageImportPolicy.Kind.WEBP);
  ok(kind("0000ftypheic0000mif1")==ImageImportPolicy.Kind.HEIF);
  ok(kind("0000ftypavif0000mif1")==ImageImportPolicy.Kind.UNKNOWN);
  ok(kind("0000ftypmp420000isom")==ImageImportPolicy.Kind.UNKNOWN);
  ok(kind("GIF89a")==ImageImportPolicy.Kind.UNKNOWN);
  ok(ImageImportPolicy.detect(png,4)==ImageImportPolicy.Kind.UNKNOWN);
  ok(!ImageImportPolicy.image(ImageImportPolicy.Kind.PDF));
  ok(ImageImportPolicy.image(ImageImportPolicy.Kind.HEIF));
  for(int[] dim:new int[][]{{600,800},{20000,20000},{1,Integer.MAX_VALUE},{Integer.MAX_VALUE,1},{12000,4000}}){
   for(boolean quality:new boolean[]{false,true}){
    int[] size=ImageImportPolicy.targetSize(dim[0],dim[1],quality);
    ok(size[0]>0&&size[1]>0&&size[0]<=dim[0]&&size[1]<=dim[1]);
    ok((long)size[0]*size[1]<=(quality?8000000:3500000)&&Math.max(size[0],size[1])<=4096);
   }
  }
  ok(ImageImportPolicy.addBytes(0,0,65536)==65536);
  try{ImageImportPolicy.addBytes(ImageImportPolicy.MAX_IMAGE_BYTES,0,1);throw new AssertionError("file limit");}catch(IllegalArgumentException expected){n++;}
  try{ImageImportPolicy.addBytes(0,ImageImportPolicy.MAX_BATCH_BYTES,1);throw new AssertionError("batch limit");}catch(IllegalArgumentException expected){n++;}
  try{ImageImportPolicy.targetSize(0,100,true);throw new AssertionError("dimensions");}catch(IllegalArgumentException expected){n++;}
  System.out.println("PASS: "+n+" RC9 assertions");
 }
}
