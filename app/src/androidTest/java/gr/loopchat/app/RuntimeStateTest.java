package gr.loopchat.app;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static gr.loopchat.app.RuntimeState.Phase.*;

@RunWith(AndroidJUnit4.class)
public class RuntimeStateTest {
 @Test public void normalAndManualLifecycle(){
  RuntimeState s=new RuntimeState();
  assertFalse(s.active());assertFalse(s.evaluating());
  s.move(MONITOR);s.move(INSPECT);assertTrue(s.evaluating());s.move(MONITOR);
  s.move(AUTO_FILL);s.move(AUTO_CLICK);s.move(AUTO_CLICK);s.move(MONITOR);
  assertTrue(s.active());assertFalse(s.evaluating());s.reset();
  s.move(MANUAL_FILL);assertFalse(s.active());assertTrue(s.evaluating());
  s.move(MANUAL_CLICK);s.move(MANUAL_ACK);s.reset();assertEquals(IDLE,s.phase());
 }
 @Test public void handoffLifecycle(){
  RuntimeState s=new RuntimeState();s.move(MONITOR);s.move(HANDOFF_INSPECT);s.move(HANDOFF_HOME);
  assertEquals(1,s.handoff());assertFalse(s.evaluating());s.move(HANDOFF_HOME_INSPECT);s.move(HANDOFF_HOME);
  s.move(HANDOFF_HOME_INSPECT);s.move(HANDOFF_FILL);assertEquals(2,s.handoff());s.move(HANDOFF_ACK);
  assertEquals(3,s.handoff());assertFalse(s.evaluating());s.move(HANDOFF_ACK_INSPECT);s.move(HANDOFF_ACK);
  s.move(HANDOFF_ACK_INSPECT);s.move(MONITOR);assertEquals(0,s.handoff());
 }
 @Test public void rejectsIllegalTransitionsAndCancelsEveryPhase(){
  RuntimeState s=new RuntimeState();boolean rejected=false;
  try{s.move(AUTO_CLICK);}catch(IllegalStateException e){rejected=true;}assertTrue(rejected);assertEquals(IDLE,s.phase());
  s.move(MONITOR);rejected=false;try{s.move(HANDOFF_ACK);}catch(IllegalStateException e){rejected=true;}assertTrue(rejected);
  s.move(INSPECT);s.reset();assertFalse(s.active());assertFalse(s.evaluating());
 }

