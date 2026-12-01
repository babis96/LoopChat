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
}
