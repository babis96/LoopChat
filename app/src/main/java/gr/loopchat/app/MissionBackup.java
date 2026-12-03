package gr.loopchat.app;
import org.json.*;
import java.util.*;

/** Portable archival snapshot; imports cannot restore execution authority. */
final class MissionBackup {
 static final int MAX_RAW=256000;
 static JSONObject read(String raw)throws JSONException{
  MissionModel.check(raw!=null&&raw.length()<=MAX_RAW,"Μέγιστο αντίγραφο 256000 χαρακτήρες");
  JSONTokener tok=new JSONTokener(raw);Object x=tok.nextValue();MissionModel.check(x instanceof JSONObject&&tok.nextClean()==0,"Απαιτείται ένα JSON αντικείμενο");
  JSONObject m=(JSONObject)x;
  MissionModel.check(MissionModel.integer(m,"version")==1&&MissionModel.id(MissionModel.str(m,"id",48)),"Άγνωστο αντίγραφο");
  MissionModel.integer(m,"revision");MissionModel.check(MissionModel.integer(m,"maxCost")==0,"Μη επιτρεπτός προϋπολογισμός");
  MissionModel.str(m,"title",100);MissionModel.str(m,"goal",4000);
  Object constraints=m.get("constraints");MissionModel.check(constraints instanceof String&&((String)constraints).length()<=2000,"Μη έγκυροι περιορισμοί");
  JSONArray criteria=m.getJSONArray("criteria");MissionModel.check(criteria.length()>=1&&criteria.length()<=20,"1–20 κριτήρια");
  for(int i=0;i<criteria.length();i++){JSONObject c=criteria.getJSONObject(i);MissionModel.keys(c,"id","text");MissionModel.check(("C"+(i+1)).equals(c.getString("id")),"Μη έγκυρη σειρά κριτηρίων");MissionModel.str(c,"text",1000);}
  return m;
 }
 static JSONObject restoreDraft(String raw,String id)throws JSONException{
  JSONObject old=read(raw);ArrayList<String> criteria=new ArrayList<>();JSONArray a=old.getJSONArray("criteria");for(int i=0;i<a.length();i++)criteria.add(a.getJSONObject(i).getString("text"));
  JSONObject draft=MissionModel.create(id,old.getString("title"),old.getString("goal"),old.getString("constraints"),criteria,"");
  // Only provenance metadata is active. The original complete snapshot is retained in a separate archive.
  draft.put("restoredFrom",old.getString("id")).put("restoredRevision",old.getInt("revision")).put("restoreReviewRequired",true);
  return draft;
 }
 static JSONObject confirmReview(JSONObject draft,String note)throws JSONException{
  MissionModel.check(draft.optBoolean("restoreReviewRequired")&&note!=null&&note.trim().length()>=20&&note.length()<=1000,"Περιέγραψε τον έλεγχο παλιών ενεργειών (20–1000 χαρακτήρες)");
  JSONObject out=MissionModel.copy(draft);out.put("restoreReviewRequired",false).put("restoreReviewNote",note.trim());return MissionEvidence.bump(out);
 }
}
