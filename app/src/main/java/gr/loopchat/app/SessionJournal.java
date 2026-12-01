package gr.loopchat.app;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.UUID;

/** Local, bounded journal. Never stores reply text, credentials or cookies. */
final class SessionJournal {
 private final SharedPreferences prefs;
 private static final String KEY="session_v1";
 private static final int MAX_EVENTS=150;
 SessionJournal(Context context){prefs=context.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE);}
 static void put(JSONObject o,String k,Object v){try{o.put(k,v);}catch(JSONException e){throw new IllegalStateException(e);}}
 JSONObject load(){try{return new JSONObject(prefs.getString(KEY,"{}"));}catch(Exception e){return new JSONObject();}}
 boolean save(String id,String route,JSONObject state,int rollovers,int phase,String event,boolean active){
  try{
   JSONObject previous=load();
   JSONArray events=previous.optJSONArray("events");
   if(events==null||!id.equals(previous.optString("id")))events=new JSONArray();
   JSONObject last=events.optJSONObject(events.length()-1);
   if(last==null||!event.equals(last.optString("event"))||last.optInt("count")!=state.optInt("count")||last.optInt("confirmed")!=state.optInt("confirmed")||last.optInt("phase")!=phase){
    JSONObject e=new JSONObject();put(e,"time",System.currentTimeMillis());put(e,"event",event);put(e,"count",state.optInt("count"));put(e,"confirmed",state.optInt("confirmed"));put(e,"phase",phase);events.put(e);
   }
   JSONArray bounded=new JSONArray();for(int i=Math.max(0,events.length()-MAX_EVENTS);i<events.length();i++)bounded.put(events.get(i));
   JSONObject snapshot=new JSONObject();put(snapshot,"schema",1);put(snapshot,"id",id);put(snapshot,"route",route);put(snapshot,"state",new JSONObject(state.toString()));put(snapshot,"rollovers",rollovers);put(snapshot,"phase",phase);put(snapshot,"active",active);put(snapshot,"events",bounded);put(snapshot,"updated",System.currentTimeMillis());
   return prefs.edit().putString(KEY,snapshot.toString()).commit();
  }catch(Exception e){return false;}
 }
 static String newId(){return UUID.randomUUID().toString();}
 static boolean recoverable(JSONObject snapshot,String route){
  return snapshot.optInt("schema")==1&&route!=null&&route.equals(snapshot.optString("route"))&&snapshot.optJSONObject("state")!=null&&snapshot.optInt("phase")==0&&!snapshot.optString("id").isEmpty();
 }
 static boolean ambiguous(JSONObject snapshot){
  JSONObject s=snapshot.optJSONObject("state");
  return snapshot.optInt("phase")!=0||(s!=null&&s.optBoolean("pending"));
 }
 String history(){
  JSONObject s=load();JSONArray events=s.optJSONArray("events");if(events==null||events.length()==0)return "Δεν υπάρχει αποθηκευμένη συνεδρία.";
  StringBuilder out=new StringBuilder("Συνεδρία "+s.optString("id")+"\n");
  java.text.DateFormat fmt=java.text.DateFormat.getDateTimeInstance();
  for(int i=events.length()-1;i>=0;i--){JSONObject e=events.optJSONObject(i);if(e==null)continue;out.append(fmt.format(new java.util.Date(e.optLong("time")))).append(" · ").append(e.optString("event")).append(" · ").append(e.optInt("confirmed")).append("/").append(e.optInt("count")).append("\n");}
  return out.toString();
 }
}