 @Test public void watchdogCanReturnOnlyReadAndUnsubmittedFillPhases(){
  RuntimeState s=new RuntimeState();s.move(MONITOR);s.move(AUTO_FILL);s.move(MONITOR);
  s.move(HANDOFF_INSPECT);s.move(MONITOR);s.move(HANDOFF_INSPECT);s.move(HANDOFF_HOME);
  s.move(HANDOFF_HOME_INSPECT);s.move(HANDOFF_FILL);s.move(HANDOFF_HOME);
  s.move(HANDOFF_HOME_INSPECT);s.move(HANDOFF_FILL);s.move(HANDOFF_ACK);s.move(HANDOFF_ACK_INSPECT);s.move(HANDOFF_ACK);
  assertTrue(ViewHealth.readWatchdog(1000,46000));assertFalse(ViewHealth.readWatchdog(1000,45999));
  assertTrue(s.active());assertFalse(s.evaluating());
  assertTrue(RuntimeState.canRollbackReservation(true,false,false,"PREPARED",3,2));
  assertFalse(RuntimeState.canRollbackReservation(true,false,false,"CLICK_REQUESTED",3,2));
  assertFalse(RuntimeState.canRollbackReservation(true,true,false,"PREPARED",3,2));
  assertFalse(RuntimeState.canRollbackReservation(true,false,true,"PREPARED",3,2));
  assertFalse(RuntimeState.canRollbackReservation(false,false,false,"PREPARED",3,2));
  assertFalse(RuntimeState.canRollbackReservation(true,false,false,"PREPARED",3,1));
 }
 @Test public void handoffPollingPacesFullReadsAfterRendererLoss(){
  assertEquals(1500L,ResourcePolicy.handoffPolling(1500L,0,6));
  assertEquals(3000L,ResourcePolicy.handoffPolling(1500L,3,0));
  assertEquals(6000L,ResourcePolicy.handoffPolling(1500L,3,6));
  assertEquals(15000L,ResourcePolicy.handoffPolling(15000L,3,6));
 }
 @Test public void resourcePolicyIsConservative(){
  assertEquals(1500L,ResourcePolicy.polling(ResourcePolicy.Profile.NORMAL,true,false,false));
  assertEquals(10000L,ResourcePolicy.polling(ResourcePolicy.Profile.ECONOMY,true,true,false));
  assertEquals(5000L,ResourcePolicy.polling(ResourcePolicy.Profile.LONG_SESSION,true,true,true));
  assertEquals("",ResourcePolicy.pauseReason(ResourcePolicy.Profile.NORMAL,80,false,0,false));
  assertFalse(ResourcePolicy.pauseReason(ResourcePolicy.Profile.NORMAL,10,false,0,false).isEmpty());
  assertFalse(ResourcePolicy.pauseReason(ResourcePolicy.Profile.ECONOMY,19,false,0,false).isEmpty());
  assertEquals("",ResourcePolicy.pauseReason(ResourcePolicy.Profile.ECONOMY,19,true,0,false));
  assertFalse(ResourcePolicy.pauseReason(ResourcePolicy.Profile.NORMAL,100,true,4,false).isEmpty());
  assertFalse(ResourcePolicy.pauseReason(ResourcePolicy.Profile.NORMAL,100,true,0,true).isEmpty());
  assertEquals(ResourcePolicy.Profile.NORMAL,ResourcePolicy.parse("bad"));
 }
 @Test public void evidenceHashMatchesKnownVectorAndRejectsOversize()throws Exception{
  byte[] abc="abc".getBytes(java.nio.charset.StandardCharsets.UTF_8);
  String expected="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
  EvidenceStore.Result result=EvidenceStore.hash(new java.io.ByteArrayInputStream(abc),3);
  assertEquals(expected,result.sha256);assertEquals(3L,result.size);
  assertTrue(EvidenceStore.record("QA","fixture",expected,result).getBoolean("match"));
  assertFalse(EvidenceStore.record("QA","fixture","0".repeat(64),result).getBoolean("match"));
  assertFalse(EvidenceStore.validExpected("fake"));
  boolean rejected=false;try{EvidenceStore.hash(new java.io.ByteArrayInputStream(abc),2);}catch(java.io.IOException e){rejected=true;}assertTrue(rejected);
 }

 @Test public void connectivityWaitRevalidateAndTimeout(){
  ConnectivityGate gate=new ConnectivityGate();
  assertEquals(ConnectivityGate.Result.READY,gate.observe(true,100));
  assertEquals(ConnectivityGate.Result.WAIT,gate.observe(false,200));
  assertTrue(gate.offline());
  assertEquals(ConnectivityGate.Result.WAIT,gate.observe(false,900199));
  assertEquals(ConnectivityGate.Result.TIMEOUT,gate.observe(false,900200));
  assertEquals(ConnectivityGate.Result.REVALIDATE,gate.observe(true,900300));
  assertFalse(gate.offline());
  assertEquals(ConnectivityGate.Result.READY,gate.observe(true,900400));
  gate.observe(false,1000000);gate.reset();assertEquals(ConnectivityGate.Result.READY,gate.observe(true,1000001));
  assertTrue(ConnectivityGate.httpReason(429).contains("χωρίς επανάληψη"));
  assertTrue(ConnectivityGate.httpReason(401).contains("σύνδεσης"));
  assertTrue(ConnectivityGate.httpReason(403).contains("πρόσβασης"));
 }

