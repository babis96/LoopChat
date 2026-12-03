package gr.loopchat.app;
import org.json.*;
import java.util.*;
import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class MissionRecoveryTest {
 interface Checked {void run()throws Exception;}
 private void rejects(Checked c)throws Exception{boolean rejected=false;try{c.run();}catch(IllegalArgumentException|JSONException e){rejected=true;}assertTrue("Must reject invalid input",rejected);}
 private JSONObject mission(String id)throws Exception{return MissionModel.create(id,"Project","Goal","No costs",Arrays.asList("Build","Test"),"");}
 private JSONObject task(String id,String criterion,String... deps)throws Exception{return new JSONObject().put("id",id).put("title","Task "+id).put("criterion",criterion).put("deps",new JSONArray(Arrays.asList(deps))).put("strategy","initial").put("maxAttempts",3).put("approvalRequired",false);}
 private String rawPlan(JSONObject m)throws Exception{return new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("tasks",new JSONArray().put(task("A","C1")).put(task("B","C2")).put(task("C","C2","A","B"))).toString();}
 private JSONObject plan(JSONObject m)throws Exception{return MissionPlan.approve(m,rawPlan(m),8);}
 private JSONObject t(JSONObject m,String id)throws Exception{return MissionPlan.task(m.getJSONObject("plan"),id);}
 private JSONObject event(JSONObject m,String id,String action)throws Exception{return MissionPlan.transition(m,id,action,"User observed "+action);}
 @Test public void existingMissionsAndLegacyPendingPromptsRemainReadable()throws Exception{
  JSONObject m=mission("M");assertEquals("PLAN_REQUIRED",MissionRecovery.inspect(m));assertEquals("REVIEW_ARCHIVE",MissionRecovery.inspect(MissionBackup.restoreDraft(m.toString(),"restored")));
  JSONObject p=plan(m);assertEquals("ROUTE_WORKSPACE",MissionRecovery.inspect(p));JSONObject r=event(p,"A","START");MissionRecovery.validate(r);assertEquals("RESOLVE_TASK",MissionRecovery.inspect(r));assertFalse(r.has("preparedPrompt"));assertTrue(MissionRecovery.notice(r).contains("ανακατασκευάζεται"));assertEquals(MissionPlan.workPrompt(r),MissionRecovery.prepared(r));
 }
 @Test public void invalidGraphAndAttemptsAreRejectedWithoutMutation()throws Exception{
  JSONObject p=plan(mission("M"));JSONObject a=MissionModel.copy(p);a.getJSONObject("plan").put("spent",1);rejects(()->MissionRecovery.validate(a));
  JSONObject b=MissionModel.copy(p);t(b,"A").put("deps",new JSONArray().put("C"));rejects(()->MissionRecovery.validate(b));
  JSONObject c=event(p,"A","START");t(c,"A").put("history",new JSONArray());rejects(()->MissionRecovery.validate(c));
  JSONObject d=MissionModel.copy(p);t(d,"C").put("state","USER_ACCEPTED");rejects(()->MissionRecovery.validate(d));assertEquals("ROUTE_WORKSPACE",MissionRecovery.inspect(p));
 }
 @Test public void unknownAndReviewRoutesPreserveExistingWork()throws Exception{
  JSONObject p=plan(mission("M")),r=event(p,"A","START");JSONObject unknown=event(r,"A","UNKNOWN");assertEquals("RECONCILE_FIRST",MissionRecovery.inspect(unknown));rejects(()->MissionRecovery.prepared(unknown));
  JSONObject report=event(unknown,"A","APPLIED");assertEquals("REVIEW_EXISTING",MissionRecovery.inspect(report));JSONObject accepted=event(report,"A","ACCEPT");assertEquals("ROUTE_WORKSPACE",MissionRecovery.inspect(accepted));
 }
 @Test public void exactPreparedPromptDigestAndRevisionAreBound()throws Exception{
  JSONObject r=event(plan(mission("M")),"A","START");String prompt=MissionPlan.workPrompt(r);MissionRecovery.seal(r,prompt);assertEquals(prompt,MissionRecovery.prepared(new JSONObject(r.toString())));assertTrue(MissionRecovery.notice(r).contains("ακριβές"));
  JSONObject corrupted=MissionModel.copy(r);corrupted.getJSONObject("preparedPrompt").put("text","different");rejects(()->MissionRecovery.prepared(corrupted));
  JSONObject stale=MissionModel.copy(r);stale.put("revision",r.getInt("revision")+1);rejects(()->MissionRecovery.validate(stale));JSONObject changed=MissionModel.copy(r);t(changed,"A").put("title","Changed without revision");rejects(()->MissionRecovery.validate(changed));
 }
 @Test public void batchIdentityAndUncertainAbandonment()throws Exception{
  JSONObject b=MissionBatch.prepare(plan(mission("M")),Arrays.asList("A","B"));MissionRecovery.seal(b,MissionBatch.prompt(b));assertEquals("RESOLVE_BATCH",MissionRecovery.inspect(b));assertEquals(MissionBatch.prompt(b),MissionRecovery.prepared(b));
  JSONObject bad=MissionModel.copy(b);bad.getJSONObject("plan").getJSONObject("batch").getJSONArray("items").getJSONObject(1).put("task","A");rejects(()->MissionRecovery.validate(bad));
  JSONObject u=MissionBatch.abandon(b,"Interrupted");assertEquals("RECONCILE_FIRST",MissionRecovery.inspect(u));assertEquals(2,u.getJSONObject("plan").getInt("spent"));rejects(()->MissionRecovery.prepared(u));
 }
 @Test public void persistedCheckpointSurvivesRestartAndClearsAfterReport()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();String ns="loopchat_recovery_test_v1";MissionStore s=new MissionStore(c,ns);JSONObject m=s.create("QA","Goal","",Arrays.asList("Build","Test"),"");String id=m.getString("id");
  try{JSONObject p=s.approvePlan(id,0,rawPlan(m),8),r=s.taskEvent(id,p.getInt("revision"),"A","START","Start");MissionStore again=new MissionStore(c,ns);assertTrue(r.has("preparedPrompt"));assertEquals(MissionRecovery.prepared(r),MissionRecovery.prepared(again.get(id)));
   JSONObject report=again.taskEvent(id,r.getInt("revision"),"A","REPORT","Observed result");assertFalse(report.has("preparedPrompt"));assertFalse(s.get(id).has("preparedPrompt"));assertEquals("REVIEW_EXISTING",MissionRecovery.inspect(s.get(id)));
   rejects(()->s.taskEvent(id,r.getInt("revision"),"A","REPORT","Duplicate"));
  }finally{c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().remove("mission:"+id).commit();}
 }
 @Test public void corruptedSnapshotCannotBeMutatedAndOriginalIsPreserved()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();String ns="loopchat_recovery_corrupt_test_v1";MissionStore s=new MissionStore(c,ns);JSONObject m=s.create("QA","Goal","",Arrays.asList("Build","Test"),"");String id=m.getString("id");
  try{JSONObject p=s.approvePlan(id,0,rawPlan(m),8);p.getJSONObject("plan").put("spent",4);String corrupt=p.toString();
   c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().putString("mission:"+id,corrupt).commit();
   rejects(()->s.get(id));rejects(()->s.taskEvent(id,p.getInt("revision"),"A","START","Attempt"));assertEquals(corrupt,s.rawSnapshot(id));
  }finally{c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().remove("mission:"+id).commit();}
 }
 @Test public void persistedBatchCanBeInterruptedWithoutReplaying()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();String ns="loopchat_recovery_batch_test_v1";MissionStore s=new MissionStore(c,ns);JSONObject m=s.create("QA","Goal","",Arrays.asList("Build","Test"),"");String id=m.getString("id");
  try{JSONObject p=s.approvePlan(id,0,rawPlan(m),8),b=s.startBatch(id,p.getInt("revision"),Arrays.asList("A","B"));MissionStore again=new MissionStore(c,ns);assertEquals(MissionRecovery.prepared(b),MissionRecovery.prepared(again.get(id)));
   JSONObject u=again.abandonBatch(id,b.getInt("revision"),"Response unavailable");assertFalse(u.has("preparedPrompt"));assertEquals("RECONCILE_FIRST",MissionRecovery.inspect(s.get(id)));assertEquals(2,s.get(id).getJSONObject("plan").getInt("spent"));rejects(()->s.startBatch(id,u.getInt("revision"),Arrays.asList("A","B")));
  }finally{c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().remove("mission:"+id).commit();}
 }

 @Test public void strictStorageRejectsDuplicateFieldsAndTrailingData()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();String ns="loopchat_strict_storage_test";MissionStore s=new MissionStore(c,ns);
  JSONObject m=s.create("QA","Goal","",Arrays.asList("Build","Test"),"");String id=m.getString("id"),key="mission:"+id,raw=m.toString();
  android.content.SharedPreferences prefs=c.getSharedPreferences(ns,Context.MODE_PRIVATE);
  try{
   String[] malformed={raw+" trailing",raw.substring(0,raw.length()-1)+",\"revision\":0}",raw.substring(0,raw.length()-1)+",\"nested\":"+ "[".repeat(34)+"0"+"]".repeat(34)+"}"};
   for(String bad:malformed){
    assertTrue(prefs.edit().putString(key,bad).commit());
    rejects(()->s.get(id));rejects(()->s.approvePlan(id,0,rawPlan(m),8));assertEquals(bad,s.rawSnapshot(id));
   }
   assertTrue(prefs.edit().putString(key,raw).commit());
   assertEquals(raw,s.get(id).toString());assertEquals("ROUTE_WORKSPACE",MissionRecovery.inspect(s.approvePlan(id,0,rawPlan(m),8)));
  }finally{prefs.edit().remove(key).commit();}
 }
 @Test public void strictStorageAcceptsEscapedAndUnicodeText()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();String ns="loopchat_unicode_storage_test";MissionStore s=new MissionStore(c,ns);
  JSONObject m=s.create("Έργο","Δοκιμή \"quotes\" \\ slash\nline","",Arrays.asList("Έλεγχος"),"");String id=m.getString("id");
  try{assertEquals(m.toString(),new MissionStore(c,ns).get(id).toString());}
  finally{c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().remove("mission:"+id).commit();}
 }
}
