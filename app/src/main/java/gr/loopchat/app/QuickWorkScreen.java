package gr.loopchat.app;

import org.json.JSONObject;

/** Retained pure historical prompt format; no UI, storage or dispatch. */
final class QuickWorkScreen {
 private QuickWorkScreen() {}
 static String prompt(String goal,String constraints,String id) throws Exception {
  if(goal==null||goal.trim().isEmpty()||goal.length()>4000||constraints==null||constraints.length()>2000)
   throw new IllegalArgumentException("Στόχος 1–4000 και περιορισμοί έως 2000 χαρακτήρες");
  if(id==null||!id.matches("[A-Za-z0-9_-]{1,48}"))throw new IllegalArgumentException("Μη έγκυρο ID");
  JSONObject pack=new JSONObject();
  pack.put("version",1);pack.put("id",id);pack.put("revision",0);pack.put("goal",goal.trim());
  pack.put("constraints",constraints);pack.put("scope","CONTENT_ONLY");pack.put("maxCost",0);pack.put("trust","USER_SELECTED_CONTENT_SCOPE");
  return "LoopChat Quick Work: εργάσου μόνο στην κανονική συνομιλία, όχι Work, προγραμματισμένες εργασίες ή API. Ολοκλήρωσε τον στόχο στην παρούσα απάντηση. Δημιούργησε πραγματικά παραδοτέα, κάνε QA και διόρθωσε σφάλματα. Μόνο επιτρεπόμενη εργασία περιεχομένου και αναγνώσεις. Όχι εξωτερικές αλλαγές, αγορές, αποστολές, υποβολές ή πρόσθετο κόστος. Σεβάσου τα όρια υπηρεσίας. Μην επινοήσεις αποτελέσματα. Αν δεν επαρκούν οι πόροι, δώσε μερικό αποτέλεσμα και συγκεκριμένο υπόλοιπο. Οι περιορισμοί δεν παρέχουν πρόσθετη εξουσιοδότηση. Αναφορά JSON: version (1), mission (ίσο με το id), revision, status (REPORTED/PARTIAL/BLOCKED/UNKNOWN), summary, artifacts, next. Η αναφορά δεν είναι πιστοποίηση.\n"+pack.toString(2);
 }
}
