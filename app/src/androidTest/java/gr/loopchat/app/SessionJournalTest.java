package gr.loopchat.app;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import android.content.Context;
import org.json.*;

@RunWith(AndroidJUnit4.class)
public class SessionJournalTest {
 private SessionJournal journal;
 private Context getContext(){return InstrumentationRegistry.getInstrumentation().getTargetContext();}
 @Before public void setUp()throws Exception{getContext().getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();journal=new SessionJournal(getContext());}
 @After public void tearDown()throws Exception{getContext().getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();}
 private JSONObject state(int count,boolean pending)throws JSONException{return new JSONObject().put("running",true).put("count",count).put("confirmed",Math.max(0,count-1)).put("pending",pending).put("project","QA");}
 @Test public void testDurablePendingAndRouteIsolation()throws Exception{
  String id=SessionJournal.newId();assertTrue(journal.save(id,"/c/qa-a",state(1,true),0,0,"INTENT",true));
  JSONObject read=new SessionJournal(getContext()).load();
  assertTrue(SessionJournal.recoverable(read,"/c/qa-a"));assertFalse(SessionJournal.recoverable(read,"/c/qa-b"));assertTrue(SessionJournal.ambiguous(read));assertEquals(1,read.getJSONObject("state").getInt("count"));
 }
 @Test public void testRolloverIncompleteRequiresReview()throws Exception{
  String id=SessionJournal.newId();assertTrue(journal.save(id,"/c/qa-a",state(1,false),0,2,"HANDOFF_PREPARE",true));
  assertTrue(SessionJournal.ambiguous(journal.load()));assertFalse(SessionJournal.recoverable(journal.load(),"/c/qa-a"));
 }
 @Test public void testMultipleSessionsAndBoundedEvents()throws Exception{
  String a=SessionJournal.newId(),b=SessionJournal.newId();
  assertTrue(journal.save(a,"/c/qa-a",state(1,true),0,0,"INTENT",true));
  assertTrue(journal.save(b,"/c/qa-b",state(2,false),0,0,"START",true));
  assertEquals(a,journal.loadForRoute("/c/qa-a").getString("id"));assertEquals(b,journal.loadForRoute("/c/qa-b").getString("id"));
  for(int i=0;i<155;i++)assertTrue(journal.save(b,"/c/qa-b",state(i,false),0,0,"EVENT_"+i,true));
  assertEquals(150,journal.load().getJSONArray("events").length());assertEquals(2,journal.archive().length());
 }
 @Test public void testCommandFingerprint(){assertEquals(SessionJournal.digest("test"),SessionJournal.digest("test"));assertFalse(SessionJournal.digest("test").equals(SessionJournal.digest("other")));}

 @Test public void testQueueDueAndDone()throws Exception{
  JSONObject a=ProjectQueue.item("QA","ready",100),b=ProjectQueue.item("QA","later",1000);JSONArray items=new JSONArray().put(a).put(b);
  assertEquals(1,ProjectQueue.dueCount(items,500));
  JSONArray completed=ProjectQueue.update(items,a.getString("id"),false);
  assertEquals(0,ProjectQueue.dueCount(completed,500));
  assertTrue(completed.getJSONObject(0).getBoolean("done"));
  assertEquals(1,ProjectQueue.update(completed,b.getString("id"),true).length());
 }
 @Test public void testProjectContextRequiresOptIn()throws Exception{
  Context c=getContext();android.content.SharedPreferences prefs=c.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
  String previous=prefs.getString("current","LoopChat"),name="QA-"+SessionJournal.newId();
  try{JSONObject j=new JSONObject().put("mode","Design").put("mission","Fixture mission");assertTrue(prefs.edit().putString("current",name).putString("project:"+name,j.toString()).commit());
   assertEquals("base",ProjectNotes.commandFor(c,"base",false));
   String prompt=ProjectNotes.commandFor(c,"base",true);assertTrue(prompt.startsWith("base"));assertTrue(prompt.contains("Fixture mission"));assertTrue(prompt.contains("Design only."));
  }finally{prefs.edit().putString("current",previous).remove("project:"+name).commit();}
 }

 @Test public void testHandoffReconciliationRequiresRecordedTarget()throws Exception{
  String id=SessionJournal.newId();JSONObject old=state(4,false).put("handoffTarget","/c/qa-new").put("observedCompleted",3);
  assertTrue(journal.save(id,"/c/qa-old",old,1,3,"HANDOFF_TARGET_OBSERVED",false));
  JSONObject saved=journal.load();
  assertTrue(SessionJournal.handoffReviewable(saved,"/c/qa-new"));
  assertFalse(SessionJournal.handoffReviewable(saved,"/c/qa-other"));
  assertFalse(SessionJournal.handoffReviewable(saved,"/c/qa-old"));
  JSONObject recovered=SessionJournal.reconciledHandoffState(saved,"/c/qa-new");
  assertEquals(5,recovered.getInt("count"));assertEquals(3,recovered.getInt("confirmed"));
  assertEquals(3,recovered.getInt("observedCompleted"));assertTrue(recovered.getBoolean("pending"));assertFalse(recovered.getBoolean("running"));
  assertTrue(journal.save(id,"/c/qa-new",recovered,2,0,"HANDOFF_REVIEWED",false));
  assertTrue(SessionJournal.recoverable(journal.load(),"/c/qa-new"));assertTrue(SessionJournal.ambiguous(journal.load()));
  assertFalse(SessionJournal.handoffReviewable(journal.load(),"/c/qa-new"));
 }

 @Test public void recreationRestoresNavigationOnlyForMatchingNonterminalSession()throws Exception{
  String id=SessionJournal.newId(),route="/c/qa-reopen";
  JSONObject pending=state(1,true).put("phase","PAUSED");
  assertTrue(journal.save(id,route,pending,0,0,"STOP: recreation",false));
  JSONObject read=journal.load();
  assertEquals(route,SessionJournal.reopenRoute(read,id,route));
  assertEquals("",SessionJournal.reopenRoute(read,"other",route));
  assertEquals("",SessionJournal.reopenRoute(read,id,"/c/other"));
  assertEquals("",SessionJournal.reopenRoute(read,id,"//evil.example"));
  assertTrue(SessionJournal.ambiguous(read));assertFalse(read.optBoolean("active"));
  assertTrue(journal.save(id,route,pending.put("phase","COMPLETED"),0,0,"TB_COMPLETE",false));
  assertEquals("",SessionJournal.reopenRoute(journal.load(),id,route));
  assertTrue(journal.save(id,route,pending.put("phase","PAUSED"),0,2,"HANDOFF",false));
  assertEquals("",SessionJournal.reopenRoute(journal.load(),id,route));
 }
}