 @Test public void projectPolicyEnforcesLocalActions()throws Exception{
  ProjectPolicy legacy=ProjectPolicy.read(new org.json.JSONObject());
  assertEquals("",legacy.startBlock(true));assertEquals("",legacy.sendBlock(false));assertTrue(legacy.rollover(true));
  ProjectPolicy restricted=ProjectPolicy.read(new org.json.JSONObject().put("allowAuto",false).put("allowManual",true));
  assertFalse(restricted.startBlock(false).isEmpty());assertFalse(restricted.sendBlock(false).isEmpty());assertEquals("",restricted.sendBlock(true));assertFalse(restricted.rollover(true));
  ProjectPolicy scoped=ProjectPolicy.read(new org.json.JSONObject().put("allowBackground",false).put("allowHandoff",false).put("allowManual",false));
  assertEquals("",scoped.startBlock(false));assertFalse(scoped.startBlock(true).isEmpty());assertFalse(scoped.sendBlock(true).isEmpty());assertFalse(scoped.rollover(true));assertFalse(legacy.fingerprint().equals(scoped.fingerprint()));
 }
 @Test public void evidenceCountsLatestDistinctArtifacts()throws Exception{
  org.json.JSONArray items=new org.json.JSONArray();
  items.put(new org.json.JSONObject().put("project","A").put("label","one").put("match",true).put("time",1));
  items.put(new org.json.JSONObject().put("project","A").put("label","one").put("match",false).put("time",2));
  items.put(new org.json.JSONObject().put("project","A").put("label","two").put("match",true).put("time",3));
  items.put(new org.json.JSONObject().put("project","A").put("label","two").put("match",true).put("time",4));
  items.put(new org.json.JSONObject().put("project","B").put("label","one").put("match",true).put("time",5));
  EvidenceStore.Summary a=EvidenceStore.summarize(items,"A");
  assertEquals(2,a.unique);assertEquals(1,a.matched);assertEquals(1,a.failed);assertEquals(4L,a.lastMatchAt);
  assertEquals(1,EvidenceStore.summarize(items,"B").matched);
 }

