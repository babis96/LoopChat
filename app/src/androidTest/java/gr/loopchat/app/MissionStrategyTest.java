package gr.loopchat.app;
import org.json.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class MissionStrategyTest {
 interface Checked {void run()throws Exception;}
 private void rejects(Checked c)throws Exception{boolean rejected=false;try{c.run();}catch(IllegalArgumentException|JSONException e){rejected=true;}assertTrue("Must reject invalid input",rejected);}
 private Set<String> all(){return new LinkedHashSet<>(Arrays.asList(MissionStrategy.MODES));}
 private JSONObject mission()throws Exception{
  JSONObject m=MissionModel.create("test","Mission","Goal","No costs",Arrays.asList("Tests"),"");
  JSONObject task=new JSONObject().put("id","A").put("title","Implement first method").put("criterion","C1").put("deps",new JSONArray()).put("strategy","initial").put("maxAttempts",5).put("approvalRequired",false);
  return MissionPlan.approve(m,new JSONObject().put("version",1).put("mission","test").put("revision",0).put("tasks",new JSONArray().put(task)).toString(),5);
 }
 private JSONObject event(JSONObject m,String a,String note)throws Exception{return MissionPlan.transition(m,"A",a,note);}
 private JSONObject fail(JSONObject m)throws Exception{return event(event(event(m,"START","Start"),"REPORT","Initial test result"),"REJECT","Tests failed");}
 private JSONObject task(JSONObject m)throws Exception{return MissionPlan.task(m.getJSONObject("plan"),"A");}
 @Test public void policyChoosesUntriedAvailableMode()throws Exception{
  assertEquals("CONTROLLED_TEST",MissionStrategy.advise("QA_FAILED",3,false,false,all(),Collections.emptySet()).getString("mode"));
  assertEquals("LOCAL_ANALYSIS",MissionStrategy.advise("QA_FAILED",3,false,false,all(),Collections.singleton("CONTROLLED_TEST")).getString("mode"));
  assertEquals("BLOCKED",MissionStrategy.advise("QA_FAILED",3,false,false,Collections.singleton("DOCUMENTATION"),Collections.emptySet()).getString("action"));
 }
 @Test public void boundaryAndUncertainEffectsNeverRecommendAlternative()throws Exception{
  for(String f:new String[]{"USAGE_LIMIT","ACCESS_DENIED"})assertEquals("STOP_AT_SERVICE_BOUNDARY",MissionStrategy.advise(f,3,false,false,all(),Collections.emptySet()).getString("action"));
  assertEquals("RECONCILE_FIRST",MissionStrategy.advise("QA_FAILED",3,true,false,all(),Collections.emptySet()).getString("action"));
  assertEquals("WAIT_USER",MissionStrategy.advise("USER_APPROVAL_REQUIRED",3,false,false,all(),Collections.emptySet()).getString("action"));
  assertEquals("ATTEMPT_LIMIT",MissionStrategy.advise("QA_FAILED",0,false,false,all(),Collections.emptySet()).getString("action"));
  assertEquals("STOP",MissionStrategy.advise("QA_FAILED",3,false,true,all(),Collections.emptySet()).getString("action"));
 }
 @Test public void diagnosisBlocksRetryWhenBoundaryRemains()throws Exception{
  JSONObject f=fail(mission()),d=MissionStrategy.diagnose(f,"A","USAGE_LIMIT","Service limit reached",all());
  assertFalse(task(f).has("diagnosis"));
  rejects(()->MissionPlan.replanPrompt(d));rejects(()->event(d,"REPLAN","alt: A genuinely different test method"));
  assertEquals(1,d.getJSONObject("plan").getInt("spent"));
  assertEquals("REPLAN",MissionPlan.decision(d).getString("action"));
 }
 @Test public void attemptedStrategyIsRememberedAndNextAdviceChanges()throws Exception{
  JSONObject f=fail(mission()),d=MissionStrategy.diagnose(f,"A","QA_FAILED","Regression failure",all());
  JSONObject r=event(d,"REPLAN","alt: Run a deterministic isolated fixture");
  assertFalse(task(r).has("triedModes"));
  JSONObject run=event(r,"START","Start");assertEquals("CONTROLLED_TEST",task(run).getString("activeMode"));
  assertTrue(MissionContext.prompt(run).contains("CONTROLLED_TEST"));
  JSONObject failed=event(event(run,"REPORT","Still failed"),"REJECT","Failed fixture");
  JSONObject next=MissionStrategy.diagnose(failed,"A","QA_FAILED","Fixture failed",all());
  assertEquals("LOCAL_ANALYSIS",task(next).getJSONObject("diagnosis").getJSONObject("advice").getString("mode"));
 }
 @Test public void diagnosisRequiresCurrentFailedTaskAndKnownCapabilities()throws Exception{
  JSONObject m=mission();rejects(()->MissionStrategy.diagnose(m,"A","QA_FAILED","Reason",all()));
  JSONObject f=fail(m);rejects(()->MissionStrategy.diagnose(f,"A","UNKNOWN_KIND","Reason",all()));
  rejects(()->MissionStrategy.diagnose(f,"A","QA_FAILED","Reason",Collections.singleton("UNAVAILABLE_API")));
  rejects(()->MissionStrategy.diagnose(f,"B","QA_FAILED","Reason",all()));
 }
 @Test public void stagnationIsAdvisoryAndShortTextsDoNotMatch()throws Exception{
  assertFalse(MissionStagnation.similar("done","done"));
  String report="The build completed with regression tests passing and source artifacts unchanged";
  assertTrue(MissionStagnation.similar(report,report+" today"));
  assertFalse(MissionStagnation.similar(report,"Different approach uses an isolated fixture and validates all database migrations"));
  JSONObject m=event(event(mission(),"START","Start"),"REPORT",report);
  m=event(m,"REJECT","Failed");m=event(m,"REPLAN","alt: Run separate regression tests first");
  m=event(event(m,"START","Start"),"REPORT",report+" today");
  JSONObject signals=MissionStagnation.inspect(m);assertEquals(1,signals.getInt("similarReports"));assertTrue(signals.getBoolean("warning"));assertTrue(signals.getBoolean("advisoryOnly"));
  assertEquals("REVIEW",MissionPlan.decision(m).getString("action"));
 }
 @Test public void repeatedEvidenceDoesNotCreateAcceptance()throws Exception{
  JSONObject m=event(event(mission(),"START","Start"),"REPORT","Report one");m=MissionEvidence.attach(m,"A","USER_REFERENCE","same CI run","");
  m=event(m,"REJECT","Failed");m=event(m,"REPLAN","alt: Inspect a separate minimal fixture");m=event(event(m,"START","Start"),"REPORT","Report two");m=MissionEvidence.attach(m,"A","USER_REFERENCE","same CI run","");m=event(m,"REJECT","Failed again");
  JSONObject s=MissionStagnation.inspect(m);assertEquals(1,s.getInt("repeatedReferenceSets"));assertEquals(2,s.getInt("unresolvedFailureStreaks"));assertEquals("FAILED",task(m).getString("state"));assertEquals(0,MissionModel.acceptedCount(m));
 }
 @Test public void importedFailureSuggestionIsNotDiagnosisOrPermission()throws Exception{
  JSONObject m=event(mission(),"START","Start");
  JSONObject raw=new JSONObject().put("version",1).put("mission","test").put("revision",m.getInt("revision")).put("task","A").put("attempt",1).put("status","REPORTED").put("report","Failed regression").put("references",new JSONArray()).put("failureSuggestion",new JSONObject().put("failure","QA_FAILED").put("reason","Fixture failed"));
  JSONObject r=MissionResult.importResult(m,raw.toString());assertEquals("REVIEW",MissionPlan.decision(r).getString("action"));assertEquals("UNVERIFIED_REPORT",task(r).getJSONObject("failureSuggestion").getString("trust"));assertFalse(task(r).has("diagnosis"));
  JSONObject f=event(r,"REJECT","Confirmed failed test");assertFalse(task(f).has("diagnosis"));JSONObject d=MissionStrategy.diagnose(f,"A","QA_FAILED","User confirmed",all());assertEquals("CONTROLLED_TEST",task(d).getJSONObject("diagnosis").getJSONObject("advice").getString("mode"));
  raw.getJSONObject("failureSuggestion").put("failure","UNKNOWN_EFFECT");rejects(()->MissionResult.importResult(m,raw.toString()));
  raw.getJSONObject("failureSuggestion").put("failure","QA_FAILED").put("approved",true);rejects(()->MissionResult.importResult(m,raw.toString()));
 }
}
