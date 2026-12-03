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

 @Test public void nativeWorkspaceBlocksBusyClassic(){
  for(int i=0;i<8;i++)assertEquals(i!=0,NativeWorkspaceActivity.blocked((i&1)!=0,(i&2)!=0,(i&4)!=0));
 }
 @Test public void ordinaryChatMarkers(){
  assertEquals(NativeChatPrompt.Marker.CONTINUE,NativeChatPrompt.marker(" TB_CONTINUE "));
  assertEquals(NativeChatPrompt.Marker.COMPLETE,NativeChatPrompt.marker("TB_COMPLETE"));
  assertEquals(NativeChatPrompt.Marker.BLOCKED,NativeChatPrompt.marker("TB_BLOCKED"));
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
 @Test public void acceptsExplicitMarkerSharing(){
  for(String action:new String[]{android.content.Intent.ACTION_SEND,android.content.Intent.ACTION_PROCESS_TEXT}){
   assertEquals(NativeChatPrompt.Marker.CONTINUE,NativeMarkerShare.received(action,"text/plain"," TB_CONTINUE "));
   assertEquals(NativeChatPrompt.Marker.COMPLETE,NativeMarkerShare.received(action,"text/plain","TB_COMPLETE"));
   assertEquals(NativeChatPrompt.Marker.BLOCKED,NativeMarkerShare.received(action,"text/plain","TB_BLOCKED"));
  }
 }
 @Test public void rejectsNonMarkerContent(){
  for(String s:new String[]{null,"","https://chatgpt.com/share/example","Answer\nTB_CONTINUE","TB_CONTINUE extra","x".repeat(65)})assertEquals(NativeChatPrompt.Marker.UNKNOWN,NativeMarkerShare.received(android.content.Intent.ACTION_SEND,"text/plain",s));
 }
 @Test public void rejectsUnrelatedIntent(){
  assertEquals(NativeChatPrompt.Marker.UNKNOWN,NativeMarkerShare.received(android.content.Intent.ACTION_VIEW,"text/plain","TB_CONTINUE"));
  assertEquals(NativeChatPrompt.Marker.UNKNOWN,NativeMarkerShare.received(android.content.Intent.ACTION_SEND,"text/html","TB_CONTINUE"));
 }
 private boolean hasWebView(android.view.View v){
  if(v instanceof android.webkit.WebView)return true;
  if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(hasWebView(g.getChildAt(i)))return true;}
  return false;
 }
 @Test public void nativeWorkspaceLaunchesWithoutWebView(){
  try(androidx.test.core.app.ActivityScenario<NativeWorkspaceActivity> s=androidx.test.core.app.ActivityScenario.launch(NativeWorkspaceActivity.class)){
   s.onActivity(a->{assertFalse(a.isFinishing());assertFalse(hasWebView(a.getWindow().getDecorView()));assertEquals(-1,LoopService.runningSession);});
  }
 }
 @Test public void markerShareClearsIncomingIntent(){
  android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
  android.content.Intent i=new android.content.Intent(c,NativeMarkerShare.class).setAction(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,"TB_COMPLETE");
  try(androidx.test.core.app.ActivityScenario<NativeMarkerShare> s=androidx.test.core.app.ActivityScenario.launch(i)){
   s.onActivity(a->{assertFalse(a.isFinishing());assertEquals(android.content.Intent.ACTION_SEND,a.getIntent().getAction());assertEquals("text/plain",a.getIntent().getType());assertNull(a.getIntent().getExtras());assertNull(a.getIntent().getClipData());});
  }
 }
 @Test public void sanitizedIntentRetainsIdentityNotPayload(){
  android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
  for(String action:new String[]{android.content.Intent.ACTION_SEND,android.content.Intent.ACTION_PROCESS_TEXT}){
   android.content.Intent i=new android.content.Intent(c,NativeMarkerShare.class).setAction(action).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,"TB_CONTINUE").putExtra(android.content.Intent.EXTRA_PROCESS_TEXT,"TB_BLOCKED");
   i.setClipData(android.content.ClipData.newPlainText("fixture","discard"));
   android.content.Intent clean=NativeMarkerShare.sanitized(i);
   assertTrue(i.filterEquals(clean));assertNull(clean.getExtras());assertNull(clean.getClipData());assertNotNull(i.getExtras());
  }
 }
}
