package gr.loopchat.app;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import android.content.Context;
import org.json.*;

@RunWith(AndroidJUnit4.class)
public class SessionJournalTest {
 private SessionJournal journal;
 private Context getContext(){return InstrumentationRegistry.getInstrumentation().getTargetContext();}
 @Before public void setUp()throws Exception{getContext().getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();journal=new SessionJournal(getContext());}
 @After public void tearDown()throws Exception{getContext().getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();}
 private JSONObject state(int count,boolean pending)throws JSONException{return new JSONObject().put("running",true).put("count",count).put("confirmed",Math.max(0,count-1)).put("pending",pending).put("project","QA");}
 static final class HandoffFixture implements CoreHandoffController.Port{
  final LoopCoreSession core=new LoopCoreSession();final CoreHandoffController controller=new CoreHandoffController(core,this);
  final java.util.ArrayList<String> events=new java.util.ArrayList<>();
  String url="https://chatgpt.com/c/source",script="",stopped="";Object host=new Object();int epoch=1,clicks=0,links=0;boolean allowJournal=true,network=true;
  android.webkit.ValueCallback<String> pending;Runnable scheduled;
  HandoffFixture()throws Exception{
   core.sessionRoute="/c/source";core.sessionProject="QA";core.sessionId="fixture";core.sessionCommand="Offline only";core.state.put("count",1).put("confirmed",1).put("running",true);
   core.settings=new CoreSettings(0,0,true,true,true,true,false,ResourcePolicy.Profile.NORMAL,new ProjectPolicy(true,true,true,true));core.runtime.move(RuntimeState.Phase.MONITOR);
  }
  public boolean active(){return core.runtime.active();}public boolean canRun(){return active();}public boolean evaluating(){return core.runtime.evaluating();}public boolean conversation(){return !ClassicBrowser.conversationRoute(url).isEmpty();}public boolean chat(){return url.startsWith("https://chatgpt.com/");}public boolean hasBrowser(){return host!=null;}public boolean dynamic(){return true;}public boolean dynamicHandoffAllowed(){return true;}public boolean freshRolloverTarget(String route){return "/c/target".equals(route);}public boolean resourceGate(){return true;}public boolean networkAvailable(){return network;}public boolean backgroundAllowed(){return true;}
  public int epoch(){return epoch;}public long deadline(){return 0;}public String protocol(){return "Offline fixture";}public String url(){return url;}public Object browserIdentity(){return host;}
  public void move(RuntimeState.Phase phase){core.runtime.move(phase);}public void eval(String js,android.webkit.ValueCallback<String> callback){assertNull(pending);script=js;pending=callback;if(js.startsWith("return JSON.stringify(clickFilled(")){assertTrue(events.contains("HANDOFF_CLICK_INTENT"));clicks++;}}
  public void post(Runnable work,long delay){assertNull(scheduled);scheduled=work;}public void resetReadTimers(){}
  public boolean requireJournal(String event){events.add(event);if(!allowJournal){stop("journal failure");return false;}return true;}public void status(String message){}public void stop(String reason){stopped=reason;core.runtime.reset();epoch++;}
  public void openHome(){assertTrue(events.contains("HANDOFF_START"));url="https://chatgpt.com/";}
  public void observed(long requested){}
  public boolean commitLink(String project,String previous,String next){assertEquals("QA",project);assertEquals("/c/source",previous);assertEquals("/c/target",next);assertTrue(events.contains("HANDOFF_RECEIPT_VERIFIED"));events.add("LINK");links++;return true;}
  public void rememberCommittedRoute(String route){assertTrue(events.contains("HANDOFF_COMMIT"));assertEquals("/c/target",route);}public void hideSubmittedKeyboard(){}public void resetFollow(){}
  void respond(JSONObject response){assertNotNull(pending);android.webkit.ValueCallback<String> callback=pending;pending=null;callback.onReceiveValue(response.toString());}
  void runDelayed(){assertNotNull(scheduled);Runnable work=scheduled;scheduled=null;work.run();}
  void prepare()throws Exception{
   controller.beginRollover();respond(new JSONObject().put("ok",true).put("text","Offline handoff only"));assertEquals(RuntimeState.Phase.HANDOFF_HOME,core.runtime.phase());
   controller.tickRollover();respond(new JSONObject().put("ready",true));respond(new JSONObject().put("ok",true));assertEquals(RuntimeState.Phase.HANDOFF_FILL,core.runtime.phase());
  }
 }
 @Test public void actualHandoffControllerRequiresReceiptBeforeLinkAndNeverReplaysSource()throws Exception{
  HandoffFixture f=new HandoffFixture();f.prepare();f.runDelayed();assertEquals(1,f.clicks);
  f.respond(new JSONObject().put("ok",true).put("freshDocument","doc-a"));assertEquals(RuntimeState.Phase.HANDOFF_ACK,f.core.runtime.phase());
  f.url="https://chatgpt.com/c/source";f.controller.tickRollover();assertNull(f.pending);assertEquals(1,f.clicks);assertEquals(0,f.links);
  f.url="https://chatgpt.com/c/target";JSONObject receipt=new JSONObject().put("ready",true).put("exact",true).put("evidence","exact_handoff_user").put("user","user-a").put("document","doc-b").put("matches",1);
  f.controller.tickRollover();f.respond(receipt);assertEquals(0,f.links);assertEquals("/c/source",f.core.sessionRoute);
  f.controller.tickRollover();f.respond(receipt);assertEquals(1,f.links);assertEquals(1,f.clicks);assertEquals("/c/target",f.core.sessionRoute);assertEquals(2,f.core.state.optInt("count"));assertEquals(2,f.core.state.optInt("confirmed"));assertEquals(RuntimeState.Phase.MONITOR,f.core.runtime.phase());
  assertTrue(f.events.indexOf("HANDOFF_RECEIPT_VERIFIED")<f.events.indexOf("LINK"));assertTrue(f.events.indexOf("LINK")<f.events.indexOf("HANDOFF_COMMIT"));
 }
 @Test public void handoffDelayedClickRejectsStaleHostGenerationAndFailedJournal()throws Exception{
  HandoffFixture host=new HandoffFixture();host.prepare();host.host=new Object();host.runDelayed();assertEquals(0,host.clicks);assertNull(host.pending);
  HandoffFixture serial=new HandoffFixture();serial.prepare();serial.core.inspectSerial++;serial.runDelayed();assertEquals(0,serial.clicks);
  HandoffFixture journal=new HandoffFixture();journal.prepare();journal.allowJournal=false;journal.runDelayed();assertEquals(0,journal.clicks);assertEquals("journal failure",journal.stopped);
 }
 @Test public void handoffReadCallbacksWaitForNetworkBeforeNavigationFillOrCommit()throws Exception{
  HandoffFixture source=new HandoffFixture();source.controller.beginRollover();source.network=false;
  source.respond(new JSONObject().put("ok",true).put("text","Offline handoff only"));
  assertEquals(RuntimeState.Phase.MONITOR,source.core.runtime.phase());assertEquals("https://chatgpt.com/c/source",source.url);assertEquals(0,source.clicks);
  HandoffFixture home=new HandoffFixture();home.controller.beginRollover();home.respond(new JSONObject().put("ok",true).put("text","Offline handoff only"));
  home.controller.tickRollover();home.network=false;home.respond(new JSONObject().put("ready",true));
  assertEquals(RuntimeState.Phase.HANDOFF_HOME,home.core.runtime.phase());assertNull(home.pending);assertEquals(0,home.clicks);
  HandoffFixture ack=new HandoffFixture();ack.prepare();ack.runDelayed();ack.respond(new JSONObject().put("ok",true).put("freshDocument","doc-a"));
  ack.url="https://chatgpt.com/c/target";JSONObject receipt=new JSONObject().put("ready",true).put("exact",true).put("evidence","exact_handoff_user").put("user","user-a").put("document","doc-b").put("matches",1);
  ack.controller.tickRollover();ack.respond(receipt);ack.controller.tickRollover();ack.network=false;ack.respond(receipt);
  assertEquals(0,ack.links);assertEquals(1,ack.clicks);assertEquals(RuntimeState.Phase.HANDOFF_ACK,ack.core.runtime.phase());
  ack.network=true;ack.controller.tickRollover();ack.respond(receipt);assertEquals(0,ack.links);ack.controller.tickRollover();ack.respond(receipt);assertEquals(1,ack.links);assertEquals(1,ack.clicks);
 }
 @Test public void optionalRetirementRequiresExactAuthorizedCommittedSourceAndSettledReceipt()throws Exception{
  LoopCoreSession core=new LoopCoreSession();core.settings=new CoreSettings(0,0,true,true,true,true,true,ResourcePolicy.Profile.NORMAL,new ProjectPolicy(true,true,true,true));core.runtime.move(RuntimeState.Phase.MONITOR);
  core.sessionRoute="/c/target";core.receiptCommand="fixture command";String old="/c/source";
  core.state.put("count",1).put("confirmed",1).put("lastConfirmedAttempt",1).put("handoffCommittedSource",old).put("cleanupOldRoute",old);
  assertFalse(CoreCleanupPolicy.candidate(core,old,true,true,true));
  core.state.put("cleanupExactAuthorized",true);assertTrue(CoreCleanupPolicy.candidate(core,old,true,true,true));
  assertFalse(CoreCleanupPolicy.candidate(core,old,false,true,true));assertFalse(CoreCleanupPolicy.candidate(core,old,true,false,true));assertFalse(CoreCleanupPolicy.candidate(core,old,true,true,false));
  assertFalse(CoreCleanupPolicy.candidate(core,"/c/other",true,true,true));
  core.state.put("pending",true);assertFalse(CoreCleanupPolicy.candidate(core,old,true,true,true));core.state.put("pending",false);
  core.state.put("recoveryGuard",true);assertFalse(CoreCleanupPolicy.candidate(core,old,true,true,true));core.state.put("recoveryGuard",false);
  core.state.put("lastConfirmedAttempt",0);assertFalse(CoreCleanupPolicy.candidate(core,old,true,true,true));core.state.put("lastConfirmedAttempt",1);
  core.state.remove("cleanupOldRoute");assertFalse(CoreCleanupPolicy.candidate(core,old,true,true,true));
 }
 @Test public void coreHandoffEvidenceRequiresTwoMatchingNonemptyObservations()throws Exception{
  LoopCoreSession a=new LoopCoreSession(),b=new LoopCoreSession();
  assertFalse(a.handoff.observeReceipt("user:a","doc-a"));
  assertFalse(a.handoff.observeReceipt("user:a","doc-b"));
  assertTrue(a.handoff.observeReceipt("user:a","doc-b"));
  assertFalse(a.handoff.observeReceipt("","doc-b"));
  assertFalse(a.handoff.observeReceipt("user:a",""));
  assertFalse(a.handoff.observeReceipt("user:b","doc-b"));
  assertEquals(0,b.handoff.rolloverReadySamples);assertTrue(a.handoff.observeReceipt("user:b","doc-b"));
  a.handoff.resetEvidence();assertFalse(a.handoff.observeReceipt("user:b","doc-b"));
 }
 @Test public void repeatedRendererLossPreservesOriginalReceiptAnchor()throws Exception{
  LoopCoreSession c=new LoopCoreSession();c.state.put("count",1).put("confirmed",0).put("sawBusy",true);
  CoreRecovery.prepareEvidence(c,"NIGHT_PROJECT_RENDERER_LOST",true,"doc-a","user-a","turn-a","rev-a");
  assertTrue(c.state.optBoolean("recoveryGuard"));assertEquals("turn-a",c.state.optString("recoveryTurn"));
  CoreRecovery.prepareEvidence(c,"NIGHT_PROJECT_RENDERER_LOST",true,"","user-b","turn-b","rev-b");
  assertEquals("doc-a",c.state.optString("recoveryDocument"));assertEquals("turn-a",c.state.optString("recoveryTurn"));assertEquals("user-a",c.state.optString("recoveryUser"));assertEquals("rev-a",c.state.optString("recoveryRevision"));assertTrue(c.state.optBoolean("recoverySawBusy"));assertEquals(1,c.state.optInt("count"));assertEquals(0,c.state.optInt("confirmed"));
  CoreRecovery.prepareEvidence(c,"NIGHT_PROJECT_RENDERER_LOST",true,"doc-c","","","");
  assertEquals("doc-c",c.state.optString("recoveryDocument"));assertEquals("turn-a",c.state.optString("recoveryTurn"));
 }
 @Test public void coreDecisionCannotDispatchBeforeJournalOrAfterDeadline()throws Exception{
  LoopCoreSession core=new LoopCoreSession();core.state=new JSONObject().put("running",true).put("sentTurn","turn-a");
  JSONObject result=new JSONObject().put("reason","test").put("action","send").put("nextPrompt","fixture");
  java.util.ArrayList<String> calls=new java.util.ArrayList<>();
  final boolean[] saved={false};final long[] deadline={0};
  CoreDecision.Port p=new CoreDecision.Port(){
   public boolean persist(String reason,boolean running,boolean force){calls.add("journal");return saved[0];}
   public void stop(String reason){calls.add("stop");}public boolean advanceBatch(){calls.add("batch");return false;}public void refreshHealth(){calls.add("health");}
   public long deadline(){return deadline[0];}public void markNotSubmitted(String reason){calls.add("rollback");}
   public void cleanup(String old){calls.add("cleanup");}public void recover(){calls.add("recover");}public void send(String turn,String next){assertEquals("turn-a",turn);assertEquals("fixture",next);calls.add("send");}public void rollover(){calls.add("rollover");}
  };
  CoreDecision.dispatch(core,result,"",()->100,p);assertEquals(java.util.Arrays.asList("journal","stop"),calls);
  calls.clear();saved[0]=true;deadline[0]=100;CoreDecision.dispatch(core,result,"",()->100,p);assertEquals(java.util.Arrays.asList("journal","health","rollback","stop"),calls);
  calls.clear();deadline[0]=0;CoreDecision.dispatch(core,result,"",()->100,p);assertEquals(java.util.Arrays.asList("journal","health","send"),calls);
  calls.clear();core.state.put("running",false);CoreDecision.dispatch(core,result,"",()->100,p);assertEquals(java.util.Arrays.asList("journal","stop"),calls);
 }
 @Test public void coreSettingsAndProgressRemainIndependentOfUi()throws Exception{
  LoopCoreSession core=new LoopCoreSession();core.sessionRoute="/c/qa";core.runtime.move(RuntimeState.Phase.MONITOR);
  CoreSettings cfg=new CoreSettings(3,30,true,true,true,true,false,ResourcePolicy.Profile.NORMAL,new ProjectPolicy(true,true,true,true));
  core.settings=cfg;
  JSONObject decision=cfg.decisionConfig(false,true,false,false,true,true);
  assertEquals(3,decision.getInt("max"));assertTrue(decision.getBoolean("strict"));assertTrue(decision.getBoolean("rollover"));assertTrue(decision.getBoolean("dynamicRollover"));assertTrue(decision.getBoolean("idleRollover"));
  decision.put("max",99);assertEquals(3,cfg.decisionConfig(false,false,false,false,false,false).getInt("max"));
  assertFalse(cfg.decisionConfig(false,false,true,true,false,false).getBoolean("dynamicRollover"));
  CoreSettings denied=new CoreSettings(0,0,true,true,true,true,false,ResourcePolicy.Profile.NORMAL,new ProjectPolicy(true,true,false,true));
  assertFalse(denied.decisionConfig(false,false,false,false,false,false).getBoolean("rollover"));
  JSONObject first=new JSONObject().put("valid",true).put("route","/c/qa").put("documentStamp","doc").put("key","answer").put("content",4).put("height",10).put("scroll",0);
  assertTrue(CoreMonitor.valid(core,first,"doc"));assertFalse(CoreMonitor.valid(core,first,"other"));assertFalse(CoreMonitor.valid(core,null,"doc"));
  CoreJournalWriter.put(core.state,"phase","GENERATING");
  JSONObject next=new JSONObject(first.toString()).put("content",5).put("scroll",1);
  assertTrue(CoreMonitor.accept(core,first,next,1000));assertEquals(1000L,core.state.optLong("busySince"));assertEquals(1000L,core.state.optLong("lastVisualActivity"));
  assertFalse(CoreMonitor.accept(core,next,next,2000));assertEquals(1000L,core.state.optLong("busySince"));
  assertTrue(CoreMonitor.interval(core,ResourcePolicy.Profile.NORMAL,false,1000,next,2000)>0);
 }
 @Test public void extractedCoreSessionsAndJournalWriterPreserveIsolationAndSchema()throws Exception{
  LoopCoreSession a=new LoopCoreSession(),b=new LoopCoreSession();
  assertNotSame(a.state,b.state);assertNotSame(a.runtime,b.runtime);assertNotSame(a.pulse,b.pulse);
  a.sessionId="core-a";a.sessionRoute="/c/core-a";a.sessionProject="QA";a.commandDigest=SessionJournal.digest("private fixture");
  a.sessionCommand="private fixture";a.receiptCommand="private receipt";a.state=state(1,true);
  a.runtime.move(RuntimeState.Phase.MONITOR);assertFalse(b.runtime.active());assertEquals(0,b.state.optInt("count"));
  assertTrue(CoreJournalWriter.save(a,journal,"CORE_INTENT",true,true,"policy",0,true,true,true,0,true,0,0));
  JSONObject read=journal.load(),st=read.getJSONObject("state");
  assertEquals("core-a",read.getString("id"));assertEquals("/c/core-a",read.getString("route"));assertTrue(read.getBoolean("active"));
  assertTrue(st.getBoolean("resumeAuthorized"));assertEquals("policy",st.getString("policyFingerprint"));assertEquals(a.commandDigest,st.getString("commandDigest"));
  assertFalse(read.toString().contains("private fixture"));assertFalse(read.toString().contains("private receipt"));
  int events=read.getJSONArray("events").length();
  assertTrue(CoreJournalWriter.save(a,journal,"CORE_INTENT",true,false,"policy",0,true,true,true,0,true,0,0));
  assertEquals(events,journal.load().getJSONArray("events").length());
  assertTrue(CoreJournalWriter.save(a,journal,"CORE_STOP",false,true,"policy",0,true,true,true,0,true,0,0));
  assertFalse(journal.load().getBoolean("active"));assertFalse(journal.load().getJSONObject("state").getBoolean("resumeAuthorized"));
  assertFalse(CoreJournalWriter.save(b,journal,"EMPTY",true,true,"policy",0,true,true,true,0,true,0,0));
  assertEquals("core-a",journal.load().getString("id"));
 }
 @Test public void testDurablePendingAndRouteIsolation()throws Exception{
  String id=SessionJournal.newId();assertTrue(journal.save(id,"/c/qa-a",state(1,true),0,0,"INTENT",true));
  JSONObject read=new SessionJournal(getContext()).load();
  assertTrue(SessionJournal.recoverable(read,"/c/qa-a"));assertFalse(SessionJournal.recoverable(read,"/c/qa-b"));assertTrue(SessionJournal.ambiguous(read));assertEquals(1,read.getJSONObject("state").getInt("count"));
 }
 @Test public void testRolloverIncompleteRequiresReview()throws Exception{
  String id=SessionJournal.newId();assertTrue(journal.save(id,"/c/qa-a",state(1,false),0,2,"HANDOFF_PREPARE",true));
  assertTrue(SessionJournal.ambiguous(journal.load()));assertFalse(SessionJournal.recoverable(journal.load(),"/c/qa-a"));
 }
 @Test public void testMultipleSessionsAndBoundedEvents()throws Exception{
  String a=SessionJournal.newId(),b=SessionJournal.newId();
  assertTrue(journal.save(a,"/c/qa-a",state(1,true),0,0,"INTENT",true));
  assertTrue(journal.save(b,"/c/qa-b",state(2,false),0,0,"START",true));
  assertEquals(a,journal.loadForRoute("/c/qa-a").getString("id"));assertEquals(b,journal.loadForRoute("/c/qa-b").getString("id"));
  for(int i=0;i<155;i++)assertTrue(journal.save(b,"/c/qa-b",state(i,false),0,0,"EVENT_"+i,true));
  assertEquals(150,journal.load().getJSONArray("events").length());assertEquals(2,journal.archive().length());
 }
 private JSONObject dynamicSnapshot()throws Exception{
  String route="/c/dynamic-review";
  JSONObject s=state(3,true).put("phase","PAUSED").put("configDynamic",true).put("sentDynamic",true)
   .put("lastConfirmedAttempt",2).put("operationStage","CLICK_OBSERVED").put("sentTurn","message:old")
   .put("sentRevision","old-revision").put("sentPromptDigest",SessionJournal.digest("private prompt"));
  assertTrue(journal.save("dynamic-review",route,s,0,0,"STOP",false));return journal.load();
 }
 private JSONObject completedReview()throws Exception{
  return new JSONObject().put("route","/c/dynamic-review").put("ok",true).put("documentReady",true)
   .put("documentStamp","doc-new").put("complete",true).put("editor",true).put("turn","message:new")
   .put("revision","new-revision").put("marker","TB_CONTINUE").put("validNextPrompt",true);
 }
 @Test public void dynamicReviewPreservesCountersWithoutSending()throws Exception{
  JSONObject saved=dynamicSnapshot(),p=completedReview();
  assertTrue(SessionJournal.dynamicReviewable(saved,"/c/dynamic-review"));
  saved.put("active",true); // persisted active flag after process death
  assertTrue(SessionJournal.dynamicReviewable(saved,"/c/dynamic-review"));
  JSONObject reviewed=SessionJournal.reconciledDynamicState(saved,"/c/dynamic-review",p,p);
  assertEquals(3,reviewed.optInt("count"));assertEquals(3,reviewed.optInt("confirmed"));
  assertFalse(reviewed.optBoolean("running"));assertFalse(reviewed.optBoolean("pending"));
  assertEquals("user_reviewed_response",reviewed.optString("receiptEvidence"));
  assertFalse(reviewed.toString().contains("private prompt"));assertEquals(2,saved.getJSONObject("state").optInt("confirmed"));
  assertTrue(journal.save("dynamic-review","/c/dynamic-review",reviewed,0,0,"DYNAMIC_RECEIPT_REVIEWED",false));
  assertFalse(SessionJournal.ambiguous(journal.load()));assertFalse(SessionJournal.dynamicReviewable(journal.load(),"/c/dynamic-review"));
 }
 @Test public void dynamicReviewRejectsStaleOrUnsafeObservations()throws Exception{
  JSONObject saved=dynamicSnapshot(),p=completedReview();String route="/c/dynamic-review";
  assertFalse(SessionJournal.dynamicReviewable(saved,"/c/other"));
  for(String k:new String[]{"busy","draft","error","hidden","alertUnconfirmed","conversationFull"})assertFalse(SessionJournal.dynamicReviewObservation(saved,route,new JSONObject(p.toString()).put(k,true)));
  assertFalse(SessionJournal.dynamicReviewObservation(saved,route,new JSONObject(p.toString()).put("validNextPrompt",false)));
  assertFalse(SessionJournal.dynamicReviewObservation(saved,route,new JSONObject(p.toString()).put("turn","message:old")));
  assertFalse(SessionJournal.dynamicReviewObservation(saved,route,new JSONObject(p.toString()).put("revision","old-revision")));
  assertFalse(SessionJournal.sameDynamicReview(p,new JSONObject(p.toString()).put("documentStamp","other")));
  try{SessionJournal.reconciledDynamicState(saved,route,p,new JSONObject(p.toString()).put("turn","message:changed"));fail("Changed answer");}catch(IllegalArgumentException expected){}
  saved.getJSONObject("state").put("operationStage","PREPARED");assertFalse(SessionJournal.dynamicReviewable(saved,route));
 }
 @Test public void supervisorRestartsOnlyAuthorizedActiveSameProject()throws Exception{
  JSONObject s=state(0,false).put("resumeAuthorized",true).put("configDynamic",true).put("configRollover",true).put("configDuration",0);
  assertTrue(journal.save("supervisor","/c/qa",s,0,0,"SESSION_START",true));JSONObject saved=journal.load();long now=saved.optLong("updated");
  assertTrue(SessionSupervisor.authorized(saved,"QA",now));assertFalse(SessionSupervisor.authorized(saved,"other",now));assertFalse(SessionSupervisor.authorized(saved,"QA",now+SessionSupervisor.MAX_REOPEN_AGE+1));
  assertTrue(journal.save("supervisor","/c/qa",s,0,0,"STOP: manual",false));assertFalse(SessionSupervisor.authorized(journal.load(),"QA",System.currentTimeMillis()));
  for(String key:new String[]{"resumeAuthorized","configDynamic","configRollover"}){JSONObject off=new JSONObject(s.toString()).put(key,false);assertTrue(journal.save("supervisor","/c/qa",off,0,0,"START",true));assertFalse(SessionSupervisor.authorized(journal.load(),"QA",System.currentTimeMillis()));}
  assertTrue(journal.save("supervisor","/c/qa",s.put("configDuration",30),0,0,"START",true));assertFalse(SessionSupervisor.authorized(journal.load(),"QA",System.currentTimeMillis()));
 }
 @Test public void supervisorHandoffRequiresDurableAnchorAndStableReply()throws Exception{
  JSONObject s=state(4,false).put("configDynamic",true).put("handoffClickRequested",true).put("handoffClickObserved",true).put("handoffCandidate","/c/qa-new").put("handoffAnchorRoute","/c/qa-new").put("handoffAnchorTurn","message:new");
  assertTrue(journal.save("handoff","/c/qa-old",s,0,3,"HANDOFF_RESPONSE_ANCHOR",true));JSONObject saved=journal.load();
  JSONObject p=completedReview().put("route","/c/qa-new").put("lastAssistant",true).put("assistantCount",1).put("turnCount",1);
  assertTrue(SessionSupervisor.handoffProof(saved,"/c/qa-new",p));assertFalse(SessionSupervisor.handoffProof(saved,"/c/qa-new",new JSONObject(p.toString()).put("turn","message:foreign")));assertFalse(SessionSupervisor.handoffProof(saved,"/c/qa-new",new JSONObject(p.toString()).put("turnCount",3)));assertFalse(SessionSupervisor.handoffProof(saved,"/c/qa-new",new JSONObject(p.toString()).put("draft",true)));
  assertTrue(SessionSupervisor.same(p,new JSONObject(p.toString())));assertFalse(SessionSupervisor.same(p,new JSONObject(p.toString()).put("revision","other")));
  assertFalse(SessionSupervisor.mayRetryDriver(RuntimeState.Phase.AUTO_CLICK));assertFalse(SessionSupervisor.mayRetryDriver(RuntimeState.Phase.HANDOFF_FILL));assertTrue(SessionSupervisor.mayRetryDriver(RuntimeState.Phase.HANDOFF_ACK_INSPECT));
 }
 @Test public void testCommandFingerprint(){assertEquals(SessionJournal.digest("test"),SessionJournal.digest("test"));assertFalse(SessionJournal.digest("test").equals(SessionJournal.digest("other")));}

