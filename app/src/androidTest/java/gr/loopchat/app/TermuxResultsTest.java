package gr.loopchat.app;
import android.content.*;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TermuxResultsTest {
 Context c;String id="11111111-1111-1111-1111-111111111111";
 @Before public void setup(){c=InstrumentationRegistry.getInstrumentation().getTargetContext();c.getSharedPreferences("tb_actions_results_v1",Context.MODE_PRIVATE).edit().clear().commit();}
 @After public void cleanup(){c.getSharedPreferences("tb_actions_results_v1",Context.MODE_PRIVATE).edit().clear().commit();}
 Bundle result(int err,int exit){Bundle b=new Bundle();b.putInt("err",err);b.putInt("exitCode",exit);b.putString("stdout","TB_ACTION_OK");return b;}
 @Test public void outcomesAndMissingData(){assertEquals("SUCCESS",TermuxResults.state(result(-1,0)));assertEquals("FAILED",TermuxResults.state(result(-1,1)));assertEquals("ERROR",TermuxResults.state(result(1,0)));assertEquals("UNKNOWN",TermuxResults.state(new Bundle()));assertEquals("UNKNOWN",TermuxResults.state(null));}
 @Test public void batchAndStaleResults(){assertTrue(TermuxResults.begin(c,TermuxActions.Action.values(),id));assertFalse(TermuxResults.begin(c,TermuxActions.Action.values(),id));assertFalse(TermuxResults.finish(c,TermuxActions.Action.TEST,"other",result(-1,0)));assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,0)));assertFalse(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,0)));assertTrue(TermuxResults.pending(c));TermuxResults.abandon(c);assertFalse(TermuxResults.pending(c));assertFalse(TermuxResults.finish(c,TermuxActions.Action.ARCH,id,result(-1,0)));assertTrue(TermuxResults.report(c).contains("TB_ACTION_OK"));}
 @Test public void callbackIdentityAndBoundedOutput(){Intent a=TermuxActions.callback(c,TermuxActions.Action.TEST,id),b=TermuxActions.callback(c,TermuxActions.Action.ARCH,id);assertFalse(a.filterEquals(b));assertEquals(TermuxResultReceiver.class.getName(),a.getComponent().getClassName());assertTrue(TermuxResults.bounded("x".repeat(9000)).endsWith("[truncated]"));}
 @Test public void receiverProcessesOnlyMatchingPendingResult(){assertTrue(TermuxResults.begin(c,new TermuxActions.Action[]{TermuxActions.Action.TEST},id));Intent i=TermuxActions.callback(c,TermuxActions.Action.TEST,id).putExtra("result",result(-1,0));new TermuxResultReceiver().onReceive(c,i);assertFalse(TermuxResults.pending(c));assertTrue(TermuxResults.report(c).contains("SUCCESS"));}

 @Test public void connectionTestRequiresExpectedOutput(){
  assertTrue(TermuxResults.begin(c,new TermuxActions.Action[]{TermuxActions.Action.TEST},id));
  Bundle b=result(-1,0);b.putString("stdout","different");
  assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,id,b));
  assertEquals("FAILED",TermuxResults.states(c)[0]);
  assertEquals(ActionRouter.Next.REVIEW_FAILURE,ActionRouter.choose(TermuxResults.states(c)));
 }
}
