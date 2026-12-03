package gr.loopchat.app;
import org.json.*;

/** A bounded, archival projection. Never imports permissions, execution state, or accepted criteria. */
final class LegacyMissionContext {
 static final int MAX_ARCHIVE=64000;
 private static String text(JSONObject j,String field)throws JSONException{
  if(!j.has(field))return "";
  Object value=j.get(field);
  if(!(value instanceof String)||((String)value).length()>16000)throw new IllegalArgumentException("Invalid legacy text: "+field);
  return (String)value;
 }
 static JSONObject capture(String name,String raw)throws JSONException{
  if(name==null||name.trim().isEmpty()||name.length()>100||raw==null)throw new IllegalArgumentException("Missing legacy record");
  MissionModel.boundJson(raw,256000);
  JSONObject source=new JSONObject(raw),out=new JSONObject().put("source",name).put("trust","USER_NOTES_UNVERIFIED");
  for(String field:new String[]{"mode","mission","constraints","checkpoint","next"})out.put(field,text(source,field));
  if(source.has("done")||source.has("total")){
   int done=MissionModel.integer(source,"done"),total=MissionModel.integer(source,"total");
   if(done<0||total<done)throw new IllegalArgumentException("Invalid legacy milestones");
   out.put("done",done).put("total",total);
  }
  JSONArray history=source.optJSONArray("history"),notes=new JSONArray();
  if(source.has("history")&&history==null)throw new IllegalArgumentException("Invalid legacy history");
  if(history!=null){
   if(history.length()>10)throw new IllegalArgumentException("Too much legacy history");
   for(int i=0;i<history.length();i++){
    JSONObject h=history.getJSONObject(i),n=new JSONObject().put("checkpoint",text(h,"checkpoint"));
    if(h.has("time")){Object value=h.get("time");if(!(value instanceof Number))throw new IllegalArgumentException("Invalid timestamp");n.put("time",value);}
    notes.put(n);
   }
  }
  out.put("history",notes);
  MissionModel.boundJson(out.toString(),MAX_ARCHIVE);
  return out;
 }
 static String preview(JSONObject snapshot){
  return "Πηγή: "+snapshot.optString("source")+"\nCheckpoint: "+LegacyLocalArchive.bounded(snapshot.optString("checkpoint"))+"\nΕπόμενη εργασία: "+LegacyLocalArchive.bounded(snapshot.optString("next"))+"\nΠαλαιότερα checkpoints: "+snapshot.optJSONArray("history").length()+"\nΑποθηκεύονται ως ιστορικά στοιχεία, όχι ως νέες εγκρίσεις.";
 }
}
