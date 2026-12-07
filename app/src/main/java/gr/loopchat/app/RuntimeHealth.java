package gr.loopchat.app;
import org.json.JSONObject;

/** Bounded, local session metrics. No text, URLs, credentials or execution authority. */
final class RuntimeHealth {
 enum Event { DRIVER_GAP, NETWORK_WAIT, NETWORK_RESTORED, MEMORY_PRESSURE, READ_RETRY, RECOVERY, RENDERER_LOSS, DRIVER_EXCEPTION }
 static final String KEY="runtimeHealth";
 static void record(JSONObject state,Event event){
  JSONObject h=state.optJSONObject(KEY);
  if(h==null){h=new JSONObject();SessionJournal.put(state,KEY,h);}
  int old=Math.max(0,h.optInt(event.name()));
  SessionJournal.put(h,event.name(),old==Integer.MAX_VALUE?old:old+1);
 }
 static int count(JSONObject state,Event event){
  JSONObject h=state.optJSONObject(KEY);return h==null?0:Math.max(0,h.optInt(event.name()));
 }
 static void carry(JSONObject from,JSONObject to){
  for(Event e:Event.values()){
   int n=Math.max(count(from,e),count(to,e));if(n==0)continue;
   JSONObject h=to.optJSONObject(KEY);
   if(h==null){h=new JSONObject();SessionJournal.put(to,KEY,h);}
   SessionJournal.put(h,e.name(),n);
  }
 }
 static String signature(JSONObject s){StringBuilder b=new StringBuilder();for(Event e:Event.values())b.append(count(s,e)).append(':');return b.toString();}
 static String summary(JSONObject s){
  return "Κενά παρακολούθησης: "+count(s,Event.DRIVER_GAP)
   +"\nΑναμονές δικτύου: "+count(s,Event.NETWORK_WAIT)
   +"\nΕπανασυνδέσεις: "+count(s,Event.NETWORK_RESTORED)
   +"\nΠεριστατικά RAM: "+count(s,Event.MEMORY_PRESSURE)
   +"\nΕπανέλεγχοι: "+count(s,Event.READ_RETRY)
   +"\nΑνακτήσεις: "+count(s,Event.RECOVERY)
   +"\nΤερματισμοί renderer: "+count(s,Event.RENDERER_LOSS);
 }
}
