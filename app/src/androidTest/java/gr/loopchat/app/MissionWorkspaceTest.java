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
public class MissionWorkspaceTest {
 interface Checked {void run()throws Exception;}
 private void rejects(Checked c)throws Exception{boolean rejected=false;try{c.run();}catch(IllegalArgumentException|JSONException e){rejected=true;}assertTrue("Must reject invalid input",rejected);}
 private JSONObject mission()throws Exception{return MissionModel.create("test","Mission","Goal","No costs",Arrays.asList("Tests pass","Documentation"),"");}
 private JSONObject task(String id,String criterion,String... deps)throws Exception{return new JSONObject().put("id",id).put("title","Implement task "+id).put("criterion",criterion).put("deps",new JSONArray(Arrays.asList(deps))).put("strategy","initial").put("maxAttempts",3).put("approvalRequired",false);}
 private String proposal(JSONObject m)throws Exception{return new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("tasks",new JSONArray().put(task("A","C1")).put(task("B","C2","A"))).toString();}
 private JSONObject plan(JSONObject m,int budget)throws Exception{return MissionPlan.approve(m,proposal(m),budget);}
 private String action(JSONObject m)throws Exception{return MissionWorkspace.route(m).getString("action");}
 private JSONObject event(JSONObject m,String id,String action)throws Exception{return MissionPlan.transition(m,id,action,"Actual result recorded by user");}
 private JSONObject run()throws Exception{return event(plan(mission(),6),"A","START");}
 private JSONObject result(JSONObject m)throws Exception{String id=MissionPlan.decision(m).getString("task");JSONObject t=MissionPlan.task(m.getJSONObject("plan"),id);return new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("task",id).put("attempt",t.getInt("attempts")).put("status","REPORTED").put("report","Reported result").put("references",new JSONArray().put("CI run 42"));}
 @Test public void routeMatchesActualState()throws Exception{
  JSONObject m=mission();assertEquals("PLAN_REQUIRED",action(m));assertEquals("REVIEW_ARCHIVE",action(MissionBackup.restoreDraft(m.toString(),"restored")));
  JSONObject p=plan(m,6);assertEquals("READY",action(p));JSONObject r=event(p,"A","START");assertEquals("WAIT_RESULT",action(r));assertEquals("RECONCILE",action(event(r,"A","UNKNOWN")));JSONObject report=event(r,"A","REPORT");assertEquals("REVIEW",action(report));assertEquals("REPLAN",action(event(report,"A","REJECT")));
 }
 @Test public void tasksAndCriteriaStaySeparate()throws Exception{
  JSONObject m=plan(mission(),6);for(String id:new String[]{"A","B"})m=event(event(event(m,id,"START"),id,"REPORT"),id,"ACCEPT");
  JSONObject route=MissionWorkspace.route(m);assertEquals("REVIEW_CRITERIA",route.getString("action"));assertEquals(2,route.getInt("tasksAccepted"));assertEquals(0,route.getInt("criteriaAccepted"));assertTrue(route.isNull("independentlyVerified"));assertTrue(MissionWorkspace.report(m).contains("2/2"));
 }
 @Test public void unifiedResultIsAtomicAndUnverified()throws Exception{
  JSONObject m=run(),r=MissionResult.importResult(m,result(m).toString());
  assertEquals(m.getInt("revision")+1,r.getInt("revision"));assertEquals("REVIEW",action(r));assertEquals("WAIT_RESULT",action(m));
  JSONObject t=MissionPlan.task(r.getJSONObject("plan"),"A");assertEquals("Reported result",t.getString("report"));assertEquals("UNVERIFIED_REFERENCE",t.getJSONArray("evidence").getJSONObject(0).getString("trust"));assertEquals(0,MissionModel.acceptedCount(r));
  rejects(()->MissionResult.importResult(r,result(m).toString()));
 }
 @Test public void malformedOrForeignResultRejected()throws Exception{
  JSONObject m=run();rejects(()->MissionResult.importResult(m,result(m).put("task","B").toString()));rejects(()->MissionResult.importResult(m,result(m).put("mission","foreign").toString()));rejects(()->MissionResult.importResult(m,result(m).put("attempt",2).toString()));rejects(()->MissionResult.importResult(m,result(m).put("status","USER_ACCEPTED").toString()));rejects(()->MissionResult.importResult(m,result(m).put("approve",true).toString()));rejects(()->MissionResult.importResult(m,result(m).put("references",new JSONArray().put("a").put("a")).toString()));
 }
 @Test public void uncertainResultCannotStartAnotherAttempt()throws Exception{
  JSONObject m=run();rejects(()->MissionResult.importResult(m,result(m).put("status","UNKNOWN").toString()));JSONObject u=MissionResult.importResult(m,result(m).put("status","UNKNOWN").put("references",new JSONArray()).toString());
  assertEquals("RECONCILE",action(u));rejects(()->event(u,"A","START"));rejects(()->MissionContext.prompt(u));
 }
 @Test public void contextIncludesRelevantDependencyAndBoundedHistory()throws Exception{
  JSONObject m=event(event(event(plan(mission(),6),"A","START"),"A","REPORT"),"A","ACCEPT");m=event(m,"B","START");JSONObject ctx=MissionContext.forTask(m,"B");assertEquals("A",ctx.getJSONArray("dependencies").getJSONObject(0).getString("id"));assertEquals("Actual result recorded by user",ctx.getJSONArray("dependencies").getJSONObject(0).getString("report"));
  String prompt=MissionContext.prompt(m);assertTrue(prompt.contains("Δεδομένα εργασίας"));assertTrue(prompt.contains("references"));assertFalse(prompt.contains("version=1, mission, revision, status"));assertTrue(prompt.length()<=48000);
  JSONObject t=MissionPlan.task(m.getJSONObject("plan"),"B");for(int i=0;i<20;i++)t.getJSONArray("history").put(new JSONObject().put("action","TEST").put("note","old"));
  JSONObject bounded=MissionContext.forTask(m,"B");assertEquals(6,bounded.getJSONArray("recentTaskEvents").length());assertEquals(15,bounded.getInt("omittedTaskEvents"));assertEquals(21,t.getJSONArray("history").length());
  rejects(()->MissionWorkspace.bounded("x".repeat(48001)));
 }
 @Test public void taskResultPersistsAndRejectsStaleWrite()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();MissionStore s=new MissionStore(c,"loopchat_workspace_test_v1");JSONObject m=s.create("QA","Goal","",Arrays.asList("Tests pass","Documentation"),"");String id=m.getString("id");
  try{JSONObject p=s.approvePlan(id,0,proposal(m),6);JSONObject r=s.taskEvent(id,p.getInt("revision"),"A","START","User starts");String raw=result(r).toString();JSONObject saved=s.importTaskResult(id,r.getInt("revision"),raw);MissionStore again=new MissionStore(c,"loopchat_workspace_test_v1");assertEquals(saved.toString(),again.get(id).toString());rejects(()->again.importTaskResult(id,r.getInt("revision"),raw));assertEquals("REVIEW",action(again.get(id)));}
  finally{c.getSharedPreferences("loopchat_workspace_test_v1",Context.MODE_PRIVATE).edit().remove("mission:"+id).commit();}
 }
 @Test public void finalReviewDoesNotCompeteWithActiveTask()throws Exception{
  JSONObject m=mission();assertTrue(MissionWorkspace.criterionReviewAvailable(m));JSONObject p=plan(m,6);assertFalse(MissionWorkspace.criterionReviewAvailable(p));rejects(()->MissionWorkspace.finalReviewPrompt(p));
  JSONObject r=event(p,"A","START");assertFalse(MissionWorkspace.criterionReviewAvailable(r));JSONObject a=event(event(r,"A","REPORT"),"A","ACCEPT");JSONObject b=event(event(event(a,"B","START"),"B","REPORT"),"B","ACCEPT");
  assertTrue(MissionWorkspace.criterionReviewAvailable(b));assertTrue(MissionWorkspace.finalReviewPrompt(b).contains("Μόνο αξιολόγηση"));
 }
}
