package sbr.recruitlens.devicetest;
import java.util.*;
final class SyncSources {
 interface IdParser {String parse(String value)throws Exception;}
 static final class Source {final String id,tab;Source(String id,String tab){this.id=id;this.tab=tab;}}
 static List<Source> parse(String links,String tabs,IdParser parser)throws Exception{
  LinkedHashSet<String> defaults=new LinkedHashSet<>();for(String line:tabs.split("\\r?\\n"))if(!line.trim().isEmpty())defaults.add(line.trim());
  if(defaults.size()>10)throw new IllegalArgumentException();
  Set<String> files=new HashSet<>(),seen=new HashSet<>();List<Source> out=new ArrayList<>();
  for(String line:links.split("\\r?\\n")){if(line.trim().isEmpty())continue;String[] pair=line.split("\\|",2);String id=parser.parse(pair[0].trim());files.add(id);
   Collection<String> names=pair.length==2?Collections.singletonList(pair[1].trim()):defaults;
   if(names.isEmpty())throw new IllegalArgumentException();
   for(String name:names){if(name.isEmpty()||name.length()>100)throw new IllegalArgumentException();if(seen.add(id+"\n"+name))out.add(new Source(id,name));}
  }
  if(out.isEmpty()||out.size()>30||files.size()>10)throw new IllegalArgumentException();return out;
 }
}
