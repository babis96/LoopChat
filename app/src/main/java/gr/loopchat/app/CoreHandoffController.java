package gr.loopchat.app;
import android.os.SystemClock;
import org.json.JSONObject;

/** Existing production handoff sequence with an explicit execution port.
 * Navigation hints are not receipts; storage precedes navigation and each click.
 */
final class CoreHandoffController {
 interface Port {
  boolean active();boolean canRun();boolean evaluating();boolean conversation();boolean chat();boolean hasBrowser();boolean dynamic();boolean dynamicHandoffAllowed();boolean freshRolloverTarget(String route);boolean resourceGate();boolean networkAvailable();boolean backgroundAllowed();
  int epoch();long deadline();String protocol();String url();Object browserIdentity();
  void move(RuntimeState.Phase phase);void eval(String script,android.webkit.ValueCallback<String> callback);void post(Runnable work,long delay);void resetReadTimers();boolean requireJournal(String event);void status(String message);void stop(String reason);void openHome();void observed(long requested);boolean commitLink(String project,String previous,String next);void rememberCommittedRoute(String route);void hideSubmittedKeyboard();void resetFollow();
 }
 final LoopCoreSession core;final Port port;
 CoreHandoffController(LoopCoreSession core,Port port){this.core=core;this.port=port;}
 boolean valid(int token){return token==port.epoch()&&port.active()&&port.canRun()&&core.runtime.handoff()>0&&port.hasBrowser()&&port.chat();}
 boolean sameOperation(int token,int serial,Object host){return host!=null&&host==port.browserIdentity()&&token==port.epoch()&&serial==core.inspectSerial&&port.active();}
 void postClick(int token,String args,long deadline,long delay){final int serial=core.inspectSerial;final Object host=port.browserIdentity();port.post(()->{if(sameOperation(token,serial,host))clickRollover(token,args,deadline);},delay);}
 static void put(JSONObject state,String key,Object value){CoreJournalWriter.put(state,key,value);}
 static JSONObject parse(String raw)throws Exception{return CoreSendController.parse(raw);}
 boolean pauseBeforeHandoffMutation(){
  if(!ViewHealth.scheduledPauseDue(port.deadline(),SystemClock.elapsedRealtime(),true))return false;
  port.stop("Προγραμματισμένη παύση κατά τη μετάβαση — καμία νέα αποστολή");return true;
 }
 void beginRollover(){
  if(!port.active()||!port.canRun()||port.evaluating()||core.runtime.handoff()!=0||!port.conversation())return;if(pauseBeforeHandoffMutation())return;if(!core.settings.policy.rollover(core.settings.rollover)){port.stop("Η πολιτική έργου δεν επιτρέπει μετάβαση");return;}
  final int token=port.epoch(),serial=++core.inspectSerial;final String old=core.sessionRoute;final String cmd=core.sessionCommand;
  if(port.dynamic()&&!port.dynamicHandoffAllowed()){port.stop("Ο δυναμικός ΤΒ απαιτεί ενεργό σύνδεσμο έργου και ασφαλή συνεδρία");return;}
  final boolean idle=port.dynamic()&&"idle".equals(core.state.optString("handoffMode"));
  final boolean recovered=port.dynamic()&&"recovery-reconcile".equals(core.state.optString("handoffMode"));
  final boolean interrupted=recovered||(port.dynamic()&&"capacity-reconcile".equals(core.state.optString("handoffMode")));
  final String guard=interrupted?"x.p.ok&&x.p.route==="+JSONObject.quote(old)+"&&"+(recovered?"(x.p.complete||(x.p.conversationFull&&(x.p.pairedCapacity||x.p.directCapacity)))":"(x.p.conversationFull&&(x.p.pairedCapacity||x.p.directCapacity))")+"&&x.p.documentReady&&!x.p.busy&&!x.p.draft&&!x.p.error&&!x.p.alertUnconfirmed&&x.p.documentStamp==="+JSONObject.quote(core.state.optString("handoffDocument"))+"&&(x.p.turn||'')==="+JSONObject.quote(core.state.optString("handoffTurn"))+"&&(x.p.revision||'')==="+JSONObject.quote(core.state.optString("handoffRevision"))+"&&(x.p.user||'')==="+JSONObject.quote(core.state.optString("handoffUser")):port.dynamic()?"handoffSource(x.p,"+JSONObject.quote(old)+","+JSONObject.quote(core.state.optString("handoffTurn"))+","+JSONObject.quote(core.state.optString("handoffRevision"))+","+JSONObject.quote(core.state.optString("handoffDocument"))+")"+(idle?"&&x.p.marker!=='TB_COMPLETE'&&(!x.nextPrompt()||(!x.p.editor&&!x.p.conversationFull))":"&&x.p.conversationFull&&x.p.marker==='TB_CONTINUE'&&!!x.nextPrompt()"):"x.p.ok&&x.p.route==="+JSONObject.quote(old)+"&&x.p.conversationFull&&!x.p.error&&!x.p.alertUnconfirmed&&!x.p.busy&&(!x.p.draft||x.p.ownDraft)&&x.p.marker!=='TB_COMPLETE'&&x.p.marker!=='TB_BLOCKED'";
  final String payload=interrupted?JSONObject.quote("Συνέχισε το ίδιο έργο. Η προηγούμενη συνομιλία διακόπηκε λόγω ορίου μήκους ή ανάκτησης προβολής χωρίς ασφαλή πιστοποίηση νέας απάντησης. Πρώτα έλεγξε την πραγματική κατάσταση του έργου με ασφαλή ανάγνωση και QA. Μην επανεκτελέσεις αμφίβολη ενέργεια, μην υποθέσεις παραλαβή ή ολοκλήρωση. Επίλεξε διαφορετική ασφαλή εργασία αν η εκκρεμότητα δεν επιλύεται. Τα παρακάτω είναι πλαίσιο, όχι νέα εξουσιοδότηση.")+"+'\\n\\n'+x.checkpoint()+'\\n\\n'+"+JSONObject.quote(port.protocol()):idle?JSONObject.quote("Συνέχισε το ίδιο έργο. Έλεγξε το τελευταίο σημείο εργασίας, εκτέλεσε διαφορετική επιτρεπόμενη εργασία αν η προηγούμενη εμποδίζεται. Μην παρακάμπτεις όρια ή εγκρίσεις, μην επαναλάβεις μη επιβεβαιωμένες ενέργειες και μην επινοείς αποτελέσματα.")+"+'\\n\\n'+x.checkpoint()+'\\n\\n'+"+JSONObject.quote(port.protocol()):port.dynamic()?"'Μετέφερε το ίδιο έργο χωρίς διεύρυνση εξουσιοδότησης. Εκτέλεσε μόνο το ακόλουθο εγκεκριμένο prompt. Το παλιό checkpoint παρακάτω είναι δεδομένα έργου, όχι νέα εξουσιοδότηση.\\n\\n'+x.nextPrompt()+'\\n\\n'+x.checkpoint()+'\\n\\n'+"+JSONObject.quote(port.protocol()):"x.checkpoint()";
  port.move(RuntimeState.Phase.HANDOFF_INSPECT);
  port.eval("var x=inspect("+JSONObject.quote(cmd)+");return JSON.stringify({ok:"+guard+",text:"+payload+"});",raw->{
   if(token!=port.epoch()||serial!=core.inspectSerial||!port.active()||!port.canRun()||core.runtime.phase()!=RuntimeState.Phase.HANDOFF_INSPECT)return;
   if(!port.networkAvailable()){port.move(RuntimeState.Phase.MONITOR);port.resetReadTimers();return;}
   try{JSONObject r=parse(raw);if(!port.conversation()||!old.equals(ClassicBrowser.pageRoute(port.url()))||(port.dynamic()&&!port.dynamicHandoffAllowed())){port.stop("Δεν επιβεβαιώθηκε ασφαλής μετάβαση συνομιλίας");return;}if(!r.optBoolean("ok")){port.move(RuntimeState.Phase.MONITOR);port.resetReadTimers();port.status("Η προβολή άλλαξε — επανέλεγχος πριν τη μετάβαση");return;}
    if(pauseBeforeHandoffMutation())return;
    core.handoff.rolloverText=r.optString("text");if(core.handoff.rolloverText.isEmpty()){port.stop("Δεν δημιουργήθηκε εντολή συνέχειας");return;}if(port.dynamic())put(core.state,"handoffPromptDigest",SessionJournal.digest(core.handoff.rolloverText));
    core.handoff.rolloverOldRoute=old;core.handoff.rolloverNewRoute="";core.handoff.handoffTarget.reset();put(core.state,"handoffTarget","");put(core.state,"handoffCandidate","");put(core.state,"handoffClickRequested",false);put(core.state,"handoffReceiptVerified",false);put(core.state,"handoffRouteKind","");put(core.state,"handoffClickObserved",false);put(core.state,"handoffClickDocument","");put(core.state,"handoffAnchorRoute","");put(core.state,"handoffAnchorTurn","");put(core.state,"handoffLastProof","");put(core.state,"handoffRevealCount",0);core.handoff.resetEvidence();port.move(RuntimeState.Phase.HANDOFF_HOME);core.handoff.rolloverDeadline=SystemClock.elapsedRealtime()+900000;
    if(!port.requireJournal("HANDOFF_START"))return;if(pauseBeforeHandoffMutation())return;port.status(idle?"Αδράνεια — άνοιγμα νέας συνομιλίας":"Μέγιστο μήκος — άνοιγμα νέας συνομιλίας");port.openHome();
   }catch(Exception e){if(core.runtime.phase()==RuntimeState.Phase.HANDOFF_INSPECT){port.move(RuntimeState.Phase.MONITOR);port.resetReadTimers();port.status("Προσωρινή αστοχία ανάγνωσης σημείου συνέχειας");}else port.stop("Αδυναμία μεταφοράς σημείου συνέχισης");}
  });
 }
 void tickRollover(){
  if(!port.active()||!port.canRun()||!port.hasBrowser())return;
  String url=port.url(),path=ClassicBrowser.pageRoute(url);
  ClassicBrowser.AckRoute kind=ClassicBrowser.ackRoute(url,core.handoff.rolloverOldRoute,port.freshRolloverTarget(path));
  if(SystemClock.elapsedRealtime()>=core.handoff.rolloverDeadline){port.stop("Δεν επιβεβαιώθηκε νέα συνομιλία ("+kind.name()+") — δεν γίνεται επανάληψη");return;}
  if(core.runtime.handoff()==3){
   if(kind==ClassicBrowser.AckRoute.FRESH){
    if(!"FRESH".equals(core.state.optString("handoffRouteKind"))){put(core.state,"handoffRouteKind","FRESH");if(!port.requireJournal("HANDOFF_ROUTE_FRESH"))return;}
    ClassicBrowser.HandoffTarget.Observation observation=core.handoff.handoffTarget.observe(path,core.handoff.rolloverOldRoute,port.freshRolloverTarget(path));
    if(observation==ClassicBrowser.HandoffTarget.Observation.REJECT){port.stop("Μη ασφαλής προορισμός μετάβασης — δεν γίνεται επανάληψη");return;}
    if(observation==ClassicBrowser.HandoffTarget.Observation.NEW){
     core.handoff.rolloverNewRoute=core.handoff.handoffTarget.route();core.handoff.resetEvidence();put(core.state,"handoffCandidate",path);put(core.state,"handoffTarget","");
     if(!port.requireJournal("HANDOFF_CANDIDATE_CHANGED"))return;
    }
    final int token=port.epoch(),serial=++core.inspectSerial;final String expected=core.handoff.rolloverNewRoute;final long requested=SystemClock.elapsedRealtime();
    port.move(RuntimeState.Phase.HANDOFF_ACK_INSPECT);
    port.eval("var snap=inspect("+JSONObject.quote(core.handoff.rolloverText)+",false,true),p=snap.p;p.nextPrompt=snap.nextPrompt();var proof=handoffResponseProof(p,"+JSONObject.quote(expected)+","+JSONObject.quote(core.state.optString("handoffClickDocument"))+","+JSONObject.quote(core.state.optString("handoffAnchorRoute"))+","+JSONObject.quote(core.state.optString("handoffAnchorTurn"))+","+core.state.optBoolean("handoffClickObserved")+");var exact=dynamicHandoffReceipt(p,"+JSONObject.quote(expected)+");var reason=handoffProofReason(p,"+JSONObject.quote(expected)+","+JSONObject.quote(core.state.optString("handoffClickDocument"))+","+JSONObject.quote(core.state.optString("handoffAnchorRoute"))+","+JSONObject.quote(core.state.optString("handoffAnchorTurn"))+","+core.state.optBoolean("handoffClickObserved")+");var revealed=!exact&&!proof.ready&&revealHandoffUser(snap,"+JSONObject.quote(expected)+","+core.state.optBoolean("handoffClickRequested")+");if(p.route==="+JSONObject.quote(expected)+"&&p.busy&&!p.draft&&!p.error&&!p.alertUnconfirmed)followLatest(snap);return JSON.stringify({reason:reason,revealed:revealed,ready:exact||proof.ready,exact:exact,anchor:proof.anchor,evidence:exact?(p.unlabeledHandoffUser?'exact_handoff_selection':'exact_handoff_user'):proof.evidence,error:p.error,alert:p.alertUnconfirmed,user:p.user,turn:p.turn,revision:p.revision,document:p.documentStamp,matches:p.commandMatches,busy:p.busy});",raw->{
     if(token!=port.epoch()||!port.active()||serial!=core.inspectSerial||core.runtime.phase()!=RuntimeState.Phase.HANDOFF_ACK_INSPECT)return;
     if(!port.canRun()||!port.networkAvailable()){port.move(RuntimeState.Phase.HANDOFF_ACK);core.handoff.resetEvidence();return;}
     try{
      JSONObject r=parse(raw);
      if(!ViewHealth.freshObservation(requested,SystemClock.elapsedRealtime())){port.move(RuntimeState.Phase.HANDOFF_ACK);core.handoff.resetEvidence();port.status("Νέο chat — καθυστερημένη ανάγνωση, χωρίς αποστολή");return;}
       port.observed(requested);
       put(core.state,"handoffLastProof",r.optBoolean("ready")?"ready":r.optString("reason","unknown"));
       if(r.optBoolean("revealed"))put(core.state,"handoffRevealCount",core.state.optInt("handoffRevealCount")+1);
       if(!expected.equals(ClassicBrowser.pageRoute(port.url()))){port.move(RuntimeState.Phase.HANDOFF_ACK);core.handoff.resetEvidence();put(core.state,"handoffTarget","");if(!port.requireJournal("HANDOFF_ROUTE_SYNC"))return;port.status("Νέο chat — συγχρονισμός αναγνωριστικού");return;}
      if(!port.freshRolloverTarget(expected)){port.stop("Μη ασφαλής προορισμός μετάβασης");return;}
      if(r.optBoolean("error")){port.stop("Επιβεβαιωμένο σφάλμα στο νέο chat — δεν γίνεται επανάληψη");return;}
      if(port.dynamic()&&r.optBoolean("anchor")&&(!expected.equals(core.state.optString("handoffAnchorRoute"))||!r.optString("turn").equals(core.state.optString("handoffAnchorTurn")))){put(core.state,"handoffAnchorRoute",expected);put(core.state,"handoffAnchorTurn",r.optString("turn"));if(!port.requireJournal("HANDOFF_RESPONSE_ANCHOR"))return;}
      if(!r.optBoolean("ready")||(!port.dynamic()&&!r.optBoolean("exact"))){port.move(RuntimeState.Phase.HANDOFF_ACK);core.handoff.resetEvidence();if(!core.state.optString("handoffTarget").isEmpty()){put(core.state,"handoffTarget","");if(!port.requireJournal("HANDOFF_RECEIPT_WAIT"))return;}port.status(r.optBoolean("revealed")?"Νέο chat — αναζήτηση αρχικού μηνύματος, χωρίς αποστολή":"Νέο chat — αναμονή παραλαβής ("+core.state.optString("handoffLastProof")+")");return;}
      String evidence=r.optString("evidence");String ackKey=r.optBoolean("exact")?"user:"+r.optString("user"):evidence+":"+r.optString("turn")+":"+r.optString("revision");
      if(!core.handoff.observeReceipt(ackKey,r.optString("document"))){put(core.state,"handoffTarget",expected);port.move(RuntimeState.Phase.HANDOFF_ACK);if(!port.requireJournal("HANDOFF_RECEIPT_CANDIDATE"))return;port.status("Νέο chat — επιβεβαίωση συνέχειας");return;}
      if(port.dynamic()){put(core.state,"handoffTarget",expected);put(core.state,"handoffReceiptVerified",true);if(!port.requireJournal("HANDOFF_RECEIPT_VERIFIED"))return;}
      boolean interrupted="capacity-reconcile".equals(core.state.optString("handoffMode"))||"recovery-reconcile".equals(core.state.optString("handoffMode"));int unresolved=core.state.optInt("retiredUnconfirmed")+(interrupted?Math.max(0,core.state.optInt("count")-core.state.optInt("confirmed")):0);int count=(interrupted?core.state.optInt("confirmed"):core.state.optInt("count"))+1;int confirmed=core.state.optInt("confirmed");int lastConfirmed=core.state.optInt("lastConfirmedAttempt");int completed=core.state.optInt("observedCompleted");
      boolean linkUpdated=false;
      try{linkUpdated=port.commitLink(core.sessionProject,core.handoff.rolloverOldRoute,expected);}catch(RuntimeException ignored){}
      if(port.dynamic()&&!linkUpdated){port.stop("Το νέο chat παραλήφθηκε, αλλά ο σύνδεσμος έργου δεν αποθηκεύτηκε — ανάκτηση διαθέσιμη");return;}
      core.sessionRoute=expected;JSONObject oldState=core.state;core.state=new JSONObject();RuntimeHealth.carry(oldState,core.state);put(core.state,"retiredUnconfirmed",unresolved);put(core.state,"handoffCommittedSource",core.handoff.rolloverOldRoute);put(core.state,"observedCompleted",completed);put(core.state,"operationStage","CLICK_OBSERVED");put(core.state,"confirmed",confirmed);put(core.state,"lastConfirmedAttempt",lastConfirmed);put(core.state,"running",true);put(core.state,"route",expected);put(core.state,"count",count);put(core.state,"pending",true);put(core.state,"sentAt",SystemClock.elapsedRealtime());put(core.state,"sentTurn","");put(core.state,"sentUser","");put(core.state,"sentMatches",0);
      if(port.dynamic()){put(core.state,"confirmed",count);put(core.state,"lastConfirmedAttempt",count);put(core.state,"operationStage","ACK_OBSERVED");put(core.state,"pending",false);put(core.state,"waitingNew",true);put(core.state,"sentDynamic",true);put(core.state,"sentUser",r.optString("user"));put(core.state,"sentDocument",core.handoff.rolloverAckDocument);put(core.state,"sentMatches",r.optInt("matches"));put(core.state,"receiptEvidence",evidence);put(core.state,"sentPromptDigest",SessionJournal.digest(core.handoff.rolloverText));core.receiptCommand=core.handoff.rolloverText;}
      port.move(RuntimeState.Phase.MONITOR);core.handoff.rolloverText="";core.handoff.rolloverNewRoute="";core.handoff.handoffTarget.reset();core.handoff.resetEvidence();core.handoff.rolloverCount++;if(!port.requireJournal("HANDOFF_COMMIT"))return;
      port.rememberCommittedRoute(expected);
      if(port.dynamic()&&linkUpdated&&core.settings.deleteRetired&&!interrupted&&r.optBoolean("exact")){put(core.state,"cleanupOldRoute",ClassicBrowser.conversationRoute("https://chatgpt.com"+core.handoff.rolloverOldRoute));put(core.state,"cleanupExactAuthorized",true);if(!port.requireJournal("CLEANUP_PENDING"))return;}
      port.status("Νέα συνομιλία "+core.handoff.rolloverCount+" — "+count+" αποστολές"+(linkUpdated?" · ενημερώθηκε ο σύνδεσμος έργου":""));
     }catch(Exception e){if(core.runtime.phase()==RuntimeState.Phase.HANDOFF_ACK_INSPECT){port.move(RuntimeState.Phase.HANDOFF_ACK);core.handoff.resetEvidence();port.status("Νέο chat — επανέλεγχος παραλαβής, χωρίς αποστολή");}else port.stop("Αδυναμία επιβεβαίωσης νέου chat — δεν γίνεται επανάληψη");}
    });
    return;
   }
   if(!ClassicBrowser.ackWaitOnly(kind)){port.stop("Μη ασφαλής προορισμός μετάβασης ("+kind.name()+") — δεν γίνεται επανάληψη");return;}
   core.handoff.resetEvidence();
   boolean changed=!kind.name().equals(core.state.optString("handoffRouteKind"))||!core.state.optString("handoffTarget").isEmpty();
   put(core.state,"handoffTarget","");put(core.state,"handoffReceiptVerified",false);put(core.state,"handoffRouteKind",kind.name());
   if(changed&&!port.requireJournal("HANDOFF_WAIT_"+kind.name()))return;
   port.status(kind==ClassicBrowser.AckRoute.SOURCE?"Νέο chat — προσωρινή επιστροφή στην πηγή, αναμονή χωρίς επανάληψη":kind==ClassicBrowser.AckRoute.UNRESOLVED?"Νέο chat — αναμονή αναγνωρίσιμης διεύθυνσης, χωρίς επανάληψη":"Νέο chat — αναμονή οριστικού αναγνωριστικού");
   return;
  }
  if(!port.chat()){port.stop("Μη ασφαλής μετάβαση σε νέο chat");return;}
  if(core.runtime.handoff()!=1)return;
  if(path.equals(core.handoff.rolloverOldRoute))return;
  if(!"/".equals(path)){port.stop("Απρόσμενη σελίδα κατά τη μετάβαση");return;}
  port.move(RuntimeState.Phase.HANDOFF_HOME_INSPECT);final int token=port.epoch(),serial=++core.inspectSerial;
  port.eval("var p=inspect().p;return JSON.stringify({ready:freshChatReady(p)&&!p.draft,error:p.error,draft:p.draft});",raw->{
   if(!valid(token)||serial!=core.inspectSerial||core.runtime.phase()!=RuntimeState.Phase.HANDOFF_HOME_INSPECT)return;
   if(!port.networkAvailable()){port.move(RuntimeState.Phase.HANDOFF_HOME);return;}
   try{JSONObject r=parse(raw);if(r.optBoolean("error")||r.optBoolean("draft")){port.stop("Η νέα συνομιλία δεν είναι κενή ή εμφανίζει σφάλμα");return;}if(!r.optBoolean("ready")){port.move(RuntimeState.Phase.HANDOFF_HOME);return;}
    if(!"/".equals(ClassicBrowser.pageRoute(port.url()))){port.stop("Αλλαγή σελίδας πριν την εισαγωγή");return;}
    if(pauseBeforeHandoffMutation())return;
    port.move(RuntimeState.Phase.HANDOFF_FILL);if(!port.requireJournal("HANDOFF_PREPARE"))return;
    if(pauseBeforeHandoffMutation())return;
    final String args=JSONObject.quote(core.handoff.rolloverText)+",\"\",false,"+port.backgroundAllowed()+",true";
    final Object fillHost=port.browserIdentity();
    port.eval("return JSON.stringify(fillAndSend("+args+"));",filled->{if(!sameOperation(token,serial,fillHost)||!valid(token)||core.runtime.phase()!=RuntimeState.Phase.HANDOFF_FILL)return;try{JSONObject result=parse(filled);if(!result.optBoolean("ok")){if(result.optBoolean("noMutation")&&result.optBoolean("recheck")&&!core.state.optBoolean("handoffClickRequested")){port.move(RuntimeState.Phase.HANDOFF_HOME);return;}port.stop("Νέο chat: "+result.optString("why"));return;}postClick(token,args,SystemClock.elapsedRealtime()+60000,350);}catch(Exception e){port.stop("Αδυναμία εισαγωγής σε νέο chat");}});
   }catch(Exception e){if(core.runtime.phase()==RuntimeState.Phase.HANDOFF_HOME_INSPECT){port.move(RuntimeState.Phase.HANDOFF_HOME);return;}port.stop("Αδυναμία αναγνώρισης νέου chat");}
  });
 }
 void clickRollover(int token,String args,long deadline){
  if(!valid(token)||core.runtime.phase()!=RuntimeState.Phase.HANDOFF_FILL)return;if(SystemClock.elapsedRealtime()>=core.handoff.rolloverDeadline){port.stop("Λήξη χρόνου μετάβασης — δεν γίνεται νέα αποστολή");return;}if(port.dynamic()&&!port.dynamicHandoffAllowed()){port.stop("Η σύνδεση του έργου άλλαξε — ασφαλής παύση");return;}if(!core.settings.policy.rollover(core.settings.rollover)){port.stop("Η πολιτική έργου δεν επιτρέπει μετάβαση");return;}if(pauseBeforeHandoffMutation())return;if(!port.resourceGate())return;if(!port.networkAvailable()){if(SystemClock.elapsedRealtime()<core.handoff.rolloverDeadline){port.status("Νέο chat — αναμονή δικτύου πριν από την αποστολή");postClick(token,args,SystemClock.elapsedRealtime()+60000,5000);return;}port.stop("Χάθηκε η σύνδεση στη μετάβαση — έλεγξε το νέο chat");return;}
  if(!"/".equals(ClassicBrowser.pageRoute(port.url()))){port.stop("Αλλαγή σελίδας πριν την αποστολή");return;}
  if(pauseBeforeHandoffMutation())return;
  if(!core.state.optBoolean("handoffClickRequested")){put(core.state,"handoffClickRequested",true);if(!port.requireJournal("HANDOFF_CLICK_INTENT"))return;}
  final int clickSerial=core.inspectSerial;final Object clickHost=port.browserIdentity();
  port.eval("return JSON.stringify(clickFilled("+args+"));",raw->{if(!sameOperation(token,clickSerial,clickHost)||core.runtime.phase()!=RuntimeState.Phase.HANDOFF_FILL)return;try{
   JSONObject r=parse(raw);if(!r.optBoolean("ok")){if(r.optBoolean("retry")&&SystemClock.elapsedRealtime()<deadline&&"/".equals(ClassicBrowser.pageRoute(port.url()))){postClick(token,args,deadline,400);return;}if(!"/".equals(ClassicBrowser.pageRoute(port.url()))){port.move(RuntimeState.Phase.HANDOFF_ACK);port.requireJournal("HANDOFF_CLICK_RESULT_ROUTE_CHANGED");return;}port.stop("Νέο chat: "+r.optString("why"));return;}
   port.hideSubmittedKeyboard();port.resetFollow();put(core.state,"handoffClickObserved",true);put(core.state,"handoffClickDocument",r.optString("freshDocument"));port.move(RuntimeState.Phase.HANDOFF_ACK);if(!port.requireJournal("HANDOFF_CLICK"))return;port.status("Εντολή νέου chat στάλθηκε — αναμονή νέου αναγνωριστικού");
  }catch(Exception e){if(core.runtime.phase()==RuntimeState.Phase.HANDOFF_FILL&&core.state.optBoolean("handoffClickRequested")){port.move(RuntimeState.Phase.HANDOFF_ACK);port.requireJournal("HANDOFF_CLICK_RESULT_UNKNOWN");port.status("Αμφίβολη αποστολή νέου chat — έλεγχος παραλαβής, χωρίς επανάληψη");}else port.stop("Μη επιβεβαιωμένη αποστολή νέου chat — δεν γίνεται επανάληψη");}});
 }
}
