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
 Context c,base;String ns;SharedPreferences isolated;java.util.Map<String,?> original;
 String id="11111111-1111-1111-1111-111111111111";
 @Before public void setup(){
  base=InstrumentationRegistry.getInstrumentation().getTargetContext();
  original=base.getSharedPreferences("tb_actions_results_v1",Context.MODE_PRIVATE).getAll();
  ns="__qa_termux_results_"+java.util.UUID.randomUUID();
  isolated=base.getSharedPreferences(ns,Context.MODE_PRIVATE);
  c=new ContextWrapper(base){
   @Override public SharedPreferences getSharedPreferences(String name,int mode){
    assertEquals("tb_actions_results_v1",name);return isolated;
   }
  };
  assertTrue(isolated.getAll().isEmpty());
 }
 @After public void cleanup(){
  if(base!=null&&ns!=null)assertTrue(base.deleteSharedPreferences(ns));
  if(base!=null&&original!=null)assertEquals(original,base.getSharedPreferences("tb_actions_results_v1",Context.MODE_PRIVATE).getAll());
 }
 Bundle result(int err,int exit){Bundle b=new Bundle();b.putInt("err",err);b.putInt("exitCode",exit);b.putString("stdout","TB_ACTION_OK");return b;}
 @Test public void outcomesAndMissingData(){assertEquals("SUCCESS",TermuxResults.state(result(-1,0)));assertEquals("FAILED",TermuxResults.state(result(-1,1)));assertEquals("ERROR",TermuxResults.state(result(1,0)));assertEquals("UNKNOWN",TermuxResults.state(new Bundle()));assertEquals("UNKNOWN",TermuxResults.state(null));}
 @Test public void batchAndStaleResults(){
  TermuxActions.Action[] first={TermuxActions.Action.TEST},rest={TermuxActions.Action.ARCH,TermuxActions.Action.DISK,TermuxActions.Action.SYSTEM};
  String second="22222222-2222-2222-2222-222222222222";
  assertTrue(TermuxResults.begin(c,first,id,TermuxResults.snapshot(c)));
  assertFalse(TermuxResults.begin(c,rest,second,TermuxResults.snapshot(c)));
  assertFalse(TermuxResults.finish(c,TermuxActions.Action.TEST,"other",result(-1,0)));
  assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,0)));
  assertFalse(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,0)));
  assertTrue(TermuxResults.begin(c,rest,second,TermuxResults.snapshot(c)));
  assertTrue(TermuxResults.pending(c));assertTrue(TermuxResults.abandon(c,TermuxResults.snapshot(c)));
  assertFalse(TermuxResults.pending(c));assertFalse(TermuxResults.finish(c,TermuxActions.Action.ARCH,second,result(-1,0)));
  assertTrue(TermuxResults.report(c).contains("TB_ACTION_OK"));
 }
 @Test public void callbackIdentityAndBoundedOutput(){Intent a=TermuxActions.callback(c,TermuxActions.Action.TEST,id),b=TermuxActions.callback(c,TermuxActions.Action.ARCH,id);assertFalse(a.filterEquals(b));assertEquals(TermuxResultReceiver.class.getName(),a.getComponent().getClassName());assertTrue(TermuxResults.bounded("x".repeat(9000)).endsWith("[truncated]"));}
 @Test public void receiverProcessesOnlyMatchingPendingResult(){assertTrue(TermuxResults.begin(c,new TermuxActions.Action[]{TermuxActions.Action.TEST},id,TermuxResults.snapshot(c)));Intent i=TermuxActions.callback(c,TermuxActions.Action.TEST,id).putExtra("result",result(-1,0));new TermuxResultReceiver().onReceive(c,i);assertFalse(TermuxResults.pending(c));assertTrue(TermuxResults.report(c).contains("SUCCESS"));}

 @Test public void connectionTestRequiresExpectedOutput(){
  assertTrue(TermuxResults.begin(c,new TermuxActions.Action[]{TermuxActions.Action.TEST},id,TermuxResults.snapshot(c)));
  Bundle b=result(-1,0);b.putString("stdout","different");
  assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,id,b));
  assertEquals("FAILED",TermuxResults.states(c)[0]);
  assertEquals(ActionRouter.Next.REVIEW_FAILURE,ActionRouter.choose(TermuxResults.states(c)));
 }

 @Test public void rejectsUnapprovedSelectionAndStaleRevision(){
  TermuxResults.Snapshot old=TermuxResults.snapshot(c);
  TermuxActions.Action[] first={TermuxActions.Action.TEST};
  assertFalse(TermuxResults.begin(c,new TermuxActions.Action[]{TermuxActions.Action.ARCH},id,old));
  assertTrue(TermuxResults.begin(c,first,id,old));
  TermuxResults.Snapshot pending=TermuxResults.snapshot(c);
  assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,1)));
  assertFalse(TermuxResults.abandon(c,pending));
  assertFalse(TermuxResults.begin(c,first,"22222222-2222-2222-2222-222222222222",old));
  assertFalse(TermuxResults.begin(c,first,id,TermuxResults.snapshot(c)));
 }
 @Test public void snapshotArraysAreDefensiveAndSameStatesDoNotRestoreApproval(){
  TermuxActions.Action[] first={TermuxActions.Action.TEST};String second="22222222-2222-2222-2222-222222222222",third="33333333-3333-3333-3333-333333333333";
  assertTrue(TermuxResults.begin(c,first,id,TermuxResults.snapshot(c)));assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,1)));
  TermuxResults.Snapshot failed=TermuxResults.snapshot(c);String[] copy=failed.states();copy[0]="SUCCESS";assertEquals("FAILED",failed.states()[0]);
  assertTrue(TermuxResults.begin(c,first,second,failed));assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,second,result(-1,1)));
  assertArrayEquals(failed.states(),TermuxResults.states(c));assertFalse(TermuxResults.begin(c,first,third,failed));
 }
}
