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
public class MissionHierarchyTest {
 interface Checked {void run()throws Exception;}
 private void rejects(Checked c)throws Exception{boolean rejected=false;try{c.run();}catch(IllegalArgumentException|JSONException e){rejected=true;}assertTrue("Must reject invalid input",rejected);}
 private JSONObject mission(String id)throws Exception{return MissionModel.create(id,"Project "+id,"Goal","No costs",Arrays.asList("Build","Test"),"");}
 private JSONObject task(String id,String criterion,boolean approval,String... deps)throws Exception{return new JSONObject().put("id",id).put("title","Task "+id).put("criterion",criterion).put("deps",new JSONArray(Arrays.asList(deps))).put("strategy","initial").put("maxAttempts",3).put("approvalRequired",approval);}
 private String planRaw(JSONObject m)throws Exception{return new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("tasks",new JSONArray().put(task("A","C1",true)).put(task("B","C2",false,"A"))).toString();}
 private JSONObject plan(JSONObject m,int budget)throws Exception{return MissionPlan.approve(m,planRaw(m),budget);}
 private JSONObject child(String id,String... deps)throws Exception{return new JSONObject().put("id",id).put("title","Subtask "+id).put("deps",new JSONArray(Arrays.asList(deps))).put("maxAttempts",2);}
 private JSONObject split(JSONObject m,String parent,String x,String y)throws Exception{return new JSONObject().put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("parent",parent).put("children",new JSONArray().put(child(x)).put(child(y,x)));}
 private JSONObject t(JSONObject m,String id)throws Exception{return MissionPlan.task(m.getJSONObject("plan"),id);}
 private JSONObject event(JSONObject m,String id,String action)throws Exception{return MissionPlan.transition(m,id,action,"User recorded "+action);}
 @Test public void decompositionPreservesGraphAndBudget()throws Exception{
  JSONObject m=plan(mission("M"),8);String before=m.toString();JSONObject n=MissionHierarchy.candidate(m,split(m,"A","X","Y").toString());
  assertEquals(before,m.toString());assertEquals(3,n.getJSONObject("plan").getJSONArray("tasks").length());assertEquals("[\"X\",\"Y\"]",t(n,"B").getJSONArray("deps").toString());assertTrue(t(n,"X").getBoolean("approvalRequired"));assertTrue(t(n,"Y").getBoolean("approvalRequired"));assertEquals("C1",t(n,"Y").getString("criterion"));assertEquals("X",MissionPlan.decision(n).getString("task"));assertEquals(8,n.getJSONObject("plan").getInt("maxAttempts"));assertEquals(0,n.getJSONObject("plan").getInt("spent"));assertEquals("A",n.getJSONObject("plan").getJSONArray("decompositions").getJSONObject(0).getJSONObject("parent").getString("id"));
 }
 @Test public void descendantsWaitForEveryChild()throws Exception{
  JSONObject m=plan(mission("M"),8),n=MissionHierarchy.candidate(m,split(m,"A","X","Y").toString());rejects(()->event(n,"B","START"));rejects(()->event(n,"Y","START"));
  JSONObject x=event(event(event(n,"X","START"),"X","REPORT"),"X","ACCEPT");assertEquals("Y",MissionPlan.decision(x).getString("task"));rejects(()->event(x,"B","START"));
  JSONObject y=event(event(event(x,"Y","START"),"Y","REPORT"),"Y","ACCEPT");assertEquals("B",MissionPlan.decision(y).getString("task"));
 }
 @Test public void rejectsStaleCyclesAndScopeChanges()throws Exception{
  JSONObject m=plan(mission("M"),8);JSONObject p=split(m,"A","X","Y");rejects(()->MissionHierarchy.candidate(m,new JSONObject(p.toString()).put("revision",0).toString()));rejects(()->MissionHierarchy.candidate(m,new JSONObject(p.toString()).put("mission","N").toString()));rejects(()->MissionHierarchy.candidate(m,split(m,"A","B","Y").toString()));
  JSONObject cycle=split(m,"A","X","Y");cycle.getJSONArray("children").getJSONObject(0).put("deps",new JSONArray().put("Y"));rejects(()->MissionHierarchy.candidate(m,cycle.toString()));
  JSONObject extra=split(m,"A","X","Y");extra.getJSONArray("children").getJSONObject(0).put("approvalRequired",false);rejects(()->MissionHierarchy.candidate(m,extra.toString()));
 }
 @Test public void rejectsUnresolvedAndBudgetExhaustion()throws Exception{
  JSONObject m=plan(mission("M"),2);rejects(()->MissionHierarchy.candidate(m,split(m,"A","X","Y").toString()));
  JSONObject r=event(plan(mission("M"),8),"A","START");rejects(()->MissionHierarchy.candidate(r,split(r,"B","X","Y").toString()));
  JSONObject u=event(r,"A","UNKNOWN");rejects(()->MissionHierarchy.candidate(u,split(u,"B","X","Y").toString()));
 }
 @Test public void nestedLineageAndArchivedIdsSurvive()throws Exception{
  JSONObject m=plan(mission("M"),12),a=MissionHierarchy.candidate(m,split(m,"A","X","Y").toString()),b=MissionHierarchy.candidate(a,split(a,"X","U","V").toString());
  assertEquals(2,t(b,"U").getInt("depth"));assertEquals("X",t(b,"U").getString("parent"));JSONArray parents=MissionContext.forTask(b,"U").getJSONArray("parentTasks");assertEquals("X",parents.getJSONObject(0).getString("id"));assertEquals("A",parents.getJSONObject(1).getString("id"));
  rejects(()->MissionHierarchy.candidate(b,split(b,"U","A","Z").toString()));rejects(()->MissionPlan.amend(b,planRaw(b),12));
 }
 @Test public void portfolioPrioritizesUnknownAndDoesNotCertifyCommonGoal()throws Exception{
  JSONObject a=plan(mission("A"),8),b=event(event(plan(mission("B"),8),"A","START"),"A","UNKNOWN");JSONObject group=MissionPortfolio.create("G","Group","Common goal",Arrays.asList("A","B","C"));Map<String,JSONObject> found=new HashMap<>();found.put("A",a);found.put("B",b);
  JSONObject r=MissionPortfolio.inspect(group,found);assertEquals("B",r.getJSONArray("rows").getJSONObject(0).getString("id"));assertEquals("RECONCILE",r.getJSONArray("rows").getJSONObject(0).getString("action"));assertEquals(1,r.getInt("missing"));assertEquals(0,r.getInt("userAcceptedMissions"));assertTrue(r.isNull("commonGoalVerified"));assertTrue(r.getBoolean("advisoryOnly"));assertEquals(4,r.getInt("criteriaTotal"));
  rejects(()->MissionPortfolio.create("G","Group","Goal",Arrays.asList("A","A")));
 }
 @Test public void durableSplitAndPortfolioDoNotModifyOtherMission()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();String ns="loopchat_hierarchy_test_v1";MissionStore s=new MissionStore(c,ns);JSONObject a=s.create("A","Goal","",Arrays.asList("Build","Test"),""),b=s.create("B","Goal","",Arrays.asList("Build","Test"),"");String id=a.getString("id"),other=b.getString("id");String group="";
  try{JSONObject p=s.approvePlan(id,0,planRaw(a),8);JSONObject n=s.decompose(id,p.getInt("revision"),split(p,"A","X","Y").toString());assertEquals(n.toString(),new MissionStore(c,ns).get(id).toString());rejects(()->s.decompose(id,p.getInt("revision"),split(p,"A","X","Y").toString()));JSONObject g=s.createPortfolio("Group","Goal",Arrays.asList(id,other));group=g.getString("id");assertEquals(2,new MissionStore(c,ns).portfolioStatus(group).getInt("members"));assertEquals(b.toString(),s.get(other).toString());
  }finally{c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().remove("mission:"+id).remove("mission:"+other).remove("portfolio:"+group).commit();}
 }
 @Test public void corruptMemberDoesNotBreakOtherProjects()throws Exception{
  JSONObject a=plan(mission("A"),8),b=new JSONObject().put("id","B");
  JSONObject group=MissionPortfolio.create("G","Group","Goal",Arrays.asList("A","B"));Map<String,JSONObject> found=new HashMap<>();found.put("A",a);found.put("B",b);
  JSONObject r=MissionPortfolio.inspect(group,found);assertEquals(1,r.getInt("missing"));assertEquals("A",r.getJSONArray("rows").getJSONObject(0).getString("id"));assertEquals("READY",r.getJSONArray("rows").getJSONObject(0).getString("action"));
 }
 @Test public void synthesisUsesOnlySelectedSummaryAndNoExecutionAuthority()throws Exception{
  JSONObject a=plan(mission("A"),8),b=plan(mission("B"),8),other=mission("SECRET_OTHER");
  JSONObject g=MissionPortfolio.create("G","Group","Common goal",Arrays.asList("A","B"));Map<String,JSONObject> found=new HashMap<>();found.put("A",a);found.put("B",b);found.put("SECRET_OTHER",other);
  String p=MissionPortfolio.synthesisPrompt(g,MissionPortfolio.inspect(g,found));assertTrue(p.contains("Common goal"));assertTrue(p.contains("Μην εκτελέσεις εξωτερικές πράξεις"));assertFalse(p.contains("SECRET_OTHER"));
 }
}
