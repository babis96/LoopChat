package gr.loopchat.app;
import android.os.SystemClock;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.json.JSONException;

/** Production submission controller. Owns fill/click/receipt sequencing; UI is only a port.
 * Journal intent precedes each mutation; browser identity and epoch fence delayed work.
 */
final class CoreSendController {
 interface Port {
  boolean busyElsewhere();boolean foreground();boolean canRun();boolean active();boolean conversation();boolean evaluating();boolean pendingProject();boolean projectRouteAllowed();
  boolean resourceGate();boolean queueBound();boolean networkAvailable();boolean rollbackUnsubmitted(String event);boolean batchActive();boolean batchInitial();boolean dynamic();boolean backgroundAllowed();
  int epoch();long deadline();Object browserIdentity();String route();String initialTask();String activeCommand();String dynamicCommand(String next);ProjectPolicy manualPolicy();ProjectPolicy policy();
  void move(RuntimeState.Phase phase);void sending(boolean manual);void status(String message);void matches(int matches);void clearInitialTask();void resetFollow();void hideSubmittedKeyboard();void stop(String reason);
  boolean persist(String event,boolean running,boolean force);boolean requireJournal(String event);
  void eval(String script,android.webkit.ValueCallback<String> callback);void post(Runnable work,long delay);
 }
 final LoopCoreSession core;final Port port;int beforeMatches;
 CoreSendController(LoopCoreSession core,Port port){this.core=core;this.port=port;}
 static void put(JSONObject state,String key,Object value){CoreJournalWriter.put(state,key,value);}
 static JSONObject parse(String raw)throws Exception{Object o=new JSONTokener(raw).nextValue();if(o instanceof String)return new JSONObject((String)o);if(o instanceof JSONObject)return (JSONObject)o;throw new JSONException("No result");}
 void markNotSubmitted(String reason){if(port.active()){put(core.state,"pending",false);put(core.state,"waitingNew",false);put(core.state,"operationStage","NOT_SUBMITTED");port.persist(reason,true,true);}}
 String initialGuard(){
  JSONObject g=new JSONObject();put(g,"route",core.sessionRoute);put(g,"documentStamp",core.state.optString("sentDocument"));put(g,"user",core.state.optString("sentUser"));return g.toString();
 }
 void performSend(boolean manual,String expected){performSend(manual,expected,"");}
 void performSend(boolean manual,String expected,String nextPrompt){
  if(port.busyElsewhere()){port.status("Υπάρχει άλλη ενεργή συνεδρία — καμία νέα αποστολή");return;}
  if((manual?(!port.foreground()||port.active()):(!port.canRun()||!port.active()))||!port.conversation()||port.evaluating())return;if(manual&&(port.pendingProject()||!port.projectRouteAllowed()))return;String denied=(manual?port.manualPolicy():port.policy()).sendBlock(manual);if(!denied.isEmpty()){port.stop(denied);return;}if(!port.resourceGate())return;if(!manual&&core.state.has("queueId")&&!port.queueBound()){markNotSubmitted("QUEUE_BINDING_CHANGED");port.stop("Η σύνδεση εργασίας άλλαξε — καμία αποστολή");return;}if(!port.networkAvailable()){if(!manual&&port.rollbackUnsubmitted("NETWORK_BEFORE_FILL"))return;port.stop("Χωρίς σύνδεση — δεν έγινε αποστολή");return;}
  port.move(manual?RuntimeState.Phase.MANUAL_FILL:RuntimeState.Phase.AUTO_FILL);port.sending(manual);
  final int token=port.epoch();final Object sendHost=port.browserIdentity();final String text;final boolean dynamic=!manual&&port.dynamic();final boolean initial=dynamic&&core.state.optBoolean("queueInitialSubmission");if(initial&&(!port.batchActive()||!port.batchInitial()||port.initialTask().isEmpty()||!SessionJournal.digest(port.initialTask()).equals(core.state.optString("queueDigest")))){markNotSubmitted("INITIAL_AUTHORIZATION_LOST");port.stop("Η αρχική έγκριση χάθηκε");return;}if(dynamic&&!initial&&(nextPrompt.trim().isEmpty()||nextPrompt.length()>8000)){markNotSubmitted("DYNAMIC_PROMPT_INVALID");port.stop("Λείπει έγκυρο επόμενο prompt");return;}try{text=initial?port.initialTask():dynamic?port.dynamicCommand(nextPrompt):port.activeCommand();}catch(Exception e){port.stop("Το πλαίσιο έργου είναι υπερβολικά μεγάλο");return;}final String route=port.route();
  if(text.isEmpty()){port.stop("Κενή εντολή");return;}
  final String args=JSONObject.quote(text)+","+JSONObject.quote(expected)+","+manual+","+(!manual&&port.backgroundAllowed())+",false,"+JSONObject.quote(manual?"":core.state.optString("sentRevision"))+","+JSONObject.quote(dynamic&&!initial?nextPrompt:"")+","+(initial?initialGuard(): "null");
  if(!manual){core.receiptCommand=text;put(core.state,"operationStage","PREPARED");if(dynamic)put(core.state,"sentPromptDigest",SessionJournal.digest(text));else core.state.remove("sentPromptDigest");if(!port.requireJournal("SUBMISSION_INTENT"))return;}
  port.status(dynamic?"Εισαγωγή επόμενου δυναμικού prompt…":"Εισαγωγή εντολής…");
  port.eval("return JSON.stringify(fillAndSend("+args+"));",raw->{if(sendHost!=port.browserIdentity()||!validSend(token,route)||core.runtime.phase()!=(manual?RuntimeState.Phase.MANUAL_FILL:RuntimeState.Phase.AUTO_FILL))return;try{
   JSONObject r=parse(raw);if(!r.optBoolean("ok")){if(!manual&&r.optBoolean("noMutation")&&r.optBoolean("recheck")&&port.rollbackUnsubmitted("FILL_RECHECK"))return;if(!manual)markNotSubmitted("FILL_REJECTED");port.stop("Αποτυχία: "+r.optString("why"));return;}
   beforeMatches=r.optInt("commandMatches");port.matches(beforeMatches);if(dynamic){put(core.state,"sentMatches",beforeMatches);put(core.state,"sentUser",r.optString("user"));if(!port.requireJournal("DYNAMIC_FILL_VERIFIED"))return;}port.status("Το κείμενο εισήχθη — αναμονή κουμπιού αποστολής");
   port.post(()->{if(sendHost==port.browserIdentity())attemptClick(token,route,args,manual,r.optString("user"),r.optString("turn"),SystemClock.elapsedRealtime()+60000);},350);
  }catch(Exception e){if(!manual)markNotSubmitted("FILL_RESULT_UNKNOWN");port.stop("Αποτυχία εισαγωγής");}});
 }
 boolean validSend(int token,String route){return port.browserIdentity()!=null&&token==port.epoch()&&port.evaluating()&&port.canRun()&&port.conversation()&&route.equals(port.route());}
 void attemptClick(int token,String route,String args,boolean manual,String beforeUser,String beforeTurn,long deadline){
  if(!validSend(token,route))return;
  if(!manual&&port.deadline()>0&&SystemClock.elapsedRealtime()>=port.deadline()){markNotSubmitted("SCHEDULED_PAUSE_BEFORE_CLICK");port.stop("Προγραμματισμένη παύση — δεν έγινε νέα αποστολή");return;}
  if(!manual&&SystemClock.elapsedRealtime()>=deadline){markNotSubmitted("CLICK_WAIT_EXPIRED");port.stop("Το πεδίο αποστολής δεν επανήλθε — το προσχέδιο διατηρήθηκε");return;}if(!manual&&core.state.has("queueId")&&!port.queueBound()){markNotSubmitted("QUEUE_BINDING_BEFORE_CLICK");port.stop("Η δέσμευση εργασίας άλλαξε — καμία αποστολή");return;}String denied=(manual?port.manualPolicy():port.policy()).sendBlock(manual);if(!denied.isEmpty()){if(!manual)markNotSubmitted("POLICY_BEFORE_CLICK");port.stop(denied);return;}if(!port.resourceGate())return;if(!port.networkAvailable()){if(!manual&&SystemClock.elapsedRealtime()<deadline){final Object waitingHost=port.browserIdentity();port.status("Αναμονή δικτύου — η εντολή δεν αποστέλλεται");port.post(()->{if(waitingHost==port.browserIdentity())attemptClick(token,route,args,manual,beforeUser,beforeTurn,deadline);},5000);return;}if(!manual)markNotSubmitted("NETWORK_BEFORE_CLICK");port.stop("Χάθηκε η σύνδεση πριν την αποστολή — έλεγξε το προσχέδιο");return;}
  if(manual?core.runtime.phase()!=RuntimeState.Phase.MANUAL_FILL&&core.runtime.phase()!=RuntimeState.Phase.MANUAL_CLICK:core.runtime.phase()!=RuntimeState.Phase.AUTO_FILL&&core.runtime.phase()!=RuntimeState.Phase.AUTO_CLICK)return;
  final Object clickHost=port.browserIdentity();port.move(manual?RuntimeState.Phase.MANUAL_CLICK:RuntimeState.Phase.AUTO_CLICK);
  if(!manual){put(core.state,"operationStage","CLICK_REQUESTED");if(!port.requireJournal("CLICK_INTENT"))return;}
  port.eval("return JSON.stringify(clickFilled("+args+"));",raw->{if(clickHost!=port.browserIdentity()||!validSend(token,route)||core.runtime.phase()!=(manual?RuntimeState.Phase.MANUAL_CLICK:RuntimeState.Phase.AUTO_CLICK))return;try{
   JSONObject r=parse(raw);
   if(!r.optBoolean("ok")){
    if(r.optBoolean("retry")&&SystemClock.elapsedRealtime()<deadline){
     port.post(()->{if(clickHost==port.browserIdentity())attemptClick(token,route,args,manual,beforeUser,beforeTurn,deadline);},400);return;
    }
    if(!manual)markNotSubmitted("CLICK_REJECTED");port.stop("Δεν στάλθηκε: "+r.optString("why")+" — πάτησε Διαγνωστικά");return;
   }
   port.hideSubmittedKeyboard();port.resetFollow();port.status("Το κουμπί πατήθηκε — αναμονή επιβεβαίωσης");
   if(manual){port.move(RuntimeState.Phase.MANUAL_ACK);port.post(()->verifyManual(token,route,beforeUser,beforeTurn,JSONObject.quote(port.activeCommand()),beforeMatches,SystemClock.elapsedRealtime()+900000),700);}
   else {port.clearInitialTask();port.move(RuntimeState.Phase.MONITOR);put(core.state,"sentAt",SystemClock.elapsedRealtime());put(core.state,"operationStage","CLICK_OBSERVED");port.requireJournal("CLICK_OBSERVED");}
  }catch(Exception e){if(!manual&&core.runtime.phase()==RuntimeState.Phase.AUTO_CLICK){port.move(RuntimeState.Phase.MONITOR);put(core.state,"sentAt",SystemClock.elapsedRealtime());port.requireJournal("CLICK_RESULT_UNKNOWN");port.status("Αμφίβολη αποστολή — έλεγχος παραλαβής, χωρίς επανάληψη");}else port.stop("Αδυναμία επιβεβαίωσης click — δεν επαναλαμβάνεται");}});
 }
 void verifyManual(int token,String route,String beforeUser,String beforeTurn,String quotedCommand,int previousMatches,long deadline){
  if(!validSend(token,route))return;
  port.eval("return JSON.stringify(inspect("+quotedCommand+").p);",raw->{if(!validSend(token,route))return;try{
   JSONObject p=parse(raw);
   if(p.optBoolean("error")){port.stop("Σφάλμα μετά το click — δεν επαναλαμβάνεται");return;}
   boolean newUser=!p.optString("user").isEmpty()&&!p.optString("user").equals(beforeUser);
   boolean newTurn=!p.optString("turn").isEmpty()&&!p.optString("turn").equals(beforeTurn);
   boolean newMatchingCommand=p.optInt("commandMatches")>previousMatches;
   if(!p.optBoolean("draft")&&(newUser||newTurn||newMatchingCommand||p.optBoolean("busy"))){port.stop("Δοκιμή: παρατηρήθηκε νέα δραστηριότητα — έλεγξε την απάντηση");return;}
   if(SystemClock.elapsedRealtime()>=deadline){port.stop("Μη επιβεβαιωμένη αποστολή — δεν επαναλαμβάνεται");return;}
   port.post(()->verifyManual(token,route,beforeUser,beforeTurn,quotedCommand,previousMatches,deadline),800);
  }catch(Exception e){port.stop("Αδυναμία επιβεβαίωσης — δεν επαναλαμβάνεται");}});
 }
}
