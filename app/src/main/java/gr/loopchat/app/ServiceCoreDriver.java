package gr.loopchat.app;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.*;
import android.webkit.*;
import org.json.JSONObject;

/** Service-leased production controller for a linked, non-queue dynamic session.
 * The UI can attach the browser, but never owns scheduling, controller callbacks or journal.
 * Activation is gated to debug migration QA until lifecycle and recovery certification.
 */
final class ServiceCoreDriver implements LoopDriverPort,CoreSendController.Port,CoreHandoffController.Port,CoreDecision.Port {
 static final String PROTOCOL="Ενεργοποίησε δυναμικό ΤΒ. Σε κάθε απάντηση, αν υπάρχει επόμενη εκτελέσιμη εργασία, στο τέλος γράψε σε ξεχωριστές απλές παραγράφους (κενή γραμμή ανάμεσά τους): TB_NEXT_PROMPT_BEGIN, το πλήρες συγκεκριμένο επόμενο prompt (στόχος, περιορισμοί, QA και οδηγία διατήρησης αυτού του πρωτοκόλλου), TB_NEXT_PROMPT_END και τελευταία γραμμή TB_CONTINUE. Χωρίς code fences ή κουμπί αντί του κειμένου. Αν ολοκληρώθηκε το έργο γράψε μόνο TB_COMPLETE ως τελικό σήμα . Αν μία εργασία εμποδίζεται, κατέγραψε το εμπόδιο και εκτέλεσε διαφορετική επιτρεπόμενη εργασία του ίδιου έργου (έρευνα, QA, τεκμηρίωση ή προετοιμασία), χωρίς παράκαμψη εγκρίσεων ή ορίων. Μην χρησιμοποιείς τρίτο τελικό σήμα. Αν το μόνο εμπόδιο είναι το μήκος της συνομιλίας αλλά υπάρχει ασφαλής επόμενη εργασία, χρησιμοποίησε TB_CONTINUE με πλήρες αυτοτελές prompt συνέχειας. Μην διευρύνεις την εξουσιοδότηση του χρήστη.";
 final Context app;final LoopCoreSession core;final SessionJournal journal;final Handler handler=new Handler(Looper.getMainLooper());
 final String engine,probe;final CoreSendController sender;final CoreHandoffController handoff;
 final int generation;final long sessionDeadline;final boolean resumeAuthorized;
 LoopBrowserHost host;boolean running=true,leased=false,loading=false;long loadingAt=-1,readyAt=0,evaluatingSince=0,offlineAt=-1,lastFullAt=-1,lastPulse=-1;
 long recoveryRetryAt=-1;int recoveryLoadRetries;boolean recoveryRebuilt;
 int invalidReads,staleReads,fullReads,lightReads,inspectionRetries,observedAttempt=-1;boolean observedNoDraft;long lastFollowAt=-1,lastActivityAt=-1;String message="Παρακολούθηση",document="",user="",turn="",revision="";JSONObject sample=new JSONObject();
 ServiceCoreDriver(Context context,LoopCoreSession core,LoopBrowserHost host,String engine,String probe,int epoch,long deadline,boolean resume){
  this.app=context.getApplicationContext();this.core=core;this.host=host;this.engine=engine;this.probe=probe;generation=epoch;sessionDeadline=deadline;resumeAuthorized=resume;
  journal=new SessionJournal(app);sender=new CoreSendController(core,this);handoff=new CoreHandoffController(core,this);
  if(!eligible(core)||host==null||host.closed()||!core.sessionRoute.equals(route()))throw new IllegalArgumentException("Invalid ownership migration");
 }
 static boolean eligible(LoopCoreSession c){return c!=null&&c.settings!=null&&c.settings.dynamic&&c.settings.strict&&!c.state.has("queueId")&&!c.state.optBoolean("recoveryGuard")&&!c.state.optBoolean("pending")&&!c.state.optBoolean("waitingNew")&&c.runtime.phase()==RuntimeState.Phase.MONITOR&&!c.sessionId.isEmpty()&&!ClassicBrowser.reopenUrl(c.sessionRoute).isEmpty();}
 void adopt(){installClients();}
 void awaitLease(){post(()->{if(!backgroundAllowed())stop("Η υπηρεσία δεν επιβεβαιώθηκε — καμία νέα αποστολή");},15000);}
 static void put(JSONObject state,String key,Object value){CoreJournalWriter.put(state,key,value);}
 public int epoch(){return generation;}
 public boolean requested(){return running;}public boolean hasWork(){return running;}public boolean active(){return running&&core.runtime.active();}public boolean evaluating(){return core.runtime.evaluating();}
 public boolean pulse(){return core.pulse.run(this);}
 public boolean canRun(){return active()&&backgroundAllowed();}
 public boolean backgroundAllowed(){return leased&&LoopService.runningFor(this,generation);}
 public boolean foreground(){return hasBrowser()&&host.attached()&&host.view().isShown()&&host.view().hasWindowFocus();}
 public boolean hasBrowser(){return host!=null&&!host.closed();}
 public Object browserIdentity(){return host;}
 public String url(){return hasBrowser()?host.view().getUrl():null;}
 public String route(){return ClassicBrowser.pageRoute(url());}
 public boolean conversation(){return !ClassicBrowser.conversationRoute(url()).isEmpty();}
 public boolean chat(){try{android.net.Uri u=android.net.Uri.parse(url());return "https".equals(u.getScheme())&&"chatgpt.com".equals(u.getAuthority());}catch(Exception e){return false;}}
 public boolean busyElsewhere(){return LoopService.busyElsewhere(this);}
 public boolean pendingProject(){return false;}
 public boolean projectRouteAllowed(){return projectBound()&&core.sessionRoute.equals(route());}
 boolean projectBound(){return projectBound(false);}
 boolean projectBound(boolean needsCapacity){
  try{return core.sessionProject.equals(ProjectNotes.current(app))&&ProjectNotes.policy(app).fingerprint().equals(core.settings.policy.fingerprint())&&ProjectLinks.bound(ProjectNotes.links(app),core.sessionProject,core.sessionRoute,needsCapacity);}catch(RuntimeException e){return false;}
 }
 public boolean dynamicHandoffAllowed(){return core.settings.policy.rollover(core.settings.rollover)&&projectBound(true);}
 public boolean freshRolloverTarget(String route){try{return ProjectLinks.freshHandoffTarget(ProjectNotes.links(app),route,core.handoff.rolloverOldRoute);}catch(RuntimeException e){return false;}}
 public boolean commitLink(String project,String previous,String next){return projectBound()&&ProjectNotes.recordClassicTransition(app,project,previous,next);}
 public void rememberCommittedRoute(String route){if(!ClassicBrowser.reopenUrl(route).isEmpty())app.getSharedPreferences("MainActivity",Context.MODE_PRIVATE).edit().putString("classic_last_route",route).commit();}
 public boolean dynamic(){return core.settings.dynamic;}
 public ProjectPolicy policy(){return projectBound()?core.settings.policy:new ProjectPolicy(false,false,false,false);}
 public ProjectPolicy manualPolicy(){return new ProjectPolicy(false,false,false,false);}
 public String activeCommand(){return core.sessionCommand;}
 public String dynamicCommand(String next){if(!projectBound())throw new IllegalStateException("Project changed");return ProjectNotes.commandFor(app,next,core.settings.attachProject);}
 public String protocol(){return PROTOCOL;}
 public String initialTask(){return "";}public boolean queueBound(){return false;}public boolean batchActive(){return false;}public boolean batchInitial(){return false;}public boolean advanceBatch(){return false;}
 public long deadline(){return sessionDeadline;}
 public void move(RuntimeState.Phase phase){core.runtime.move(phase);evaluatingSince=core.runtime.evaluating()?SystemClock.elapsedRealtime():0;}
 public void sending(boolean manual){}public void matches(int matches){}public void clearInitialTask(){}public void resetFollow(){lastFollowAt=-1;}public void hideSubmittedKeyboard(){}
 public void status(String text){message=text;}
 public String notification(){return message+" • "+core.state.optInt("confirmed")+"/"+core.state.optInt("count");}
 public long interval(){return CoreMonitor.interval(core,core.settings.profile,foreground(),lastFullAt,sample,SystemClock.elapsedRealtime());}
 public void serviceOwnsTicker(){leased=true;}
 public void serviceStopped(int epoch){if(epoch==generation&&running)stop("Η υπηρεσία τερματίστηκε — χωρίς επανάληψη");if(hasBrowser()&&!host.attached())closeBrowser(false);}
 public void fault(){RuntimeHealth.record(core.state,RuntimeHealth.Event.DRIVER_EXCEPTION);stop("Αστοχία οδηγού — ασφαλής παύση χωρίς επανάληψη");}
 public void stop(String reason){
  if(!running)return;boolean serviceOwned=LoopService.ownedCore()==this;
  if(cleanupRunning){cleanupRunning=false;if(hasBrowser()&&cleanupHost==host)eval("cleanupAbort();return JSON.stringify({ok:true});",ignored->{});cleanupHost=null;cleanupCommand="";}
  running=false;core.inspectSerial++;handler.removeCallbacksAndMessages(null);message=reason;
  put(core.state,"running",false);String phase=core.state.optString("phase");
  if(!"COMPLETED".equals(phase)&&!"NEEDS_USER".equals(phase)&&!"STOPPED".equals(phase))put(core.state,"phase","PAUSED");
  if(!core.journalFault&&!persist("STOP: "+reason,false,true))message="Αδυναμία αποθήκευσης — έλεγξε τη συνεδρία";
  core.runtime.reset();core.receiptCommand="";core.handoff.rolloverText="";leased=false;
  // A retained browser must not continue running the LoopChat observation listeners after Stop.
  // No navigation, send or page mutation other than releasing our own watcher.
  if(hasBrowser()&&host.attached())try{host.evaluate("window.__loopchatActivity?.dispose?.();window.__loopchatActivity=null;",null);}catch(RuntimeException ignored){}
  invalidateActivity();LoopService.detach(this);if(serviceOwned)app.stopService(new Intent(app,LoopService.class));
  if(hasBrowser()&&!host.attached())closeBrowser(false);
 }
 public boolean persist(String event,boolean active,boolean force){
  CoreSettings c=core.settings;return CoreJournalWriter.save(core,journal,event,active,force,c.policy.fingerprint(),c.max,c.strict,c.dynamic,c.rollover,c.duration,resumeAuthorized,core.handoff.rolloverCount,core.runtime.handoff());
 }
 public boolean requireJournal(String event){if(persist(event,running,true))return true;stop("Αδυναμία αποθήκευσης — καμία νέα αποστολή");return false;}
 public void eval(String script,ValueCallback<String> callback){if(!hasBrowser())return;LoopBrowserHost expected=host;expected.evaluate("(function(){"+probe+"\n"+script+"})()",raw->{if(running&&host==expected)callback.onReceiveValue(raw);});}
 public void post(Runnable work,long delay){handler.postDelayed(()->{if(running)work.run();},delay);}
 public void resetReadTimers(){for(String k:new String[]{"stableSince","idleAt","handoffAt","capacityAt","recoveryAt","staleHandoffAt","receiptCandidateAt"})put(core.state,k,0);}
 public boolean rollbackUnsubmitted(String event){
  if(!active()||!RuntimeState.canRollbackReservation(true,false,false,core.state.optString("operationStage"),core.state.optInt("count"),core.state.optInt("confirmed")))return false;
  put(core.state,"count",core.state.optInt("confirmed"));put(core.state,"pending",false);put(core.state,"waitingNew",false);put(core.state,"operationStage","NOT_SUBMITTED");put(core.state,"phase","VALIDATING");put(core.state,"sentPromptDigest","");resetReadTimers();put(core.state,"unknownSince",0);put(core.state,"staleSince",0);core.receiptCommand="";
  if(core.runtime.phase()==RuntimeState.Phase.AUTO_FILL)move(RuntimeState.Phase.MONITOR);requireJournal(event);return true;
 }
 public void markNotSubmitted(String reason){sender.markNotSubmitted(reason);}
 public void send(String turn,String next){if(!projectRouteAllowed()){stop("Ο σύνδεσμος έργου άλλαξε");return;}sender.performSend(false,turn,next);}
 public void rollover(){handoff.beginRollover();}
 // Debug-only, fixed diagnostic labels; never log routes, page text or credentials.
 void cleanupDiagnostic(String stage,String status,String reason){
  if((app.getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)==0)return;
  if(!java.util.Arrays.asList("menu","wait","clicked","deleted","skip","guard","error","confirmed","unconfirmed").contains(status))status="other";
  if(!java.util.Arrays.asList("","start_guard","anchor_missing","title_invalid","row_missing","button_invalid","transaction_missing","route_or_timeout","receipt_changed","row_changed","unexpected_dialog","delete_item_missing","dialog_title_mismatch","dialog_controls_missing","unknown_stage","local_pruned","local_retained").contains(reason))reason="other";
  android.util.Log.i("LoopChatQA","CLEANUP_DIAGNOSTIC stage="+stage+" operation="+cleanupGeneration+" status="+status+" reason="+reason);
 }
 boolean cleanupRunning;int cleanupGeneration;long cleanupDeadline;String cleanupSource="",cleanupTarget="",cleanupCommand="";Object cleanupHost;
 String cleanupCandidate(){
  String old=core.state.optString("cleanupOldRoute");
  try{return CoreCleanupPolicy.candidate(core,old,foreground(),projectBound(),ProjectLinks.retire(ProjectNotes.links(app),core.sessionProject,old,core.sessionRoute)!=null)?old:"";}catch(RuntimeException e){return "";}
 }
 public void cleanup(String old){
  if(cleanupRunning||old.isEmpty()||!old.equals(cleanupCandidate())||!networkAvailable())return;
  cleanupSource=old;cleanupTarget=core.sessionRoute;cleanupCommand=core.receiptCommand;cleanupHost=host;
  // Consume the authority before opening the menu. Never retry a deletion after uncertain outcome.
  core.state.remove("cleanupOldRoute");core.state.remove("cleanupExactAuthorized");
  if(!requireJournal("CLEANUP_ATTEMPT"))return;
  cleanupRunning=true;final int operation=++cleanupGeneration;cleanupDeadline=SystemClock.elapsedRealtime()+12000L;
  eval("return JSON.stringify(cleanupStart("+JSONObject.quote(cleanupSource)+","+JSONObject.quote(cleanupTarget)+","+JSONObject.quote(cleanupCommand)+"));",raw->{
   if(!cleanupRunning||!running||cleanupHost!=host||operation!=cleanupGeneration)return;
   try{JSONObject result=CoreSendController.parse(raw);cleanupDiagnostic("start",result.optString("status"),result.optString("reason"));if("menu".equals(result.optString("status")))post(()->cleanupStep(operation),350);else finishCleanup(false);}catch(Exception e){cleanupDiagnostic("start","error","");finishCleanup(false);}
  });
 }
 boolean cleanupSafe(){
  return active()&&cleanupHost==host&&hasBrowser()&&foreground()&&networkAvailable()&&projectRouteAllowed()&&cleanupTarget.equals(core.sessionRoute)&&SystemClock.elapsedRealtime()<cleanupDeadline&&(sessionDeadline<=0||SystemClock.elapsedRealtime()<sessionDeadline);
 }
 void cleanupStep(int operation){
  if(!cleanupRunning||operation!=cleanupGeneration)return;if(!cleanupSafe()){finishCleanup(false);return;}
  eval("return JSON.stringify(cleanupStep("+JSONObject.quote(cleanupCommand)+"));",raw->{
   if(!cleanupRunning||!running||cleanupHost!=host||operation!=cleanupGeneration)return;
   try{JSONObject response=CoreSendController.parse(raw);String result=response.optString("status");cleanupDiagnostic("step",result,response.optString("reason"));if("deleted".equals(result)){finishCleanup(true);return;}if("skip".equals(result)){finishCleanup(false);return;}post(()->cleanupStep(operation),350);}catch(Exception e){cleanupDiagnostic("step","error","");finishCleanup(false);}
  });
 }
 void finishCleanup(boolean deleted){
  if(!cleanupRunning)return;cleanupRunning=false;
  if(!deleted&&hasBrowser()&&cleanupHost==host)eval("cleanupAbort();return JSON.stringify({ok:true});",ignored->{});
  boolean pruned=false;
  if(deleted&&projectRouteAllowed()&&cleanupTarget.equals(core.sessionRoute))try{pruned=ProjectNotes.retireClassic(app,core.sessionProject,cleanupSource,cleanupTarget);}catch(RuntimeException ignored){}
  cleanupDiagnostic("finish",deleted?"confirmed":"unconfirmed",pruned?"local_pruned":"local_retained");
  cleanupHost=null;cleanupSource="";cleanupTarget="";cleanupCommand="";
  if(!requireJournal(deleted?"CLEANUP_CONFIRMED":"CLEANUP_UNCONFIRMED"))return;
  status(deleted?(pruned?"Παλιά συνομιλία διαγράφηκε":"Διαγραφή επιβεβαιώθηκε · ιστορικό διατηρήθηκε"):"Διαγραφή μη επιβεβαιωμένη · ο ΤΒ συνεχίζει");
 }

