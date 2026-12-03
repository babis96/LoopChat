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
public class MissionEvidenceTest {
 interface Checked {void run()throws Exception;}
 private void rejects(Checked c)throws Exception{boolean rejected=false;try{c.run();}catch(IllegalArgumentException|JSONException e){rejected=true;}assertTrue("Must reject invalid input",rejected);}
 private JSONObject mission()throws Exception{return MissionModel.create("test","Mission","Goal","No costs",Arrays.asList("A criteria","B criteria","C criteria","D criteria"),"");}
 private JSONObject task(String id,String criterion,String... deps)throws Exception{return new JSONObject().put("id",id).put("title","Implement and test "+id).put("criterion",criterion).put("deps",new JSONArray(Arrays.asList(deps))).put("strategy","initial").put("maxAttempts",3).put("approvalRequired",false);}
 private JSONObject proposal(JSONObject m,JSONObject... tasks)throws Exception{return new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("tasks",new JSONArray(Arrays.asList(tasks)));}
 private JSONObject graph(JSONObject m)throws Exception{return MissionPlan.approve(m,proposal(m,task("A","C1"),task("B","C2","A"),task("C","C3","B"),task("D","C4")).toString(),20);}
 private JSONObject event(JSONObject m,String id,String action)throws Exception{return MissionPlan.transition(m,id,action,"Actual result recorded by user");}
 private JSONObject review(JSONObject m,String id)throws Exception{return event(event(m,id,"START"),id,"REPORT");}
 private JSONObject all()throws Exception{JSONObject m=graph(mission());for(String id:new String[]{"A","B","C","D"})m=event(review(m,id),id,"ACCEPT");return m;}
 private JSONObject get(JSONObject m,String id)throws Exception{return MissionPlan.task(m.getJSONObject("plan"),id);}
 @Test public void actualTextHashAndEvidenceBinding()throws Exception{
  JSONObject m=review(graph(mission()),"A");JSONObject n=MissionEvidence.attach(m,"A","LOCAL_TEXT_IDENTITY","Pasted fixture","abc");
  JSONObject e=get(n,"A").getJSONArray("evidence").getJSONObject(0);
  assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",e.getString("sha256"));
  assertEquals(3,e.getInt("bytes"));assertEquals(1,e.getInt("attempt"));assertEquals("LOCAL_TEXT_HASH_ONLY",e.getString("trust"));
  assertFalse(get(m,"A").has("evidence"));assertEquals(0,MissionModel.acceptedCount(n));
  JSONObject accepted=event(n,"A","ACCEPT");assertEquals(e.toString(),get(accepted,"A").getJSONArray("acceptedEvidence").getJSONObject(0).toString());
 }
 @Test public void evidenceCannotSelfVerifyOrAttachToWrongTask()throws Exception{
  JSONObject m=review(graph(mission()),"A");
  rejects(()->MissionEvidence.attach(m,"A","VERIFIED","Ref",""));
  rejects(()->MissionEvidence.attach(m,"B","USER_REFERENCE","Ref",""));
  rejects(()->MissionEvidence.attach(m,"A","LOCAL_TEXT_IDENTITY","Ref",""));
  JSONObject n=MissionEvidence.attach(m,"A","MODEL_REPORT","CI run reported","");assertEquals("UNVERIFIED_REFERENCE",get(n,"A").getJSONArray("evidence").getJSONObject(0).getString("trust"));
  rejects(()->MissionEvidence.attach(event(n,"A","ACCEPT"),"A","USER_REFERENCE","Ref",""));
 }
 @Test public void upstreamInvalidationPreservesIndependentWorkAndBudget()throws Exception{
  JSONObject m=all();JSONObject n=MissionEvidence.invalidate(m,"A","Upstream artifact changed");
  assertEquals(new LinkedHashSet<>(Arrays.asList("A","B","C")),MissionEvidence.closure(m.getJSONObject("plan"),"A"));
  for(String id:new String[]{"A","B","C"}){assertEquals("FAILED",get(n,id).getString("state"));assertEquals(1,get(n,id).getInt("attempts"));assertFalse(get(n,id).has("report"));}
  assertEquals("USER_ACCEPTED",get(n,"D").getString("state"));assertEquals(4,n.getJSONObject("plan").getInt("spent"));assertEquals("REPLAN",MissionPlan.decision(n).getString("action"));assertEquals("A",MissionPlan.decision(n).getString("task"));
  assertEquals("USER_ACCEPTED",get(m,"A").getString("state"));
 }
 @Test public void invalidationBlocksDuringUnresolvedWork()throws Exception{
  JSONObject a=event(review(graph(mission()),"A"),"A","ACCEPT"),b=event(a,"B","START");
  rejects(()->MissionEvidence.invalidate(b,"A","Changed"));
  JSONObject u=event(b,"B","UNKNOWN");rejects(()->MissionEvidence.invalidate(u,"A","Changed"));
  JSONObject r=event(b,"B","REPORT");rejects(()->MissionEvidence.invalidate(r,"A","Changed"));
 }
 @Test public void amendmentPreservesHistoricalTasksAndSpent()throws Exception{
  JSONObject m=event(review(graph(mission()),"A"),"A","ACCEPT");
  String raw=proposal(m,task("A","C1"),task("E","C2","A"),task("C","C3","E"),task("D","C4")).toString();
  JSONObject n=MissionPlan.amend(m,raw,25);assertEquals("USER_ACCEPTED",get(n,"A").getString("state"));assertEquals(1,n.getJSONObject("plan").getInt("spent"));assertEquals(25,n.getJSONObject("plan").getInt("maxAttempts"));assertEquals("E",MissionPlan.decision(n).getString("task"));rejects(()->get(n,"B"));
  rejects(()->MissionPlan.amend(m,raw,19));
  rejects(()->MissionPlan.amend(m,proposal(m,task("A","C1").put("title","Changed"),task("B","C2"),task("C","C3"),task("D","C4")).toString(),25));
  rejects(()->MissionPlan.amend(m,proposal(m,task("Z","C1"),task("B","C2"),task("C","C3"),task("D","C4")).toString(),25));
 }
 @Test public void amendmentRejectsUnresolvedOrStaleProposals()throws Exception{
  JSONObject m=graph(mission());String raw=proposal(m,task("A","C1"),task("B","C2","A"),task("C","C3","B"),task("D","C4")).toString();
  JSONObject running=event(m,"A","START");rejects(()->MissionPlan.amend(running,raw,20));
  rejects(()->MissionPlan.amend(m,new JSONObject(raw).put("revision",0).toString(),20));
 }
 @Test public void backupRestoresNoExecutionOrAcceptanceAuthority()throws Exception{
  JSONObject original=all(),draft=MissionBackup.restoreDraft(original.toString(),"restored");
  assertEquals("restored",draft.getString("id"));assertEquals("test",draft.getString("restoredFrom"));assertEquals(0,draft.getInt("revision"));assertEquals(0,MissionModel.acceptedCount(draft));assertFalse(draft.has("plan"));assertTrue(draft.optBoolean("restoreReviewRequired"));
  rejects(()->MissionModel.prompt(draft));rejects(()->MissionBackup.confirmReview(draft,"too short"));
  JSONObject checked=MissionBackup.confirmReview(draft,"I inspected the archived external effects");
  assertFalse(checked.optBoolean("restoreReviewRequired"));assertTrue(MissionModel.prompt(checked).contains("archived external effects"));
  rejects(()->MissionBackup.restoreDraft(new JSONObject(original.toString()).put("maxCost",1).toString(),"restored"));
  rejects(()->MissionBackup.restoreDraft(original.toString()+" garbage","restored"));
 }
 @Test public void durableArchiveIsSeparateAndReviewGated()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();MissionStore s=new MissionStore(c,"loopchat_archive_test_v1");
  String raw=all().toString();JSONObject m=s.restore(raw);String id=m.getString("id");
  try{
   assertEquals(raw,new MissionStore(c,"loopchat_archive_test_v1").archive(id));
   String p=proposal(m,task("A","C1"),task("B","C2"),task("C","C3"),task("D","C4")).toString();
   rejects(()->s.approvePlan(id,0,p,20));
   JSONObject checked=s.confirmRestore(id,0,"I reviewed previous effects and uncertainty");assertEquals(1,checked.getInt("revision"));rejects(()->s.confirmRestore(id,0,"I reviewed previous effects and uncertainty"));
   assertEquals(raw,s.archive(id));assertFalse(s.get(id).has("plan"));
  }finally{c.getSharedPreferences("loopchat_archive_test_v1",Context.MODE_PRIVATE).edit().remove("mission:"+id).remove("archive:"+id).commit();}
 }
 @Test public void strictImportRejectsDuplicateKeysAndDeepNesting()throws Exception{
  MissionModel.boundJson("{\"a\":[true,1,\"text\",null]}",1000);
  rejects(()->MissionModel.boundJson("{\"a\":1,\"a\":2}",1000));
  rejects(()->MissionModel.boundJson("{'a':1}",1000));
  rejects(()->MissionModel.boundJson("{\"a\":"+"[".repeat(40)+"0"+"]".repeat(40)+"}",1000));
  rejects(()->MissionModel.boundJson("{\"a\":1} {}",1000));
 }
}