 @Test public void testQueueDueAndDone()throws Exception{
  JSONObject a=ProjectQueue.item("QA","ready",100),b=ProjectQueue.item("QA","later",1000);JSONArray items=new JSONArray().put(a).put(b);
  assertEquals(1,ProjectQueue.dueCount(items,500));
  JSONArray completed=ProjectQueue.update(items,a.getString("id"),false);
  assertEquals(0,ProjectQueue.dueCount(completed,500));
  assertTrue(completed.getJSONObject(0).getBoolean("done"));
  assertEquals(1,ProjectQueue.update(completed,b.getString("id"),true).length());
 }
 @Test public void testProjectContextRequiresOptIn()throws Exception{
  Context c=getContext();android.content.SharedPreferences prefs=c.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
  String previous=prefs.getString("current","LoopChat"),name="QA-"+SessionJournal.newId();
  try{JSONObject j=new JSONObject().put("mode","Design").put("mission","Fixture mission");assertTrue(prefs.edit().putString("current",name).putString("project:"+name,j.toString()).commit());
   assertEquals("base",ProjectNotes.commandFor(c,"base",false));
   String prompt=ProjectNotes.commandFor(c,"base",true);assertTrue(prompt.startsWith("base"));assertTrue(prompt.contains("Fixture mission"));assertTrue(prompt.contains("Design only."));
  }finally{prefs.edit().putString("current",previous).remove("project:"+name).commit();}
 }

