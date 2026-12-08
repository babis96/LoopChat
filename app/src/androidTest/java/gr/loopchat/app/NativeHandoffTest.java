package gr.loopchat.app;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import org.json.JSONObject;

@RunWith(AndroidJUnit4.class)
public class NativeHandoffTest {
 @Test public void officialPackage(){assertEquals("com.openai.chatgpt",NativeHandoff.PACKAGE);}
 @Test public void quickPromptHasBoundaries() throws Exception {
  String p=QuickWorkScreen.prompt("Test","No cost","M1");
  assertTrue(p.contains("Όχι εξωτερικές αλλαγές"));assertTrue(p.contains("Η αναφορά δεν είναι πιστοποίηση"));
 }
 @Test public void quickPackMatchesContract() throws Exception {
  String p=QuickWorkScreen.prompt("  Test  ","No cost","M1");
  JSONObject pack=new JSONObject(p.substring(p.indexOf("\n")+1));
  assertEquals("M1",pack.getString("id"));assertEquals("Test",pack.getString("goal"));
  assertEquals(1,pack.getInt("version"));assertEquals(0,pack.getInt("revision"));assertEquals(0,pack.getInt("maxCost"));
  assertEquals("CONTENT_ONLY",pack.getString("scope"));assertEquals("USER_SELECTED_CONTENT_SCOPE",pack.getString("trust"));
 }
 @Test(expected=IllegalArgumentException.class) public void rejectsEmptyGoal() throws Exception {QuickWorkScreen.prompt("   ","","M1");}
 @Test(expected=IllegalArgumentException.class) public void rejectsOversizeConstraints() throws Exception {QuickWorkScreen.prompt("Test","x".repeat(2001),"M1");}
 @Test(expected=IllegalArgumentException.class) public void rejectsInvalidIdentifier() throws Exception {QuickWorkScreen.prompt("Test","","../../bad");}
 @Test public void onlyPromptsOfferHandoff(){
  assertTrue(NativeHandoff.isPromptLabel("LoopChat task"));assertTrue(NativeHandoff.isPromptLabel("LoopChat batch"));assertFalse(NativeHandoff.isPromptLabel("LoopChat report"));assertFalse(NativeHandoff.isPromptLabel("LoopChat mission snapshot"));assertFalse(NativeHandoff.isPromptLabel(null));
 }
 private JSONObject report(String status,String next)throws Exception{
  return new JSONObject().put("version",1).put("mission","M1").put("revision",0).put("status",status).put("summary","Example").put("artifacts",new org.json.JSONArray().put("Artifact")).put("next",next);
 }
 @Test public void reportIsUnverified()throws Exception{
  JSONObject x=QuickWorkReport.parse("M1",report("REPORTED","").toString());assertEquals("UNVERIFIED_REPORT",x.getString("trust"));assertFalse(x.getBoolean("automaticallyAccepted"));assertFalse(x.getBoolean("automaticReplay"));
 }
 @Test(expected=org.json.JSONException.class) public void rejectsWrongMission()throws Exception{QuickWorkReport.parse("M2",report("REPORTED","").toString());}
 @Test(expected=org.json.JSONException.class) public void rejectsPartialWithoutNext()throws Exception{QuickWorkReport.parse("M1",report("PARTIAL","").toString());}
 @Test(expected=org.json.JSONException.class) public void rejectsTrailingText()throws Exception{QuickWorkReport.parse("M1",report("REPORTED","").toString()+" extra");}

