package sbr.recruitlens.v09;

import java.util.*;
import java.util.function.LongSupplier;

/** In-process, trusted UI gateway. Not an HTTP server. Never expose approval methods to plugins. */
public final class PluginGateway {
 public enum Tool { DOCUMENT_STATUS, READ_EVIDENCE }
 public enum State { PENDING, APPROVED, DENIED, EXPIRED, REVOKED, RUNNING, COMPLETED, FAILED }
 public interface Handler { String run(Tool tool, String documentId) throws Exception; }
 public static final class Request {
  public final String id, plugin, document; public final Tool tool; public final long expiresAt;
  private Request(String id,String plugin,Tool tool,String document,long expiresAt){this.id=id;this.plugin=plugin;this.tool=tool;this.document=document;this.expiresAt=expiresAt;}
 }
 public static final class Event {
  public final String requestId; public final State state; public final long elapsedMs;
  private Event(String id, State state,long time){requestId=id;this.state=state;elapsedMs=time;}
 }
 private static final class Grant {
  final Set<Tool> tools; final Set<String> docs; boolean enabled;
  Grant(Set<Tool> t,Set<String> d){tools=Collections.unmodifiableSet(EnumSet.copyOf(t));docs=Collections.unmodifiableSet(new HashSet<>(d));}
 }
 private static final class Entry {final Request request; State state=State.PENDING; Entry(Request r){request=r;}}
 public static final int MAX_REQUESTS=256,MAX_PLUGINS=32,MAX_DOCS=100,MAX_RESULT=12000;
 public static final long TTL_MS=120000;
 private final Map<String,Grant> grants=new HashMap<>();
 private final Map<String,Entry> entries=new LinkedHashMap<>();
 private final List<Event> events=new ArrayList<>();
 private final LongSupplier clock; private final Handler handler;
 public PluginGateway(Handler handler){this(handler,()->System.nanoTime()/1000000L);}
 public PluginGateway(Handler handler,LongSupplier elapsedClock){this.handler=Objects.requireNonNull(handler);clock=Objects.requireNonNull(elapsedClock);}
 private static String id(String value){if(value==null||!value.matches("[A-Za-z0-9_-]{1,80}"))throw new IllegalArgumentException("Invalid opaque ID");return value;}
 /** Trusted UI only. Registration starts disabled. Reconfiguration revokes old approvals. */
 public synchronized void configure(String plugin,Set<Tool> tools,Set<String> documents){
  id(plugin); if(tools==null||tools.isEmpty()||documents==null||documents.isEmpty()||documents.size()>MAX_DOCS)throw new IllegalArgumentException("Invalid grant");
  for(String d:documents)id(d); if(!grants.containsKey(plugin)&&grants.size()>=MAX_PLUGINS)throw new IllegalStateException("Plugin capacity");
  Grant next=new Grant(tools,documents); revoke(plugin);grants.put(plugin,next);
 }
 public synchronized void enable(String plugin,boolean enabled){Grant g=grants.get(id(plugin));if(g==null)throw new SecurityException("Unknown plugin");g.enabled=enabled;if(!enabled)revoke(plugin);}
 private void revoke(String plugin){for(Entry e:entries.values())if(e.request.plugin.equals(plugin)&&(e.state==State.PENDING||e.state==State.APPROVED))transition(e,State.REVOKED);}
 private boolean permitted(String plugin,Tool tool,String doc){Grant g=grants.get(plugin);return g!=null&&g.enabled&&g.tools.contains(tool)&&g.docs.contains(doc);}
 /** Caller supplies plugin identity from trusted host context, not from model output. */
 public synchronized Request submit(String plugin,Tool tool,String document){
  id(plugin);id(document);Objects.requireNonNull(tool);if(!permitted(plugin,tool,document))throw new SecurityException("Permission denied");
  if(entries.size()>=MAX_REQUESTS)throw new IllegalStateException("Session capacity; close session before creating another");
  Request r=new Request(UUID.randomUUID().toString(),plugin,tool,document,Math.addExact(clock.getAsLong(),TTL_MS));
  Entry e=new Entry(r);entries.put(r.id,e);transition(e,State.PENDING);return r;
 }
 private Entry entry(String requestId){Entry e=entries.get(id(requestId));if(e==null)throw new SecurityException("Unknown request");return e;}
 private void transition(Entry e,State s){e.state=s;events.add(new Event(e.request.id,s,clock.getAsLong()));}
 private void refresh(Entry e){if(e.state==State.PENDING||e.state==State.APPROVED){if(clock.getAsLong()>=e.request.expiresAt)transition(e,State.EXPIRED);else if(!permitted(e.request.plugin,e.request.tool,e.request.document))transition(e,State.REVOKED);}}
 public synchronized State state(String requestId){Entry e=entry(requestId);refresh(e);return e.state;}
 /** Trusted UI only. Approval binds exact immutable request; cannot change tool or document. */
 public synchronized void approve(String requestId,boolean approve){Entry e=entry(requestId);refresh(e);if(e.state!=State.PENDING)throw new IllegalStateException("Not pending");transition(e,approve?State.APPROVED:State.DENIED);}
 /** Trusted UI only. Result is for local display only; do not return directly to external transport. */
 public synchronized String executeLocal(String requestId){
  Entry e=entry(requestId);refresh(e);if(e.state!=State.APPROVED)throw new SecurityException("Not approved");transition(e,State.RUNNING);
  try{String result=handler.run(e.request.tool,e.request.document);if(result==null||result.length()>MAX_RESULT)throw new IllegalArgumentException("Invalid result");transition(e,State.COMPLETED);return result;}
  catch(Exception ex){transition(e,State.FAILED);throw new IllegalStateException("Local tool failed; no automatic retry");}
 }
 public synchronized List<Event> audit(){return Collections.unmodifiableList(new ArrayList<>(events));}
 public synchronized List<Tool> available(String plugin,String doc){id(plugin);id(doc);List<Tool> out=new ArrayList<>();for(Tool t:Tool.values())if(permitted(plugin,t,doc))out.add(t);return Collections.unmodifiableList(out);}
}
