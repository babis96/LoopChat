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
}
