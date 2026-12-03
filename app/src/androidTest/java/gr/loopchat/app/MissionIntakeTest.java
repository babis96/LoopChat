package gr.loopchat.app;
import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class MissionIntakeTest {
 interface Checked {void run()throws Exception;}
 private void rejects(Checked c)throws Exception{boolean rejected=false;try{c.run();}catch(IllegalArgumentException|JSONException e){rejected=true;}assertTrue("Must reject invalid input",rejected);}
 private JSONObject draft()throws Exception{return MissionIntake.draft("test","Develop Android application","No costs","AUTO");}
 private JSONObject task(String id,String criterion,JSONArray deps)throws Exception{return new JSONObject().put("id",id).put("title","Implement "+id).put("criterion",criterion).put("deps",deps).put("strategy","initial").put("maxAttempts",2).put("approvalRequired",false);}
 private JSONObject proposal(JSONObject d)throws Exception{return new JSONObject().put("version",1).put("mission",d.getString("id")).put("revision",0).put("title","App").put("criteria",new JSONArray().put(new JSONObject().put("id","C1").put("text","Build")).put(new JSONObject().put("id","C2").put("text","Test"))).put("tasks",new JSONArray().put(task("A","C1",new JSONArray())).put(task("B","C2",new JSONArray().put("A"))));}
 @Test public void goalOnlyProposalKeepsOriginalContract()throws Exception{
  JSONObject d=draft(),m=MissionIntake.candidate(d,proposal(d).toString(),4);
  assertEquals(d.getString("goal"),m.getString("goal"));assertEquals("No costs",m.getString("constraints"));assertEquals(0,m.getInt("maxCost"));assertEquals(2,m.getJSONArray("criteria").length());assertEquals("A",MissionPlan.decision(m).getString("task"));
  assertEquals(0,MissionModel.acceptedCount(m));assertTrue(MissionIntake.preview(m).startsWith("ΠΡΟΤΑΣΗ"));assertTrue(MissionIntake.prompt(d).contains("μηχανικός υλοποίησης"));assertFalse(d.has("plan"));
 }
 @Test public void scopeAndBudgetCannotBeChangedByProposal()throws Exception{
  JSONObject d=draft();rejects(()->MissionIntake.candidate(d,proposal(d).put("goal","Changed").toString(),4));rejects(()->MissionIntake.candidate(d,proposal(d).put("maxCost",1).toString(),4));rejects(()->MissionIntake.candidate(d,proposal(d).put("mission","foreign").toString(),4));rejects(()->MissionIntake.candidate(d,proposal(d).put("revision",1).toString(),4));rejects(()->MissionIntake.candidate(d,proposal(d).toString(),1));rejects(()->MissionIntake.candidate(d,proposal(d).toString(),101));
 }
 @Test public void graphAndCriteriaValidatedTogether()throws Exception{
  JSONObject d=draft();JSONObject p=proposal(d);p.getJSONArray("tasks").getJSONObject(0).put("deps",new JSONArray().put("B"));rejects(()->MissionIntake.candidate(d,p.toString(),4));
  JSONObject q=proposal(d);q.getJSONArray("criteria").getJSONObject(1).put("text","Build");rejects(()->MissionIntake.candidate(d,q.toString(),4));
  JSONObject r=proposal(d);r.getJSONArray("tasks").remove(1);rejects(()->MissionIntake.candidate(d,r.toString(),4));
 }
 @Test public void roleProfilesAdaptWithoutChangingScope()throws Exception{
  assertEquals("SOFTWARE",MissionRoles.select("AUTO","Android app"));assertEquals("RESEARCH",MissionRoles.select("AUTO","Έρευνα πηγών"));assertEquals("ANALYSIS",MissionRoles.select("AUTO","statistics"));assertEquals("WRITING",MissionRoles.select("AUTO","write article"));assertEquals("GENERAL",MissionRoles.select("AUTO","organize"));
  JSONObject d=draft(),m=MissionIntake.candidate(d,proposal(d).toString(),4);
  assertEquals("RESEARCH",MissionRoles.forTask(m,new JSONObject().put("title","Research sources")));assertEquals("SOFTWARE",MissionRoles.forTask(m,new JSONObject().put("title","Implement")));
  m.put("profile","WRITING");assertEquals("WRITING",MissionRoles.forTask(m,new JSONObject().put("title","Android")));
  rejects(()->MissionIntake.draft("test","Goal","","foreign"));
 }
 @Test public void draftPersistsAndApprovalIsAtomic()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();String ns="loopchat_intake_test_v1";MissionStore s=new MissionStore(c,ns);JSONObject d=s.startIntake("Goal","","AUTO");String id=d.getString("id");
  try{
   MissionStore again=new MissionStore(c,ns);assertEquals(d.toString(),again.intakeDraft().toString());assertFalse(again.ids().contains(id));rejects(()->again.startIntake("Other","","AUTO"));rejects(()->again.approveIntake(id,"{}",4));assertEquals(d.toString(),again.intakeDraft().toString());
   JSONObject m=again.approveIntake(id,proposal(d).toString(),4);assertEquals(m.toString(),s.get(id).toString());assertNull(s.intakeDraft());rejects(()->s.approveIntake(id,proposal(d).toString(),4));
  }finally{c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().remove("intake:draft").remove("mission:"+id).commit();}
 }
 @Test public void cancellationDoesNotCreateMission()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();String ns="loopchat_intake_cancel_test_v1";MissionStore s=new MissionStore(c,ns);JSONObject d=s.startIntake("Goal","","AUTO");String id=d.getString("id");
  try{rejects(()->s.cancelIntake("foreign"));s.cancelIntake(id);assertNull(s.intakeDraft());assertFalse(s.ids().contains(id));}finally{c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().remove("intake:draft").commit();}
 }
}
