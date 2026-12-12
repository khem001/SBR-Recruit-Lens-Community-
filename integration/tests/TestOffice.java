import sbr.recruitlens.v06.OfficeText;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
public final class TestOffice {
 static int n;static void ok(boolean b){if(!b)throw new AssertionError("Office assertion "+n);n++;}
 static final String W="http://schemas.openxmlformats.org/wordprocessingml/2006/main", A="http://schemas.openxmlformats.org/drawingml/2006/main", S="http://schemas.openxmlformats.org/spreadsheetml/2006/main";
 static File zip(Path dir,String name,String... parts)throws Exception{
  File f=dir.resolve(name).toFile();
  try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(f))){out.putNextEntry(new ZipEntry("[Content_Types].xml"));out.write("<Types/>".getBytes(StandardCharsets.UTF_8));out.closeEntry();for(int i=0;i<parts.length;i+=2){out.putNextEntry(new ZipEntry(parts[i]));out.write(parts[i+1].getBytes(StandardCharsets.UTF_8));out.closeEntry();}}
  return f;
 }
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("office-beta-");
  try{
   File word=zip(dir,"word.docx","word/document.xml","<w:document xmlns:w='"+W+"'><w:body><w:p><w:r><w:t>ประสบการณ์ 3 ปี</w:t></w:r><w:r><w:t> Canva</w:t></w:r></w:p><w:tbl><w:tr><w:tc><w:p><w:r><w:t>Excel</w:t></w:r></w:p></w:tc></w:tr></w:tbl></w:body></w:document>","word/header1.xml","<w:hdr xmlns:w='"+W+"'><w:p><w:r><w:t>Header</w:t></w:r></w:p></w:hdr>");
   ok(OfficeText.detectZip(word)==OfficeText.Kind.DOCX);String w=OfficeText.read(word,OfficeText.Kind.DOCX,()->false);ok(w.contains("ประสบการณ์ 3 ปี Canva\n"));ok(w.contains("Excel"));ok(w.contains("Header"));
   File slides=zip(dir,"slides.pptx","ppt/presentation.xml","<presentation/>","ppt/slides/slide10.xml","<a:p xmlns:a='"+A+"'><a:r><a:t>Last slide</a:t></a:r></a:p>","ppt/slides/slide2.xml","<a:p xmlns:a='"+A+"'><a:r><a:t>Event design</a:t></a:r></a:p>");
   ok(OfficeText.detectZip(slides)==OfficeText.Kind.PPTX);String p=OfficeText.read(slides,OfficeText.Kind.PPTX,()->false);ok(p.contains("Event design"));ok(p.indexOf("Event design")<p.indexOf("Last slide"));
   File sheet=zip(dir,"sheet.xlsx","xl/workbook.xml","<workbook/>","xl/sharedStrings.xml","<sst xmlns='"+S+"'><si><t>Canva</t></si></sst>","xl/worksheets/sheet1.xml","<worksheet xmlns='"+S+"'><sheetData><row><c r='A1' t='s'><v>0</v></c><c r='B1' t='inlineStr'><is><t>Excel</t></is></c><c r='C1'><f>1+2</f><v>3</v></c></row></sheetData></worksheet>");
   ok(OfficeText.detectZip(sheet)==OfficeText.Kind.XLSX);String x=OfficeText.read(sheet,OfficeText.Kind.XLSX,()->false);ok(x.contains("A1: Canva"));ok(x.contains("B1: Excel"));ok(x.contains("C1: 3 [cached formula value; not recalculated]"));
   File csv=dir.resolve("input.csv").toFile();Files.write(csv.toPath(),"\ufeffชื่อ,ทักษะ\nตัวอย่าง,Excel\n".getBytes(StandardCharsets.UTF_8));ok(OfficeText.read(csv,OfficeText.Kind.CSV,()->false).equals("ชื่อ,ทักษะ\nตัวอย่าง,Excel\n"));
   File dtd=zip(dir,"dtd.docx","word/document.xml","<!DOCTYPE x [<!ENTITY e SYSTEM 'file:///etc/passwd'>]><w:p xmlns:w='"+W+"'><w:t>&e;</w:t></w:p>");
   try{OfficeText.read(dtd,OfficeText.Kind.DOCX,()->false);throw new AssertionError("DTD accepted");}catch(IOException expected){n++;}
   File bad=dir.resolve("binary.txt").toFile();Files.write(bad.toPath(),new byte[]{(byte)0xff});try{OfficeText.read(bad,OfficeText.Kind.TXT,()->false);throw new AssertionError("Bad UTF8 accepted");}catch(IOException expected){n++;}
   File big=dir.resolve("big.txt").toFile();byte[] b=new byte[OfficeText.MAX_CHARS+1];Arrays.fill(b,(byte)'a');Files.write(big.toPath(),b);try{OfficeText.read(big,OfficeText.Kind.TXT,()->false);throw new AssertionError("Over budget");}catch(IOException expected){n++;}
   try{OfficeText.read(word,OfficeText.Kind.DOCX,()->true);throw new AssertionError("Cancellation ignored");}catch(InterruptedIOException expected){n++;}
   File other=zip(dir,"other.zip","example.txt","not office");try{OfficeText.detectZip(other);throw new AssertionError("Generic zip classified as Office");}catch(IOException expected){n++;}
  }finally{try(java.util.stream.Stream<Path> files=Files.walk(dir)){for(Path f:(Iterable<Path>)files.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(f);}}
  System.out.println("PASS: "+n+" Office assertions");
 }
}
