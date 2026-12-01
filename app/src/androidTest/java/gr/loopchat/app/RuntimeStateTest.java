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
}
