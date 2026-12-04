package gr.loopchat.app;
import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class RoadTo3Test {
 @Test public void metricsCountAndCarry(){
  JSONObject s=new JSONObject(),t=new JSONObject();
  assertEquals(0,RuntimeHealth.count(s,RuntimeHealth.Event.DRIVER_GAP));
  RuntimeHealth.record(s,RuntimeHealth.Event.DRIVER_GAP);RuntimeHealth.record(s,RuntimeHealth.Event.DRIVER_GAP);
  RuntimeHealth.record(s,RuntimeHealth.Event.NETWORK_WAIT);RuntimeHealth.carry(s,t);
  assertEquals(2,RuntimeHealth.count(t,RuntimeHealth.Event.DRIVER_GAP));
  assertEquals(1,RuntimeHealth.count(t,RuntimeHealth.Event.NETWORK_WAIT));
  assertEquals(0,RuntimeHealth.count(t,RuntimeHealth.Event.RECOVERY));
  RuntimeHealth.record(t,RuntimeHealth.Event.DRIVER_GAP);
  assertEquals(2,RuntimeHealth.count(s,RuntimeHealth.Event.DRIVER_GAP));
  assertEquals(3,RuntimeHealth.count(t,RuntimeHealth.Event.DRIVER_GAP));
  RuntimeHealth.carry(s,t);assertEquals(3,RuntimeHealth.count(t,RuntimeHealth.Event.DRIVER_GAP));
  assertNotEquals(RuntimeHealth.signature(s),RuntimeHealth.signature(t));
 }
 @Test public void metricSaturation(){
  JSONObject s=new JSONObject(),h=new JSONObject();
  SessionJournal.put(s,RuntimeHealth.KEY,h);SessionJournal.put(h,"RECOVERY",Integer.MAX_VALUE);
  RuntimeHealth.record(s,RuntimeHealth.Event.RECOVERY);assertEquals(Integer.MAX_VALUE,RuntimeHealth.count(s,RuntimeHealth.Event.RECOVERY));
  SessionJournal.put(h,"READ_RETRY",-20);RuntimeHealth.record(s,RuntimeHealth.Event.READ_RETRY);
  assertEquals(1,RuntimeHealth.count(s,RuntimeHealth.Event.READ_RETRY));
 }
 @Test public void queueOrderAndEligibility(){
  JSONObject future=ProjectQueue.item("A","Future",101),first=ProjectQueue.item("B","First",1),second=ProjectQueue.item("C","Second",1),done=ProjectQueue.item("D","Done",0);
  SessionJournal.put(done,"done",true);
  JSONArray a=new JSONArray().put(future).put(done).put(first).put(second);
  assertSame(first,ProjectQueue.nextDue(a,100));assertEquals(2,ProjectQueue.dueCount(a,100));
  assertFalse(ProjectQueue.eligible(future,100));assertFalse(ProjectQueue.eligible(done,100));
  assertSame(second,ProjectQueue.nextDue(ProjectQueue.update(a,first.optString("id"),false),100));
  assertNull(ProjectQueue.find(a,"unknown"));assertSame(first,ProjectQueue.find(a,first.optString("id")));
  assertFalse(ProjectQueue.eligible(new JSONObject(),100));
 }
 @Test public void queueClaimIsExclusiveAndBoundToExactTask(){
  JSONObject j=ProjectQueue.item("QA","Original",10),expected;
  try{expected=new JSONObject(j.toString());}catch(JSONException e){throw new AssertionError(e);}
  JSONArray a=new JSONArray().put(j);
  assertFalse(ProjectQueue.reserve(a,expected,"/c/qa","s1",9));
  assertTrue(ProjectQueue.reserve(a,expected,"/c/qa","s1",10));
  assertFalse(ProjectQueue.reserve(a,expected,"/c/qa","s2",20));
  assertEquals(0,ProjectQueue.dueCount(a,20));
  JSONObject st=new JSONObject();SessionJournal.put(st,"queueId",j.optString("id"));SessionJournal.put(st,"queueDigest",SessionJournal.digest("Original"));
  assertTrue(ProjectQueue.matchesBinding(a,st,"s1","/c/qa","QA"));
  assertFalse(ProjectQueue.matchesBinding(a,st,"s2","/c/qa","QA"));
  assertFalse(ProjectQueue.matchesBinding(a,st,"s1","/c/other","QA"));
  assertFalse(ProjectQueue.matchesBinding(a,st,"s1","/c/qa","Other"));
  SessionJournal.put(j,"task","Changed");assertFalse(ProjectQueue.matchesBinding(a,st,"s1","/c/qa","QA"));
 }
 @Test public void queueReleaseRequiresMatchingReservation(){
  JSONObject j=ProjectQueue.item("QA","Original",10);JSONArray a=new JSONArray().put(j);
  assertTrue(ProjectQueue.reserve(a,j,"/c/qa","s1",10));
  assertFalse(ProjectQueue.releaseBinding(a,j.optString("id"),"other"));
  assertEquals(0,ProjectQueue.dueCount(a,20));
  assertTrue(ProjectQueue.releaseBinding(a,j.optString("id"),"s1"));
  assertFalse(j.has("session"));assertFalse(j.has("route"));
  assertEquals(1,ProjectQueue.dueCount(a,20));
  assertFalse(ProjectQueue.releaseBinding(a,j.optString("id"),"s1"));
 }
 @Test public void batchPlanIsBoundedOrderedAndRouteUnique(){
  JSONObject a=ProjectQueue.item("A","A task",20),b=ProjectQueue.item("B","B task",10),c=ProjectQueue.item("A","Second task",30),future=ProjectQueue.item("C","Later",100);
  JSONArray q=new JSONArray().put(a).put(b).put(c).put(future);
  java.util.Map<String,java.util.List<String>> links=new java.util.HashMap<>();
  links.put("A",java.util.Arrays.asList("/c/a"));links.put("B",java.util.Arrays.asList("/c/b"));links.put("C",java.util.Arrays.asList("/c/c"));
  JSONArray plan=ProjectQueue.batchPlan(q,links,50);assertEquals(2,plan.length());
  JSONObject entry=plan.optJSONObject(0);assertEquals(b.optString("id"),entry.optString("id"));assertFalse(entry.has("task"));
  assertTrue(ProjectQueue.batchMatches(entry,b,50));SessionJournal.put(b,"task","Changed");assertFalse(ProjectQueue.batchMatches(entry,b,50));
  assertTrue(ProjectQueue.reserve(q,a,"/c/a","session-a",50));
  assertEquals(1,ProjectQueue.batchPlan(q,links,50).length());
  assertFalse(ProjectQueue.reserve(q,c,"/c/a","session-c",50));
  assertFalse(ProjectQueue.reserve(q,c,"/c/alternate","session-c",50));
 }
 @Test public void batchAdvanceRequiresConfirmedTerminalAndExactBinding(){
  JSONObject item=ProjectQueue.item("A","Task",0);JSONArray q=new JSONArray().put(item);
  java.util.Map<String,java.util.List<String>> links=new java.util.HashMap<>();links.put("A",java.util.Arrays.asList("/c/a"));
  JSONObject entry=ProjectQueue.batchPlan(q,links,1).optJSONObject(0),st=new JSONObject();
  SessionJournal.put(st,"phase","COMPLETED");SessionJournal.put(st,"count",2);SessionJournal.put(st,"confirmed",2);SessionJournal.put(st,"lastConfirmedAttempt",2);
  SessionJournal.put(st,"queueId",entry.optString("id"));SessionJournal.put(st,"queueDigest",entry.optString("digest"));SessionJournal.put(st,"project","A");SessionJournal.put(st,"route","/c/a");
  assertTrue(ProjectQueue.batchTerminal(st,entry));
  SessionJournal.put(st,"pending",true);assertFalse(ProjectQueue.batchTerminal(st,entry));SessionJournal.put(st,"pending",false);
  SessionJournal.put(st,"confirmed",1);assertFalse(ProjectQueue.batchTerminal(st,entry));SessionJournal.put(st,"confirmed",2);
  SessionJournal.put(st,"phase","NEEDS_USER");assertFalse(ProjectQueue.batchTerminal(st,entry));SessionJournal.put(st,"phase","COMPLETED");
  SessionJournal.put(st,"route","/c/other");assertFalse(ProjectQueue.batchTerminal(st,entry));
 }
 @Test public void corruptQueueFailsClosedWithoutOverwrite(){
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
  android.content.SharedPreferences p=c.getSharedPreferences("loopchat_queue",Context.MODE_PRIVATE);
  String prior=p.getString("items",null);
  try{
   assertTrue(p.edit().putString("items","{broken").commit());
   try{ProjectQueue.load(c);fail("Corrupt queue must not be interpreted as empty");}catch(IllegalStateException expected){}
   assertEquals("μη αναγνώσιμη",ProjectQueue.dueLabel(c,100));
   assertFalse(ProjectQueue.save(c,new JSONArray()));assertEquals("{broken",p.getString("items",""));
   String malformed=new JSONArray().put(ProjectQueue.item("A","Task",1)).put("bad").toString();
   assertTrue(p.edit().putString("items",malformed).commit());assertFalse(ProjectQueue.save(c,new JSONArray()));assertEquals(malformed,p.getString("items",""));
   JSONObject one=ProjectQueue.item("A","Task",1);String duplicate=new JSONArray().put(one).put(one).toString();
   assertTrue(p.edit().putString("items",duplicate).commit());assertFalse(ProjectQueue.save(c,new JSONArray()));assertEquals(duplicate,p.getString("items",""));
  }finally{if(prior==null)p.edit().remove("items").commit();else p.edit().putString("items",prior).commit();}
 }
}
