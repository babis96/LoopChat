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
 private void seed(String action,String token,String state,long revision){
  assertTrue(isolated.edit().putString(action+":id",token).putString(action+":state",state).putLong("revision",revision).commit());
 }
 @Test public void outcomesAndMissingData(){
  assertEquals("SUCCESS",TermuxResults.state(result(-1,0)));assertEquals("FAILED",TermuxResults.state(result(-1,1)));
  assertEquals("ERROR",TermuxResults.state(result(1,0)));assertEquals("UNKNOWN",TermuxResults.state(new Bundle()));assertEquals("UNKNOWN",TermuxResults.state(null));
 }
 @Test public void batchAndStaleResults(){
  seed("TEST",id,"PENDING",1);
  String second="22222222-2222-2222-2222-222222222222";
  seed("ARCH",second,"UNKNOWN",1);seed("DISK",second,"PENDING",1);seed("SYSTEM",second,"PENDING",1);
  assertTrue(isolated.edit().putString("ARCH:output","prior uncertainty").commit());
  java.util.Map<String,?> before=isolated.getAll();
  assertFalse(TermuxResults.finish(c,TermuxActions.Action.TEST,second,result(-1,0)));
  assertFalse(TermuxResults.finish(c,TermuxActions.Action.ARCH,second,result(-1,0)));
  assertEquals(before,isolated.getAll());
  assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,0)));
  assertFalse(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,0)));
  assertTrue(TermuxResults.pending(c));
  assertTrue(TermuxResults.finish(c,TermuxActions.Action.DISK,second,result(-1,1)));
  assertTrue(TermuxResults.finish(c,TermuxActions.Action.SYSTEM,second,null));
  assertFalse(TermuxResults.pending(c));
  assertEquals("UNKNOWN",isolated.getString("ARCH:state",""));
  assertEquals("prior uncertainty",isolated.getString("ARCH:output",""));
  assertEquals("FAILED",isolated.getString("DISK:state",""));
  assertEquals("UNKNOWN",isolated.getString("SYSTEM:state",""));
  assertEquals(4L,isolated.getLong("revision",0));
  assertTrue(TermuxResults.report(c).contains("TB_ACTION_OK"));
 }
 @Test public void callbackIdentityAndBoundedOutput(){
  Intent a=TermuxActions.callback(c,TermuxActions.Action.TEST,id),b=TermuxActions.callback(c,TermuxActions.Action.ARCH,id);
  assertFalse(a.filterEquals(b));assertEquals(TermuxResultReceiver.class.getName(),a.getComponent().getClassName());
  assertTrue(TermuxResults.bounded("x".repeat(9000)).endsWith("[truncated]"));
 }
 @Test public void receiverProcessesOnlyMatchingPendingResult(){
  seed("TEST",id,"PENDING",1);
  Intent i=TermuxActions.callback(c,TermuxActions.Action.TEST,id).putExtra("result",result(-1,0));
  new TermuxResultReceiver().onReceive(c,i);
  assertFalse(TermuxResults.pending(c));assertTrue(TermuxResults.report(c).contains("SUCCESS"));
 }
 @Test public void connectionTestRequiresExpectedOutput(){
  seed("TEST",id,"PENDING",1);Bundle b=result(-1,0);b.putString("stdout","different");
  assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,id,b));
  assertEquals("FAILED",TermuxResults.states(c)[0]);
  assertEquals(ActionRouter.Next.REVIEW_FAILURE,ActionRouter.choose(TermuxResults.states(c)));
 }
 @Test public void missingIdentityAndExhaustedRevisionPreserveRecords(){
  seed("TEST",id,"PENDING",Long.MAX_VALUE);
  java.util.Map<String,?> before=isolated.getAll();
  assertFalse(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,0)));
  assertEquals(before,isolated.getAll());
  seed("TEST",id,"PENDING",-1);
  before=isolated.getAll();
  assertFalse(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,0)));
  assertEquals(before,isolated.getAll());
  seed("TEST",id,"PENDING",1);
  before=isolated.getAll();
  assertFalse(TermuxResults.finish(c,TermuxActions.Action.TEST,null,result(-1,0)));
  assertFalse(TermuxResults.finish(c,null,id,result(-1,0)));
  assertFalse(TermuxResults.finish(c,TermuxActions.Action.ARCH,id,result(-1,0)));
  assertEquals(before,isolated.getAll());
 }
 @Test public void snapshotArraysAreDefensiveAndSameStatesDoNotRestoreApproval(){
  seed("TEST",id,"PENDING",1);
  assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,1)));
  TermuxResults.Snapshot failed=TermuxResults.snapshot(c);String[] copy=failed.states();copy[0]="SUCCESS";
  assertEquals("FAILED",failed.states()[0]);
  String second="22222222-2222-2222-2222-222222222222";
  seed("TEST",second,"PENDING",3);
  assertTrue(TermuxResults.finish(c,TermuxActions.Action.TEST,second,result(-1,1)));
  assertArrayEquals(failed.states(),TermuxResults.states(c));assertFalse(TermuxResults.matches(c,failed));
  java.util.Map<String,?> before=isolated.getAll();
  assertFalse(TermuxResults.finish(c,TermuxActions.Action.TEST,id,result(-1,0)));
  assertEquals(before,isolated.getAll());
 }
}