 @Test public void enduranceWatchdogCadenceAndOfflineBudget(){
  assertTrue(ViewHealth.followDue(true,false,-1,100));
  assertFalse(ViewHealth.followDue(true,false,100,4099));
  assertTrue(ViewHealth.followDue(true,false,100,4100));
  assertFalse(ViewHealth.followDue(false,false,100,12099));
  assertTrue(ViewHealth.followDue(false,false,100,12100));
  assertFalse(ViewHealth.followDue(false,true,100,99999));
  assertTrue(ViewHealth.leaseDue(false,100,101));
  assertFalse(ViewHealth.leaseDue(true,100,600099));
  assertTrue(ViewHealth.leaseDue(true,100,600100));
  assertTrue(ViewHealth.leaseDue(true,100,99));
  assertEquals(1100L,ViewHealth.shiftDeadlineBase(100,1000,1500));
  assertEquals(1500L,ViewHealth.shiftDeadlineBase(100,2000,1500));
  assertEquals(-1L,ViewHealth.shiftDeadlineBase(-1,2000,1500));
  assertFalse(ViewHealth.retryInvalidRead(0));assertTrue(ViewHealth.retryInvalidRead(1));
  assertTrue(ViewHealth.retryInvalidRead(3));assertFalse(ViewHealth.retryInvalidRead(4));
 }
 @Test public void enduranceReadFailuresAndTransientErrors(){
  assertFalse(ViewHealth.delayedReadLimit(3,180000));assertFalse(ViewHealth.delayedReadLimit(4,179999));assertTrue(ViewHealth.delayedReadLimit(4,180000));assertFalse(ViewHealth.delayedReadLimit(4,-1));
  assertTrue(ViewHealth.transientLoadError(-2));assertTrue(ViewHealth.transientLoadError(-6));assertTrue(ViewHealth.transientLoadError(-7));assertTrue(ViewHealth.transientLoadError(-8));
  assertFalse(ViewHealth.transientLoadError(-11));assertFalse(ViewHealth.transientLoadError(-9));
  assertTrue(ViewHealth.transientHttpError(502));assertTrue(ViewHealth.transientHttpError(503));assertTrue(ViewHealth.transientHttpError(504));
  assertFalse(ViewHealth.transientHttpError(401));assertFalse(ViewHealth.transientHttpError(403));assertFalse(ViewHealth.transientHttpError(429));
 }
 @Test public void deepIdleAndDriverGapPolicy(){
  assertTrue(ViewHealth.idleBlocksNetwork(true,false));assertFalse(ViewHealth.idleBlocksNetwork(true,true));assertFalse(ViewHealth.idleBlocksNetwork(false,false));assertFalse(ViewHealth.idleBlocksNetwork(false,true));
  assertFalse(ViewHealth.driverGap(-1,60000));assertFalse(ViewHealth.driverGap(100,60099));assertTrue(ViewHealth.driverGap(100,60100));assertFalse(ViewHealth.driverGap(100,99));
 }
 @Test public void freshnessIsNotCompletion(){
  ViewHealth h=new ViewHealth();assertEquals(-1L,h.inspectionAge(1000));
  h.observed(1000);assertEquals(2000L,h.inspectionAge(3000));
  assertFalse(ViewHealth.possiblyStale(true,1000,300999));
  assertTrue(ViewHealth.possiblyStale(true,1000,301000));
  assertFalse(ViewHealth.possiblyStale(false,1000,301000));
  assertFalse(ViewHealth.possiblyStale(true,0,500000));
  assertTrue(ViewHealth.notice(true,1000,301000).contains("Ίσως"));
  h.reset();assertEquals(-1L,h.inspectionAge(5000));
 }
 @Test public void retryOnlyForegroundReadOnlyInspection(){
  assertFalse(ViewHealth.retryReadOnly(false,true,1000,46000));
  assertFalse(ViewHealth.retryReadOnly(true,false,1000,46000));
  assertFalse(ViewHealth.retryReadOnly(true,true,1000,45999));
  assertTrue(ViewHealth.retryReadOnly(true,true,1000,46000));
  RuntimeState s=new RuntimeState();s.move(MONITOR);s.move(INSPECT);s.move(MONITOR);
  assertTrue(s.active());assertFalse(s.evaluating());
 }

 @Test public void delayedInspectionCannotAuthorizeNextAction(){
  assertTrue(ViewHealth.freshObservation(1000,1000));
  assertTrue(ViewHealth.freshObservation(1000,16000));
  assertFalse(ViewHealth.freshObservation(1000,16001));
  assertFalse(ViewHealth.freshObservation(1000,999));
  assertFalse(ViewHealth.freshObservation(-1,1000));
  assertFalse(ViewHealth.freshObservation(1000,900000));
 }

 @Test public void memoryPressureSlowsPollingAndRecovers(){
  MemoryGate g=new MemoryGate();
  assertEquals(MemoryGate.Result.READY,g.observe(false,100));
  assertEquals(1500L,g.polling(1500));
  g.signal(200);assertTrue(g.waiting());
  assertEquals(MemoryGate.Result.PRESSURE,g.observe(false,300));
  assertEquals(15000L,g.polling(1500));
  assertEquals(MemoryGate.Result.PRESSURE,g.observe(false,30299));
  assertEquals(MemoryGate.Result.RECOVERED,g.observe(false,30300));
  assertFalse(g.waiting());
  assertEquals(1500L,g.polling(1500));
 }
 @Test public void repeatedMemoryPressureRestartsHealthyWindow(){
  MemoryGate g=new MemoryGate();
  assertEquals(MemoryGate.Result.PRESSURE,g.observe(true,100));
  assertEquals(MemoryGate.Result.PRESSURE,g.observe(false,200));
  g.signal(29000);
  assertEquals(MemoryGate.Result.PRESSURE,g.observe(false,30000));
  assertEquals(MemoryGate.Result.PRESSURE,g.observe(false,59999));
  assertEquals(MemoryGate.Result.RECOVERED,g.observe(false,60000));
 }
 @Test public void prolongedMemoryPressureRemainsAdvisory(){
  MemoryGate g=new MemoryGate();g.signal(100);
  assertEquals(MemoryGate.Result.PRESSURE,g.observe(true,900100));
  assertEquals(MemoryGate.Result.PRESSURE,g.observe(true,28800100));
  assertEquals(15000L,g.polling(1500));
  assertEquals(20000L,g.polling(20000));
  g.reset();assertEquals(MemoryGate.Result.READY,g.observe(false,28800101));
 }

