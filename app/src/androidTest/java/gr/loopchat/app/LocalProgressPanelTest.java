package gr.loopchat.app;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import org.json.*;
@RunWith(AndroidJUnit4.class)
public class LocalProgressPanelTest {
 @Test public void acceptedCountsSeparateFromCompletion()throws Exception{
  LocalProgressPanel.Counts c=new LocalProgressPanel.Counts();c.add(new JSONObject().put("criteriaAccepted",1).put("criteriaTotal",2).put("tasksAccepted",2).put("tasksTotal",3).put("action","READY"));c.add(new JSONObject().put("criteriaAccepted",2).put("criteriaTotal",2).put("tasksAccepted",4).put("tasksTotal",4).put("action","SUMMARY"));assertEquals(2,c.readable);assertEquals(3,c.accepted);assertEquals(4,c.criteria);assertEquals(6,c.tasksAccepted);assertEquals(1,c.complete);
 }
 @Test public void malformedCountsCannotChangeAggregate()throws Exception{
  LocalProgressPanel.Counts c=new LocalProgressPanel.Counts();try{c.add(new JSONObject().put("criteriaAccepted",9).put("criteriaTotal",2).put("tasksAccepted",0).put("tasksTotal",0).put("action","SUMMARY"));fail();}catch(IllegalArgumentException expected){}assertEquals(0,c.readable);assertEquals(0,c.accepted);
 }
 @Test public void queueDueFutureCompletedAndMalformed()throws Exception{
  JSONArray q=new JSONArray().put(new JSONObject().put("done",true).put("due",10)).put(new JSONObject().put("done",false).put("due",20)).put(new JSONObject().put("done",false).put("due",30)).put(new JSONObject());
  assertArrayEquals(new int[]{1,1,1,1},LocalProgressPanel.queueCounts(q,20));
 }
 @Test public void summaryDoesNotClaimVerification()throws Exception{
  String s=LocalProgressPanel.summary(new LocalProgressPanel.Counts(),new int[4],new JSONObject(),new EvidenceStore.Summary(),new String[]{"SUCCESS","NOT_RUN","NOT_RUN","NOT_RUN"},"QA");assertTrue(s.contains("όχι ανεξάρτητη πιστοποίηση"));assertTrue(s.contains("Άγνωστα"));assertTrue(s.contains("1/4"));assertTrue(s.contains("δεν αθροίζονται"));
 }

 @Test public void unreadableDataDoesNotBecomeZero()throws Exception{
  assertNull(LocalProgressPanel.strictArray("{broken"));assertNull(LocalProgressPanel.strictArray("{}"));assertNull(LocalProgressPanel.queueCounts(null,0));assertEquals(0,LocalProgressPanel.strictArray("[]").length());
  String s=LocalProgressPanel.summary(new LocalProgressPanel.Counts(),null,new JSONObject(),null,new String[]{"NOT_RUN","NOT_RUN","NOT_RUN","NOT_RUN"},"QA");
  assertTrue(s.contains("Ουρά: Μη αναγνώσιμη"));assertTrue(s.contains("Συμφωνία SHA-256: Μη αναγνώσιμο ιστορικό"));
 }
}
