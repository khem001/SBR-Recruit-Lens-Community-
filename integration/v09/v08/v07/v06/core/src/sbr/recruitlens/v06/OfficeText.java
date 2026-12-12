package sbr.recruitlens.v06;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

/** Offline, bounded text extraction. No macros, formula evaluation, external links or XML entities. */
public final class OfficeText {
 public enum Kind {DOCX,PPTX,XLSX,TXT,CSV}
 public static final int MAX_CHARS=400000, MAX_XML=16*1024*1024, MAX_ENTRIES=10000;
 private static final long MAX_XML_TOTAL=64L*1024*1024;
 private static final String W="http://schemas.openxmlformats.org/wordprocessingml/2006/main", A="http://schemas.openxmlformats.org/drawingml/2006/main", S="http://schemas.openxmlformats.org/spreadsheetml/2006/main";
 private OfficeText(){}
 public static Kind detectZip(File f)throws IOException{
  try(ZipFile z=new ZipFile(f)){
   if(z.size()>MAX_ENTRIES)throw new IOException("Too many ZIP entries");
   int types=0;Kind k=null;
   if(z.getEntry("word/document.xml")!=null){types++;k=Kind.DOCX;}
   if(z.getEntry("ppt/presentation.xml")!=null){types++;k=Kind.PPTX;}
   if(z.getEntry("xl/workbook.xml")!=null){types++;k=Kind.XLSX;}
   if(types!=1||z.getEntry("[Content_Types].xml")==null)throw new IOException("Unsupported or ambiguous Office archive");
   return k;
  }
 }
 private static void check(BooleanSupplier stop)throws InterruptedIOException{if(stop.getAsBoolean())throw new InterruptedIOException("Cancelled");}
 private static String utf8(byte[] bytes)throws IOException{
  try{String s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();return s.startsWith("\ufeff")?s.substring(1):s;}
  catch(CharacterCodingException e){throw new IOException("Only UTF-8 text/XML is supported",e);}
 }
 private static byte[] bounded(InputStream in,int limit,BooleanSupplier stop)throws IOException{
  ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
  while((n=in.read(b))!=-1){check(stop);if(n>limit-out.size())throw new IOException("Text/XML extraction limit exceeded");out.write(b,0,n);}
  return out.toByteArray();
 }
 private static void append(StringBuilder b,String s)throws SAXException{if(s.length()>MAX_CHARS-b.length())throw new SAXException("Office text exceeds extraction budget");b.append(s);}
 private static void parse(ZipFile z,ZipEntry entry,DefaultHandler handler,long[] total,BooleanSupplier stop)throws Exception{
  check(stop);if(entry.getSize()>MAX_XML)throw new IOException("Office XML part too large");
  byte[] bytes;try(InputStream in=z.getInputStream(entry)){bytes=bounded(in,MAX_XML,stop);}
  total[0]+=bytes.length;if(total[0]>MAX_XML_TOTAL)throw new IOException("Office XML total exceeds budget");
  String xml=utf8(bytes);
  // Parsing a UTF-8 character stream with declarations prohibited prevents DTD/entity expansion,
  // including on Android parsers that do not implement the optional disallow-doctype feature.
  if(xml.contains("<!DOCTYPE")||xml.contains("<!ENTITY")||xml.indexOf('\0')>=0)throw new IOException("DTD/entity declarations are not supported");
  SAXParserFactory factory=SAXParserFactory.newInstance();factory.setNamespaceAware(true);
  XMLReader reader=factory.newSAXParser().getXMLReader();
  reader.setEntityResolver((publicId,systemId)->{throw new SAXException("External entity forbidden");});
  reader.setContentHandler(handler);reader.setErrorHandler(handler);
  reader.parse(new InputSource(new StringReader(xml)));check(stop);
 }
 private static List<ZipEntry> parts(ZipFile z,String regex)throws IOException{
  List<ZipEntry> result=new ArrayList<>();Set<String> names=new HashSet<>();
  Enumeration<? extends ZipEntry> entries=z.entries();int n=0;
  while(entries.hasMoreElements()){
   ZipEntry e=entries.nextElement();if(++n>MAX_ENTRIES)throw new IOException("Too many ZIP entries");
   if(!names.add(e.getName()))throw new IOException("Duplicate ZIP entry");
   if(!e.isDirectory()&&e.getName().matches(regex))result.add(e);
  }
  result.sort(Comparator.comparingInt(e->partNumber(e.getName())));return result;
 }
 private static int partNumber(String name){String digits=name.replaceAll("^.*?(\\d+)\\.xml$","$1");try{return Integer.parseInt(digits);}catch(NumberFormatException e){return 0;}}
 private static final class TextHandler extends DefaultHandler{
  final StringBuilder out;final String ns;final BooleanSupplier stop;boolean text;
  TextHandler(StringBuilder out,String ns,BooleanSupplier stop){this.out=out;this.ns=ns;this.stop=stop;}
  @Override public void startElement(String uri,String local,String q,Attributes a)throws SAXException{
   if(stop.getAsBoolean())throw new SAXException("Cancelled");
   if(ns.equals(uri)){if("t".equals(local))text=true;else if("tab".equals(local))append(out,"\t");else if("br".equals(local)||"cr".equals(local))append(out,"\n");}
  }
  @Override public void characters(char[] c,int start,int len)throws SAXException{if(text)append(out,new String(c,start,len));}
  @Override public void endElement(String uri,String local,String q)throws SAXException{
   if(!ns.equals(uri))return;if("t".equals(local))text=false;else if("p".equals(local))append(out,"\n");else if("tc".equals(local))append(out,"\t");else if("tr".equals(local))append(out,"\n");
  }
 }
 private static final class Shared extends DefaultHandler{
  final List<String> strings=new ArrayList<>();StringBuilder current;boolean text;int sum;final BooleanSupplier stop;
  Shared(BooleanSupplier stop){this.stop=stop;}
  @Override public void startElement(String uri,String local,String q,Attributes a)throws SAXException{
   if(stop.getAsBoolean())throw new SAXException("Cancelled");if(!S.equals(uri))return;
   if("si".equals(local))current=new StringBuilder();if("t".equals(local)&&current!=null)text=true;
  }
  @Override public void characters(char[] c,int start,int len)throws SAXException{if(text&&current!=null)append(current,new String(c,start,len));}
  @Override public void endElement(String uri,String local,String q)throws SAXException{
   if(!S.equals(uri))return;if("t".equals(local))text=false;
   if("si".equals(local)&&current!=null){sum+=current.length();if(sum>MAX_CHARS||strings.size()>=100000)throw new SAXException("Shared strings budget exceeded");strings.add(current.toString());current=null;}
  }
 }
 private static final class Sheet extends DefaultHandler{
  final StringBuilder out;final List<String> strings;final BooleanSupplier stop;
  String type="",ref="";StringBuilder value;boolean reading,formula;
  Sheet(StringBuilder out,List<String> strings,BooleanSupplier stop){this.out=out;this.strings=strings;this.stop=stop;}
  @Override public void startElement(String uri,String local,String q,Attributes a)throws SAXException{
   if(stop.getAsBoolean())throw new SAXException("Cancelled");if(!S.equals(uri))return;
   if("c".equals(local)){type=Objects.toString(a.getValue("t"),"");ref=Objects.toString(a.getValue("r"),"");value=new StringBuilder();formula=false;}
   if(value!=null&&("v".equals(local)||("inlineStr".equals(type)&&"t".equals(local))))reading=true;
   if("f".equals(local))formula=true;
  }
  @Override public void characters(char[] c,int start,int len)throws SAXException{if(reading&&value!=null)append(value,new String(c,start,len));}
  @Override public void endElement(String uri,String local,String q)throws SAXException{
   if(!S.equals(uri))return;if("v".equals(local)||"t".equals(local))reading=false;
   if("c".equals(local)&&value!=null){
    String v=value.toString();
    if("s".equals(type)){try{v=strings.get(Integer.parseInt(v));}catch(RuntimeException e){throw new SAXException("Invalid shared string index");}}
    if("b".equals(type))v="1".equals(v)?"TRUE":"0".equals(v)?"FALSE":v;
    if(!v.isEmpty()||formula){append(out,ref+": "+v+(formula?" [cached formula value; not recalculated]":"")+"\t");}value=null;
   }
   if("row".equals(local))append(out,"\n");
  }
 }
 public static String read(File f,Kind kind,BooleanSupplier stop)throws Exception{
  check(stop);
  if(kind==Kind.TXT||kind==Kind.CSV){
   String s;try(InputStream in=new FileInputStream(f)){s=utf8(bounded(in,MAX_CHARS*4,stop));}
   if(s.length()>MAX_CHARS)throw new IOException("Text exceeds extraction budget");
   if(s.indexOf('\0')>=0)throw new IOException("Binary data is not supported as text");return s;
  }
  if(detectZip(f)!=kind)throw new IOException("Office type changed");
  StringBuilder out=new StringBuilder();long[] total={0};
  try(ZipFile z=new ZipFile(f)){
   if(kind==Kind.DOCX){
    // Main document only; separate headers/footers appended with labels.
    List<ZipEntry> all=parts(z,"word/(document|header[0-9]+|footer[0-9]+)\\.xml");
    ZipEntry main=z.getEntry("word/document.xml");parse(z,main,new TextHandler(out,W,stop),total,stop);
    for(ZipEntry e:all)if(!e.getName().equals(main.getName())){append(out,"\n["+e.getName()+"]\n");parse(z,e,new TextHandler(out,W,stop),total,stop);}
   }else if(kind==Kind.PPTX){
    for(ZipEntry e:parts(z,"ppt/slides/slide[0-9]+\\.xml")){append(out,"\n["+e.getName()+"]\n");parse(z,e,new TextHandler(out,A,stop),total,stop);}
   }else{
    Shared shared=new Shared(stop);ZipEntry ss=z.getEntry("xl/sharedStrings.xml");if(ss!=null)parse(z,ss,shared,total,stop);
    for(ZipEntry e:parts(z,"xl/worksheets/sheet[0-9]+\\.xml")){append(out,"\n["+e.getName()+"]\n");parse(z,e,new Sheet(out,shared.strings,stop),total,stop);}
   }
  }
  check(stop);return out.toString();
 }
}