 @Test public void testHandoffReconciliationRequiresRecordedTarget()throws Exception{
  String id=SessionJournal.newId();JSONObject old=state(4,false).put("handoffTarget","/c/qa-new").put("observedCompleted",3);
  assertTrue(journal.save(id,"/c/qa-old",old,1,3,"HANDOFF_TARGET_OBSERVED",false));
  JSONObject saved=journal.load();
  assertTrue(SessionJournal.handoffReviewable(saved,"/c/qa-new"));
  assertFalse(SessionJournal.handoffReviewable(saved,"/c/qa-other"));
  assertFalse(SessionJournal.handoffReviewable(saved,"/c/qa-old"));
  JSONObject recovered=SessionJournal.reconciledHandoffState(saved,"/c/qa-new");
  assertEquals(5,recovered.getInt("count"));assertEquals(3,recovered.getInt("confirmed"));
  assertEquals(3,recovered.getInt("observedCompleted"));assertTrue(recovered.getBoolean("pending"));assertFalse(recovered.getBoolean("running"));
  assertTrue(journal.save(id,"/c/qa-new",recovered,2,0,"HANDOFF_REVIEWED",false));
  assertTrue(SessionJournal.recoverable(journal.load(),"/c/qa-new"));assertTrue(SessionJournal.ambiguous(journal.load()));
  assertFalse(SessionJournal.handoffReviewable(journal.load(),"/c/qa-new"));
 }