 @Test public void nightRecoveryRequiresConfirmedReceiptAndSameRoute(){
  assertTrue(NightRecovery.safe(true,true,true,false,0,1,1,1));
  assertFalse(NightRecovery.safe(false,true,true,false,0,1,1,1));
  assertFalse(NightRecovery.safe(true,false,true,false,0,1,1,1));
  assertFalse(NightRecovery.safe(true,true,false,false,0,1,1,1));
  assertFalse(NightRecovery.safe(true,true,true,true,0,1,1,1));
  assertFalse(NightRecovery.safe(true,true,true,false,1,1,1,1));
  assertFalse(NightRecovery.safe(true,true,true,false,0,2,1,1));
  assertFalse(NightRecovery.safe(true,true,true,false,0,1,1,0));
  assertFalse(NightRecovery.safe(true,true,true,false,0,0,0,0));
 }
 @Test public void deadRendererRecoveryIsIndependentOfVoluntaryCooldown(){
  NightRecovery n=new NightRecovery();long t=1000000;
  assertTrue(n.recreate(t));assertFalse(n.recreate(t+1));
  assertEquals(1000L,n.deadRendererDelay(t));assertEquals(2000L,n.deadRendererDelay(t+10000));assertEquals(4000L,n.deadRendererDelay(t+20000));
  for(int i=0;i<20;i++)assertTrue(n.deadRendererDelay(t+21000+i*1000)<=120000L);
  assertEquals(120000L,n.deadRendererDelay(t+50000));assertEquals(1000L,n.deadRendererDelay(t+350000));assertEquals(1,n.deadRendererStreak());
 }
 @Test public void nightRecoveryBudget(){
  NightRecovery n=new NightRecovery();long t=1000000;
  assertFalse(n.reload(1,899999,t));assertTrue(n.reload(1,900000,t));
  assertFalse(n.reload(1,900000,t+300000));assertFalse(n.reload(2,900000,t+299999));
  assertTrue(n.reload(2,900000,t+300000));assertTrue(n.reload(3,900000,t+600000));
  assertFalse(n.reload(4,900000,t+900000));assertTrue(n.reload(4,900000,t+3600000));
  assertTrue(n.recreate(t));assertFalse(n.recreate(t+1));assertTrue(n.recreate(t+300000));assertFalse(n.recreate(t+600000));
  assertFalse(NightRecovery.loadTimedOut(t,t+119999));assertTrue(NightRecovery.loadTimedOut(t,t+120000));
 }
 @Test public void authorizedNightNetworkOutageRemainsRecoverable(){
  ConnectivityGate g=new ConnectivityGate();
  assertEquals(ConnectivityGate.Result.WAIT,g.observe(false,100,true));
  assertEquals(ConnectivityGate.Result.WAIT,g.observe(false,28800100,true));
  assertEquals(ConnectivityGate.Result.REVALIDATE,g.observe(true,28800200,true));
  assertEquals(ConnectivityGate.Result.READY,g.observe(true,28800300,true));
  assertTrue(ViewHealth.retryReadOnly(true,true,100,45100));
  assertFalse(ViewHealth.retryReadOnly(false,true,100,45100));
 }

