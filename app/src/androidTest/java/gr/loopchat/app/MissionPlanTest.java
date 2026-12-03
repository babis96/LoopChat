package gr.loopchat.app;
import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class MissionPlanTest {
 interface Checked {void run()throws Exception;}
 private void rejects(Checked c)throws Exception{boolean rejected=false;try{c.run();}catch(IllegalArgumentException|JSONException e){rejected=true;}assertTrue("Must reject invalid input",rejected);}
 private JSONObject mission()throws Exception{return MissionModel.create("test","Mission","Goal","No costs",Arrays.asList("Tests pass","Documentation"),"");}
 private JSONObject task(String id,String criterion,String... deps)throws Exception{return new JSONObject().put("id",id).put("title","Implement and test task "+id).put("criterion",criterion).put("deps",new JSONArray(Arrays.asList(deps))).put("strategy","initial").put("maxAttempts",3).put("approvalRequired",false);}
 private JSONObject proposal(JSONObject m,JSONObject... tasks)throws Exception{return new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("tasks",new JSONArray(Arrays.asList(tasks)));}
 private JSONObject plan(JSONObject m,int budget)throws Exception{return MissionPlan.approve(m,proposal(m,task("B","C2","A"),task("A","C1")).toString(),budget);}
 private String next(JSONObject m)throws Exception{return MissionPlan.decision(m).getString("action");}
 private JSONObject event(JSONObject m,String id,String action)throws Exception{return MissionPlan.transition(m,id,action,"Observed evidence for "+action);}
 @Test public void graphTopologicalOrderAndImmutableApproval()throws Exception{
  JSONObject m=mission(),p=proposal(m,task("B","C2","A"),task("A","C1"));String before=m.toString();JSONObject preview=MissionPlan.proposal(m,p.toString());assertEquals("UNAPPROVED_PLAN",preview.getString("trust"));assertEquals("A",preview.getJSONArray("tasks").getJSONObject(0).getString("id"));assertEquals(before,m.toString());
  JSONObject approved=MissionPlan.approve(m,p.toString(),6);assertEquals("USER_APPROVED_PLAN",approved.getJSONObject("plan").getString("trust"));assertEquals(1,approved.getInt("revision"));assertEquals(0,approved.getJSONObject("plan").getInt("maxCost"));assertEquals("A",MissionPlan.decision(approved).getString("task"));
 }
 @Test public void invalidGraphRejected()throws Exception{
  JSONObject m=mission();rejects(()->MissionPlan.proposal(m,proposal(m,task("A","C1","B"),task("B","C2","A")).toString()));rejects(()->MissionPlan.proposal(m,proposal(m,task("A","C1","X"),task("B","C2")).toString()));rejects(()->MissionPlan.proposal(m,proposal(m,task("A","C1","A"),task("B","C2")).toString()));rejects(()->MissionPlan.proposal(m,proposal(m,task("A","C1"),task("A","C2")).toString()));rejects(()->MissionPlan.proposal(m,proposal(m,task("A","C1")).toString()));
 }
 @Test public void noPlanMayGrantAuthorityOrChangeMission()throws Exception{
  JSONObject m=mission(),p=proposal(m,task("A","C1"),task("B","C2"));
  rejects(()->MissionPlan.proposal(m,new JSONObject(p.toString()).put("revision",2).toString()));rejects(()->MissionPlan.proposal(m,new JSONObject(p.toString()).put("mission","X").toString()));rejects(()->MissionPlan.proposal(m,new JSONObject(p.toString()).put("maxCost",2).toString()));rejects(()->MissionPlan.approve(m,p.toString(),101));rejects(()->MissionPlan.approve(plan(m,5),p.toString(),5));
 }
 @Test public void resultRequiresReviewAndDependenciesStayClosed()throws Exception{
  JSONObject m=plan(mission(),6);rejects(()->event(m,"B","START"));rejects(()->event(m,"A","ACCEPT"));
  JSONObject run=event(m,"A","START");assertEquals("WAIT_RESULT",next(run));assertTrue(MissionPlan.workPrompt(run).contains("Δεδομένα εργασίας"));rejects(()->event(run,"A","START"));
  JSONObject report=event(run,"A","REPORT");assertEquals("REVIEW",next(report));rejects(()->event(report,"B","START"));
  JSONObject accepted=event(report,"A","ACCEPT");assertEquals("B",MissionPlan.decision(accepted).getString("task"));assertEquals(0,MissionModel.acceptedCount(accepted));
  JSONObject end=event(event(event(accepted,"B","START"),"B","REPORT"),"B","ACCEPT");assertEquals("USER_ACCEPTED_ALL",next(end));assertEquals(0,MissionModel.acceptedCount(end));
 }
 @Test public void unknownOutcomeMustBeReconciled()throws Exception{
  JSONObject u=event(event(plan(mission(),5),"A","START"),"A","UNKNOWN");assertEquals("RECONCILE",next(u));rejects(()->event(u,"A","START"));rejects(()->event(u,"B","START"));rejects(()->MissionPlan.workPrompt(u));assertEquals("REVIEW",next(event(u,"A","APPLIED")));assertEquals("REPLAN",next(event(u,"A","NOT_APPLIED")));
 }
 @Test public void novelStrategyRequiredAndRepeatDetected()throws Exception{
  JSONObject a=event(event(event(plan(mission(),6),"A","START"),"A","REPORT"),"A","REJECT");assertEquals("REPLAN",next(a));assertTrue(MissionPlan.replanPrompt(a).contains("διαφορετική"));
  rejects(()->MissionPlan.transition(a,"A","REPLAN","initial: A different strategy for this task"));rejects(()->MissionPlan.transition(a,"A","REPLAN","alt: Implement and test task A"));
  JSONObject retry=MissionPlan.transition(a,"A","REPLAN","alt: Test a deterministic minimal fixture first");assertEquals("READY",next(retry));JSONObject run=event(retry,"A","START");assertTrue(MissionPlan.workPrompt(run).contains("deterministic minimal fixture"));JSONObject second=event(run,"A","REPORT");assertEquals(1,MissionPlan.stagnation(second).getInt("repeatedReports"));assertTrue(MissionPlan.stagnation(second).getBoolean("warning"));JSONObject failed=event(second,"A","REJECT");assertEquals(2,MissionPlan.stagnation(failed).getInt("failedAttempts"));
 }
 @Test public void budgetDoesNotDiscardPendingReview()throws Exception{
  JSONObject r=event(event(plan(mission(),1),"A","START"),"A","REPORT");assertEquals("REVIEW",next(r));JSONObject a=event(r,"A","ACCEPT");assertEquals("BUDGET_EXHAUSTED",next(a));rejects(()->event(a,"B","START"));
 }
 @Test public void persistedPlanSurvivesRestartAndRejectsStaleWrite()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();MissionStore s=new MissionStore(c,"loopchat_plan_test_v1");JSONObject m=s.create("QA","Goal","",Arrays.asList("Tests pass","Documentation"),"");String id=m.getString("id");
  try{JSONObject p=proposal(m,task("A","C1"),task("B","C2","A"));JSONObject approved=s.approvePlan(id,0,p.toString(),6);JSONObject run=s.taskEvent(id,approved.getInt("revision"),"A","START","User starts");MissionStore reopened=new MissionStore(c,"loopchat_plan_test_v1");assertEquals("WAIT_RESULT",next(reopened.get(id)));assertEquals(run.toString(),reopened.get(id).toString());rejects(()->reopened.taskEvent(id,1,"A","REPORT","Stale report"));}
  finally{c.getSharedPreferences("loopchat_plan_test_v1",Context.MODE_PRIVATE).edit().remove("mission:"+id).commit();}
 }
}
