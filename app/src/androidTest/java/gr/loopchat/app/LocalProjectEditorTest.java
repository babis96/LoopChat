package gr.loopchat.app;
import android.content.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import org.json.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class LocalProjectEditorTest {
 @Test public void preservesPermissionsAndUnknownFields()throws Exception{
  JSONObject old=new JSONObject().put("allowAuto",false).put("allowBackground",false).put("extra","keep").put("checkpoint","old");
  JSONObject next=LocalProjectEditor.candidate(old.toString(),new String[]{"goal","limits","new","next"},1,2,123);
  assertFalse(next.getBoolean("allowAuto"));assertFalse(next.getBoolean("allowBackground"));assertEquals("keep",next.getString("extra"));assertEquals("old",next.getJSONArray("history").getJSONObject(0).getString("checkpoint"));assertEquals("new",next.getString("checkpoint"));
 }
 @Test public void unchangedCheckpointDoesNotAppendHistory()throws Exception{
  JSONObject old=new JSONObject().put("checkpoint","old").put("history",new JSONArray().put(new JSONObject().put("checkpoint","earlier")));
  assertEquals(1,LocalProjectEditor.candidate(old.toString(),new String[]{"","","old",""},0,0,1).getJSONArray("history").length());
 }
 @Test public void invalidCountsRejected()throws Exception{
  try{LocalProjectEditor.candidate("{}",new String[]{"","","",""},3,2,0);fail();}catch(IllegalArgumentException expected){}
 }
 @Test public void staleEditsAndSelectionsRejected()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();SharedPreferences p=c.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);String name="QA-"+java.util.UUID.randomUUID(),key="project:"+name;String old="{\"checkpoint\":\"old\"}",current="{\"checkpoint\":\"current\"}";
  try{assertTrue(p.edit().putString(key,current).commit());assertFalse(LocalProjectEditor.save(c,name,old,new String[]{"","","new",""},0,0));assertFalse(LocalProjectEditor.select(c,name,old));assertEquals(current,p.getString(key,""));assertTrue(LocalProjectEditor.save(c,name,current,new String[]{"","","new",""},0,0));assertEquals("new",new JSONObject(p.getString(key,"")).getString("checkpoint"));}finally{p.edit().remove(key).commit();}
 }
}
