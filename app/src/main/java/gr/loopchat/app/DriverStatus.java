package gr.loopchat.app;

/** Presentation-neutral notification priority; no content or credentials. */
final class DriverStatus {
 static String message(boolean active,boolean batch,boolean loading,boolean guard,boolean doze,boolean offline,boolean pressure,boolean rendererUnresponsive,int confirmed,int attempts){
  if(!active&&batch)return "Σειρά ΤΒ — μετάβαση έργου χωρίς αποστολή";
  if(loading)return "Ανάκτηση προβολής — χωρίς επανάληψη αποστολής";
  if(guard)return "Αναμονή επιβεβαίωσης μετά την ανάκτηση";
  if(doze)return "Doze — αναμονή διαθέσιμου δικτύου";
  if(offline)return "Χωρίς δίκτυο — αναμονή";
  if(pressure||rendererUnresponsive)return null;
  return "Επιβεβαιωμένες αποστολές: "+confirmed+" / "+attempts;
 }
}