 private void assertClassRemoved(String name){
  android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
  try{
   Class.forName(c.getPackageName()+"."+name,false,c.getClassLoader());
   fail("Retired production class still loadable: "+name);
  }catch(ClassNotFoundException expected){}
 }
 @Test public void nativeWorkspaceClassRemoved(){assertClassRemoved("NativeWorkspaceActivity");}
 @Test public void ordinaryChatMarkers(){
  assertEquals(NativeChatPrompt.Marker.CONTINUE,NativeChatPrompt.marker(" TB_CONTINUE "));
  assertEquals(NativeChatPrompt.Marker.COMPLETE,NativeChatPrompt.marker("TB_COMPLETE"));
  assertEquals(NativeChatPrompt.Marker.UNKNOWN,NativeChatPrompt.marker("TB_BLOCKED"));
  for(String x:new String[]{null,"","TB_CONTINUE extra","text\nTB_CONTINUE","\u0060TB_CONTINUE\u0060","tb_continue"})assertEquals(NativeChatPrompt.Marker.UNKNOWN,NativeChatPrompt.marker(x));
 }
 @Test public void ordinaryChatScope(){
  String p=NativeChatPrompt.start(" Goal "," Limit ");assertTrue(p.contains("πληρωμένο API"));assertTrue(p.contains("κανονική συνομιλία"));assertTrue(p.contains("5 ουσιαστικούς κύκλους"));assertTrue(p.endsWith("Στόχος: Goal\nΠεριορισμοί: Limit"));
  assertTrue(NativeChatPrompt.continuation("TB_CONTINUE").contains("ίδια συνομιλία"));
 }
 @Test public void ordinaryChatRefusesNonContinue(){
  for(String x:new String[]{null,"","TB_COMPLETE","TB_BLOCKED","TB_CONTINUE extra"}){try{NativeChatPrompt.continuation(x);fail("Unexpected continuation");}catch(IllegalArgumentException expected){}}
 }
 @Test public void ordinaryChatRejectsInvalidGoal(){
  for(String x:new String[]{null," ","x".repeat(4001)}){try{NativeChatPrompt.start(x,"");fail("Unexpected goal");}catch(IllegalArgumentException expected){}}
 }
 @Test public void nativeMarkerShareClassRemoved(){assertClassRemoved("NativeMarkerShare");}
 @Test public void nativeChatScreenClassRemoved(){assertClassRemoved("NativeChatScreen");}
 @Test public void retiredMissionAndQuickWorkUiAbsent(){
  assertClassRemoved("MissionScreen");
  java.util.Set<String> quickMethods=new java.util.HashSet<>(),handoffMethods=new java.util.HashSet<>();
  for(java.lang.reflect.Method method:QuickWorkScreen.class.getDeclaredMethods())quickMethods.add(method.getName());
  for(java.lang.reflect.Method method:NativeHandoff.class.getDeclaredMethods())handoffMethods.add(method.getName());
  assertEquals(java.util.Collections.singleton("prompt"),quickMethods);
  assertEquals(java.util.Collections.singleton("isPromptLabel"),handoffMethods);
  assertClassRemoved("NativeWorkspaceActivity");assertClassRemoved("NativeMarkerShare");assertClassRemoved("NativeChatScreen");
  for(java.lang.reflect.Method method:EvidenceStore.class.getDeclaredMethods()){
   assertFalse(java.util.Arrays.asList("add","load","report","summary","prefs").contains(method.getName()));
  }
  for(java.lang.reflect.Method method:MainActivity.class.getDeclaredMethods()){
   assertFalse(java.util.Arrays.asList("pickEvidence","showEvidence","showReport","onActivityResult").contains(method.getName()));
  }
  android.util.Log.i("LoopChatQA","CLASSIC_EVIDENCE_UI_REMOVED_PASS");
  android.util.Log.i("LoopChatQA","LEGACY_NATIVE_UI_REMOVED_PASS");
 }
 @Test public void noNativeSendHandler(){
  assertNoShare(android.content.Intent.ACTION_SEND);
 }
 private void assertNoShare(String action){
  android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
  android.content.Intent i=new android.content.Intent(action).addCategory(android.content.Intent.CATEGORY_DEFAULT).setType("text/plain").setPackage(c.getPackageName());
  assertTrue(c.getPackageManager().queryIntentActivities(i,0).isEmpty());
 }
 private void assertRetired(String className){
  android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
  android.content.ComponentName component=new android.content.ComponentName(c.getPackageName(),className);
  try{
   c.getPackageManager().getActivityInfo(component,android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS);
   fail("Retired Native activity still registered: "+className);
  }catch(android.content.pm.PackageManager.NameNotFoundException expected){}
 }
 @Test public void nativeWorkspaceNotRegistered(){
  assertRetired("gr.loopchat.app.NativeWorkspaceActivity");
 }
 @Test public void markerShareNotRegistered(){
  assertRetired("gr.loopchat.app.NativeMarkerShare");
 }
 @Test public void noNativeProcessTextHandler(){
  assertNoShare(android.content.Intent.ACTION_PROCESS_TEXT);
 }
}
