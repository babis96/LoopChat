package gr.loopchat.app;
import org.json.*;
import java.util.*;

/** Strict format validation of a user-pasted report, never proof of execution. */
final class QuickWorkReport {
 private QuickWorkReport(){}
 static JSONObject parse(String mission,String raw) throws JSONException {
  if(mission==null||!mission.matches("[A-Za-z0-9_-]{1,48}")||raw==null||raw.length()>16000)throw new JSONException("Μη έγκυρο ID ή μέγεθος αναφοράς");
  JSONTokener tok=new JSONTokener(raw);Object value=tok.nextValue();
  if(!(value instanceof JSONObject)||tok.nextClean()!=0)throw new JSONException("Απαιτείται ένα JSON αντικείμενο");
  JSONObject x=(JSONObject)value;
  Set<String> keys=new HashSet<>();Iterator<String> it=x.keys();while(it.hasNext())keys.add(it.next());
  if(!keys.equals(new HashSet<>(Arrays.asList("version","mission","revision","status","summary","artifacts","next"))))throw new JSONException("Μη έγκυρα πεδία");
  if(!(x.get("version") instanceof Integer)||x.getInt("version")!=1||!(x.get("revision") instanceof Integer)||x.getInt("revision")!=0||!mission.equals(x.get("mission")))throw new JSONException("Η αναφορά αφορά διαφορετική εργασία ή έκδοση");
  String status=str(x.get("status"),32,false),summary=str(x.get("summary"),2000,false),next=str(x.get("next"),2000,true);
  if(!Arrays.asList("REPORTED","PARTIAL","BLOCKED","UNKNOWN").contains(status))throw new JSONException("Μη έγκυρη κατάσταση");
  Object values=x.get("artifacts");if(!(values instanceof JSONArray))throw new JSONException("Απαιτείται πίνακας παραδοτέων");
  JSONArray arr=(JSONArray)values;if(arr.length()>10||("REPORTED".equals(status)&&arr.length()==0)||(!"REPORTED".equals(status)&&next.trim().isEmpty()))throw new JSONException("Ελλιπής αναφορά");
  Set<String> refs=new HashSet<>();for(int i=0;i<arr.length();i++)if(!refs.add(str(arr.get(i),1000,false).trim()))throw new JSONException("Διπλό παραδοτέο");
  x.put("trust","UNVERIFIED_REPORT");x.put("automaticallyAccepted",false);x.put("automaticReplay",false);return x;
 }
 private static String str(Object x,int max,boolean empty)throws JSONException {
  if(!(x instanceof String)||((String)x).length()>max||(!empty&&((String)x).trim().isEmpty()))throw new JSONException("Μη έγκυρο κείμενο");return (String)x;
 }
}
