package gr.loopchat.app;
import java.util.*;
import org.json.*;

/** Functional perspectives for one model, not claims about independent agents. */
final class MissionRoles {
 static final String[] PROFILES={"AUTO","SOFTWARE","RESEARCH","WRITING","ANALYSIS","GENERAL"};
 static boolean valid(String p){return Arrays.asList(PROFILES).contains(p);}
 static String select(String profile,String text){
  if(valid(profile)&&!"AUTO".equals(profile))return profile;
  String s=text==null?"":text.toLowerCase(Locale.ROOT);
  if(matches(s,"android","github","software","code","bug","κώδικ","εφαρμογ","προγραμματισ"))return "SOFTWARE";
  if(matches(s,"dataset","statistics","spreadsheet","στατισ","δεδομέν","υπολογισ"))return "ANALYSIS";
  if(matches(s,"research","sources","literature","έρευν","πηγ","βιβλιογραφ"))return "RESEARCH";
  if(matches(s,"write","essay","article","κείμεν","συγγραφ","άρθρ"))return "WRITING";
  return "GENERAL";
 }
 private static boolean matches(String s,String... tokens){for(String token:tokens)if(s.contains(token))return true;return false;}
 static String guidance(String profile,String stage){
  String role;
  switch(profile){
   case "SOFTWARE":role="Αρχιτέκτονας, μηχανικός υλοποίησης, ελεγκτής παλινδρόμησης.";break;
   case "RESEARCH":role="Ερευνητής, κριτικός πηγών, συνθέτης τεκμηρίων.";break;
   case "WRITING":role="Συγγραφέας, επιμελητής, ελεγκτής απαιτήσεων.";break;
   case "ANALYSIS":role="Αναλυτής, ελεγκτής μεθόδου, ελεγκτής αποτελεσμάτων.";break;
   default:role="Σχεδιαστής, εκτελεστής, αξιολογητής.";break;
  }
  return "Λειτουργικές οπτικές: "+role+("PLAN".equals(stage)?" Πρότεινε, αμφισβήτησε και σύνθεσε ένα ελέγξιμο σχέδιο.":" Εφάρμοσε μόνο όσες οπτικές είναι ουσιαστικές. Δώσε σύντομη σύνοψη αποφάσεων και πραγματικό QA, όχι ιδιωτικό συλλογισμό.");
 }
 static String forTask(JSONObject m,JSONObject t)throws JSONException{String p=m.optString("profile","AUTO");if(valid(p)&&!"AUTO".equals(p))return p;String taskProfile=select("AUTO",t.getString("title"));return "GENERAL".equals(taskProfile)?select("AUTO",m.getString("goal")):taskProfile;}
}
