package gr.loopchat.app;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.*;
import org.junit.runner.RunWith;
import org.json.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class LegacyLocalArchiveTest {
 @Test public void checkpointOnlySelectedFields()throws Exception{
  JSONObject j=new JSONObject().put("mission","goal").put("checkpoint","reviewed").put("secret","SECRET_FIELD").put("allowAuto",true);
  String s=LegacyLocalArchive.checkpoint("QA",j);assertTrue(s.contains("goal"));assertTrue(s.contains("reviewed"));assertFalse(s.contains("SECRET_FIELD"));assertFalse(s.contains("allowAuto"));
 }
 @Test public void sessionExcludesPrivateRouteAndArbitraryEventText()throws Exception{
  JSONObject j=new JSONObject().put("schema",1).put("route","PRIVATE_ROUTE").put("state",new JSONObject().put("count",3).put("confirmed",2).put("pending",true).put("project","QA").put("commandDigest","PRIVATE_DIGEST")).put("events",new JSONArray().put(new JSONObject().put("event","PRIVATE_EVENT").put("count",3).put("confirmed",2)));
  String s=LegacyLocalArchive.session(j);assertTrue(s.contains("2/3"));assertTrue(s.contains("Ναι"));assertFalse(s.contains("PRIVATE_"));
 }
 @Test public void malformedAndOversizedHistoryIsBounded()throws Exception{
  JSONArray arr=new JSONArray();for(int i=0;i<30;i++)arr.put(new JSONObject().put("schema",1).put("state",new JSONObject().put("count",i)));
  arr.put("bad");assertEquals(19,LegacyLocalArchive.sessions(arr).size());assertEquals(29,LegacyLocalArchive.sessions(arr).get(0).getJSONObject("state").getInt("count"));assertTrue(LegacyLocalArchive.sessions(null).isEmpty());
 }
 @Test public void fieldsAreBounded(){StringBuilder b=new StringBuilder();for(int i=0;i<5000;i++)b.append('x');assertTrue(LegacyLocalArchive.bounded(b.toString()).length()<4100);}

 @Test public void checkpointHistoryIsBoundedAndNewestFirst()throws Exception{
  JSONArray history=new JSONArray();for(int i=0;i<12;i++)history.put(new JSONObject().put("checkpoint","VALUE_"+i+";").put("time",i));
  String s=LegacyLocalArchive.checkpoint("QA",new JSONObject().put("history",history));
  assertTrue(s.indexOf("VALUE_11;")<s.indexOf("VALUE_10;"));assertTrue(s.contains("VALUE_2;"));assertFalse(s.contains("VALUE_1;"));assertFalse(s.contains("VALUE_0;"));
 }
}