 @Test public void uncertainRecoveryIsReadOnlyAndBoundToOneAttempt(){
  assertTrue(NightRecovery.readOnlyUncertain(true,true,true,0,1,0,true,"CLICK_OBSERVED"));
  assertTrue(NightRecovery.readOnlyUncertain(true,true,true,0,1,0,true,"CLICK_REQUESTED"));
  assertFalse(NightRecovery.readOnlyUncertain(true,true,true,0,1,0,true,"PREPARED"));
  assertFalse(NightRecovery.readOnlyUncertain(true,true,true,1,1,0,true,"CLICK_OBSERVED"));
  assertFalse(NightRecovery.readOnlyUncertain(true,true,true,0,2,0,true,"CLICK_OBSERVED"));
  assertFalse(NightRecovery.readOnlyUncertain(true,false,true,0,1,0,true,"CLICK_OBSERVED"));
  assertFalse(NightRecovery.readOnlyUncertain(true,true,false,0,1,0,true,"CLICK_OBSERVED"));
  assertFalse(NightRecovery.readOnlyUncertain(true,true,true,0,1,0,false,"CLICK_OBSERVED"));
 }
 @Test public void hungRecoveryRequiresExhaustedReadsAndSharesBudget(){
  NightRecovery n=new NightRecovery();long t=1000000;
  assertFalse(n.hungReload(1,1,180000,45000,t));
  assertFalse(n.hungReload(1,2,179999,45000,t));
  assertFalse(n.hungReload(1,2,180000,44999,t));
  assertTrue(n.hungReload(1,2,180000,45000,t));
  assertFalse(n.reload(1,900000,t+300000));
  assertFalse(n.hungReload(2,2,180000,45000,t+299999));
  assertTrue(n.hungReload(2,2,180000,45000,t+300000));
 }

 @Test public void lightLaneBoundedAndNeverUsedInRecovery(){
  assertEquals(2000L,ResourcePolicy.activityPolling(ResourcePolicy.Profile.NORMAL,true,5000));
  assertEquals(4000L,ResourcePolicy.activityPolling(ResourcePolicy.Profile.NORMAL,false,5000));
  assertEquals(6000L,ResourcePolicy.activityPolling(ResourcePolicy.Profile.LONG_SESSION,false,8000));
  assertEquals(5000L,ResourcePolicy.activityPolling(ResourcePolicy.Profile.ECONOMY,true,10000));
  assertEquals(1500L,ResourcePolicy.activityPolling(ResourcePolicy.Profile.NORMAL,true,1500));
  assertTrue(ViewHealth.useLightLane(true,false,true,100,20099));
  assertFalse(ViewHealth.useLightLane(true,false,true,100,20100));
  assertFalse(ViewHealth.useLightLane(false,false,true,100,200));
  assertFalse(ViewHealth.useLightLane(true,true,true,100,200));
  assertFalse(ViewHealth.useLightLane(true,false,false,100,200));
  assertFalse(ViewHealth.useLightLane(true,false,true,-1,200));
  assertFalse(ViewHealth.useLightLane(true,false,true,200,100));
  assertTrue(ViewHealth.recentActivitySample(100,10100));
  assertFalse(ViewHealth.recentActivitySample(100,10101));
 }
 @Test public void initialRecoveryRequiresNoAttemptAndStableIdentity(){
  assertTrue(NightRecovery.initial(true,true,true,0,0,0,false,"","user:stable","","",false));
  assertTrue(NightRecovery.initial(true,true,true,0,0,0,false,"","","message:stable","partial",true));
  assertFalse(NightRecovery.initial(true,true,true,0,0,0,false,"","","message:stable","partial",false));
  assertFalse(NightRecovery.initial(true,true,true,0,0,0,false,"","mounted:1","mounted:2","partial",true));
  assertFalse(NightRecovery.initial(true,true,true,0,1,0,false,"","user:stable","","",false));
  assertFalse(NightRecovery.initial(true,true,true,0,0,0,true,"","user:stable","","",false));
  assertFalse(NightRecovery.initial(true,true,false,0,0,0,false,"","user:stable","","",false));
  assertFalse(NightRecovery.initial(true,false,true,0,0,0,false,"","user:stable","","",false));
  NightRecovery n=new NightRecovery();assertTrue(n.reload(0,900000,1000000));
  assertFalse(n.reload(0,900000,1300000));assertTrue(n.reload(1,900000,1300000));
 }
}
