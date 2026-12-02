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
public class MissionModelTest {
 interface Checked {void run()throws Exception;}
 private void rejects(Checked c)throws Exception{boolean rejected=false;try{c.run();}catch(IllegalArgumentException|JSONException e){rejected=true;}assertTrue("Must reject invalid input",rejected);}
 private JSONObject mission()throws Exception{return MissionModel.create("test","Mission","Goal","No costs",Arrays.asList("Tests pass","Documentation"),"");}
 private JSONObject report(JSONObject m)throws Exception{return new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("status","REPORTED").put("summary","Report").put("next","Check tests").put("claims",new JSONArray().put(new JSONObject().put("criterion","C1").put("claim","Passed").put("evidenceRef","run-123")));}
 @Test public void initialMissionAndPrompt()throws Exception{
  JSONObject m=mission();assertEquals(0,m.getInt("maxCost"));assertEquals("C1",MissionModel.nextCriterion(m));assertEquals(0,MissionModel.acceptedCount(m));
  String p=MissionModel.prompt(m);assertTrue(p.contains("test"));assertTrue(p.contains("χειροκίνητη αντιγραφή"));assertTrue(p.contains("Μηδενικό πρόσθετο κόστος"));
  rejects(()->MissionModel.create("bad/id","Title","Goal","",Arrays.asList("A"),""));
  rejects(()->MissionModel.create("test","Title","Goal","",Arrays.asList("A"," A "),""));
 }
 @Test public void importDoesNotVerifyOrModifyContract()throws Exception{
  JSONObject m=mission();String before=m.toString();JSONObject n=MissionModel.importReport(m,report(m).toString());
  assertEquals(before,m.toString());assertEquals(1,n.getInt("revision"));assertEquals("Goal",n.getString("goal"));assertEquals("No costs",n.getString("constraints"));
  assertEquals("UNVERIFIED_REPORT",n.getJSONObject("checkpoint").getJSONArray("claims").getJSONObject(0).getString("trust"));assertEquals(0,MissionModel.acceptedCount(n));
 }
 @Test public void staleForeignAndInvalidReportsRejected()throws Exception{
  JSONObject m=mission(),n=MissionModel.importReport(m,report(m).toString());
  rejects(()->MissionModel.importReport(n,report(m).toString()));
  rejects(()->MissionModel.importReport(m,report(m).put("mission","foreign").toString()));
  rejects(()->MissionModel.importReport(m,report(m).put("revision","0").toString()));
  rejects(()->MissionModel.importReport(m,report(m).toString()+" trailing"));
  rejects(()->MissionModel.importReport(m,"x".repeat(24001)));
  rejects(()->MissionModel.importReport(m,"[]"));
 }
 @Test public void reportCannotGrantPermissionOrClaimCompletion()throws Exception{
  JSONObject m=mission();
  rejects(()->MissionModel.importReport(m,report(m).put("status","COMPLETE").toString()));
  rejects(()->MissionModel.importReport(m,report(m).put("approve",true).toString()));
  rejects(()->MissionModel.importReport(m,report(m).put("goal","Changed").toString()));
  JSONObject x=report(m);x.getJSONArray("claims").getJSONObject(0).put("trust","VERIFIED");rejects(()->MissionModel.importReport(m,x.toString()));
 }
 @Test public void duplicateAndUnknownCriteriaRejected()throws Exception{
  JSONObject m=mission(),x=report(m);JSONArray a=x.getJSONArray("claims");a.put(a.getJSONObject(0));rejects(()->MissionModel.importReport(m,x.toString()));
  JSONObject y=report(m);y.getJSONArray("claims").getJSONObject(0).put("criterion","C99");rejects(()->MissionModel.importReport(m,y.toString()));
 }
 @Test public void explicitReviewIsBoundAndReopenedByNewClaim()throws Exception{
  JSONObject m=mission(),r=MissionModel.importReport(m,report(m).toString());
  rejects(()->MissionModel.review(r,"C1","",true));rejects(()->MissionModel.review(r,"C2","Checked",true));
  JSONObject accepted=MissionModel.review(r,"C1","Reviewed actual log",true);
  assertEquals(1,MissionModel.acceptedCount(accepted));assertEquals("C2",MissionModel.nextCriterion(accepted));
  JSONObject v=accepted.getJSONObject("reviews").getJSONObject("C1");assertEquals("USER_ACCEPTED",v.getString("state"));assertEquals("run-123",v.getString("evidenceRef"));assertEquals("Passed",v.getString("claim"));
  JSONObject reopened=MissionModel.importReport(accepted,report(accepted).toString());assertEquals(0,MissionModel.acceptedCount(reopened));
  JSONObject rejected=MissionModel.review(reopened,"C1","Log failed",false);assertEquals("C1",MissionModel.nextCriterion(rejected));assertEquals(0,MissionModel.acceptedCount(rejected));
 }
 @Test public void boundedHistoryAndRestartSerialization()throws Exception{
  JSONObject m=mission();for(int i=0;i<30;i++)m=MissionModel.importReport(m,report(m).toString());
  assertEquals(20,m.getJSONArray("history").length());assertEquals(30,m.getInt("revision"));
  JSONObject restored=new JSONObject(m.toString());assertEquals(MissionModel.prompt(m),MissionModel.prompt(restored));
 }
 @Test public void persistedMissionSeparateFromLegacyAndStaleWriteRejected()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
  // Dedicated test namespace; never clear target app projects or journal.
  Map<String,?> legacy=new HashMap<>(c.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE).getAll());
  Map<String,?> journal=new HashMap<>(c.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll());
  MissionStore s=new MissionStore(c,"loopchat_missions_test_v1");JSONObject m=s.create("QA","Goal","",Arrays.asList("Test"),"Existing");
  String id=m.getString("id");try{
   JSONObject r=s.importReport(id,0,report(m).toString());MissionStore reopened=new MissionStore(c,"loopchat_missions_test_v1");assertEquals(r.toString(),reopened.get(id).toString());
   rejects(()->reopened.importReport(id,0,report(m).toString()));assertEquals(1,reopened.get(id).getInt("revision"));
   assertEquals(legacy,c.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE).getAll());assertEquals(journal,c.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll());
  }finally{c.getSharedPreferences("loopchat_missions_test_v1",Context.MODE_PRIVATE).edit().remove("mission:"+id).commit();}
 }
 @Test public void invalidImportDoesNotOverwriteDurableMission()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();MissionStore s=new MissionStore(c,"loopchat_missions_test_v1");JSONObject m=s.create("QA","Goal","",Arrays.asList("Test"),"");String id=m.getString("id");
  try{rejects(()->s.importReport(id,0,report(m).put("status","COMPLETE").toString()));assertEquals(m.toString(),new MissionStore(c,"loopchat_missions_test_v1").get(id).toString());}
  finally{c.getSharedPreferences("loopchat_missions_test_v1",Context.MODE_PRIVATE).edit().remove("mission:"+id).commit();}
 }
}
