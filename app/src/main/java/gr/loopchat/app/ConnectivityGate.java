package gr.loopchat.app;

/** Local observation only; never retries a submission or bypasses service limits. */
final class ConnectivityGate {
 enum Result { READY, WAIT, REVALIDATE, TIMEOUT }
 private long since=-1;
 boolean offline(){return since>=0;}
 void reset(){since=-1;}
 Result observe(boolean connected,long now){return observe(connected,now,false);}
 Result observe(boolean connected,long now,boolean keepWaiting){
  if(!connected){
   if(since<0||now<since)since=now;
   return !keepWaiting&&now-since>=900000L?Result.TIMEOUT:Result.WAIT;
  }
  if(since>=0){since=-1;return Result.REVALIDATE;}
  return Result.READY;
 }
 static String httpReason(int code){
  if(code==401||code==403)return "Απαιτείται έλεγχος σύνδεσης ή άδειας πρόσβασης — παύση";
  if(code==429)return "Όριο αιτημάτων υπηρεσίας — παύση χωρίς επανάληψη";
  return "HTTP "+code+" — παύση (χωρίς αυτόματη επανάληψη)";
 }
}
