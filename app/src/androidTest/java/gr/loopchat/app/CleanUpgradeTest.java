package gr.loopchat.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.Assume;
import org.junit.runner.RunWith;
import org.json.*;
import java.util.*;
import static org.junit.Assert.*;

/** Explicit two-install fixture. Release-only first launch remains network-isolated; never dispatch external actions. */
@RunWith(AndroidJUnit4.class)
public class CleanUpgradeTest {
 private static final String PROJECT="QA upgrade synthetic";
 private static final String ROUTE="/c/qa-upgrade-synthetic";
 private static final String SESSION="qa-upgrade-session";
 private static final List<String> LEGACY=Arrays.asList("loopchat_missions_v1","loopchat_workspace","quick_work_local","tb_actions_results_v1","loopchat_evidence","loopchat_queue");
 private static String token(String stage){
  android.os.Bundle args=InstrumentationRegistry.getArguments();
  Assume.assumeTrue("Explicit upgrade fixture only",stage.equals(args.getString("upgrade_stage")));
  String token=args.getString("upgrade_token","");
  assertTrue("Unique explicit fixture token",token.matches("[a-f0-9]{32}"));
  assertTrue("Dedicated emulator required",Build.FINGERPRINT.contains("generic")||Build.MODEL.contains("sdk_gphone"));
  return token;
 }
 private static Context context(){return InstrumentationRegistry.getInstrumentation().getTargetContext();}
 private static SharedPreferences prefs(Context c,String name){return c.getSharedPreferences(name,Context.MODE_PRIVATE);}
 private static Map<String,Object> values(Object... pairs){
  Map<String,Object> out=new TreeMap<>();
  for(int i=0;i<pairs.length;i+=2)out.put((String)pairs[i],pairs[i+1]);
  return out;
 }
 private static Map<String,Map<String,Object>> fixtures(String token)throws Exception{
  Map<String,Map<String,Object>> all=new LinkedHashMap<>();
  for(String name:LEGACY)all.put(name,values(
    "__upgrade_token",token,"__upgrade_raw","{invalid Ελληνικά 😀 "+token,
    "__upgrade_int",Integer.MIN_VALUE,"__upgrade_long",Long.MAX_VALUE,
    "__upgrade_flag",false,"__upgrade_float",-0.0f,
    "__upgrade_set",new HashSet<>(Arrays.asList("","PENDING","Ω"))));
  all.get("tb_actions_results_v1").putAll(values("revision",7L,"TEST:state","PENDING","TEST:id",token,"ARCH:state","UNKNOWN","ARCH:output","historic"));
  JSONObject task=new JSONObject().put("id",token).put("project",PROJECT).put("task","Synthetic inert task")
    .put("due",Long.MAX_VALUE).put("done",false).put("session",SESSION).put("route",ROUTE);
  all.get("loopchat_queue").put("items",new JSONArray().put(task).toString());
  JSONObject notes=new JSONObject().put("mission","Synthetic "+token).put("allowAuto",false)
    .put("allowManual",false).put("allowBackground",false).put("allowHandoff",false);
  all.put("loopchat_projects",values("current",PROJECT,"project:"+PROJECT,notes.toString(),
    "chatlinks:"+PROJECT,new JSONArray().put("/c/qa-upgrade-old").put(ROUTE).toString()));
  all.put("MainActivity",values("loop_command_v2","Synthetic "+token,"resource_profile","ECONOMY","classic_last_route",ROUTE,
    "background_optin",false,"night_recovery_optin",true,"auto_rollover_optin",true,"retired_cleanup_optin",false,"dynamic_prompt_v1",true,"attach_project",false,"duration_minutes",30));
  JSONObject state=new JSONObject().put("phase","PAUSED").put("running",false).put("pending",false)
    .put("project",PROJECT).put("route",ROUTE).put("queueId",token);
  JSONObject journal=new JSONObject().put("schema",1).put("id",SESSION).put("route",ROUTE)
    .put("phase",0).put("active",false).put("state",state).put("events",new JSONArray());
  all.put("loopchat_journal",values("session_v1",journal.toString(),"sessions_v1",new JSONArray().put(journal).toString()));
  return all;
 }
 @SuppressWarnings("unchecked")
 private static void write(SharedPreferences p,Map<String,Object> data){
  SharedPreferences.Editor e=p.edit();
  for(Map.Entry<String,Object> item:data.entrySet()){
   String k=item.getKey();Object v=item.getValue();
   if(v instanceof String)e.putString(k,(String)v);
   else if(v instanceof Integer)e.putInt(k,(Integer)v);
   else if(v instanceof Long)e.putLong(k,(Long)v);
   else if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);
   else if(v instanceof Float)e.putFloat(k,(Float)v);
   else if(v instanceof Set)e.putStringSet(k,(Set<String>)v);
   else throw new AssertionError("Unexpected type");
  }
  assertTrue(e.commit());
 }
 @Test public void seedOldInstall()throws Exception{
  String token=token("seed");Context c=context();
  Map<String,Map<String,Object>> all=fixtures(token);
  // Check every store before making any write. Never clear or overwrite existing data.
  for(String name:all.keySet())assertTrue("Store not empty: "+name,prefs(c,name).getAll().isEmpty());
  for(String name:all.keySet()){
   write(prefs(c,name),all.get(name));
   assertEquals(all.get(name),prefs(c,name).getAll());
  }
  Log.i("LoopChatQA","CLEAN_UPGRADE_SEED_PASS "+token);
 }
 @Test public void verifyNewInstall()throws Exception{
  String token=token("verify");Context c=context();
  Map<String,Map<String,Object>> all=fixtures(token);
  for(String name:all.keySet())assertEquals(name,all.get(name),prefs(c,name).getAll());
  for(String name:LEGACY)assertEquals(all.get(name),LegacyArchiveDialog.read(c,name));
  assertEquals(PROJECT,ProjectNotes.current(c));
  assertEquals(Arrays.asList("/c/qa-upgrade-old",ROUTE),ProjectNotes.links(c).get(PROJECT));
  assertEquals("https://chatgpt.com"+ROUTE,ProjectNotes.linkedUrl(c,PROJECT));
  assertEquals(SESSION,new SessionJournal(c).load().getString("id"));
  assertEquals(SESSION,ProjectQueue.load(c).getJSONObject(0).getString("session"));
  assertTrue(TermuxResults.pending(c));
  assertEquals(7L,TermuxResults.snapshot(c).revision);
  for(String name:all.keySet())assertEquals("Read mutated "+name,all.get(name),prefs(c,name).getAll());
  String variant=InstrumentationRegistry.getArguments().getString("upgrade_variant","debug");
  assertTrue("Known candidate variant","debug".equals(variant)||"release".equals(variant));
  if("release".equals(variant)){
   boolean debug=(c.getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0;
   assertFalse("Installed release must not be debuggable",debug);
   assertTrue("Eligible release selection without QA opt-in",
     OwnedCoreSelection.allows(debug,false,true,true,true,false,()->true,()->true,()->true));
   try{
    c.getPackageManager().getActivityInfo(new android.content.ComponentName(c.getPackageName(),c.getPackageName()+".CoreFixtureActivity"),0);
    fail("Debug-only fixture Activity present in release");
   }catch(android.content.pm.PackageManager.NameNotFoundException expected){}
   Log.i("LoopChatQA","CLEAN_UPGRADE_RELEASE_VARIANT_PASS "+token);
   verifyPausedLaunch(c,token,all);
   Log.i("LoopChatQA","CLEAN_UPGRADE_PAUSED_LAUNCH_PASS "+token);
  }
  Log.i("LoopChatQA","CLEAN_UPGRADE_DATA_PRESERVED_PASS "+token);
 }
 private static void assertOffline(Context c){
  android.net.ConnectivityManager cm=c.getSystemService(android.net.ConnectivityManager.class);
  assertNotNull(cm);assertNull("Active network before/after offline launch",cm.getActiveNetwork());
  for(android.net.Network n:cm.getAllNetworks()){
   android.net.NetworkCapabilities cap=cm.getNetworkCapabilities(n);
   assertFalse("Internet-capable network during offline launch",cap!=null&&cap.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET));
  }
  assertEquals(1,android.provider.Settings.Global.getInt(c.getContentResolver(),android.provider.Settings.Global.AIRPLANE_MODE_ON,0));
 }
 private static void verifyPausedLaunch(Context c,String token,Map<String,Map<String,Object>> all)throws Exception{
  assertOffline(c);
  assertNull(LoopService.instance.get());
  try(androidx.test.core.app.ActivityScenario<MainActivity> scenario=androidx.test.core.app.ActivityScenario.launch(MainActivity.class)){
   for(int i=0;i<3;i++){
    scenario.onActivity(a->{
     assertOffline(a);
     assertFalse(a.active());assertFalse(a.evaluating());assertFalse(a.batchActive());
     assertNull(a.ownedDriver);assertNull(LoopService.instance.get());
     assertTrue("No automatic recovery of paused session",a.launchResumeId.isEmpty());
     assertFalse(a.localTickerNeeded());assertFalse(a.supervisorNeeded());
     if(Build.VERSION.SDK_INT>=29){assertFalse(a.h.hasCallbacks(a.ticker));assertFalse(a.h.hasCallbacks(a.supervisorTicker));}
     assertEquals(PROJECT,ProjectNotes.current(a));assertEquals("https://chatgpt.com"+ROUTE,ProjectNotes.linkedUrl(a,PROJECT));
     assertEquals("Synthetic "+token,a.command.getText().toString());
     assertTrue(a.dynamicPrompt.isChecked());assertTrue(a.autoRecover.isChecked());assertTrue(a.autoRollover.isChecked());
     assertFalse(a.background.isChecked());assertFalse(a.autoDeleteRetired.isChecked());assertFalse(a.attachProject.isChecked());
     assertEquals(ResourcePolicy.Profile.ECONOMY,a.resourceProfile);assertEquals(30,a.durationMinutes);assertFalse(a.pause.isEnabled());
    });
    if(i<2)android.os.SystemClock.sleep(3000);
   }
  }
  assertOffline(c);assertNull(LoopService.instance.get());
  // First launch may legitimately introduce defaults or browser navigation metadata.
  // All original typed values must survive; no changes to project, journal or retired stores.
  for(String name:all.keySet()){
   Map<String,?> got=prefs(c,name).getAll();
   if("MainActivity".equals(name)){
    for(Map.Entry<String,Object> item:all.get(name).entrySet())assertEquals(name+":"+item.getKey(),item.getValue(),got.get(item.getKey()));
   }else assertEquals("Launch mutated "+name,all.get(name),got);
  }
 }
}