 public void openHome(){if(hasBrowser())host.view().loadUrl("https://chatgpt.com/");}
 public void observed(long requested){lastFullAt=SystemClock.elapsedRealtime();core.viewHealth.observed(lastFullAt);}
 long rendererUnresponsiveAt=-1;
 public void refreshHealth(){
  String notice=ViewHealth.notice("GENERATING".equals(core.state.optString("phase")),core.state.optLong("busySince"),SystemClock.elapsedRealtime());
  if(rendererUnresponsiveAt>=0)notice="Ο Android renderer δεν αποκρίνεται — ασφαλής παρακολούθηση";
  if(core.memoryGate.waiting())notice=notice.isEmpty()?"Πίεση RAM — μειωμένη συχνότητα ελέγχων":notice+" · Πίεση RAM";
  if(!notice.isEmpty())status(notice);
 }
 boolean idleBlocksNetwork(){try{PowerManager pm=app.getSystemService(PowerManager.class);return pm!=null&&ViewHealth.idleBlocksNetwork(pm.isDeviceIdleMode(),pm.isIgnoringBatteryOptimizations(app.getPackageName()));}catch(RuntimeException ex){return true;}}
 public boolean networkAvailable(){if(idleBlocksNetwork())return false;try{ConnectivityManager cm=app.getSystemService(ConnectivityManager.class);Network n=cm.getActiveNetwork();NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);return c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);}catch(Exception e){return false;}}
 public boolean resourceGate(){int battery=-1,thermal=-1;boolean charging=false,low=false;try{BatteryManager bm=app.getSystemService(BatteryManager.class);if(bm!=null){battery=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);charging=bm.isCharging();}PowerManager pm=app.getSystemService(PowerManager.class);if(Build.VERSION.SDK_INT>=29&&pm!=null)thermal=pm.getCurrentThermalStatus();ActivityManager am=app.getSystemService(ActivityManager.class);if(am!=null){ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();am.getMemoryInfo(info);low=info.lowMemory;}}catch(RuntimeException ignored){}
  String reason=ResourcePolicy.pauseReason(core.settings.profile,battery,charging,thermal,false);if(!reason.isEmpty()){stop(reason);return false;}boolean wasPressure=core.memoryGate.waiting();core.memoryGate.observe(low,SystemClock.elapsedRealtime());if(!wasPressure&&core.memoryGate.waiting())RuntimeHealth.record(core.state,RuntimeHealth.Event.MEMORY_PRESSURE);return true;
 }
 void memoryPressure(){if(!core.memoryGate.waiting())RuntimeHealth.record(core.state,RuntimeHealth.Event.MEMORY_PRESSURE);core.memoryGate.signal(SystemClock.elapsedRealtime());}
 void cancelOfflineRead(){
  // These are read-only phases. Never roll back or reissue a pending fill/click.
  RuntimeState.Phase next;
  switch(core.runtime.phase()){
   case INSPECT:case HANDOFF_INSPECT:next=RuntimeState.Phase.MONITOR;break;
   case HANDOFF_HOME_INSPECT:next=RuntimeState.Phase.HANDOFF_HOME;break;
   case HANDOFF_ACK_INSPECT:next=RuntimeState.Phase.HANDOFF_ACK;core.handoff.resetEvidence();break;
   default:return;
  }
  core.inspectSerial++;move(next);invalidateActivity();put(core.state,"stableSince",0);
 }
 boolean networkGate(long now,boolean connected){
  switch(core.connectivity.observe(connected,now,core.settings.recover)){
   case WAIT:if(offlineAt<0){offlineAt=now;RuntimeHealth.record(core.state,RuntimeHealth.Event.NETWORK_WAIT);requireJournal("NETWORK_WAIT");}status("Χωρίς διαθέσιμο δίκτυο — αναμονή");return false;
   case TIMEOUT:stop("Χωρίς δίκτυο — παύση");return false;
   case REVALIDATE:cancelOfflineRead();invalidateActivity();if(offlineAt>=0){long gap=now-offlineAt;if(loading){loadingAt=ViewHealth.shiftDeadlineBase(loadingAt,gap,now);if(recoveryRetryAt>=0)recoveryRetryAt=now+5000L;}if(core.runtime.handoff()>0)core.handoff.rolloverDeadline+=Math.min(gap,86400000L);}offlineAt=-1;resetReadTimers();put(core.state,"unknownSince",0);put(core.state,"staleSince",0);if(core.state.optBoolean("pending"))put(core.state,"sentAt",now);RuntimeHealth.record(core.state,RuntimeHealth.Event.NETWORK_RESTORED);requireJournal("NETWORK_RESTORED");return false;
   default:return true;
  }
 }
 public void tick(){
  if(!canRun())return;long now=SystemClock.elapsedRealtime();
  // Respect the selected duration even if the network or renderer is unavailable.
  // An outstanding mutation still follows its receipt/watchdog path.
  if(!cleanupRunning&&ViewHealth.scheduledPauseDue(sessionDeadline,now,SessionSupervisor.mayRetryDriver(core.runtime.phase()))){stop("Προγραμματισμένη παύση — διατηρήθηκε η συνεδρία");return;}
  if(!resourceGate())return;
  if(cleanupRunning){if(!cleanupSafe())finishCleanup(false);return;}
  if(!projectBound()){stop("Η πολιτική ή ο σύνδεσμος έργου άλλαξε");return;}
  if(ViewHealth.driverGap(lastPulse,now)){RuntimeHealth.record(core.state,RuntimeHealth.Event.DRIVER_GAP);resetReadTimers();invalidateActivity();if(core.runtime.phase()==RuntimeState.Phase.INSPECT){core.inspectSerial++;move(RuntimeState.Phase.MONITOR);}}lastPulse=now;
  // One observation for this synchronous pulse. Asynchronous callbacks and sends
  // continue to obtain a new network observation before accepting or mutating state.
  final boolean connected=networkAvailable();
  if(!connected)cancelOfflineRead();
  if(!networkGate(now,connected)||!hasBrowser())return;
  if(loading&&!recoveryGate(now))return;
  if(evaluating()){
   if(core.runtime.phase()==RuntimeState.Phase.INSPECT&&maybeRecoverHung(now))return;
   if(ViewHealth.readWatchdog(evaluatingSince,now)){
    switch(core.runtime.phase()){
     case INSPECT:core.inspectSerial++;move(RuntimeState.Phase.MONITOR);resetReadTimers();invalidateActivity();RuntimeHealth.record(core.state,RuntimeHealth.Event.READ_RETRY);inspectionRetries++;if(++invalidReads>3)recover();return;
     case HANDOFF_INSPECT:core.inspectSerial++;move(RuntimeState.Phase.MONITOR);resetReadTimers();return;
     case HANDOFF_HOME_INSPECT:core.inspectSerial++;move(RuntimeState.Phase.HANDOFF_HOME);return;
     case HANDOFF_ACK_INSPECT:core.inspectSerial++;move(RuntimeState.Phase.HANDOFF_ACK);core.handoff.resetEvidence();return;
     default:break;
    }
   }
   if(ViewHealth.age(evaluatingSince,now)>=900000L){
    if(core.runtime.phase()==RuntimeState.Phase.HANDOFF_FILL&&core.state.optBoolean("handoffClickRequested")){core.inspectSerial++;move(RuntimeState.Phase.HANDOFF_ACK);requireJournal("HANDOFF_CLICK_TIMEOUT");}
    else if(core.runtime.phase()==RuntimeState.Phase.AUTO_CLICK&&"CLICK_REQUESTED".equals(core.state.optString("operationStage"))){core.inspectSerial++;move(RuntimeState.Phase.MONITOR);put(core.state,"sentAt",now);requireJournal("CLICK_TIMEOUT");}
    else stop("Αμφίβολη ενέργεια — ασφαλής παύση");}
   return;
  }
  if(sessionDeadline>0&&now>=sessionDeadline){stop("Προγραμματισμένη παύση");return;}
  if(core.runtime.handoff()>0){handoff.tickRollover();return;}
  if(!projectRouteAllowed()){stop("Αλλαγή συνομιλίας — παύση");return;}
  if(maybeRecoverStale(now))return;
  if(ViewHealth.useLightLane("GENERATING".equals(core.state.optString("phase")),core.state.optBoolean("recoveryGuard"),sample.optBoolean("valid"),lastFullAt,now))lightTick(now);else inspect(now);
 }
 void invalidateActivity(){sample=new JSONObject();lastFullAt=-1;lastActivityAt=-1;}
 void lightTick(long requested){
  move(RuntimeState.Phase.INSPECT);final int serial=++core.inspectSerial;final LoopBrowserHost expected=host;
  final boolean follow=foreground()&&ViewHealth.followDue(true,core.memoryGate.waiting(),lastFollowAt,requested);if(follow)lastFollowAt=requested;
  expected.evaluate("JSON.stringify(window.__loopchatActivity?.sample("+follow+")||{valid:false})",raw->{
   if(!canRun()||host!=expected||serial!=core.inspectSerial||core.runtime.phase()!=RuntimeState.Phase.INSPECT)return;
   move(RuntimeState.Phase.MONITOR);long now=SystemClock.elapsedRealtime();
   if(!ViewHealth.freshObservation(requested,now)||!networkAvailable()||!projectRouteAllowed()){invalidateActivity();return;}
   try{
    JSONObject next=CoreSendController.parse(raw);
    if(!CoreMonitor.valid(core,next,document)){invalidateActivity();put(core.state,"stableSince",0);LoopService.kick(generation);return;}
    boolean progress=CoreMonitor.accept(core,sample,next,now);sample=next;lastActivityAt=now;lightReads++;
    if(progress)status("Παραγωγή — νέα δραστηριότητα");
   }catch(Exception e){invalidateActivity();}
  });
 }
 void inspect(long now){
  move(RuntimeState.Phase.INSPECT);final int serial=++core.inspectSerial;final LoopBrowserHost expected=host;
  JSONObject cfg=core.settings.decisionConfig(false,true,false,false,dynamicHandoffAllowed(),core.settings.recover&&!core.state.optBoolean("recoveryGuard"));
  // Same production JS engine and probe. No synthetic page visibility or extra submissions.
  final boolean follow=foreground()&&ViewHealth.followDue(true,core.memoryGate.waiting(),lastFollowAt,now);if(follow)lastFollowAt=now;
  final String cleanupOld=cleanupCandidate();
  String cmd=core.receiptCommand.isEmpty()?core.sessionCommand:core.receiptCommand;
  eval(engine+"\nvar snap=inspect("+JSONObject.quote(cmd)+",false),p=snap.p;p.nextPrompt=snap.nextPrompt();var activity=sampleActivity(snap,"+follow+"&&p.route==="+JSONObject.quote(core.sessionRoute)+");if(!activity.valid&&"+follow+"&&p.route==="+JSONObject.quote(core.sessionRoute)+")followLatest(snap);var r=("+(!cleanupOld.isEmpty()&&!core.state.optBoolean("streamGuard")&&core.state.optJSONObject("streamFailure")==null)+"&&cleanupReady(p,"+JSONObject.quote(cleanupOld)+","+JSONObject.quote(core.sessionRoute)+"))?{state:"+core.state+",action:\"cleanup\",reason:\"Επιβεβαιωμένη συνέχεια — καθαρισμός παλιού chat\"}:decide("+core.state+",p,"+now+","+cfg+");r.noDraft=!p.draft&&p.ok&&!p.error&&!p.alertUnconfirmed;r.documentStamp=p.documentStamp;r.user=p.user;r.turn=p.turn;r.revision=p.revision;r.activity=activity;if(r.action==='send')r.nextPrompt=p.nextPrompt;return JSON.stringify(r);",raw->{
   if(!canRun()||host!=expected||serial!=core.inspectSerial||core.runtime.phase()!=RuntimeState.Phase.INSPECT)return;
   move(RuntimeState.Phase.MONITOR);
   if(!ViewHealth.freshObservation(now,SystemClock.elapsedRealtime())){resetReadTimers();if(++staleReads>=4)recover();return;}
   if(!networkAvailable()||!resourceGate())return;
   JSONObject result;try{result=CoreSendController.parse(raw);if(result.optJSONObject("state")==null)throw new IllegalArgumentException();}catch(Exception e){resetReadTimers();if(!ViewHealth.retryInvalidRead(++invalidReads))recover();return;}
   try{
    if(!projectRouteAllowed()){stop("Αλλαγή συνομιλίας — παύση");return;}
    document=result.optString("documentStamp");user=result.optString("user");turn=result.optString("turn");revision=result.optString("revision");
    CoreDecision.accept(core,result);observedNoDraft=result.optBoolean("noDraft");observedAttempt=core.state.optInt("count");invalidReads=0;staleReads=0;inspectionRetries=0;observed(now);fullReads++;
    JSONObject next=result.optJSONObject("activity");if(CoreMonitor.valid(core,next,document)){CoreMonitor.accept(core,sample,next,lastFullAt);sample=next;lastActivityAt=lastFullAt;}else{sample=new JSONObject();lastActivityAt=-1;}
    status(result.optString("reason"));CoreDecision.dispatch(core,result,cleanupOld,SystemClock::elapsedRealtime,this);
   }catch(Exception e){stop("Αδυναμία ανάλυσης — χωρίς επανάληψη");}
  });
 }
 boolean safeObservedRecovery(){
  if(!core.settings.recover||!dynamicHandoffAllowed()||!projectRouteAllowed()||document.isEmpty()||core.state.optBoolean("recoveryGuard")||observedAttempt!=core.state.optInt("count"))return false;
  JSONObject state=core.state;int count=state.optInt("count"),confirmed=state.optInt("confirmed"),phase=core.runtime.handoff();
  boolean pending=state.optBoolean("pending"),waiting=state.optBoolean("waitingNew");
  if(count==0)return NightRecovery.initial(true,true,observedNoDraft,phase,count,confirmed,pending||waiting,state.optString("operationStage"),user,turn,revision,state.optBoolean("sawBusy"));
  if(state.optString("sentRevision").isEmpty())return false;
  return waiting&&NightRecovery.safe(true,true,observedNoDraft,pending,phase,count,confirmed,state.optInt("lastConfirmedAttempt"))||
   NightRecovery.readOnlyUncertain(true,true,observedNoDraft,phase,count,confirmed,pending||waiting,state.optString("operationStage"));
 }
 boolean maybeRecoverStale(long now){
  long age=core.viewHealth.inspectionAge(now);
  if(loading||evaluating()||age<0||age>30000||!networkAvailable()||!safeObservedRecovery())return false;
  String phase=core.state.optString("phase");
  if("GENERATING".equals(phase)&&(lastFullAt<0||now-lastFullAt>10000L||(sample.optBoolean("valid")&&!ViewHealth.recentActivitySample(lastActivityAt,now))))return false;
  long stalled="GENERATING".equals(phase)?core.state.optLong("busySince"):"ACK_PENDING".equals(phase)?core.state.optLong("sentAt"):"WAITING_NEW".equals(phase)?core.state.optLong("staleSince"):0;
  if(!core.nightRecovery.reload(core.state.optInt("count"),ViewHealth.age(stalled,now),now))return false;
  if(prepareRecovery("NIGHT_RELOAD"))host.view().reload();return true;
 }
 boolean maybeRecoverHung(long now){
  if(loading||!networkAvailable()||!safeObservedRecovery()||!core.nightRecovery.hungReload(core.state.optInt("count"),inspectionRetries,core.viewHealth.inspectionAge(now),ViewHealth.age(evaluatingSince,now),now))return false;
  if(prepareRecovery("NIGHT_HUNG_INSPECTION"))host.view().reload();return true;
 }
 public void recover(){
  if(!core.settings.recover||!dynamicHandoffAllowed()||!projectRouteAllowed()||core.runtime.handoff()!=0||core.state.optBoolean("recoveryGuard")||!core.nightRecovery.reload(core.state.optInt("count"),NightRecovery.STALE_MS,SystemClock.elapsedRealtime())){stop("Δεν επιβεβαιώθηκε ασφαλής ανάκτηση");return;}
  if(!prepareRecovery(core.state.optBoolean("streamGuard")?"STREAM_READ_ONLY_RELOAD":"NIGHT_TIMEOUT_RELOAD"))return;host.view().reload();
 }
 boolean prepareRecovery(String event){
  core.inspectSerial++;core.runtime.reset();move(RuntimeState.Phase.MONITOR);invalidateActivity();observedNoDraft=false;inspectionRetries=0;
  CoreRecovery.prepareEvidence(core,event,true,document,user,turn,revision);loading=true;loadingAt=SystemClock.elapsedRealtime();readyAt=0;recoveryRetryAt=-1;recoveryLoadRetries=0;recoveryRebuilt=false;RuntimeHealth.record(core.state,RuntimeHealth.Event.RECOVERY);return requireJournal(event);
 }
 boolean scheduleRecoveryRead(String target){
  if(core.state.optBoolean("streamGuard")||!active()||!core.settings.recover||!dynamicHandoffAllowed()||core.runtime.handoff()!=0||!core.sessionRoute.equals(ClassicBrowser.conversationRoute(target)))return false;
  if(!loading){
   if(!projectRouteAllowed()||core.state.optBoolean("recoveryGuard")||!core.nightRecovery.reload(core.state.optInt("count"),NightRecovery.STALE_MS,SystemClock.elapsedRealtime())||!prepareRecovery("TRANSIENT_PAGE_ERROR"))return false;
  }
  if(recoveryRetryAt>=0)return true;
  if(recoveryLoadRetries>=1)return false;
  recoveryLoadRetries++;recoveryRetryAt=SystemClock.elapsedRealtime()+5000L;readyAt=0;
  status("Ανάκτηση: προσωρινό σφάλμα φόρτωσης — μία ασφαλής επανάληψη ανάγνωσης");return requireJournal("RECOVERY_READ_RETRY");
 }
 boolean recoveryGate(long now){
  if(NightRecovery.loadTimedOut(loadingAt,now)){
   if(!core.state.optBoolean("streamGuard")&&!recoveryRebuilt&&core.state.optBoolean("recoveryGuard")&&core.settings.recover&&projectBound()&&networkAvailable()&&core.nightRecovery.recreate(now)){
    recoveryRebuilt=true;loadingAt=now;readyAt=0;recoveryRetryAt=-1;recoveryLoadRetries=0;
    if(!requireJournal("RECOVERY_REBUILD_VIEW"))return false;
    try{closeBrowser(false);newBrowser(core.sessionRoute);status("Ανάκτηση ίδιας συνομιλίας — χωρίς νέα αποστολή");}catch(RuntimeException e){stop("Αδυναμία επαναδημιουργίας προβολής");}
    return false;
   }
   stop("Η ανάκτηση δεν επιβεβαιώθηκε");return false;
  }
  if(recoveryRetryAt>=0){if(now<recoveryRetryAt)return false;recoveryRetryAt=-1;readyAt=0;host.view().loadUrl(ClassicBrowser.reopenUrl(core.sessionRoute));return false;}
  if(readyAt<=0||now<readyAt)return false;
  if(!projectRouteAllowed()){stop("Αλλαγή διεύθυνσης στην ανάκτηση");return false;}
  loading=false;invalidReads=0;invalidateActivity();put(core.state,"stableSince",0);return requireJournal("NIGHT_PAGE_READY");
 }
 void newBrowser(String route){
  if(hasBrowser())throw new IllegalStateException("Browser already owned");
  host=new LoopBrowserHost(app);BrowserConfiguration.configure(host.view());installClients();host.view().loadUrl(ClassicBrowser.reopenUrl(route));
 }
 boolean allowed(String target){
  if(core.runtime.handoff()==0)return core.sessionRoute.equals(ClassicBrowser.conversationRoute(target));
  String r=ClassicBrowser.pageRoute(target);
  if(core.runtime.handoff()>=2&&core.state.optBoolean("handoffClickRequested")){ClassicBrowser.AckRoute kind=ClassicBrowser.ackRoute(target,core.handoff.rolloverOldRoute,freshRolloverTarget(r));return kind==ClassicBrowser.AckRoute.FRESH||ClassicBrowser.ackWaitOnly(kind);}
  return "/".equals(r)||r.equals(core.sessionRoute);
 }
 void navigation(String target){
  if(!running)return;if(!allowed(target)){stop("Μη αναμενόμενη αλλαγή σελίδας");return;}
  String r=ClassicBrowser.conversationRoute(target);
  if(core.runtime.handoff()>=2&&core.state.optBoolean("handoffClickRequested")&&freshRolloverTarget(r)&&!r.equals(core.state.optString("handoffCandidate"))){put(core.state,"handoffCandidate",r);put(core.state,"handoffTarget","");put(core.state,"handoffReceiptVerified",false);requireJournal("HANDOFF_NAVIGATION_HINT");}
 }
 // Instrumentation-only local pages; no network fallback while this fixture is installed.
 private volatile java.util.Map<String,String> offlinePages;
 void installOfflineFixtures(java.util.Map<String,String> pages){
  if((app.getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)==0||leased||!hasBrowser()||pages==null||pages.isEmpty())throw new IllegalStateException("Offline QA only before lease");
  java.util.HashMap<String,String> copy=new java.util.HashMap<>();
  for(java.util.Map.Entry<String,String> e:pages.entrySet()){
   if(!"https://chatgpt.com/".equals(e.getKey())&&ClassicBrowser.conversationRoute(e.getKey()).isEmpty())throw new IllegalArgumentException("Invalid fixture route");
   if(e.getValue()==null)throw new IllegalArgumentException("Missing fixture");
   copy.put(e.getKey(),e.getValue());
  }
  offlinePages=java.util.Collections.unmodifiableMap(copy);installClients();
 }
 void installClients(){
  host.installClients(new WebViewClient(){
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
    java.util.Map<String,String> local=offlinePages;if(local==null)return null;
    String page=r.isForMainFrame()?local.get(r.getUrl().toString()):null;
    byte[] bytes=(page==null?"":page).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    return new WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(bytes));
   }
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){if(!r.isForMainFrame())return false;if(allowed(r.getUrl().toString()))return false;stop("Εξωτερική ή μη εγκεκριμένη πλοήγηση — παύση");return true;}
   @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){if(hasBrowser()&&host.owns(v))navigation(url);}
   @Override public void doUpdateVisitedHistory(WebView v,String url,boolean reload){if(hasBrowser()&&host.owns(v))navigation(url);}
   @Override public void onPageFinished(WebView v,String url){if(hasBrowser()&&host.owns(v)&&running){navigation(url);if(loading&&recoveryRetryAt<0&&allowed(url))readyAt=SystemClock.elapsedRealtime()+5000;}}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(hasBrowser()&&host.owns(v)&&r.isForMainFrame()){if(ViewHealth.transientLoadError(e.getErrorCode())&&scheduleRecoveryRead(r.getUrl().toString()))return;stop("Σφάλμα φόρτωσης — χωρίς νέα αποστολή");}}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(hasBrowser()&&host.owns(v)&&r.isForMainFrame()){if(ViewHealth.transientHttpError(e.getStatusCode())&&scheduleRecoveryRead(r.getUrl().toString()))return;stop(ConnectivityGate.httpReason(e.getStatusCode()));}}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){if(hasBrowser()&&host.owns(v))rendererGone(v.getUrl(),detail);return true;}
  },new WebChromeClient(),Build.VERSION.SDK_INT>=29?new WebViewRenderProcessClient(){
   @Override public void onRenderProcessUnresponsive(WebView v,WebViewRenderProcess process){if(hasBrowser()&&host.owns(v)&&rendererUnresponsiveAt<0)rendererUnresponsiveAt=SystemClock.elapsedRealtime();}
   @Override public void onRenderProcessResponsive(WebView v,WebViewRenderProcess process){if(hasBrowser()&&host.owns(v))rendererUnresponsiveAt=-1;}
  }:null);
 }
 void rendererGone(String oldUrl,RenderProcessGoneDetail detail){
  RuntimeHealth.record(core.state,RuntimeHealth.Event.RENDERER_LOSS);put(core.state,"lastRendererExit",detail.didCrash()?"CRASH":"KILLED");
  String restore=core.sessionRoute;boolean ack=false,ok=false;
  boolean cleanupInterrupted=cleanupRunning;cleanupRunning=false;cleanupHost=null;cleanupCommand="";
  closeBrowser(true); // A dead view must never pass through normal stopLoading teardown.
  if(cleanupInterrupted&&!requireJournal("CLEANUP_UNCONFIRMED"))return;
  if(running&&core.settings.recover&&dynamicHandoffAllowed()){
   if(core.runtime.handoff()>=2&&core.state.optBoolean("handoffClickRequested")){
    navigation(oldUrl);String candidate=core.state.optString("handoffCandidate");
    if(running&&freshRolloverTarget(candidate)){restore=candidate;ack=true;core.inspectSerial++;if(core.runtime.phase()==RuntimeState.Phase.HANDOFF_FILL||core.runtime.phase()==RuntimeState.Phase.HANDOFF_ACK_INSPECT)move(RuntimeState.Phase.HANDOFF_ACK);core.handoff.resetEvidence();put(core.state,"handoffTarget","");put(core.state,"handoffReceiptVerified",false);ok=requireJournal("HANDOFF_RENDERER_RECOVERY");}
   }else if(core.runtime.handoff()==0&&core.sessionRoute.equals(ClassicBrowser.conversationRoute(oldUrl))&&(core.runtime.phase()==RuntimeState.Phase.MONITOR||core.runtime.phase()==RuntimeState.Phase.INSPECT||core.runtime.phase()==RuntimeState.Phase.AUTO_CLICK||core.runtime.phase()==RuntimeState.Phase.AUTO_FILL))ok=prepareRecovery("NIGHT_PROJECT_RENDERER_LOST");
  }
  if(!ok){stop("Τερματισμός renderer — χωρίς επανάληψη");return;}
  long delay=core.nightRecovery.deadRendererDelay(SystemClock.elapsedRealtime());put(core.state,"rendererRetryStreak",core.nightRecovery.deadRendererStreak());if(!requireJournal("RENDERER_RECREATE_WAIT"))return;
  final String route=restore;final boolean handoffAck=ack;post(()->{if(!canRun()||hasBrowser())return;if(handoffAck)core.handoff.rolloverDeadline=Math.max(core.handoff.rolloverDeadline,SystemClock.elapsedRealtime()+120000L);else loadingAt=SystemClock.elapsedRealtime();try{newBrowser(route);}catch(RuntimeException e){stop("Αδυναμία επαναδημιουργίας προβολής");}},delay);
 }
 void closeBrowser(boolean dead){LoopBrowserHost old=host;host=null;rendererUnresponsiveAt=-1;if(old!=null){if(dead)old.rendererGone();else old.close();}}
}
