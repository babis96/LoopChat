package gr.loopchat.app;
import org.json.JSONObject;

/** Enforces only operations owned by LoopChat, not the remote model's tool permissions. */
final class ProjectPolicy {
 final boolean auto,manual,handoff,background;
 ProjectPolicy(boolean auto,boolean manual,boolean handoff,boolean background){this.auto=auto;this.manual=manual;this.handoff=handoff;this.background=background;}
 static ProjectPolicy denied(){return new ProjectPolicy(false,false,false,false);}
 static ProjectPolicy read(JSONObject j){
  if(j==null)return denied();
  // Missing legacy keys retain their original defaults. Invalid present values do not.
  for(String key:new String[]{"allowAuto","allowManual","allowHandoff","allowBackground"}){
   if(j.has(key)&&!(j.opt(key) instanceof Boolean))return denied();
  }
  return new ProjectPolicy(j.optBoolean("allowAuto",true),j.optBoolean("allowManual",true),j.optBoolean("allowHandoff",true),j.optBoolean("allowBackground",true));
 }
 String fingerprint(){return (auto?"1":"0")+(manual?"1":"0")+(handoff?"1":"0")+(background?"1":"0");}
 String startBlock(boolean bg){if(!auto)return "Το έργο δεν επιτρέπει αυτόματες υποβολές";if(bg&&!background)return "Το έργο δεν επιτρέπει λειτουργία παρασκηνίου";return "";}
 String sendBlock(boolean isManual){return (isManual?manual:auto)?"":"Η πολιτική έργου δεν επιτρέπει αυτή την υποβολή";}
 boolean rollover(boolean requested){return requested&&handoff&&auto;}
}
