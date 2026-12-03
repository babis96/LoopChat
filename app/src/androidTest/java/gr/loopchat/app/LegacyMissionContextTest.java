package gr.loopchat.app;
import android.content.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import org.json.*;
import java.util.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class LegacyMissionContextTest {
 private static String fixture()throws Exception{return new JSONObject().put("mission","goal").put("constraints","limits").put("checkpoint","last").put("next","next task").put("done",2).put("total",3).put("allowAuto",true).put("preparedPrompt","PRIVATE").put("history",new JSONArray().put(new JSONObject().put("checkpoint","earlier").put("time",1).put("private","PRIVATE"))).toString();}
 @Test public void capturesOnlyArchivalContent()throws Exception{
  JSONObject o=LegacyMissionContext.capture("QA",fixture());assertEquals("last",o.getString("checkpoint"));assertEquals("next task",o.getString("next"));assertEquals("earlier",o.getJSONArray("history").getJSONObject(0).getString("checkpoint"));assertEquals(2,o.getInt("done"));assertFalse(o.has("allowAuto"));assertFalse(o.toString().contains("PRIVATE"));
 }
 @Test public void invalidCountsRejected()throws Exception{
  try{LegacyMissionContext.capture("QA","{\"done\":4,\"total\":2}");fail();}catch(IllegalArgumentException expected){}
 }
 @Test public void rejectsOversizeWithoutSilentTruncation()throws Exception{
  try{LegacyMissionContext.capture("QA",new JSONObject().put("checkpoint","x".repeat(16001)).toString());fail();}catch(IllegalArgumentException expected){}
 }
 @Test public void newMissionRetainsArchiveWithoutGrantingAcceptance()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();SharedPreferences p=c.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
  String name="QA-"+UUID.randomUUID(),key="project:"+name,ns="qa-legacy-"+UUID.randomUUID(),raw=fixture();
  MissionStore store=new MissionStore(c,ns);
  try{
   assertTrue(p.edit().putString(key,raw).commit());
   JSONObject j=store.createFromLegacy(c,"New","goal","limits",Arrays.asList("criterion"),name,raw);
   JSONObject saved=store.get(j.getString("id"));assertEquals(0,saved.getInt("revision"));assertEquals(0,saved.getJSONObject("reviews").length());assertTrue(saved.isNull("checkpoint"));assertEquals("last",saved.getJSONObject("legacyContext").getString("checkpoint"));assertEquals(raw,p.getString(key,""));
   assertEquals("PLAN_REQUIRED",MissionWorkspace.route(saved).getString("action"));assertEquals(0,MissionWorkspace.route(saved).getInt("criteriaAccepted"));
   assertEquals("last",MissionBackup.read(saved.toString()).getJSONObject("legacyContext").getString("checkpoint"));
  }finally{p.edit().remove(key).commit();c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().clear().commit();}
 }
 @Test public void rejectsStaleLegacySource()throws Exception{
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();SharedPreferences p=c.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
  String name="QA-"+UUID.randomUUID(),key="project:"+name,ns="qa-legacy-"+UUID.randomUUID();
  MissionStore store=new MissionStore(c,ns);
  try{assertTrue(p.edit().putString(key,"{}").commit());try{store.createFromLegacy(c,"New","goal","",Arrays.asList("criterion"),name,fixture());fail();}catch(IllegalArgumentException expected){}assertTrue(store.ids().isEmpty());}finally{p.edit().remove(key).commit();c.getSharedPreferences(ns,Context.MODE_PRIVATE).edit().clear().commit();}
 }
}