 @Test public void projectCandidateSurvivesProcessRestartWithoutClaimingReceipt()throws Exception{
  String id=SessionJournal.newId();
  JSONObject old=state(4,false).put("configDynamic",true).put("handoffClickRequested",true).put("handoffCandidate","/c/new").put("handoffMode","capacity-reconcile").put("handoffPromptDigest",SessionJournal.digest("private fixture"));
  assertTrue(journal.save(id,"/c/old",old,1,3,"HANDOFF_NAVIGATION_HINT",false));
  JSONObject read=new SessionJournal(getContext()).latestForProject("QA");
  assertEquals("/c/new",SessionJournal.handoffNavigation(read,"QA"));
  assertEquals("",SessionJournal.handoffNavigation(read,"other"));
  assertTrue(SessionJournal.handoffReviewable(read,"/c/new"));
  assertFalse(SessionJournal.handoffReviewable(read,"/c/old"));
  assertTrue(SessionJournal.ambiguous(read));
  assertFalse(read.getJSONObject("state").optBoolean("handoffReceiptVerified"));
  JSONObject recovered=SessionJournal.reconciledHandoffState(read,"/c/new");
  assertEquals(4,recovered.optInt("count"));assertEquals(4,recovered.optInt("confirmed"));
  assertEquals(1,recovered.optInt("retiredUnconfirmed"));assertFalse(recovered.optBoolean("pending"));
  assertEquals("/c/old",recovered.optString("handoffCommittedSource"));
  assertFalse(recovered.toString().contains("private fixture"));
  old.put("handoffClickRequested",false);assertTrue(journal.save(id,"/c/old",old,1,3,"NO_CLICK",false));
  assertEquals("",SessionJournal.handoffNavigation(journal.load(),"QA"));
  old.put("handoffTarget","/c/verified").put("handoffReceiptVerified",true);assertTrue(journal.save(id,"/c/old",old,1,3,"HANDOFF_RECEIPT_VERIFIED",false));
  assertEquals("/c/verified",SessionJournal.handoffNavigation(journal.load(),"QA"));
 }
 @Test public void recreationRestoresNavigationOnlyForMatchingNonterminalSession()throws Exception{
  String id=SessionJournal.newId(),route="/c/qa-reopen";
  JSONObject pending=state(1,true).put("phase","PAUSED");
  assertTrue(journal.save(id,route,pending,0,0,"STOP: recreation",false));
  JSONObject read=journal.load();
  assertEquals(route,SessionJournal.reopenRoute(read,id,route));
  assertEquals("",SessionJournal.reopenRoute(read,"other",route));
  assertEquals("",SessionJournal.reopenRoute(read,id,"/c/other"));
  assertEquals("",SessionJournal.reopenRoute(read,id,"//evil.example"));
  assertTrue(SessionJournal.ambiguous(read));assertFalse(read.optBoolean("active"));
  assertTrue(journal.save(id,route,pending.put("phase","COMPLETED"),0,0,"TB_COMPLETE",false));
  assertEquals("",SessionJournal.reopenRoute(journal.load(),id,route));
  assertTrue(journal.save(id,route,pending.put("phase","PAUSED"),0,2,"HANDOFF",false));
  assertEquals("",SessionJournal.reopenRoute(journal.load(),id,route));
 }
}
