package sbr.recruitlens.v09;
import java.util.*;
/** Transport-neutral MCP-shaped data; no networking, authentication or external results. */
public final class McpDraft {
 private McpDraft(){}
 private static Map<String,Object> map(Object... kv){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<kv.length;i+=2)m.put((String)kv[i],kv[i+1]);return Collections.unmodifiableMap(m);}
 public static String name(PluginGateway.Tool tool){switch(tool){case DOCUMENT_STATUS:return "document_status";case READ_EVIDENCE:return "read_evidence";default:throw new IllegalArgumentException();}}
 public static Map<String,Object> list(PluginGateway gateway,String trustedPlugin,String selectedDocument){
  List<Map<String,Object>> tools=new ArrayList<>();for(PluginGateway.Tool t:gateway.available(trustedPlugin,selectedDocument))tools.add(map("name",name(t),"description",t==PluginGateway.Tool.DOCUMENT_STATUS?"Preview local document status":"Preview local evidence for human review","inputSchema",map("type","object","properties",map("document_id",map("type","string","pattern","^[A-Za-z0-9_-]{1,80}$")),"required",Collections.singletonList("document_id"),"additionalProperties",false)));
  return map("tools",Collections.unmodifiableList(tools));
 }
 /** Stages an untrusted proposed call; identity and current document come from host, never RPC arguments. */
 public static PluginGateway.Request stage(PluginGateway gateway,String trustedPlugin,String selectedDocument,String name,Map<String,?> args){
  if(args==null||args.size()!=1||!Objects.equals(selectedDocument,args.get("document_id")))throw new SecurityException("Argument scope mismatch");
  for(PluginGateway.Tool t:PluginGateway.Tool.values())if(name(t).equals(name))return gateway.submit(trustedPlugin,t,selectedDocument);
  throw new IllegalArgumentException("Unknown tool");
 }
}
