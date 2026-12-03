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
public class MissionBatchTest {
 interface Checked {void run()throws Exception;}
 private void rejects(Checked c)throws Exception{boolean rejected=false;try{c.run();}catch(IllegalArgumentException|JSONException e){rejected=true;}assertTrue("Must reject invalid input",rejected);}
 private JSONObject mission(String id)throws Exception{return MissionModel.create(id,"Project","Goal","No costs",Arrays.asList("Build","Test"),"");}
 private JSONObject task(String id,String criterion,boolean approval,String... deps)throws Exception{return new JSONObject().put("id",id).put("title","Task "+id).put("criterion",criterion).put("deps",new JSONArray(Arrays.asList(deps))).put("strategy","initial").put("maxAttempts",3).put("approvalRequired",approval);}
 private String planRaw(JSONObject m)throws Exception{return new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("tasks",new JSONArray().put(task("A","C1",false)).put(task("B","C2",false)).put(task("C","C2",false,"A")).put(task("D","C1",true))).toString();}
 private JSONObject plan(JSONObject m,int budget)throws Exception{return MissionPlan.approve(m,planRaw(m),budget);}
 private JSONObject batch()throws Exception{return MissionBatch.prepare(plan(mission("M"),8),Arrays.asList("A","B"));}
 private JSONObject t(JSONObject m,String id)throws Exception{return MissionPlan.task(m.getJSONObject("plan"),id);}
 private JSONObject event(JSONObject m,String id,String action)throws Exception{return MissionPlan.transition(m,id,action,"User observed "+action);}
 private JSONObject result(JSONObject m,String first,String second)throws Exception{
  JSONObject batch=m.getJSONObject("plan").getJSONObject("batch");JSONArray items=batch.getJSONArray("items"),results=new JSONArray();
  for(int i=0;i<items.length();i++){JSONObject item=items.getJSONObject(i);String status=i==0?first:second;results.put(new JSONObject().put("task",item.getString("task")).put("attempt",item.getInt("attempt")).put("status",status).put("report","Observed report").put("references","REPORTED".equals(status)?new JSONArray().put("Source 42"):new JSONArray()));}
  return new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("batch",batch.getString("id")).put("results",results);
 }
 @Test public void onlyIndependentUnapprovedForExternalActionsExcluded()throws Exception{
  JSONObject m=plan(mission("M"),8);assertEquals(Arrays.asList("A","B"),MissionBatch.eligible(m));rejects(()->MissionBatch.prepare(m,Arrays.asList("A","C")));rejects(()->MissionBatch.prepare(m,Arrays.asList("A","D")));rejects(()->MissionBatch.prepare(m,Arrays.asList("A","A")));rejects(()->MissionBatch.prepare(plan(mission("M"),1),Arrays.asList("A","B")));
 }
 @Test public void startAtomicAndSingleActionBlocked()throws Exception{
  JSONObject m=plan(mission("M"),8),b=MissionBatch.prepare(m,Arrays.asList("A","B"));assertEquals(m.getInt("revision")+1,b.getInt("revision"));assertEquals(2,b.getJSONObject("plan").getInt("spent"));assertEquals(0,m.getJSONObject("plan").getInt("spent"));assertEquals("BATCH_WAIT",MissionWorkspace.route(b).getString("action"));assertEquals("RUNNING",t(b,"A").getString("state"));assertEquals("RUNNING",t(b,"B").getString("state"));rejects(()->event(b,"A","REPORT"));rejects(()->MissionEvidence.idle(b.getJSONObject("plan")));assertTrue(MissionBatch.eligible(b).isEmpty());assertTrue(MissionBatch.prompt(b).contains("Μην κάνεις εξωτερικές αλλαγές"));
 }
 @Test public void resultIsAtomicAndRequiresIndividualReview()throws Exception{
  JSONObject b=batch(),r=MissionBatch.importResult(b,result(b,"REPORTED","REPORTED").toString());assertEquals(b.getInt("revision")+1,r.getInt("revision"));assertFalse(r.getJSONObject("plan").has("batch"));assertEquals("REVIEW",t(r,"A").getString("state"));assertEquals("UNVERIFIED_REFERENCE",t(r,"A").getJSONArray("evidence").getJSONObject(0).getString("trust"));assertEquals(0,MissionModel.acceptedCount(r));JSONObject a=event(r,"A","ACCEPT");assertEquals("B",MissionPlan.decision(a).getString("task"));rejects(()->event(a,"C","START"));assertEquals("C",MissionPlan.decision(event(a,"B","ACCEPT")).getString("task"));
 }
 @Test public void unknownTakesPriorityAndBlockedCannotBeAccepted()throws Exception{
  JSONObject b=batch(),r=MissionBatch.importResult(b,result(b,"REPORTED","UNKNOWN").toString());assertEquals("RECONCILE",MissionPlan.decision(r).getString("action"));assertEquals("B",MissionPlan.decision(r).getString("task"));rejects(()->event(r,"A","ACCEPT"));JSONObject x=MissionBatch.importResult(b,result(b,"BLOCKED","REPORTED").toString());rejects(()->event(x,"A","ACCEPT"));assertEquals("FAILED",t(event(x,"A","REJECT"),"A").getString("state"));
 }
 @Test public void malformedBatchDoesNotChangeOriginal()throws Exception{
  JSONObject b=batch(),r=result(b,"REPORTED","REPORTED");String before=b.toString();rejects(()->MissionBatch.importResult(b,new JSONObject(r.toString()).put("revision",0).toString()));rejects(()->MissionBatch.importResult(b,new JSONObject(r.toString()).put("batch","foreign").toString()));rejects(()->MissionBatch.importResult(b,new JSONObject(r.toString()).put("results",new JSONArray()).toString()));JSONObject bad=new JSONObject(r.toString());bad.getJSONArray("results").getJSONObject(1).put("attempt",99);rejects(()->MissionBatch.importResult(b,bad.toString()));assertEquals(before,b.toString());
 }
 @Test public void interruptedBatchNeverRestartsBlindly()throws Exception{
  JSONObject b=batch(),u=MissionBatch.abandon(b,"Interrupted");assertEquals("RECONCILE",MissionPlan.decision(u).getString("action"));assertEquals(2,u.getJSONObject("plan").getInt("spent"));assertEquals("UNKNOWN",t(u,"B").getString("state"));assertTrue(MissionBatch.eligible(u).isEmpty());rejects(()->MissionBatch.importResult(u,result(b,"REPORTED","REPORTED").toString()));JSONObject a=event(u,"A","NOT_APPLIED");assertEquals("B",MissionPlan.decision(a).getString("task"));
 }
 @Test public void batchContextSharesDependenciesAndParentDictionaries()throws Exception{
  JSONObject m=mission("M");JSONArray tasks=new JSONArray().put(task("P","C1",false)).put(task("A","C2",false,"P")).put(task("B","C2",false,"P"));
  JSONObject p=MissionPlan.approve(m,new JSONObject().put("version",1).put("mission","M").put("revision",0).put("tasks",tasks).toString(),8);JSONObject a=event(event(event(p,"P","START"),"P","REPORT"),"P","ACCEPT");
  String prompt=MissionBatch.prompt(MissionBatch.prepare(a,Arrays.asList("A","B")));assertTrue(prompt.contains("sharedDependencies"));assertTrue(prompt.contains("sharedParents"));assertTrue(prompt.length()<=48000);
 }
 @Test public void durableBatchAndRevisionGate()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();String ns="loopchat_batch_test_v1";MissionStore s=new MissionStore(c,ns);JSONObject m=s.create("QA","Goal","",Arrays.asList("Build","Test"),"");String id=m.getString("id");
  try{JSONObject p=s.approvePlan(id,0,planRaw(m),8),b=s.startBatch(id,p.getInt("revision"),Arrays.asList("A","B"));MissionStore again=new MissionStore(c,ns);assertEquals(b.toString(),again.get(id).toString());String raw=result(b,"REPORTED","REPORTED").toString();JSONObject r=again.importBatch(id,b.getInt("revision"),raw);assertEquals(r.toString(),s.get(id).toString());rejects(()->s.importBatch(id,b.getInt("revision"),raw));}
  finally{c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().remove("mission:"+id).commit();}
 }
 @Test public void recommendationDoesNotConsumeBudgetOrApprove()throws Exception{
  JSONObject m=plan(mission("M"),8);String before=m.toString();assertEquals(new HashSet<>(Arrays.asList("A","B")),new HashSet<>(MissionBatch.suggest(m)));assertEquals(before,m.toString());assertTrue(MissionBatch.suggest(plan(mission("M"),1)).isEmpty());assertTrue(MissionBatch.suggest(batch()).isEmpty());
 }
}
