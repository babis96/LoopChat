package gr.loopchat.app;

/** Pure prompt preparation for a user-operated ordinary chat. Never submits or reads a chat. */
final class NativeChatPrompt {
 enum Marker { CONTINUE, COMPLETE, BLOCKED, UNKNOWN }
 private NativeChatPrompt() {}
 static Marker marker(String line) {
  if(line==null)return Marker.UNKNOWN;
  switch(line.trim()) {
   case "TB_CONTINUE": return Marker.CONTINUE;
   case "TB_COMPLETE": return Marker.COMPLETE;
   case "TB_BLOCKED": return Marker.BLOCKED;
   default: return Marker.UNKNOWN;
  }
 }
 static final String RULES="Εργάσου αποκλειστικά στην παρούσα κανονική συνομιλία ChatGPT. Μην ενεργοποιήσεις Work, προγραμματισμένες εργασίες, πληρωμένο API ή πρόσθετη χρέωση. Σεβάσου τα όρια χρήσης και τις απαιτούμενες εγκρίσεις. Εκτέλεσε όσα επιτρέπουν οι διαθέσιμοι πόροι στην παρούσα απάντηση: σχέδιο, υλοποίηση, QA, διόρθωση και νέα εκτέλεση. Στόχευσε σε τουλάχιστον 5 ουσιαστικούς κύκλους όταν υπάρχει αρκετή εργασία. Μην επινοήσεις αποτελέσματα ή δυνατότητες. Δώσε τον πραγματικό αριθμό κύκλων, τα παραδοτέα, το υπόλοιπο και τον λόγο τερματισμού. Τελευταία γραμμή ακριβώς TB_CONTINUE, TB_COMPLETE ή TB_BLOCKED, ανάλογα με την πραγματική κατάσταση.";
 static String start(String goal,String constraints) {
  if(goal==null||goal.trim().isEmpty()||goal.length()>4000||constraints==null||constraints.length()>2000)throw new IllegalArgumentException("Στόχος 1–4000 και περιορισμοί έως 2000 χαρακτήρες");
  return RULES+"\n\nΣτόχος: "+goal.trim()+"\nΠεριορισμοί: "+constraints.trim();
 }
 static String continuation(String marker) {
  if(marker(marker)!=Marker.CONTINUE)throw new IllegalArgumentException("Απαιτείται επιβεβαιωμένο TB_CONTINUE από εσένα");
  return "Συνέχισε με το τελευταίο εκκρεμές prompt του ΤΒ στην ίδια συνομιλία, χωρίς επανάληψη ήδη ολοκληρωμένης εργασίας.\n\n"+RULES;
 }
}
