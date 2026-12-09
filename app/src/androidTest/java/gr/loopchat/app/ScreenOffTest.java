package gr.loopchat.app;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import android.content.Context;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.ParcelFileDescriptor;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;

@RunWith(AndroidJUnit4.class)
public class ScreenOffTest {
 private MainActivity activity;
 private static final String FIXTURE="<html><body>"
  +"<article data-chatgpt-assistant-response><div data-response-body><p data-chatgpt-selection-message-id='qa-first'>TB_CONTINUE</p></div><div><button>A</button><button>B</button><button>C</button></div></article>"
  +"<form><textarea id='prompt-textarea' name='prompt'></textarea><button type='button' data-testid='send-button' onclick='sent()'>Send</button></form>"
  +"<script>window.qaSends=0;function sent(){window.qaSends++;document.getElementById('prompt-textarea').value='';const p=document.querySelector('[data-chatgpt-selection-message-id]');p.setAttribute('data-chatgpt-selection-message-id','qa-next');p.innerText='TB_COMPLETE';}</script></body></html>";
 private void ui(Runnable r){InstrumentationRegistry.getInstrumentation().runOnMainSync(r);}
 private String eval(String code)throws Exception{
  AtomicReference<String> result=new AtomicReference<>("");
  CountDownLatch done=new CountDownLatch(1);
  ui(()->activity.web.evaluateJavascript(code,v->{result.set(v);done.countDown();}));
  assertTrue("WebView evaluation timed out",done.await(15,TimeUnit.SECONDS));
  return result.get();
 }
 private boolean onUi(java.util.function.BooleanSupplier f){
  AtomicBoolean r=new AtomicBoolean();ui(()->r.set(f.getAsBoolean()));return r.get();
 }
 private void shell(String cmd)throws Exception{try(ParcelFileDescriptor p=InstrumentationRegistry.getInstrumentation().getUiAutomation().executeShellCommand(cmd)){try(java.io.InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(p)){byte[] b=new byte[512];while(in.read(b)!=-1){}}}}
 @Test public void testScreenOffLoopAndTerminalStop()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
  scenario.onActivity(a->activity=a);
  PowerManager pm=(PowerManager)activity.getSystemService(Context.POWER_SERVICE);
  try{
   ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();activity.web.stopLoading();
    assertTrue(activity.savePendingProject(ProjectNotes.current(activity),"/c/qa-old",true));
    activity.pendingProject="";activity.pendingOldRoute="";activity.pendingNew=false;activity.pendingHome=true;
    activity.restorePendingProject();
    assertEquals(ProjectNotes.current(activity),activity.pendingProject);
    assertEquals("/c/qa-old",activity.pendingOldRoute);
    assertTrue(activity.pendingRecovered);assertTrue(activity.pendingNew);assertFalse(activity.pendingHome);
    activity.begin();assertFalse(activity.active());
    assertTrue(activity.clearPendingProject());activity.restorePendingProject();assertTrue(activity.pendingProject.isEmpty());
    // Intercept the fixture only in instrumentation; no request is sent to ChatGPT.
    android.webkit.WebViewClient production=activity.web.getWebViewClient();
    activity.web.setWebViewClient(new android.webkit.WebViewClient(){
     @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){
      byte[] bytes=(r.isForMainFrame()&&"https://chatgpt.com/c/loopchat-qa".equals(r.getUrl().toString())?FIXTURE:"").getBytes(java.nio.charset.StandardCharsets.UTF_8);
      return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(bytes));
     }
     @Override public void onPageStarted(android.webkit.WebView v,String url,android.graphics.Bitmap icon){production.onPageStarted(v,url,icon);}
     @Override public void onReceivedError(android.webkit.WebView v,android.webkit.WebResourceRequest r,android.webkit.WebResourceError e){production.onReceivedError(v,r,e);}
    });
    activity.web.getSettings().setBlockNetworkLoads(false);
    activity.web.loadUrl("https://chatgpt.com/c/loopchat-qa");});
   long until=SystemClock.elapsedRealtime()+30000;
   boolean ready=false;
   while(SystemClock.elapsedRealtime()<until){
    String v=eval("document.readyState==='complete' && typeof window.qaSends==='number' && location.pathname==='/c/loopchat-qa'");
    if("true".equals(v)&&onUi(()->activity.conversation()&&"https://chatgpt.com/c/loopchat-qa".equals(activity.web.getUrl()))){ready=true;break;}SystemClock.sleep(500);
   }
   assertTrue("Offline fixture did not synchronize native and document routes",ready);
   assertTrue("Existing conversation recognized",onUi(()->activity.conversation()));
   assertTrue("Unlimited default",onUi(()->activity.maxSends==0));
   ui(()->{activity.background.setChecked(true);activity.strict.setChecked(true);activity.begin();});
   until=SystemClock.elapsedRealtime()+5000;
   while(SystemClock.elapsedRealtime()<until&&!onUi(()->activity.backgroundAllowed()))SystemClock.sleep(100);
   assertTrue("Foreground service started",onUi(()->activity.backgroundAllowed()));
   shell("input keyevent 223");
   until=SystemClock.elapsedRealtime()+5000;
   while(SystemClock.elapsedRealtime()<until&&pm.isInteractive())SystemClock.sleep(100);
   assertFalse("Emulator screen is off",pm.isInteractive());
   assertTrue("Loop not yet sent at screen lock",onUi(()->activity.core.state.optInt("count")==0));
   until=SystemClock.elapsedRealtime()+60000;
   while(SystemClock.elapsedRealtime()<until&&onUi(()->activity.active()))SystemClock.sleep(250);
   assertFalse("Screen remains off",pm.isInteractive());
   assertFalse("Terminal response stopped the loop",onUi(()->activity.active()));
   assertTrue("One send counted",onUi(()->activity.core.state.optInt("count")==1));
   assertTrue("One verified delivery",onUi(()->activity.core.state.optInt("confirmed")==1));
   assertTrue("Durable terminal state",onUi(()->!activity.journal.load().optBoolean("active")&&activity.journal.load().optJSONObject("state").optInt("confirmed")==1));
   assertTrue("TB_COMPLETE detected",onUi(()->activity.status.getText().toString().contains("TB_COMPLETE")));
   shell("input keyevent 224");shell("wm dismiss-keyguard");SystemClock.sleep(1500);
   assertEquals("Fixture received exactly one click","1",eval("window.qaSends"));
   assertFalse("Service released",onUi(()->activity.backgroundAllowed()));
   System.out.println("SCREEN_OFF_FIXTURE_PASS");
  }finally{shell("input keyevent 224");shell("wm dismiss-keyguard");ui(()->activity.stop("QA ended"));}
  }
 }

 @Test public void testBackgroundWhileScreenOn()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   final String url="https://chatgpt.com/c/loopchat-background-qa";
   PowerManager pm=activity.getSystemService(PowerManager.class);
   try{
    ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();activity.web.stopLoading();
     activity.web.setWebViewClient(new android.webkit.WebViewClient(){
      @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){
       byte[] bytes=(r.isForMainFrame()&&url.equals(r.getUrl().toString())?FIXTURE:"").getBytes(java.nio.charset.StandardCharsets.UTF_8);
       return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(bytes));
      }
     });activity.web.loadUrl(url);
    });
    long until=SystemClock.elapsedRealtime()+30000;boolean ready=false;
    while(SystemClock.elapsedRealtime()<until){if("true".equals(eval("document.readyState==='complete' && typeof window.qaSends==='number' && location.pathname==='/c/loopchat-background-qa'"))&&onUi(()->url.equals(activity.web.getUrl()))){ready=true;break;}SystemClock.sleep(300);}
    assertTrue("Offline background fixture ready",ready);
    ui(()->{activity.background.setChecked(true);activity.strict.setChecked(true);activity.begin();activity.moveTaskToBack(true);});
    until=SystemClock.elapsedRealtime()+15000;
    while(SystemClock.elapsedRealtime()<until&&!onUi(()->!activity.foreground&&activity.backgroundAllowed()))SystemClock.sleep(100);
    assertTrue("Service runs after immediate app switch",onUi(()->!activity.foreground&&activity.backgroundAllowed()));
    until=SystemClock.elapsedRealtime()+60000;
    while(SystemClock.elapsedRealtime()<until&&onUi(()->activity.active()))SystemClock.sleep(250);
    assertTrue("Screen remains on",pm.isInteractive());
    assertFalse("Terminal response stops background loop",onUi(()->activity.active()));
    assertTrue("Exactly one confirmed send",onUi(()->activity.core.state.optInt("count")==1&&activity.core.state.optInt("confirmed")==1));
    assertEquals("1",eval("window.qaSends"));
   }finally{shell("am start -n gr.loopchat.app/.MainActivity");ui(()->activity.stop("QA ended"));}
  }
 }
 private void waitFor(String message,long timeout,java.util.function.BooleanSupplier condition)throws Exception{
  long until=SystemClock.elapsedRealtime()+timeout;
  while(SystemClock.elapsedRealtime()<until){if(onUi(condition))return;SystemClock.sleep(200);}
  assertTrue(message,onUi(condition));
 }
 private String loadEnduranceFixture(String id,boolean busy)throws Exception{
  String url="https://chatgpt.com/c/"+id;
  String page=busy?FIXTURE.replace("</body>","<button id='qa-busy' data-testid='stop-button'>Stop generating</button></body>"):FIXTURE;
  ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();activity.web.stopLoading();
   android.webkit.WebViewClient production=activity.web.getWebViewClient();
   activity.web.setWebViewClient(new android.webkit.WebViewClient(){
    @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){
     byte[] bytes=(r.isForMainFrame()&&url.equals(r.getUrl().toString())?page:"").getBytes(java.nio.charset.StandardCharsets.UTF_8);
     return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(bytes));
    }
    @Override public void onPageStarted(android.webkit.WebView v,String u,android.graphics.Bitmap icon){production.onPageStarted(v,u,icon);}
    @Override public void onPageFinished(android.webkit.WebView v,String u){production.onPageFinished(v,u);}
    @Override public void onReceivedError(android.webkit.WebView v,android.webkit.WebResourceRequest r,android.webkit.WebResourceError e){production.onReceivedError(v,r,e);}
    @Override public boolean onRenderProcessGone(android.webkit.WebView v,android.webkit.RenderProcessGoneDetail d){return production.onRenderProcessGone(v,d);}
   });activity.web.loadUrl(url);
  });
  long until=SystemClock.elapsedRealtime()+30000;
  boolean ready=false;while(SystemClock.elapsedRealtime()<until){if("true".equals(eval("document.readyState==='complete' && typeof window.qaSends==='number'"))&&onUi(()->url.equals(activity.web.getUrl()))){ready=true;break;}SystemClock.sleep(250);}
  assertTrue("Endurance fixture ready",ready);return url;
 }
 private void startEnduranceFixture()throws Exception{
  ui(()->{
   // This fixture uses a fixed command, not the dynamic handoff protocol.
   // Previous tests persist their dynamic setting in MainActivity preferences.
   activity.dynamicPrompt.setChecked(false);activity.autoDeleteRetired.setChecked(false);activity.durationMinutes=0;activity.maxSends=0;
   activity.background.setChecked(true);activity.autoRecover.setChecked(true);activity.strict.setChecked(true);activity.begin();
  });
  try{waitFor("Service active",15000,()->activity.active()&&activity.backgroundAllowed());}
  catch(AssertionError e){ui(()->android.util.Log.i("LoopChatQA","ENDURANCE_START_FAILURE active="+activity.active()+" background="+activity.backgroundAllowed()+" dynamic="+activity.dynamicPrompt.isChecked()+" status="+activity.status.getText()));throw e;}
 }
 private void releaseBusyFixture()throws Exception{eval("(()=>{document.getElementById('qa-busy')?.remove();return true;})()");}
 private void assertOneTerminal()throws Exception{
  waitFor("Terminal response",90000,()->!activity.active());
  assertTrue("One confirmed attempt",onUi(()->activity.core.state.optInt("count")==1&&activity.core.state.optInt("confirmed")==1));
  assertTrue("Terminal marker observed",onUi(()->activity.status.getText().toString().contains("TB_COMPLETE")));
  assertEquals("Exactly one fixture click","1",eval("window.qaSends"));
 }
 @Test public void testFollowScrollsBeyondOldMarkerWhileBusy()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   try{
    loadEnduranceFixture("qa-follow-bottom",true);
    eval("(()=>{const a=document.querySelector('article'),v=document.createElement('div');v.id='qa-scroll';v.style.cssText='height:160px;overflow-y:auto';a.before(v);const inner=document.createElement('div');inner.style.cssText='height:100px;overflow-y:auto';v.appendChild(inner);inner.appendChild(a);const spacer=document.createElement('div');spacer.style.height='800px';inner.appendChild(spacer);const pending=document.createElement('div');pending.style.height='1400px';pending.textContent='Pending newer response';v.appendChild(pending);v.scrollTop=600;return true;})()");
    String follow="(function(){"+activity.probe+"\nreturn followLatest(inspect('',false));})()";
    assertEquals("Moved to actual bottom","true",eval(follow));
    assertEquals("Bottom reached, not old marker or nested pane","true",eval("(()=>{const v=document.getElementById('qa-scroll');return Math.abs(v.scrollTop-(v.scrollHeight-v.clientHeight))<=1&&v.firstElementChild.scrollTop===0;})()"));
    assertEquals("No upward jump or extra scroll","false",eval(follow));
    eval("document.getElementById('qa-scroll').lastElementChild.style.height='2200px'");
    assertEquals("Follows newly rendered content","true",eval(follow));
    assertEquals("No send caused by scrolling","0",eval("window.qaSends"));
    android.util.Log.i("LoopChatQA","FOLLOW_BOTTOM_NO_REWIND_PASS");
   }finally{ui(()->activity.stop("QA ended"));}
  }
 }
 @Test public void testObserverActivityAndOwnScrollIsolation()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   try{
    loadEnduranceFixture("qa-observer",true);
    eval("(()=>{const a=document.querySelector('article'),v=document.createElement('div');v.id='qa-scroll';v.style.cssText='height:160px;overflow-y:auto';a.before(v);v.appendChild(a);const pending=document.createElement('div');pending.id='qa-pending';pending.style.height='1400px';pending.textContent='Pending';v.appendChild(pending);return true;})()");
    assertEquals("true",eval("(function(){"+activity.probe+"\nwindow.qaInitial=sampleActivity(inspect('',false),true);return qaInitial.valid;})()"));
    assertEquals("Own scroll is not new activity","true",eval("(()=>{const p=window.__loopchatActivity.sample(false);return p.valid&&p.scroll===qaInitial.scroll&&p.content===qaInitial.content;})()"));
    assertEquals("true",eval("(()=>{document.getElementById('qa-pending').style.height='2000px';const p=window.__loopchatActivity.sample(false);return p.height>qaInitial.height;})()"));
    assertEquals("true",eval("(()=>{document.getElementById('qa-scroll').scrollTop=10;const p=window.__loopchatActivity.sample(false);return p.scroll>qaInitial.scroll;})()"));
    assertEquals("true",eval("(()=>{const v=document.getElementById('qa-scroll'),p=window.__loopchatActivity.sample(false),top=v.scrollTop;v.scrollTop=top+100;v.dispatchEvent(new Event('scroll'));v.scrollTop=top;v.dispatchEvent(new Event('scroll'));return window.__loopchatActivity.sample(false).scroll>=p.scroll+2;})()"));
    assertEquals("true",eval("(()=>{document.getElementById('qa-pending').textContent='New tool result';const p=window.__loopchatActivity.sample(false);return p.content>qaInitial.content;})()"));
    assertEquals("false",eval("document.getElementById('qa-busy').remove();window.__loopchatActivity.sample(false).valid"));
    assertEquals("0",eval("window.qaSends"));
    android.util.Log.i("LoopChatQA","ACTIVITY_NO_SEND_PASS");
   }finally{ui(()->activity.stop("QA ended"));}
  }
 }
 @Test public void testActiveLightLaneReturnsToFullProbe()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   try{
    loadEnduranceFixture("qa-light-to-full",true);
    eval("(()=>{const a=document.querySelector('article'),v=document.createElement('div');v.style.cssText='height:160px;overflow-y:auto';a.before(v);v.appendChild(a);const pending=document.createElement('div');pending.style.height='1400px';pending.textContent='Pending';v.appendChild(pending);return true;})()");
    startEnduranceFixture();
    waitFor("Light lane active",30000,()->activity.lightReadCount>0);
    assertEquals("0",eval("window.qaSends"));
    releaseBusyFixture();
    waitFor("Full probe detects completion",25000,()->!"GENERATING".equals(activity.core.state.optString("phase")));
    assertOneTerminal();
    android.util.Log.i("LoopChatQA","LIGHT_TO_FULL_SINGLE_SEND_PASS");
   }finally{ui(()->activity.stop("QA ended"));}
  }
 }

 @Test public void testOwnedCoreSurvivesTwoRendererDeaths()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   final String name="QA Owned Renderer "+SessionJournal.newId(),route="/c/qa-owned-repeat-renderer",url="https://chatgpt.com"+route;
   final String page=FIXTURE.replace("data-chatgpt-selection-message-id='qa-first'","style='white-space:pre-wrap' data-chatgpt-selection-message-id='qa-first'").replace("TB_CONTINUE</p>","Result\nTB_NEXT_PROMPT_BEGIN\nVerify one task.\nTB_NEXT_PROMPT_END\nTB_CONTINUE</p>").replace("p.innerText='TB_COMPLETE';","p.innerText='Working';const b=document.createElement('button');b.setAttribute('data-testid','stop-button');b.innerText='Stop generating';document.body.appendChild(b);");
   final String busyPage=FIXTURE.replace("qa-first","qa-next").replace("TB_CONTINUE</p>","Working</p>").replace("</body>","<button data-testid='stop-button'>Stop generating</button></body>");
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
   String oldProject=projects.getString("current","LoopChat");
   android.content.SharedPreferences prefs=activity.getPreferences(Context.MODE_PRIVATE);
   AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();
   try{
    ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoDeleteRetired.setChecked(false);activity.strict.setChecked(true);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.durationMinutes=0;
     installSupervisorFixture(url,page);
    });
    waitFor("Original view ready",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    ui(()->{prefs.edit().putBoolean("qa_service_core",true).commit();activity.startSession(null);ServiceCoreDriver d=activity.ownedDriver;assertNotNull(d);driver.set(d);d.installOfflineFixtures(java.util.Map.of(url,busyPage));});
    ServiceCoreDriver d=driver.get();waitFor("Owned service acquired",15000,d::backgroundAllowed);
    waitFor("One observed click and live response anchor",45000,()->d.active()&&d.core.state.optInt("count")==1&&"CLICK_OBSERVED".equals(d.core.state.optString("operationStage"))&&!d.core.state.optString("liveResponseTurn").isEmpty());
    assertEquals("1",ownedEval(d,"window.qaSends"));
    shell("svc wifi disable");shell("svc data disable");waitFor("Offline fixture",30000,()->!d.networkAvailable());
    for(int i=1;i<=2;i++){
     final int expected=i;AtomicReference<android.webkit.WebView> oldRef=new AtomicReference<>();ui(()->oldRef.set(d.host.view()));android.webkit.WebView old=oldRef.get();
     ui(()->{android.webkit.WebViewRenderProcess process=old.getWebViewRenderProcess();assertNotNull(process);assertTrue(process.terminate());});
     waitFor("Replacement renderer "+i,35000,()->d.hasBrowser()&&d.host.view()!=old&&d.active()&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RENDERER_LOSS)==expected&&d.core.state.optBoolean("recoveryGuard"));
     ui(()->{assertEquals(1,d.core.state.optInt("count"));assertEquals(0,d.core.state.optInt("confirmed"));assertFalse(d.core.state.optString("liveResponseTurn").isEmpty());assertEquals(expected,RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RENDERER_LOSS));});
     waitFor("Offline replacement route "+i,30000,()->d.hasBrowser()&&url.equals(d.url())&&d.host.view().getProgress()==100);
     assertEquals("0",ownedEval(d,"window.qaSends"));
    }
    shell("svc wifi enable");shell("svc data enable");waitFor("Network restored",45000,d::networkAvailable);
    ui(()->{assertTrue(d.active());assertTrue(d.journal.history().contains("RENDERER_RECREATE_WAIT"));assertEquals(1,d.core.state.optInt("count"));d.stop("QA ended");});
    android.util.Log.i("LoopChatQA","PRODUCTION_SERVICE_CORE_REPEATED_RENDERER_PASS");
   }finally{ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});shell("svc wifi enable");shell("svc data enable");}
  }
 }
 private static String enduranceAsset(String name)throws Exception{
  try(java.io.InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open(name);java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
   byte[] buffer=new byte[4096];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
   return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
  }
 }
 // Instrumentation-only observation of the foreground window, never production automation.
 private boolean enduranceSettingsForeground(){
  android.view.accessibility.AccessibilityNodeInfo root=InstrumentationRegistry.getInstrumentation().getUiAutomation().getRootInActiveWindow();
  return root!=null&&"com.android.settings".contentEquals(root.getPackageName()==null?"":root.getPackageName());
 }
 private void enduranceSample(EnduranceCollector c,boolean terminal,boolean multitasking)throws Exception{
  if(multitasking)assertTrue("Settings foreground before sample",enduranceSettingsForeground());
  c.sample(terminal);
  if(multitasking)assertTrue("Settings foreground after sample",enduranceSettingsForeground());
 }
 @Test public void testOwnedCoreEnduranceSmoke()throws Exception{
  final String mode=InstrumentationRegistry.getArguments().getString("endurance_mode");
  org.junit.Assume.assumeTrue("Explicit isolated smoke only","foreground-smoke".equals(mode)||"screen-off-smoke".equals(mode)||"multitasking-smoke".equals(mode));
  final boolean multitasking="multitasking-smoke".equals(mode);
  final boolean screenOff="screen-off-smoke".equals(mode);
  Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
  assertTrue("Debug emulator only",(target.getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0&&(android.os.Build.FINGERPRINT.contains("generic")||android.os.Build.MODEL.contains("sdk_gphone")));
  assertTrue(target.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
  assertTrue(target.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE).getAll().isEmpty());
  String template=enduranceAsset("endurance-smoke.html"),ledger=enduranceAsset("endurance-ledger.js"),placeholder="/*__ENDURANCE_LEDGER__*/";
  assertTrue("Exactly one ledger insertion",template.indexOf(placeholder)>=0&&template.indexOf(placeholder)==template.lastIndexOf(placeholder));
  final String page=template.replace(placeholder,ledger);
  final String name="QA Endurance "+SessionJournal.newId(),route="/c/qa-endurance-"+SessionJournal.newId(),url="https://chatgpt.com"+route;
  final AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();
  final AtomicReference<EnduranceCollector> collector=new AtomicReference<>();
  final java.io.StringWriter evidence=new java.io.StringWriter();
  try{
   try(ActivityScenario<MainActivity> scenario=launchRecoveryOffline()){
    scenario.onActivity(a->activity=a);
    android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE),prefs=activity.getPreferences(Context.MODE_PRIVATE);
    final String oldProject=projects.getString("current","LoopChat");
    try{
     ui(()->{
      activity.stop("Fixture");
      assertTrue(activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
      assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
      activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoDeleteRetired.setChecked(false);activity.strict.setChecked(true);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.durationMinutes=0;activity.maxSends=0;
      prefs.edit().putBoolean("qa_service_core",true).commit();installSupervisorFixture(url,page);
     });
     waitFor("Local page ready while isolated",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
     assertTrue("Startup still isolated",recoveryStartupOffline());
     assertEquals("true",eval("document.readyState==='complete' && window.qaEnduranceStage==='held' && window.qaSends===0"));
     android.util.Log.i("LoopChatQA","ENDURANCE_STARTUP_ISOLATED_PASS");
     restoreRecoveryRadios();
     waitFor("Network available before starting smoke service",60000,()->{
      android.net.ConnectivityManager cm=recoveryConnectivity();
      android.net.Network n=cm.getActiveNetwork();
      android.net.NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);
      return c!=null&&c.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
     });
     ui(()->{activity.startSession(null);ServiceCoreDriver d=activity.ownedDriver;assertNotNull(d);driver.set(d);d.installOfflineFixtures(java.util.Map.of(url,page));});
     ServiceCoreDriver d=driver.get();
     waitFor("Owned service acquired",15000,()->d.backgroundAllowed()&&d.foreground()&&d.networkAvailable());
     ui(()->{try{collector.set(new EnduranceCollector(d,mode,evidence));}catch(Exception e){throw new AssertionError(e);}});
     EnduranceCollector c=collector.get();assertNotNull(c);
     if(screenOff){PowerManager power=target.getSystemService(PowerManager.class);assertNotNull(power);shell("input keyevent 223");waitFor("Actual noninteractive screen before sampling",10000,()->!power.isInteractive());}
     if(multitasking){
      shell("am start -W -a android.settings.SETTINGS");
      long until=SystemClock.elapsedRealtime()+15000;
      while(SystemClock.elapsedRealtime()<until&&!enduranceSettingsForeground())SystemClock.sleep(250);
      assertTrue("Actual Settings foreground",enduranceSettingsForeground());
      waitFor("Detached or unfocused production browser",10000,()->!d.foreground());
     }
     enduranceSample(c,false,multitasking);
     long began=SystemClock.elapsedRealtime();
     // Keep the actual service monitoring the held local response. Do not
     // accelerate the production clock or polling; never tick the driver here.
     do{SystemClock.sleep(12000);enduranceSample(c,false,multitasking);}while(SystemClock.elapsedRealtime()-began<60000);
     assertEquals("true",ownedEval(d,"window.qaRelease()"));
     waitFor("One observed local click",20000,()->d.active()&&d.core.state.optInt("count")==1&&("CLICK_OBSERVED".equals(d.core.state.optString("operationStage"))||"ACK_OBSERVED".equals(d.core.state.optString("operationStage"))));
     assertEquals("true",ownedEval(d,"window.qaSends===1 && window.qaEnduranceStage==='working' && window.qaEnduranceErrors===0"));
     enduranceSample(c,false,multitasking);
     assertEquals("true",ownedEval(d,"window.qaFinish()"));
     waitFor("Natural completion and released wake lease",20000,()->!d.active()&&"COMPLETED".equals(d.core.state.optString("phase"))&&LoopService.instance.get()==null);
     enduranceSample(c,true,multitasking);
     String[] lines=evidence.toString().split("\n");assertTrue(lines.length>=4);
     for(String line:lines){assertTrue("Evidence line too long",line.length()<3000);android.util.Log.i("LoopChatQA","ENDURANCE_SMOKE_ROW "+line);}
     android.util.Log.i("LoopChatQA","OWNED_ENDURANCE_SMOKE_PASS");
    }finally{
     if(screenOff){shell("input keyevent 224");shell("wm dismiss-keyguard");}
     if(multitasking)shell("am start -W -n gr.loopchat.app/.MainActivity");
     ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});
    }
   }
  }finally{restoreRecoveryRadios();}
 }
 private void repeatSample(EnduranceCollector c,java.io.StringWriter evidence,boolean terminal,boolean multitasking)throws Exception{
  assertEquals("Pending evidence buffer must be empty",0,evidence.getBuffer().length());
  enduranceSample(c,terminal,multitasking);
  String raw=evidence.toString();
  assertTrue("Exactly one evidence row",raw.endsWith("\n")&&raw.indexOf('\n')==raw.length()-1);
  String line=raw.substring(0,raw.length()-1);
  assertTrue("Evidence line too long",line.length()<3000);
  android.util.Log.i("LoopChatQA","ENDURANCE_REPEAT_ROW "+line);
  evidence.getBuffer().setLength(0);
 }
 @Test public void testOwnedCoreEnduranceRepeat()throws Exception{
  final String mode=InstrumentationRegistry.getArguments().getString("endurance_mode");
  final boolean full=mode!=null&&java.util.Arrays.asList("foreground","screen-off","multitasking","mixed").contains(mode);
  org.junit.Assume.assumeTrue("Explicit isolated repeated-work profile only",full||(mode!=null&&mode.matches("(foreground|screen-off|multitasking)-repeat-(pilot|15m|60m)")));
  if(full)assertEquals("Separate authorized local long test required","true",InstrumentationRegistry.getArguments().getString("endurance_local_long"));
  final boolean mixed="mixed".equals(mode),screenOff=mode.startsWith("screen-off"),multitasking=mode.startsWith("multitasking");
  final long duration=full?28800000L:mode.endsWith("-60m")?3600000L:mode.endsWith("-15m")?900000L:180000L;
  final int limit=full?97:duration==3600000L?13:4,segments=mixed?3:1,totalLimit=limit*segments;
  Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
  assertTrue("Debug emulator only",(target.getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0&&(android.os.Build.FINGERPRINT.contains("generic")||android.os.Build.MODEL.contains("sdk_gphone")));
  assertTrue(target.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
  assertTrue(target.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE).getAll().isEmpty());
  String template=enduranceAsset("endurance-repeat.html"),ledger=enduranceAsset("endurance-ledger.js"),placeholder="/*__ENDURANCE_LEDGER__*/";
  assertTrue("Exactly one ledger insertion",template.indexOf(placeholder)>=0&&template.indexOf(placeholder)==template.lastIndexOf(placeholder));
  String repeatPlaceholder="/*__ENDURANCE_REPEAT__*/";
  assertTrue(template.indexOf(repeatPlaceholder)>=0&&template.indexOf(repeatPlaceholder)==template.lastIndexOf(repeatPlaceholder));
  assertTrue(template.indexOf("/*__REPEAT_LIMIT__*/")>=0&&template.indexOf("/*__REPEAT_LIMIT__*/")==template.lastIndexOf("/*__REPEAT_LIMIT__*/"));
  final String page=template.replace(placeholder,ledger).replace(repeatPlaceholder,enduranceAsset("endurance-repeat.js")).replace("/*__REPEAT_LIMIT__*/",Integer.toString(totalLimit));
  final String name="QA Endurance "+SessionJournal.newId(),route="/c/qa-endurance-"+SessionJournal.newId(),url="https://chatgpt.com"+route;
  final AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();
  final AtomicReference<EnduranceCollector> collector=new AtomicReference<>();
  final java.io.StringWriter evidence=new java.io.StringWriter();
  try{
   try(ActivityScenario<MainActivity> scenario=launchRecoveryOffline()){
    scenario.onActivity(a->activity=a);
    android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE),prefs=activity.getPreferences(Context.MODE_PRIVATE);
    final String oldProject=projects.getString("current","LoopChat");
    try{
     ui(()->{
      activity.stop("Fixture");
      assertTrue(activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
      assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
      activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoDeleteRetired.setChecked(false);activity.strict.setChecked(true);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.durationMinutes=0;activity.maxSends=0;
      prefs.edit().putBoolean("qa_service_core",true).commit();installSupervisorFixture(url,page);
     });
     waitFor("Local page ready while isolated",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
     assertTrue("Startup still isolated",recoveryStartupOffline());
     assertEquals("true",eval("document.readyState==='complete' && window.qaEnduranceStage==='held' && window.qaSends===0"));
     android.util.Log.i("LoopChatQA","ENDURANCE_STARTUP_ISOLATED_PASS");
     restoreRecoveryRadios();
     waitFor("Network available before starting smoke service",60000,()->{
      android.net.ConnectivityManager cm=recoveryConnectivity();
      android.net.Network n=cm.getActiveNetwork();
      android.net.NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);
      return c!=null&&c.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
     });
     ui(()->{activity.startSession(null);ServiceCoreDriver d=activity.ownedDriver;assertNotNull(d);driver.set(d);d.installOfflineFixtures(java.util.Map.of(url,page));});
     ServiceCoreDriver d=driver.get();
     waitFor("Owned service acquired",15000,()->d.backgroundAllowed()&&d.foreground()&&d.networkAvailable());
     ui(()->{try{collector.set(new EnduranceCollector(d,mode,evidence));}catch(Exception e){throw new AssertionError(e);}});
     EnduranceCollector c=collector.get();assertNotNull(c);
     for(int segment=0;segment<segments;segment++){
      final boolean phaseScreenOff=mixed?segment==1:screenOff,phaseMultitasking=mixed?segment==2:multitasking;
      if(mixed&&segment==2){
       shell("input keyevent 224");shell("wm dismiss-keyguard");
       PowerManager power=target.getSystemService(PowerManager.class);assertNotNull(power);
       waitFor("Actual interactive screen before mixed multitasking",10000,power::isInteractive);
      }
      if(phaseScreenOff){
       PowerManager power=target.getSystemService(PowerManager.class);assertNotNull(power);
       shell("input keyevent 223");waitFor("Actual noninteractive screen before sampling",10000,()->!power.isInteractive());
      }
      if(phaseMultitasking){
       shell("am start -W -a android.settings.SETTINGS");
       long until=SystemClock.elapsedRealtime()+15000;
       while(SystemClock.elapsedRealtime()<until&&!enduranceSettingsForeground())SystemClock.sleep(250);
       assertTrue("Actual Settings foreground",enduranceSettingsForeground());
       waitFor("Detached or unfocused production browser",10000,()->!d.foreground());
      }
      repeatSample(c,evidence,false,phaseMultitasking);
      final long began=SystemClock.elapsedRealtime();
      // No clock acceleration or forced ticks. Each phase earns its own sampled duration.
      for(int n=1;n<=limit;n++){
       long releaseAt=began+15000L+(duration-45000L)*(n-1)/(limit-1);
       // Do not sample again after a fractional wait at the release boundary:
       // the production driver may not have had another read interval yet.
       // The next actual observation is after release and the receipt wait.
       while(true){
        long remaining=releaseAt-SystemClock.elapsedRealtime();
        if(remaining<=0)break;
        SystemClock.sleep(Math.min(10000L,remaining));
        if(remaining<=10000L)break;
        repeatSample(c,evidence,false,phaseMultitasking);
       }
       assertEquals("true",ownedEval(d,"window.qaRelease()"));
       long deadline=SystemClock.elapsedRealtime()+35000L;
       final int expected=segment*limit+n;
       boolean confirmed=false;
       while(SystemClock.elapsedRealtime()<deadline){
        SystemClock.sleep(8000);
        repeatSample(c,evidence,false,phaseMultitasking);
        confirmed=onUi(()->d.active()&&d.core.state.optInt("count")==expected&&d.core.state.optInt("confirmed")==expected);
        if(confirmed)break;
       }
       assertTrue("Actual active receipt "+expected,confirmed);
       assertEquals("true",ownedEval(d,"window.qaSends==="+expected+" && window.qaEnduranceStage==='working' && window.qaEnduranceErrors===0"));
       if(n==limit){
        while(SystemClock.elapsedRealtime()-began<duration){
         SystemClock.sleep(10000);
         repeatSample(c,evidence,false,phaseMultitasking);
        }
       }
       assertEquals("true",ownedEval(d,"window.qaSettle()"));
      }
     }
     waitFor("Natural completion and released wake lease",20000,()->!d.active()&&"COMPLETED".equals(d.core.state.optString("phase"))&&LoopService.instance.get()==null);
     repeatSample(c,evidence,true,multitasking||mixed);
     android.util.Log.i("LoopChatQA","OWNED_ENDURANCE_REPEAT_PASS");
    }finally{
     if(screenOff||mixed){shell("input keyevent 224");shell("wm dismiss-keyguard");}
     if(multitasking||mixed)shell("am start -W -n gr.loopchat.app/.MainActivity");
     ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});
    }
   }
  }finally{restoreRecoveryRadios();}
 }
 private android.net.ConnectivityManager recoveryConnectivity(){
  android.net.ConnectivityManager cm=InstrumentationRegistry.getInstrumentation().getTargetContext().getSystemService(android.net.ConnectivityManager.class);
  assertNotNull("ConnectivityManager unavailable",cm);return cm;
 }
 private boolean recoveryStartupOffline(){
  android.net.ConnectivityManager cm=recoveryConnectivity();
  if(cm.getActiveNetwork()!=null)return false;
  for(android.net.Network n:cm.getAllNetworks()){
   android.net.NetworkCapabilities c=cm.getNetworkCapabilities(n);
   if(c!=null&&c.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET))return false;
  }
  return true;
 }
 private ActivityScenario<MainActivity> launchRecoveryOffline()throws Exception{
  shell("svc wifi disable");shell("svc data disable");
  waitFor("No active or internet-capable network before Activity launch",30000,this::recoveryStartupOffline);
  return ActivityScenario.launch(MainActivity.class);
 }
 private void restoreRecoveryRadios()throws Exception{
  try{shell("svc wifi enable");}finally{shell("svc data enable");}
 }
 private void connectRecoveryFixture(String url)throws Exception{
  // installSupervisorFixture has stopped the original load and intercepts all
  // WebView requests. Confirm the local document while radios are still off.
  assertTrue("Startup still isolated",recoveryStartupOffline());
  assertTrue("Expected local document",onUi(()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100));
  assertEquals("true",eval("document.readyState==='complete' && window.qaSends===0"));
  android.util.Log.i("LoopChatQA","RECOVERY_STARTUP_ISOLATED_PASS");
  restoreRecoveryRadios();
  waitFor("Network available before starting service",60000,()->{
   android.net.ConnectivityManager cm=recoveryConnectivity();
   android.net.Network n=cm.getActiveNetwork();
   android.net.NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);
   return c!=null&&c.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
  });
 }
 private void requireFreshRecoveryFixture(String mode){
  org.junit.Assume.assumeTrue("Explicit isolated recovery test only",mode.equals(InstrumentationRegistry.getArguments().getString("recovery_chain")));
  Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
  assertTrue("Debug build required",(target.getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0);
  assertTrue("Fresh emulator only",android.os.Build.FINGERPRINT.contains("generic")||android.os.Build.MODEL.contains("sdk_gphone"));
  assertTrue("Fresh journal required",target.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
  assertTrue("Fresh project registry required",target.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE).getAll().isEmpty());
 }
 @Test public void testOwnedStreamInterruptionReadOnlyRecovery()throws Exception{
  requireFreshRecoveryFixture("stream");
  final String name="QA Stream "+SessionJournal.newId(),route="/c/qa-stream-"+SessionJournal.newId(),url="https://chatgpt.com"+route;
  final String page=enduranceAsset("stream-interruption.html");
  final AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();
  try{
   try(ActivityScenario<MainActivity> scenario=launchRecoveryOffline()){
    scenario.onActivity(a->activity=a);
    android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE),prefs=activity.getPreferences(Context.MODE_PRIVATE);
    final String oldProject=projects.getString("current","LoopChat");
    try{
     ui(()->{
      activity.stop("Fixture");
      assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
      activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoDeleteRetired.setChecked(false);activity.strict.setChecked(true);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.durationMinutes=0;activity.maxSends=0;
      prefs.edit().putBoolean("qa_service_core",true).commit();installSupervisorFixture(url,page);
     });
     waitFor("Isolated stream fixture ready",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
     assertEquals("true",eval("document.readyState==='complete' && !window.qaReloaded && window.qaSends===0 && window.qaRetries===0"));
     connectRecoveryFixture(url);
     ui(()->{activity.startSession(null);ServiceCoreDriver d=activity.ownedDriver;assertNotNull(d);driver.set(d);d.installOfflineFixtures(java.util.Map.of(url,page));});
     ServiceCoreDriver d=driver.get();
     waitFor("Owned monitoring of partial response",30000,()->d.active()&&d.backgroundAllowed()&&d.foreground()&&"GENERATING".equals(d.core.state.optString("phase"))&&d.fullReads>0);
     assertEquals("true",ownedEval(d,"window.qaArmStream()"));
     assertEquals("true",ownedEval(d,"(function(){"+activity.probe+"\nconst p=inspect('',false).p;return p.error&&p.streamError&&p.streamRetryReady&&!p.alertUnconfirmed&&!p.busy&&!p.draft&&!!p.user&&!!p.turn;})()"));
     android.util.Log.i("LoopChatQA","STREAM_ALERT_CLASSIFIED_PASS");
     waitFor("One read-only recovery",45000,()->d.active()&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RECOVERY)==1&&d.core.state.optBoolean("streamGuard"));
     waitFor("Verified new response after reload",45000,()->d.hasBrowser()&&!d.core.state.optBoolean("streamGuard")&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RECOVERY)==1);
     waitFor("Natural terminal completion",20000,()->!d.active()&&"COMPLETED".equals(d.core.state.optString("phase"))&&LoopService.instance.get()==null);
     assertEquals(0,d.core.state.optInt("count"));assertEquals(0,d.core.state.optInt("confirmed"));assertEquals(1,RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RECOVERY));assertEquals(route,d.core.sessionRoute);
     assertEquals("true",ownedEval(d,"window.qaReloaded===true && window.qaSends===0 && window.qaRetries===0 && Number(sessionStorage.getItem('qa-stream-reloads'))===1"));
     android.util.Log.i("LoopChatQA","STREAM_READ_ONLY_NO_RETRY_NO_SEND_PASS");
    }finally{
     ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});
    }
   }
  }finally{restoreRecoveryRadios();}
 }
 @Test public void testOwnedStreamInterruptionAfterReceipt()throws Exception{
  requireFreshRecoveryFixture("stream-ack");
  final String name="QA Stream "+SessionJournal.newId(),route="/c/qa-stream-"+SessionJournal.newId(),url="https://chatgpt.com"+route;
  final String page=enduranceAsset("stream-interruption-ack.html");
  final AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();
  try{
   try(ActivityScenario<MainActivity> scenario=launchRecoveryOffline()){
    scenario.onActivity(a->activity=a);
    android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE),prefs=activity.getPreferences(Context.MODE_PRIVATE);
    final String oldProject=projects.getString("current","LoopChat");
    try{
     ui(()->{
      activity.stop("Fixture");
      assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
      activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoDeleteRetired.setChecked(false);activity.strict.setChecked(true);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.durationMinutes=0;activity.maxSends=0;
      prefs.edit().putBoolean("qa_service_core",true).commit();installSupervisorFixture(url,page);
     });
     waitFor("Isolated stream fixture ready",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
     assertEquals("true",eval("document.readyState==='complete' && !window.qaReloaded && window.qaSends===0 && window.qaRetries===0"));
     connectRecoveryFixture(url);
     ui(()->{activity.startSession(null);ServiceCoreDriver d=activity.ownedDriver;assertNotNull(d);driver.set(d);d.installOfflineFixtures(java.util.Map.of(url,page));});
     ServiceCoreDriver d=driver.get();
     waitFor("Owned monitoring of partial response",30000,()->d.active()&&d.backgroundAllowed()&&d.foreground()&&"GENERATING".equals(d.core.state.optString("phase"))&&d.fullReads>0);
     assertEquals("true",ownedEval(d,"window.qaRelease()"));
     waitFor("Actual acknowledged receipt before stream failure",45000,()->d.active()&&d.core.state.optInt("count")==1&&d.core.state.optInt("confirmed")==1&&"ACK_OBSERVED".equals(d.core.state.optString("operationStage"))&&d.core.state.optBoolean("waitingNew"));
     assertEquals("true",ownedEval(d,"window.qaSends===1 && window.qaRetries===0 && window.qaErrors===0"));
     assertEquals("true",ownedEval(d,"window.qaArmStream()"));
     assertEquals("true",ownedEval(d,"(function(){"+activity.probe+"\nconst p=inspect('',false).p;return p.error&&p.streamError&&p.streamRetryReady&&!p.alertUnconfirmed&&!p.busy&&!p.draft&&!!p.user&&!!p.turn;})()"));
     android.util.Log.i("LoopChatQA","STREAM_ALERT_CLASSIFIED_PASS");
     waitFor("One read-only recovery",45000,()->d.active()&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RECOVERY)==1&&d.core.state.optBoolean("streamGuard"));
     waitFor("Verified new response after reload",45000,()->d.hasBrowser()&&!d.core.state.optBoolean("streamGuard")&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RECOVERY)==1);
     waitFor("Natural terminal completion",20000,()->!d.active()&&"COMPLETED".equals(d.core.state.optString("phase"))&&LoopService.instance.get()==null);
     assertEquals(1,d.core.state.optInt("count"));assertEquals(1,d.core.state.optInt("confirmed"));assertEquals(1,RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RECOVERY));assertEquals(route,d.core.sessionRoute);
     assertEquals("true",ownedEval(d,"window.qaReloaded===true && window.qaSends===1 && window.qaRetries===0 && window.qaErrors===0 && Number(sessionStorage.getItem('qa-stream-reloads'))===1"));
     android.util.Log.i("LoopChatQA","STREAM_ACK_READ_ONLY_NO_RETRY_NO_RESEND_PASS");
    }finally{
     ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});
    }
   }
  }finally{restoreRecoveryRadios();}
 }
 @Test public void testOwnedCoreTwentyRendererReplacements()throws Exception{
  requireFreshRecoveryFixture("renderer");
  try(ActivityScenario<MainActivity> scenario=launchRecoveryOffline()){
   scenario.onActivity(a->activity=a);
   final String name="QA Owned Renderer "+SessionJournal.newId(),route="/c/qa-recovery-renderer-"+SessionJournal.newId(),url="https://chatgpt.com"+route;
   final String page=FIXTURE.replace("data-chatgpt-selection-message-id='qa-first'","style='white-space:pre-wrap' data-chatgpt-selection-message-id='qa-first'").replace("TB_CONTINUE</p>","Result\nTB_NEXT_PROMPT_BEGIN\nVerify one task.\nTB_NEXT_PROMPT_END\nTB_CONTINUE</p>").replace("p.innerText='TB_COMPLETE';","p.innerText='Working';const b=document.createElement('button');b.setAttribute('data-testid','stop-button');b.innerText='Stop generating';document.body.appendChild(b);");
   final String busyPage=FIXTURE.replace("qa-first","qa-next").replace("TB_CONTINUE</p>","Working</p>").replace("</body>","<button data-testid='stop-button'>Stop generating</button></body>");
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
   String oldProject=projects.getString("current","LoopChat");
   android.content.SharedPreferences prefs=activity.getPreferences(Context.MODE_PRIVATE);
   AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();
   try{
    ui(()->{activity.stop("Fixture");assertTrue(activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoDeleteRetired.setChecked(false);activity.strict.setChecked(true);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.durationMinutes=0;activity.maxSends=0;
     installSupervisorFixture(url,page);
    });
    waitFor("Original view ready",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    connectRecoveryFixture(url);
    ui(()->{prefs.edit().putBoolean("qa_service_core",true).commit();activity.startSession(null);ServiceCoreDriver d=activity.ownedDriver;assertNotNull(d);driver.set(d);d.installOfflineFixtures(java.util.Map.of(url,busyPage));});
    ServiceCoreDriver d=driver.get();waitFor("Owned service acquired",15000,d::backgroundAllowed);
    waitFor("One observed click and live response anchor",45000,()->d.active()&&d.core.state.optInt("count")==1&&"CLICK_OBSERVED".equals(d.core.state.optString("operationStage"))&&!d.core.state.optString("liveResponseTurn").isEmpty());
    assertEquals("1",ownedEval(d,"window.qaSends"));
    shell("svc wifi disable");shell("svc data disable");waitFor("Offline fixture",30000,()->!d.networkAvailable());
    final String[] anchors=new String[3];
    for(int i=1;i<=20;i++){
     final int expected=i;AtomicReference<android.webkit.WebView> oldRef=new AtomicReference<>();ui(()->oldRef.set(d.host.view()));android.webkit.WebView old=oldRef.get();
     ui(()->{android.webkit.WebViewRenderProcess process=old.getWebViewRenderProcess();assertNotNull(process);assertTrue(process.terminate());});
     waitFor("Replacement renderer "+i,180000,()->d.hasBrowser()&&d.host.view()!=old&&d.active()&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RENDERER_LOSS)==expected&&d.core.state.optBoolean("recoveryGuard"));
     ui(()->{assertEquals(1,d.core.state.optInt("count"));assertEquals(0,d.core.state.optInt("confirmed"));assertFalse(d.core.state.optString("liveResponseTurn").isEmpty());assertEquals(expected,RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RENDERER_LOSS));});
     waitFor("Offline replacement route "+i,30000,()->d.hasBrowser()&&url.equals(d.url())&&d.host.view().getProgress()==100);
     assertEquals("0",ownedEval(d,"window.qaSends"));
     ui(()->{
      assertEquals(d.core.sessionId,d.journal.load().optString("id"));
      assertEquals(route,d.journal.load().optString("route"));
      org.json.JSONObject saved=d.journal.load().optJSONObject("state");
      assertEquals(1,saved.optInt("count"));assertEquals(0,saved.optInt("confirmed"));
      assertTrue(saved.optBoolean("recoveryGuard"));assertEquals(expected,RuntimeHealth.count(saved,RuntimeHealth.Event.RENDERER_LOSS));
      assertEquals(java.util.Collections.singletonList(route),ProjectNotes.links(activity).get(name));
      String[] keys={"recoveryUser","recoveryTurn","recoveryRevision"};
      for(int k=0;k<keys.length;k++){if(expected==1)anchors[k]=saved.optString(keys[k]);else assertEquals(anchors[k],saved.optString(keys[k]));}
      android.util.Log.i("LoopChatQA","OWNED_RECOVERY_STEP renderer "+expected+"/20 "+d.core.sessionId);
     });
    }
    shell("svc wifi enable");shell("svc data enable");waitFor("Network restored",45000,d::networkAvailable);
    ui(()->{assertTrue(d.active());assertTrue(d.journal.history().contains("RENDERER_RECREATE_WAIT"));assertEquals(1,d.core.state.optInt("count"));d.stop("QA ended");});
    android.util.Log.i("LoopChatQA","OWNED_RECOVERY_RENDERER_PASS");
   }finally{ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});shell("svc wifi enable");shell("svc data enable");}
  }finally{restoreRecoveryRadios();}
 }
 @Test public void testOwnedCoreTwentyNetworkRestorations()throws Exception{
  requireFreshRecoveryFixture("network");
  try(ActivityScenario<MainActivity> scenario=launchRecoveryOffline()){
   scenario.onActivity(a->activity=a);
   final String name="QA Network Chain "+SessionJournal.newId(),route="/c/qa-recovery-network-"+SessionJournal.newId(),url="https://chatgpt.com"+route;
   final String page=FIXTURE.replace("data-chatgpt-selection-message-id='qa-first'","style='white-space:pre-wrap' data-chatgpt-selection-message-id='qa-first'").replace("TB_CONTINUE</p>","Result\nTB_NEXT_PROMPT_BEGIN\nVerify owned project.\nTB_NEXT_PROMPT_END\nTB_CONTINUE</p>");
   final String busyPage=page.replace("</body>","<button id='qa-busy' data-testid='stop-button'>Stop generating</button></body>");
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE),prefs=activity.getPreferences(Context.MODE_PRIVATE);
   final String oldProject=projects.getString("current","LoopChat");
   AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();
   AtomicReference<android.webkit.WebView> view=new AtomicReference<>();
   try{
    ui(()->{activity.stop("Fixture");assertTrue(activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.autoDeleteRetired.setChecked(false);activity.strict.setChecked(true);activity.durationMinutes=0;activity.maxSends=0;
     prefs.edit().putBoolean("qa_service_core",true).commit();installSupervisorFixture(url,busyPage);
    });
    waitFor("Local page ready",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    connectRecoveryFixture(url);
    ui(()->{view.set(activity.web);activity.startSession(null);ServiceCoreDriver d=activity.ownedDriver;assertNotNull(d);driver.set(d);d.installOfflineFixtures(java.util.Map.of(url,busyPage));});
    ServiceCoreDriver d=driver.get();
    waitFor("Owned service acquired",15000,d::backgroundAllowed);
    for(int i=1;i<=20;i++){
     final int expected=i;
     shell("svc wifi disable");shell("svc data disable");
     waitFor("Network wait "+i,45000,()->!d.networkAvailable()&&d.core.connectivity.offline()&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.NETWORK_WAIT)==expected);
     assertEquals("0",ownedEval(d,"window.qaSends"));
     ui(()->{assertTrue(d.active());assertEquals(0,d.core.state.optInt("count"));assertEquals(0,d.core.state.optInt("confirmed"));});
     shell("svc wifi enable");shell("svc data enable");
     waitFor("Network restored "+i,60000,()->d.networkAvailable()&&!d.core.connectivity.offline()&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.NETWORK_RESTORED)==expected);
     final int[] reads={0};ui(()->reads[0]=d.fullReads+d.lightReads);
     waitFor("Fresh read "+i,30000,()->d.active()&&d.fullReads+d.lightReads>reads[0]);
     assertEquals("0",ownedEval(d,"window.qaSends"));
     ui(()->{
      assertSame(view.get(),d.host.view());assertEquals(route,d.core.sessionRoute);
      assertEquals(java.util.Collections.singletonList(route),ProjectNotes.links(activity).get(name));
      org.json.JSONObject snapshot=d.journal.load(),saved=snapshot.optJSONObject("state");
      assertEquals(d.core.sessionId,snapshot.optString("id"));assertEquals(route,snapshot.optString("route"));
      assertEquals(0,saved.optInt("count"));assertEquals(0,saved.optInt("confirmed"));
      assertEquals(expected,RuntimeHealth.count(saved,RuntimeHealth.Event.NETWORK_RESTORED));
      assertEquals(expected,RuntimeHealth.count(saved,RuntimeHealth.Event.NETWORK_WAIT));
      android.util.Log.i("LoopChatQA","OWNED_RECOVERY_STEP network "+expected+"/20 "+d.core.sessionId);
     });
    }
    ui(()->d.host.view().evaluateJavascript("document.getElementById('qa-busy').remove()",null));
    waitFor("One verified submission",100000,()->!d.active()&&d.core.state.optInt("confirmed")==1);
    assertEquals("1",ownedEval(d,"window.qaSends"));
    ui(()->{assertEquals(1,d.core.state.optInt("count"));assertEquals("COMPLETED",d.core.state.optString("phase"));assertFalse(d.journal.load().optBoolean("active"));assertEquals(d.core.sessionId,d.journal.load().optString("id"));assertSame(view.get(),d.host.view());});
    android.util.Log.i("LoopChatQA","OWNED_RECOVERY_NETWORK_PASS");
   }finally{shell("svc wifi enable");shell("svc data enable");ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});}
  }finally{restoreRecoveryRadios();}
 }
 @Test public void testOwnedCoreRendererReceiptResolution()throws Exception{
  requireFreshRecoveryFixture("renderer-resolved");
  ownedRecoveryAfterClick(true);
 }
 @Test public void testOwnedCoreNetworkAfterClick()throws Exception{
  requireFreshRecoveryFixture("network-after-click");
  ownedRecoveryAfterClick(false);
 }
 private void ownedRecoveryAfterClick(boolean replaceRenderer)throws Exception{
  try(ActivityScenario<MainActivity> scenario=launchRecoveryOffline()){
   scenario.onActivity(a->activity=a);
   final String name="QA Receipt Recovery "+SessionJournal.newId(),route="/c/qa-recovery-receipt-"+SessionJournal.newId(),url="https://chatgpt.com"+route;
   final String prompt="Verify one task.";
   final String page=FIXTURE.replace("data-chatgpt-selection-message-id='qa-first'","style='white-space:pre-wrap' data-chatgpt-selection-message-id='qa-first'").replace("TB_CONTINUE</p>","Result\nTB_NEXT_PROMPT_BEGIN\n"+prompt+"\nTB_NEXT_PROMPT_END\nTB_CONTINUE</p>").replace("window.qaSends=0;","window.qaSends=0;window.qaPayload='';").replace("window.qaSends++;","window.qaSends++;window.qaPayload=document.getElementById('prompt-textarea').value;").replace("p.innerText='TB_COMPLETE';","p.innerText='Working';const b=document.createElement('button');b.id='qa-busy';b.setAttribute('data-testid','stop-button');b.innerText='Stop generating';document.body.appendChild(b);");
   final String busyPage=FIXTURE.replace("qa-first","qa-next").replace("TB_CONTINUE</p>","Working</p>").replace("</body>","<button id='qa-busy' data-testid='stop-button'>Stop generating</button></body>");
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE),prefs=activity.getPreferences(Context.MODE_PRIVATE);
   final String oldProject=projects.getString("current","LoopChat");
   AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();
   AtomicReference<android.webkit.WebView> view=new AtomicReference<>();
   final String mode=replaceRenderer?"renderer-resolved":"network-after-click";
   final int limit=replaceRenderer?1:20;
   try{
    ui(()->{activity.stop("Fixture");assertTrue(activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoDeleteRetired.setChecked(false);activity.strict.setChecked(true);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.durationMinutes=0;activity.maxSends=0;
     prefs.edit().putBoolean("qa_service_core",true).commit();installSupervisorFixture(url,page);
    });
    waitFor("Original view ready",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    connectRecoveryFixture(url);
    ui(()->{view.set(activity.web);activity.startSession(null);ServiceCoreDriver d=activity.ownedDriver;assertNotNull(d);driver.set(d);d.installOfflineFixtures(java.util.Map.of(url,busyPage));});
    ServiceCoreDriver d=driver.get();
    waitFor("Owned service acquired",15000,d::backgroundAllowed);
    waitFor("One observed click and live response anchor",45000,()->d.active()&&d.core.state.optInt("count")==1&&"CLICK_OBSERVED".equals(d.core.state.optString("operationStage"))&&!d.core.state.optString("liveResponseTurn").isEmpty());
    assertEquals("1",ownedEval(d,"window.qaSends"));
    assertEquals(org.json.JSONObject.quote(prompt),ownedEval(d,"window.qaPayload"));
    ui(()->{assertEquals(prompt,d.core.receiptCommand);assertEquals(0,d.core.state.optInt("confirmed"));});
    for(int i=1;i<=limit;i++){
     final int expected=i;
     shell("svc wifi disable");shell("svc data disable");
     waitFor("Offline after click "+i,45000,()->!d.networkAvailable()&&d.core.connectivity.offline()&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.NETWORK_WAIT)==expected);
     if(replaceRenderer){
      ui(()->{android.webkit.WebViewRenderProcess process=view.get().getWebViewRenderProcess();assertNotNull(process);assertTrue(process.terminate());});
      waitFor("Replacement renderer",180000,()->d.hasBrowser()&&d.host.view()!=view.get()&&d.active()&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.RENDERER_LOSS)==1&&d.core.state.optBoolean("recoveryGuard"));
      waitFor("Replacement document",30000,()->d.hasBrowser()&&url.equals(d.url())&&d.host.view().getProgress()==100);
     }
     assertEquals(replaceRenderer?"0":"1",ownedEval(d,"window.qaSends"));
     shell("svc wifi enable");shell("svc data enable");
     waitFor("Network restored after click "+i,60000,()->d.networkAvailable()&&!d.core.connectivity.offline()&&RuntimeHealth.count(d.core.state,RuntimeHealth.Event.NETWORK_RESTORED)==expected);
     final int[] reads={0};ui(()->reads[0]=d.fullReads+d.lightReads);
     waitFor("Fresh recovery read "+i,30000,()->d.active()&&d.fullReads+d.lightReads>reads[0]);
     assertEquals(replaceRenderer?"0":"1",ownedEval(d,"window.qaSends"));
     ui(()->{
      if(replaceRenderer){assertNotSame(view.get(),d.host.view());assertTrue(d.core.state.optBoolean("recoveryGuard"));}else assertSame(view.get(),d.host.view());
      assertEquals(route,d.core.sessionRoute);assertEquals(java.util.Collections.singletonList(route),ProjectNotes.links(activity).get(name));
      org.json.JSONObject snapshot=d.journal.load(),saved=snapshot.optJSONObject("state");
      assertEquals(d.core.sessionId,snapshot.optString("id"));assertEquals(route,snapshot.optString("route"));
      assertEquals(1,saved.optInt("count"));assertEquals(0,saved.optInt("confirmed"));
      assertEquals(expected,RuntimeHealth.count(saved,RuntimeHealth.Event.NETWORK_RESTORED));
      assertEquals(expected,RuntimeHealth.count(saved,RuntimeHealth.Event.NETWORK_WAIT));
      android.util.Log.i("LoopChatQA","OWNED_RECOVERY_STEP "+mode+" "+expected+"/"+limit+" "+d.core.sessionId);
     });
    }
    // Local fixture presents the exact captured submission as a synthetic server receipt.
    // No production state, journal or counter is modified by this test operation.
    assertEquals("true",ownedEval(d,"(()=>{const u=document.createElement('article');u.setAttribute('data-message-author-role','user');u.setAttribute('data-message-id','qa-recovery-user');u.innerText="+org.json.JSONObject.quote(prompt)+";const a=document.querySelector('[data-chatgpt-assistant-response]');document.body.insertBefore(u,a);const p=a.querySelector('p');p.setAttribute('data-chatgpt-selection-message-id','qa-recovery-final');p.innerText='TB_COMPLETE';document.getElementById('qa-busy').remove();return true;})()"));
    waitFor("Exactly one verified terminal receipt",100000,()->!d.active()&&d.core.state.optInt("confirmed")==1);
    assertEquals(replaceRenderer?"0":"1",ownedEval(d,"window.qaSends"));
    ui(()->{
     assertEquals(1,d.core.state.optInt("count"));assertEquals("COMPLETED",d.core.state.optString("phase"));assertFalse(d.core.state.optBoolean("recoveryGuard"));
     assertEquals(replaceRenderer?"renderer_exact_user":"exact_user",d.core.state.optString("receiptEvidence"));
     assertFalse(d.journal.load().optBoolean("active"));assertEquals(d.core.sessionId,d.journal.load().optString("id"));assertEquals(1,d.journal.load().optJSONObject("state").optInt("confirmed"));
    });
    android.util.Log.i("LoopChatQA",replaceRenderer?"OWNED_RECOVERY_RENDERER_RESOLVED_PASS":"OWNED_RECOVERY_NETWORK_AFTER_CLICK_PASS");
   }finally{shell("svc wifi enable");shell("svc data enable");ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});}
  }finally{restoreRecoveryRadios();}
 }
 @Test public void testLinkedSessionSurvivesTwoRendererDeathsWithoutReplay()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   final String name="QA Repeat Renderer "+SessionJournal.newId(),route="/c/qa-repeat-renderer",url="https://chatgpt.com"+route;
   final String page=FIXTURE.replace("data-chatgpt-selection-message-id='qa-first'","style='white-space:pre-wrap' data-chatgpt-selection-message-id='qa-first'").replace("TB_CONTINUE</p>","Result\nTB_NEXT_PROMPT_BEGIN\nVerify one task.\nTB_NEXT_PROMPT_END\nTB_CONTINUE</p>").replace("p.innerText='TB_COMPLETE';","p.innerText='Working';const b=document.createElement('button');b.setAttribute('data-testid','stop-button');b.innerText='Stop generating';document.body.appendChild(b);");
   final String busyPage=FIXTURE.replace("qa-first","qa-next").replace("TB_CONTINUE</p>","Working</p>").replace("</body>","<button data-testid='stop-button'>Stop generating</button></body>");
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
   String oldProject=projects.getString("current","LoopChat");
   try{
    ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(false);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.durationMinutes=0;
     installSupervisorFixture(url,page);
    });
    waitFor("Original view ready",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    ui(()->activity.begin());
    waitFor("One observed click and live response anchor",45000,()->activity.active()&&activity.core.state.optInt("count")==1&&"CLICK_OBSERVED".equals(activity.core.state.optString("operationStage"))&&!activity.core.state.optString("liveResponseTurn").isEmpty());
    assertEquals("1",eval("window.qaSends"));
    shell("svc wifi disable");shell("svc data disable");waitFor("Offline fixture",30000,()->!activity.networkAvailable());
    for(int i=1;i<=2;i++){
     final int expected=i;android.webkit.WebView old=activity.web;
     ui(()->{android.webkit.WebViewRenderProcess process=old.getWebViewRenderProcess();assertNotNull(process);assertTrue(process.terminate());});
     waitFor("Replacement renderer "+i,35000,()->activity.web!=null&&activity.web!=old&&activity.active()&&activity.recoveryCount==expected&&activity.core.state.optBoolean("recoveryGuard"));
     ui(()->{assertEquals(1,activity.core.state.optInt("count"));assertEquals(0,activity.core.state.optInt("confirmed"));assertFalse(activity.core.state.optString("liveResponseTurn").isEmpty());assertEquals(expected,RuntimeHealth.count(activity.core.state,RuntimeHealth.Event.RENDERER_LOSS));installSupervisorFixture(url,busyPage);});
     waitFor("Offline replacement route "+i,30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
     assertEquals("0",eval("window.qaSends"));
    }
    ui(()->{assertTrue(activity.active());assertTrue(activity.journal.history().contains("RENDERER_RECREATE_WAIT"));activity.stop("QA ended");activity.web.stopLoading();});
    android.util.Log.i("LoopChatQA","REPEATED_RENDERER_NO_REPLAY_PASS");
   }finally{ui(()->{activity.stop("QA ended");activity.dynamicPrompt.setChecked(false);activity.background.setChecked(true);projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});shell("svc wifi enable");shell("svc data enable");}
  }
 }
 @Test public void testProductionServiceCoreKeepsBrowserAcrossMainActivityRecreation()throws Exception{
  // This fixture changes emulator radio state. Do not select it implicitly in
  // a generic instrumentation sweep. The historical explicit class list stays supported.
  android.os.Bundle arguments=InstrumentationRegistry.getArguments();
  String method="gr.loopchat.app.ScreenOffTest#testProductionServiceCoreKeepsBrowserAcrossMainActivityRecreation";
  boolean explicitlySelected=java.util.Arrays.asList(arguments.getString("class","").split(",")).contains(method);
  org.junit.Assume.assumeTrue("Explicit isolated lifecycle fixture only",explicitlySelected);
  Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
  assertTrue("Dedicated debug emulator required",(target.getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0&&(android.os.Build.FINGERPRINT.contains("generic")||android.os.Build.MODEL.contains("sdk_gphone")));
  assertTrue("Fresh journal required",target.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
  assertTrue("Fresh project registry required",target.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE).getAll().isEmpty());
  try{
  try(ActivityScenario<MainActivity> scenario=launchRecoveryOffline()){
   scenario.onActivity(a->{activity=a;
    assertFalse("No idle driver work",a.localTickerNeeded());assertFalse("No idle supervisor work",a.supervisorNeeded());
    if(android.os.Build.VERSION.SDK_INT>=29){assertFalse(a.h.hasCallbacks(a.ticker));assertFalse(a.h.hasCallbacks(a.supervisorTicker));}
   });
   final String name="QA Owned "+SessionJournal.newId(),route="/c/qa-owned-production",url="https://chatgpt.com"+route;
   final String page=FIXTURE.replace("data-chatgpt-selection-message-id='qa-first'","style='white-space:pre-wrap' data-chatgpt-selection-message-id='qa-first'").replace("TB_CONTINUE</p>","Result\nTB_NEXT_PROMPT_BEGIN\nVerify owned project.\nTB_NEXT_PROMPT_END\nTB_CONTINUE</p>");
   final String busyPage=page.replace("</body>","<button id='qa-busy' data-testid='stop-button'>Stop generating</button></body>");
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
   String oldProject=projects.getString("current","LoopChat");
   android.content.SharedPreferences prefs=activity.getPreferences(Context.MODE_PRIVATE);
   AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();AtomicReference<android.webkit.WebView> view=new AtomicReference<>();
   try{
    ui(()->{activity.stop("Fixture");assertTrue(activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     // Only the newly created synthetic project is touched, while startup remains offline.
     String key="project:"+name,original=projects.getString(key,"{}");
     assertEquals("1111",ProjectNotes.policy(activity).fingerprint());
     try{
      for(String malformed:new String[]{"{invalid","{\"allowAuto\":null}","{\"allowManual\":1}","{\"allowHandoff\":\"false\"}","{\"allowBackground\":[]}"}){
       assertTrue(projects.edit().putString(key,malformed).commit());
       assertEquals("0000",ProjectNotes.policy(activity).fingerprint());
      }
      assertTrue(projects.edit().putString(key,"{\"allowAuto\":false}").commit());
      assertEquals("0111",ProjectNotes.policy(activity).fingerprint());
     }finally{assertTrue(projects.edit().putString(key,original).commit());}
     assertEquals("1111",ProjectNotes.policy(activity).fingerprint());
     assertEquals(original,projects.getString(key,""));
     android.util.Log.i("LoopChatQA","OWNED_PROJECT_POLICY_CORRUPTION_PASS");
     activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.autoDeleteRetired.setChecked(false);activity.durationMinutes=0;
     prefs.edit().putBoolean("qa_service_core",true).commit();installSupervisorFixture(url,busyPage);
    });
    waitFor("Local page ready",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    connectRecoveryFixture(url);
    ui(()->{activity.web.getSettings().setBlockNetworkLoads(true);view.set(activity.web);activity.startSession(null);
     if(activity.ownedDriver!=null)activity.ownedDriver.installOfflineFixtures(java.util.Map.of(url,busyPage));});
    waitFor("Production service acquired core",15000,()->activity.ownedDriver!=null&&activity.ownedDriver.backgroundAllowed());
    ui(()->{driver.set(activity.ownedDriver);assertSame(view.get(),driver.get().host.view());assertSame(driver.get(),LoopService.currentDriver());assertNull(activity.web);
     assertFalse(activity.localTickerNeeded());assertFalse(activity.supervisorNeeded());
     if(android.os.Build.VERSION.SDK_INT>=29){assertFalse(activity.h.hasCallbacks(activity.ticker));assertFalse(activity.h.hasCallbacks(activity.supervisorTicker));}
    });
    scenario.recreate();scenario.onActivity(a->{activity=a;assertSame(driver.get(),a.ownedDriver);assertSame(view.get(),a.ownedDriver.host.view());});
    ServiceCoreDriver d=driver.get();
    waitFor("Same view attached",10000,()->d.hasBrowser()&&d.host.attached());
    ui(()->{assertTrue(activity.ownedPause.isEnabled());assertFalse(activity.ownedReturn.isEnabled());if(android.os.Build.VERSION.SDK_INT>=29)assertTrue(activity.h.hasCallbacks(activity.ownedUiTicker));});
    // Real screen-off and network-loss observations on the same production driver, not fixture driver.
    PowerManager pm=activity.getSystemService(PowerManager.class);
    int[] reads={0};ui(()->reads[0]=d.fullReads+d.lightReads);
    shell("input keyevent 223");waitFor("Screen off",15000,()->!pm.isInteractive());
    waitFor("Service reads with screen off",30000,()->d.active()&&d.fullReads+d.lightReads>reads[0]);
    shell("input keyevent 224");shell("wm dismiss-keyguard");waitFor("Screen on",15000,pm::isInteractive);
    shell("svc wifi disable");shell("svc data disable");
    waitFor("Network unavailable",30000,()->!d.networkAvailable());
    waitFor("Offline service gate",20000,()->d.core.connectivity.offline());
    ui(()->d.host.view().evaluateJavascript("document.getElementById('qa-busy').remove()",null));
    SystemClock.sleep(6000);ui(()->{assertTrue(d.active());assertEquals(0,d.core.state.optInt("count"));});
    shell("svc wifi enable");shell("svc data enable");
    waitFor("Network available again",45000,d::networkAvailable);
    shell("am start -W -a android.settings.SETTINGS");
    waitFor("Other app in foreground",15000,()->!activity.foreground);
    ui(()->{if(android.os.Build.VERSION.SDK_INT>=29)assertFalse(activity.h.hasCallbacks(activity.ownedUiTicker));});
    assertTrue(pm.isInteractive());
    waitFor("One verified submission",100000,()->!d.active()&&d.core.state.optInt("confirmed")==1);
    AtomicReference<String> result=new AtomicReference<>();CountDownLatch latch=new CountDownLatch(1);
    ui(()->d.host.view().evaluateJavascript("JSON.stringify({sends:window.qaSends,watch:window.__loopchatActivity==null})",r->{result.set(r);latch.countDown();}));
    assertTrue(latch.await(15,TimeUnit.SECONDS));org.json.JSONObject stopped=new org.json.JSONObject((String)new org.json.JSONTokener(result.get()).nextValue());assertEquals(1,stopped.getInt("sends"));assertTrue(stopped.getBoolean("watch"));
    ui(()->{assertSame(view.get(),d.host.view());assertEquals(route,d.core.sessionRoute);assertEquals("COMPLETED",d.core.state.optString("phase"));assertFalse(d.journal.load().optBoolean("active"));assertEquals(d.core.sessionId,d.journal.load().optString("id"));});
    shell("am start -W -n gr.loopchat.app/.MainActivity");
    waitFor("Owned paused UI refreshed on return",15000,()->activity.foreground&&activity.ownedReturn.isEnabled()&&!activity.ownedPause.isEnabled());
    ui(()->{if(android.os.Build.VERSION.SDK_INT>=29)assertFalse(activity.h.hasCallbacks(activity.ownedUiTicker));});
    android.util.Log.i("LoopChatQA","PRODUCTION_SERVICE_CORE_RECREATION_PASS");
    android.util.Log.i("LoopChatQA","PRODUCTION_SERVICE_CORE_SCREEN_NETWORK_BACKGROUND_PASS");
    ui(()->{assertFalse(activity.localTickerNeeded());assertFalse(activity.supervisorNeeded());});
    android.util.Log.i("LoopChatQA","OWNED_UI_LIFECYCLE_AND_STOP_PASS");
   }finally{shell("svc wifi enable");shell("svc data enable");shell("input keyevent 224");shell("wm dismiss-keyguard");shell("am start -n gr.loopchat.app/.MainActivity");ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});}
  }
  }finally{restoreRecoveryRadios();}
 }
 @Test public void testSupervisorRestoresActiveActivityAfterRecreation()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   final String name="QA Core "+SessionJournal.newId(),route="/c/qa-core-recreate",url="https://chatgpt.com"+route;
   final String page=FIXTURE.replace("data-chatgpt-selection-message-id=\'qa-first\'","style=\'white-space:pre-wrap\' data-chatgpt-selection-message-id=\'qa-first\'").replace("TB_CONTINUE</p>","Result\nTB_NEXT_PROMPT_BEGIN\nVerify restored project.\nTB_NEXT_PROMPT_END\nTB_CONTINUE</p>");
   final String busyPage=page.replace("</body>","<button data-testid='stop-button'>Stop generating</button></body>");
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
   String oldProject=projects.getString("current","LoopChat");
   AtomicReference<String> id=new AtomicReference<>("");
   try{
    ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoRecover.setChecked(true);activity.autoRollover.setChecked(true);activity.durationMinutes=0;
     installSupervisorFixture(url,busyPage);
    });
    waitFor("Original view ready",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    ui(()->activity.begin());waitFor("Authorized session running",15000,()->activity.active()&&activity.backgroundAllowed()&&activity.resumeIntent);
    ui(()->{id.set(activity.core.sessionId);assertTrue(activity.journal.load().optBoolean("active"));assertTrue(activity.journal.load().optJSONObject("state").optBoolean("resumeAuthorized"));});
    assertEquals("0",eval("window.qaSends"));
    scenario.recreate();scenario.onActivity(a->{activity=a;assertEquals(id.get(),activity.launchResumeId);installSupervisorFixture(url,page);});
    waitFor("Restored view ready",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    // The test does not call Start again.
    waitFor("Supervisor restored and completed exactly one send",100000,()->!activity.active()&&id.get().equals(activity.journal.load().optString("id"))&&activity.journal.load().optJSONObject("state").optInt("confirmed")==1);
    assertEquals("1",eval("window.qaSends"));
    ui(()->{assertTrue(activity.journal.history().contains("SUPERVISOR_RESUME"));assertEquals("COMPLETED",activity.core.state.optString("phase"));assertFalse(activity.journal.load().optBoolean("active"));assertFalse(activity.journal.load().optJSONObject("state").optBoolean("resumeAuthorized"));});
    android.util.Log.i("LoopChatQA","SUPERVISOR_ACTIVITY_RECREATION_PASS");
   }finally{ui(()->{activity.stop("QA ended");activity.dynamicPrompt.setChecked(false);projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});}
  }
 }
 private void installSupervisorFixture(String url,String page){
  activity.web.stopLoading();android.webkit.WebViewClient production=activity.web.getWebViewClient();
  activity.web.setWebViewClient(new android.webkit.WebViewClient(){
   @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){byte[] bytes=(r.isForMainFrame()&&url.equals(r.getUrl().toString())?page:"").getBytes(java.nio.charset.StandardCharsets.UTF_8);return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(bytes));}
   @Override public void onPageStarted(android.webkit.WebView v,String u,android.graphics.Bitmap icon){production.onPageStarted(v,u,icon);}
   @Override public void onPageFinished(android.webkit.WebView v,String u){production.onPageFinished(v,u);}
   @Override public void doUpdateVisitedHistory(android.webkit.WebView v,String u,boolean reload){production.doUpdateVisitedHistory(v,u,reload);}
   @Override public void onReceivedError(android.webkit.WebView v,android.webkit.WebResourceRequest r,android.webkit.WebResourceError e){production.onReceivedError(v,r,e);}
   @Override public boolean onRenderProcessGone(android.webkit.WebView v,android.webkit.RenderProcessGoneDetail d){return production.onRenderProcessGone(v,d);}
  });activity.web.loadUrl(url);
 }
 @Test public void testDynamicFullChatHandoffUpdatesProjectLink()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   final String oldRoute="/c/qa-handoff-source",newRoute="/c/qa-handoff-target",oldUrl="https://chatgpt.com"+oldRoute,newUrl="https://chatgpt.com"+newRoute;
   final String name="QA Handoff "+SessionJournal.newId();
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
   final String oldProject=projects.getString("current","LoopChat");
   final String source=FIXTURE.replace("</body>","<div role='alert'>This conversation is too long.</div><script>sessionStorage.setItem('qaOldHandoffClicks','0');document.querySelector('[data-response-body] p').innerText='Verified result\\nTB_NEXT_PROMPT_BEGIN\\nVerify the handoff target.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE';window.sent=function(){window.qaSends++;sessionStorage.setItem('qaOldHandoffClicks',String(qaSends));};</script></body>");
   final String home="<html><body><form><textarea id='prompt-textarea' name='prompt'></textarea><button type='button' data-testid='send-button' onclick='sent()'>Send</button></form><script>window.qaSends=0;window.qaPayload='';function sent(){window.qaSends++;const ed=document.getElementById('prompt-textarea');qaPayload=ed.value;ed.value='';history.pushState({},'',"+org.json.JSONObject.quote(newRoute)+");const u=document.createElement('article');u.setAttribute('data-message-author-role','user');u.setAttribute('data-message-id','qa-handoff-user');u.innerText=qaPayload;document.body.insertBefore(u,document.querySelector('form'));const a=document.createElement('article');a.setAttribute('data-chatgpt-assistant-response','');a.innerHTML=\"<div data-response-body><p data-chatgpt-selection-message-id='qa-handoff-finish'>TB_COMPLETE</p></div><div><button>A</button><button>B</button><button>C</button></div>\";document.body.insertBefore(a,document.querySelector('form'));}</script></body></html>";
   try{
    ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();activity.web.stopLoading();
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,oldUrl));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     android.webkit.WebViewClient production=activity.web.getWebViewClient();
     activity.web.setWebViewClient(new android.webkit.WebViewClient(){
      @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){
       String u=r.getUrl().toString(),page=r.isForMainFrame()?(oldUrl.equals(u)?source:"https://chatgpt.com/".equals(u)?home:""):"";
       return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(page.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
      }
      @Override public void onPageStarted(android.webkit.WebView v,String u,android.graphics.Bitmap icon){production.onPageStarted(v,u,icon);}
      @Override public void onPageFinished(android.webkit.WebView v,String u){production.onPageFinished(v,u);}
      @Override public void doUpdateVisitedHistory(android.webkit.WebView v,String u,boolean reload){production.doUpdateVisitedHistory(v,u,reload);}
      @Override public void onReceivedError(android.webkit.WebView v,android.webkit.WebResourceRequest r,android.webkit.WebResourceError e){production.onReceivedError(v,r,e);}
     });activity.web.loadUrl(oldUrl);
    });
    waitFor("Full source loaded",30000,()->oldUrl.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    ui(()->{activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(false);activity.autoRollover.setChecked(true);activity.strict.setChecked(true);activity.maxSends=0;activity.begin();});
    waitFor("New chat link and terminal response",90000,()->!activity.active()&&newUrl.equals(activity.web.getUrl()));
    assertEquals("1",eval("window.qaSends"));assertEquals("\"0\"",eval("sessionStorage.getItem('qaOldHandoffClicks')"));
    assertEquals("true",eval("window.qaPayload.includes('Verify the handoff target.') && window.qaPayload.includes('Verified result') && window.qaPayload.includes("+org.json.JSONObject.quote(oldUrl)+")"));
    ui(()->{
     assertEquals(newUrl,ProjectNotes.linkedUrl(activity,name));assertEquals(java.util.Arrays.asList(oldRoute,newRoute),ProjectNotes.links(activity).get(name));
     assertEquals(1,activity.core.state.optInt("count"));assertEquals(1,activity.core.state.optInt("confirmed"));assertEquals("COMPLETED",activity.core.state.optString("phase"));assertEquals("exact_handoff_user",activity.core.state.optString("receiptEvidence"));assertFalse(activity.journal.load().toString().contains("Verify the handoff target."));
    });
    android.util.Log.i("LoopChatQA","DYNAMIC_CAPACITY_HANDOFF_PASS");
   }finally{ui(()->{activity.stop("QA ended");activity.dynamicPrompt.setChecked(false);projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});}
  }
 }
 @Test public void testExactUnlabelledHandoffSelectionReceipt()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   ui(()->{activity.stop("Fixture");activity.web.stopLoading();activity.web.loadDataWithBaseURL("https://chatgpt.com/c/qa-selection-receipt","<html><body><main><div id='u' data-chatgpt-selection-conversation-id='qa-selection-receipt' data-chatgpt-selection-message-id='user-1'>Exact original prompt.</div><div id='a' data-chatgpt-assistant-response data-final-response><div data-response-body><p data-chatgpt-selection-message-id='answer-1'>TB_COMPLETE</p></div></div></main><form><textarea id='prompt-textarea' name='prompt'></textarea></form></body></html>","text/html","UTF-8",null);});
   waitFor("Selection receipt fixture loaded",30000,()->activity.web.getProgress()==100);
   final String code="(function(){"+activity.probe+"\n"+"var route='/c/qa-selection-receipt',cmd='Exact original prompt.',u=document.getElementById('u');if(!u)return false;var p=inspect(cmd,false,true).p;var normal=inspect(cmd,false).p;var bad=inspect('Wrong prompt.',false,true).p;var positive=p.unlabeledHandoffUser&&dynamicHandoffReceipt(p,route)&&!normal.user&&!dynamicHandoffReceipt(bad,route);u.setAttribute('data-chatgpt-selection-conversation-id','wrong');var foreign=!inspect(cmd,false,true).p.unlabeledHandoffUser;u.setAttribute('data-chatgpt-selection-conversation-id','qa-selection-receipt');var duplicate=u.cloneNode(true);duplicate.setAttribute('data-chatgpt-selection-message-id','other');u.after(duplicate);var ambiguous=!inspect(cmd,false,true).p.unlabeledHandoffUser;duplicate.remove();u.setAttribute('data-message-author-role','user');u.innerText='Different prompt.';var explicitMismatch=!dynamicHandoffReceipt(inspect(cmd,false,true).p,route);return positive&&foreign&&ambiguous&&explicitMismatch;})()";
   assertEquals("true",eval(code));
   android.util.Log.i("LoopChatQA","HANDOFF_EXACT_SELECTION_PASS");
  }
 }
 @Test public void testHandoffReceiptRevealNeverAuthorizesUnanchoredResponse()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   ui(()->{activity.stop("Fixture");activity.web.stopLoading();activity.web.loadDataWithBaseURL("https://chatgpt.com/c/qa-receipt-reveal","<html><body><div id='scroll' style='height:100px;overflow:auto'><div style='height:1000px'><span id='answer'>answer</span></div></div></body></html>","text/html","UTF-8",null);});
   waitFor("Receipt fixture loaded",30000,()->activity.web.getProgress()==100);
   final String code="(function(){"+activity.probe+"\n"+"var s=document.getElementById('scroll'),a=document.getElementById('answer');if(!s||!a)return false;s.scrollTop=300;var p={ok:true,documentReady:true,route:'/c/qa-receipt-reveal',documentStamp:'new',complete:true,busy:false,draft:false,error:false,alertUnconfirmed:false,user:'',commandMatches:0,turnCount:1,structure:{modernResponses:1,lastRole:'assistant'},turn:'answer-id',revision:'rev',marker:'TB_CONTINUE',nextPrompt:'Continue'};var snap={p:p,followTarget:a};var unproven=!handoffResponseProof(p,p.route,'old','','',true).ready;var wrong=!revealHandoffUser(snap,'/c/wrong',true);var notClicked=!revealHandoffUser(snap,p.route,false);var revealed=revealHandoffUser(snap,p.route,true);var once=!revealHandoffUser(snap,p.route,true);var reason=handoffProofReason(p,p.route,'old','','',true);return unproven&&wrong&&notClicked&&revealed&&once&&s.scrollTop===0&&reason==='response_anchor_missing'&&!handoffResponseProof(p,p.route,'old','','',true).ready;})()";
   assertEquals("true",eval(code));
   android.util.Log.i("LoopChatQA","HANDOFF_READ_ONLY_REVEAL_PASS");
  }
 }
 @Test public void testHandoffWithoutRecognizedUserBubble()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   final String oldRoute="/c/qa-handoff-no-user-source",newRoute="/c/qa-handoff-no-user-target",oldUrl="https://chatgpt.com"+oldRoute,newUrl="https://chatgpt.com"+newRoute;
   final String name="QA Handoff "+SessionJournal.newId();
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
   final String oldProject=projects.getString("current","LoopChat");
   final String source=FIXTURE.replace("</body>","<div role='alert'>This conversation is too long.</div><script>sessionStorage.setItem('qaOldHandoffClicks','0');document.querySelector('[data-response-body] p').innerText='Verified result\\nTB_NEXT_PROMPT_BEGIN\\nVerify the handoff target.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE';window.sent=function(){window.qaSends++;sessionStorage.setItem('qaOldHandoffClicks',String(qaSends));};</script></body>");
   final String home="<html><body><form><textarea id='prompt-textarea' name='prompt'></textarea><button type='button' data-testid='send-button' onclick='sent()'>Send</button></form><script>window.qaSends=0;window.qaPayload='';function sent(){window.qaSends++;const ed=document.getElementById('prompt-textarea');qaPayload=ed.value;ed.value='';history.pushState({},'',"+org.json.JSONObject.quote(newRoute)+");const u=document.createElement('article');u.innerText='Collapsed prompt';document.body.insertBefore(u,document.querySelector('form'));const a=document.createElement('article');a.setAttribute('data-chatgpt-assistant-response','');a.innerHTML=\"<div data-response-body><p data-chatgpt-selection-message-id='qa-handoff-finish'>TB_COMPLETE</p></div><div><button>A</button><button>B</button><button>C</button></div>\";document.body.insertBefore(a,document.querySelector('form'));}</script></body></html>";
   try{
    ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();activity.web.stopLoading();
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,oldUrl));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     android.webkit.WebViewClient production=activity.web.getWebViewClient();
     activity.web.setWebViewClient(new android.webkit.WebViewClient(){
      @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){
       String u=r.getUrl().toString(),page=r.isForMainFrame()?(oldUrl.equals(u)?source:"https://chatgpt.com/".equals(u)?home:""):"";
       return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(page.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
      }
      @Override public void onPageStarted(android.webkit.WebView v,String u,android.graphics.Bitmap icon){production.onPageStarted(v,u,icon);}
      @Override public void onPageFinished(android.webkit.WebView v,String u){production.onPageFinished(v,u);}
      @Override public void doUpdateVisitedHistory(android.webkit.WebView v,String u,boolean reload){production.doUpdateVisitedHistory(v,u,reload);}
      @Override public void onReceivedError(android.webkit.WebView v,android.webkit.WebResourceRequest r,android.webkit.WebResourceError e){production.onReceivedError(v,r,e);}
     });activity.web.loadUrl(oldUrl);
    });
    waitFor("Full source loaded",30000,()->oldUrl.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    ui(()->{activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(false);activity.autoRollover.setChecked(true);activity.strict.setChecked(true);activity.maxSends=0;activity.begin();});
    waitFor("New chat link and terminal response",90000,()->!activity.active()&&newUrl.equals(activity.web.getUrl()));
    assertEquals("1",eval("window.qaSends"));assertEquals("\"0\"",eval("sessionStorage.getItem('qaOldHandoffClicks')"));
    assertEquals("true",eval("window.qaPayload.includes('Verify the handoff target.') && window.qaPayload.includes('Verified result') && window.qaPayload.includes("+org.json.JSONObject.quote(oldUrl)+")"));
    ui(()->{
     assertEquals(newUrl,ProjectNotes.linkedUrl(activity,name));assertEquals(java.util.Arrays.asList(oldRoute,newRoute),ProjectNotes.links(activity).get(name));
     assertEquals(1,activity.core.state.optInt("count"));assertEquals(1,activity.core.state.optInt("confirmed"));assertEquals("COMPLETED",activity.core.state.optString("phase"));assertEquals("same_document_handoff_response",activity.core.state.optString("receiptEvidence"));assertFalse(activity.journal.load().toString().contains("Verify the handoff target."));
    });
    android.util.Log.i("LoopChatQA","DYNAMIC_HANDOFF_NO_USER_PASS");
   }finally{ui(()->{activity.stop("QA ended");activity.dynamicPrompt.setChecked(false);projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});}
  }
 }
 private String ownedEval(ServiceCoreDriver d,String code)throws Exception{
  AtomicReference<String> result=new AtomicReference<>();CountDownLatch done=new CountDownLatch(1);
  ui(()->{assertTrue(d.hasBrowser());d.host.view().evaluateJavascript(code,v->{result.set(v);done.countDown();});});
  assertTrue("Owned browser evaluation timed out",done.await(15,TimeUnit.SECONDS));return result.get();
 }
 @Test public void testOwnedCoreTwoConsecutiveHandoffs()throws Exception{ownedChain(0);}
 @Test public void testOwnedCoreCleanupUnavailableDoesNotBlock()throws Exception{ownedChain(1);}
 @Test public void testOwnedCoreConfirmedCleanupPrunesOnlyRetiredRoute()throws Exception{ownedChain(2);}
 private void ownedChain(int cleanupMode)throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   final String oldRoute="/c/qa-owned-chain-source-"+cleanupMode,midRoute="/c/qa-owned-chain-middle-"+cleanupMode,newRoute="/c/qa-owned-chain-final-"+cleanupMode,oldUrl="https://chatgpt.com"+oldRoute,newUrl="https://chatgpt.com"+newRoute;
   final String name="QA Owned Handoff "+SessionJournal.newId();
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
   final String oldProject=projects.getString("current","LoopChat");
   final String source=FIXTURE.replace("</body>","<div role='alert'>This conversation is too long.</div><script>sessionStorage.setItem('qaOldHandoffClicks','0');sessionStorage.setItem('qaChainHandoffs','0');document.querySelector('[data-response-body] p').innerText='Verified result\\nTB_NEXT_PROMPT_BEGIN\\nVerify the handoff target.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE';window.sent=function(){window.qaSends++;sessionStorage.setItem('qaOldHandoffClicks',String(qaSends));};</script></body>");
   final String home="<html><body><form><textarea id='prompt-textarea' name='prompt'></textarea><button type='button' data-testid='send-button' onclick='sent()'>Send</button></form><script>window.qaSends=0;window.qaPayload='';function sent(){window.qaSends++;const ed=document.getElementById('prompt-textarea');qaPayload=ed.value;ed.value='';const n=Number(sessionStorage.getItem('qaChainHandoffs')||0)+1;sessionStorage.setItem('qaChainHandoffs',String(n));history.pushState({},'',n===1?"+org.json.JSONObject.quote(oldRoute)+":"+org.json.JSONObject.quote(midRoute)+");const u=document.createElement('article');u.setAttribute('data-message-author-role','user');u.setAttribute('data-message-id','qa-owned-chain-user-'+n);u.innerText=qaPayload;document.body.insertBefore(u,document.querySelector('form'));const a=document.createElement('article');a.setAttribute('data-chatgpt-assistant-response','');a.innerHTML=\"<div data-response-body><p data-chatgpt-selection-message-id='qa-owned-chain-placeholder'>Result</p></div><div><button>A</button><button>B</button><button>C</button></div>\";const p=a.querySelector('p');p.setAttribute('data-chatgpt-selection-message-id','qa-owned-chain-answer-'+n);p.innerText=n===1?'Verified middle\\nTB_NEXT_PROMPT_BEGIN\\nVerify final handoff.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE':'TB_COMPLETE';document.body.insertBefore(a,document.querySelector('form'));setTimeout(()=>{history.replaceState({},'',n===1?"+org.json.JSONObject.quote(midRoute)+":"+org.json.JSONObject.quote(newRoute)+");if(n===1){const alert=document.createElement('div');alert.setAttribute('role','alert');alert.innerText='This conversation is too long.';document.body.appendChild(alert);}},12000);}</script></body></html>";
   final String cleanupFixture="if(n===2){const nav=document.createElement('nav'),row=document.createElement('li'),link=document.createElement('a'),menuButton=document.createElement('button');link.href="+org.json.JSONObject.quote(midRoute)+";link.innerText='Retired fixture conversation';menuButton.innerText='Options';menuButton.setAttribute('aria-haspopup','menu');menuButton.setAttribute('aria-controls','qa-cleanup-menu');menuButton.setAttribute('aria-expanded','false');row.append(link,menuButton);nav.append(row);document.body.prepend(nav);menuButton.onclick=()=>{const existing=document.getElementById('qa-cleanup-menu');if(existing){existing.remove();menuButton.setAttribute('aria-expanded','false');return;}const menu=document.createElement('div'),item=document.createElement('button');menu.id='qa-cleanup-menu';menu.setAttribute('role','menu');item.setAttribute('role','menuitem');item.innerText='Delete';menu.append(item);document.body.append(menu);menuButton.setAttribute('aria-expanded','true');item.onclick=()=>{menu.remove();menuButton.setAttribute('aria-expanded','false');const dialog=document.createElement('div'),title=document.createElement('p'),del=document.createElement('button'),cancel=document.createElement('button');dialog.setAttribute('role','dialog');title.innerText='Delete Retired fixture conversation?';del.innerText='Delete';cancel.innerText='Cancel';dialog.append(title,del,cancel);document.body.append(dialog);cancel.onclick=()=>dialog.remove();del.onclick=()=>{sessionStorage.setItem('qaDeletionClicks',String(Number(sessionStorage.getItem('qaDeletionClicks')||0)+1));row.remove();dialog.remove();const receipt=document.createElement('div');receipt.setAttribute('role','status');receipt.innerText='Chat deleted';document.body.append(receipt);};};};}";
   final String localHome=cleanupMode==2?home.replace("if(n===1){const alert=",cleanupFixture+"if(n===1){const alert="):home;
   android.content.SharedPreferences prefs=activity.getPreferences(Context.MODE_PRIVATE);
   AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();
   try{
    ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();activity.web.stopLoading();
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,oldUrl));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     android.webkit.WebViewClient production=activity.web.getWebViewClient();
     activity.web.setWebViewClient(new android.webkit.WebViewClient(){
      @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){
       String u=r.getUrl().toString(),page=r.isForMainFrame()?(oldUrl.equals(u)?source:"https://chatgpt.com/".equals(u)?localHome:""):"";
       return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(page.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
      }
      @Override public void onPageStarted(android.webkit.WebView v,String u,android.graphics.Bitmap icon){production.onPageStarted(v,u,icon);}
      @Override public void onPageFinished(android.webkit.WebView v,String u){production.onPageFinished(v,u);}
      @Override public void doUpdateVisitedHistory(android.webkit.WebView v,String u,boolean reload){production.doUpdateVisitedHistory(v,u,reload);}
      @Override public void onReceivedError(android.webkit.WebView v,android.webkit.WebResourceRequest r,android.webkit.WebResourceError e){production.onReceivedError(v,r,e);}
     });activity.web.loadUrl(oldUrl);
    });
    waitFor("Full source loaded",30000,()->oldUrl.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    ui(()->{activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoRecover.setChecked(true);activity.autoDeleteRetired.setChecked(cleanupMode!=0);activity.autoRollover.setChecked(true);activity.strict.setChecked(true);activity.maxSends=0;activity.durationMinutes=0;
     prefs.edit().putBoolean("qa_service_core",true).commit();activity.startSession(null);
     ServiceCoreDriver d=activity.ownedDriver;assertNotNull(d);driver.set(d);
     d.installOfflineFixtures(java.util.Map.of(oldUrl,source,"https://chatgpt.com/",localHome));
    });
    ServiceCoreDriver d=driver.get();
    waitFor("Owned service acquired",15000,d::backgroundAllowed);
    waitFor("Two handoffs and terminal response",150000,()->!d.active()&&newUrl.equals(d.url()));
    assertEquals("1",ownedEval(d,"window.qaSends"));assertEquals("\"2\"",ownedEval(d,"sessionStorage.getItem('qaChainHandoffs')"));assertEquals("\"0\"",ownedEval(d,"sessionStorage.getItem('qaOldHandoffClicks')"));
    assertEquals("true",ownedEval(d,"window.qaPayload.includes('Verify final handoff.') && window.qaPayload.includes('Verified middle') && window.qaPayload.includes("+org.json.JSONObject.quote("https://chatgpt.com"+midRoute)+")"));
    // The second transition must use the exact approved next prompt, not capacity reconciliation.
    assertEquals("true",ownedEval(d,"window.qaPayload.startsWith('Μετέφερε το ίδιο έργο χωρίς διεύρυνση εξουσιοδότησης.')"));
    if(cleanupMode!=0){
     final String clicks=ownedEval(d,"Number(sessionStorage.getItem('qaDeletionClicks')||0)");
     ui(()->android.util.Log.i("LoopChatQA","CLEANUP_FIXTURE mode="+cleanupMode+" clicks="+clicks+" attempted="+d.journal.history().contains("CLEANUP_ATTEMPT")+" confirmed="+d.journal.history().contains("CLEANUP_CONFIRMED")+" unconfirmed="+d.journal.history().contains("CLEANUP_UNCONFIRMED")+" historySize="+ProjectNotes.links(activity).get(name).size()));
    }
    ui(()->{
     assertEquals(newUrl,ProjectNotes.linkedUrl(activity,name));assertEquals(cleanupMode==2?java.util.Arrays.asList(oldRoute,newRoute):java.util.Arrays.asList(oldRoute,midRoute,newRoute),ProjectNotes.links(activity).get(name));
     if(cleanupMode==1)assertTrue(d.journal.history().contains("CLEANUP_UNCONFIRMED"));
     if(cleanupMode==2)assertTrue(d.journal.history().contains("CLEANUP_CONFIRMED"));
     assertEquals(2,d.core.state.optInt("count"));assertEquals(2,d.core.state.optInt("confirmed"));assertEquals(newRoute,d.core.sessionRoute);assertTrue(d.journal.history().contains("HANDOFF_WAIT_SOURCE"));assertEquals("COMPLETED",d.core.state.optString("phase"));assertEquals("exact_handoff_user",d.core.state.optString("receiptEvidence"));assertFalse(d.journal.load().toString().contains("Verify the handoff target."));
    });
    if(cleanupMode!=0)assertEquals(cleanupMode==2?"1":"0",ownedEval(d,"Number(sessionStorage.getItem(\'qaDeletionClicks\')||0)"));
    android.util.Log.i("LoopChatQA",cleanupMode==2?"SERVICE_CLEANUP_CONFIRMED_PASS":cleanupMode==1?"SERVICE_CLEANUP_SKIP_PASS":"PRODUCTION_SERVICE_CORE_TWO_HANDOFF_PASS");
   }finally{ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});}
  }
 }
 @Test public void testOwnedCoreHandoffPilot()throws Exception{
  org.junit.Assume.assumeTrue("Explicit isolated pilot only","pilot".equals(InstrumentationRegistry.getArguments().getString("handoff_chain")));
  ownedLongChain(5);
 }
 @Test public void testOwnedCoreHundredHandoffs()throws Exception{
  org.junit.Assume.assumeTrue("Explicit isolated endurance only","hundred".equals(InstrumentationRegistry.getArguments().getString("handoff_chain")));
  ownedLongChain(100);
 }
 private void ownedLongChain(int limit)throws Exception{
  Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
  assertTrue("Fresh emulator only",android.os.Build.FINGERPRINT.contains("generic")||android.os.Build.MODEL.contains("sdk_gphone"));
  assertTrue("Fresh journal required",target.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());
  assertTrue("Fresh project registry required",target.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE).getAll().isEmpty());
  final int cleanupMode=2;
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   final String prefix="/c/qa-long-"+SessionJournal.newId()+"-",oldRoute=prefix+"source",midRoute=prefix+"1",newRoute=prefix+limit,oldUrl="https://chatgpt.com"+oldRoute,newUrl="https://chatgpt.com"+newRoute;
   final String name="QA Long Handoff "+SessionJournal.newId();
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
   final String oldProject=projects.getString("current","LoopChat");
   final String source=FIXTURE.replace("</body>","<div role='alert'>This conversation is too long.</div><script>sessionStorage.setItem('qaOldHandoffClicks','0');sessionStorage.setItem('qaChainHandoffs','0');sessionStorage.setItem('qaChainLedger','[]');sessionStorage.setItem('qaDeletionClicks','0');document.querySelector('[data-response-body] p').innerText='Verified result\\nTB_NEXT_PROMPT_BEGIN\\nVerify the handoff target.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE';window.sent=function(){window.qaSends++;sessionStorage.setItem('qaOldHandoffClicks',String(qaSends));};</script></body>");
   final String home="<html><body><form><textarea id='prompt-textarea' name='prompt'></textarea><button type='button' data-testid='send-button' onclick='sent()'>Send</button></form><script>window.qaSends=0;window.qaPayload='';function sent(){window.qaSends++;const ed=document.getElementById('prompt-textarea');qaPayload=ed.value;ed.value='';const n=Number(sessionStorage.getItem('qaChainHandoffs')||0)+1;sessionStorage.setItem('qaChainHandoffs',String(n));const prefix="+org.json.JSONObject.quote(prefix)+",limit="+limit+",previous=n===1?"+org.json.JSONObject.quote(oldRoute)+":prefix+(n-1),target=prefix+n;const ledger=JSON.parse(sessionStorage.getItem('qaChainLedger')||'[]');ledger.push({n:n,route:target,ok:qaSends===1&&n<=limit&&location.pathname==='/'&&qaPayload.includes('https://chatgpt.com'+previous)&&qaPayload.includes(n===1?'Verify the handoff target.':'Verify handoff '+n+'.')});sessionStorage.setItem('qaChainLedger',JSON.stringify(ledger));history.pushState({},'',previous);const u=document.createElement('article');u.setAttribute('data-message-author-role','user');u.setAttribute('data-message-id','qa-owned-chain-user-'+n);u.innerText=qaPayload;document.body.insertBefore(u,document.querySelector('form'));const a=document.createElement('article');a.setAttribute('data-chatgpt-assistant-response','');a.innerHTML=\"<div data-response-body><p data-chatgpt-selection-message-id='qa-owned-chain-placeholder'>Result</p></div><div><button>A</button><button>B</button><button>C</button></div>\";const p=a.querySelector('p');p.setAttribute('data-chatgpt-selection-message-id','qa-owned-chain-answer-'+n);p.innerText=n<limit?'Verified hop '+n+'\\nTB_NEXT_PROMPT_BEGIN\\nVerify handoff '+(n+1)+'.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE':'TB_COMPLETE';document.body.insertBefore(a,document.querySelector('form'));setTimeout(()=>{history.replaceState({},'',target);if(n<limit){const alert=document.createElement('div');alert.setAttribute('role','alert');alert.innerText='This conversation is too long.';document.body.appendChild(alert);}},12000);}</script></body></html>";
   final String cleanupFixture="if(n===2){const nav=document.createElement('nav'),row=document.createElement('li'),link=document.createElement('a'),menuButton=document.createElement('button');link.href="+org.json.JSONObject.quote(midRoute)+";link.innerText='Retired fixture conversation';menuButton.innerText='Options';menuButton.setAttribute('aria-haspopup','menu');menuButton.setAttribute('aria-controls','qa-cleanup-menu');menuButton.setAttribute('aria-expanded','false');row.append(link,menuButton);nav.append(row);document.body.prepend(nav);menuButton.onclick=()=>{const existing=document.getElementById('qa-cleanup-menu');if(existing){existing.remove();menuButton.setAttribute('aria-expanded','false');return;}const menu=document.createElement('div'),item=document.createElement('button');menu.id='qa-cleanup-menu';menu.setAttribute('role','menu');item.setAttribute('role','menuitem');item.innerText='Delete';menu.append(item);document.body.append(menu);menuButton.setAttribute('aria-expanded','true');item.onclick=()=>{menu.remove();menuButton.setAttribute('aria-expanded','false');const dialog=document.createElement('div'),title=document.createElement('p'),del=document.createElement('button'),cancel=document.createElement('button');dialog.setAttribute('role','dialog');title.innerText='Delete Retired fixture conversation?';del.innerText='Delete';cancel.innerText='Cancel';dialog.append(title,del,cancel);document.body.append(dialog);cancel.onclick=()=>dialog.remove();del.onclick=()=>{sessionStorage.setItem('qaDeletionClicks',String(Number(sessionStorage.getItem('qaDeletionClicks')||0)+1));row.remove();dialog.remove();const receipt=document.createElement('div');receipt.setAttribute('role','status');receipt.innerText='Chat deleted';document.body.append(receipt);};};};}";
   final String localHome=cleanupMode==2?home.replace("if(n<limit){const alert=",cleanupFixture+"if(n<limit){const alert="):home;
   android.content.SharedPreferences prefs=activity.getPreferences(Context.MODE_PRIVATE);
   AtomicReference<ServiceCoreDriver> driver=new AtomicReference<>();
   try{
    ui(()->{activity.stop("Fixture");assertTrue(activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).getAll().isEmpty());activity.web.stopLoading();
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,oldUrl));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     android.webkit.WebViewClient production=activity.web.getWebViewClient();
     activity.web.setWebViewClient(new android.webkit.WebViewClient(){
      @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){
       String u=r.getUrl().toString(),page=r.isForMainFrame()?(oldUrl.equals(u)?source:"https://chatgpt.com/".equals(u)?localHome:""):"";
       return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(page.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
      }
      @Override public void onPageStarted(android.webkit.WebView v,String u,android.graphics.Bitmap icon){production.onPageStarted(v,u,icon);}
      @Override public void onPageFinished(android.webkit.WebView v,String u){production.onPageFinished(v,u);}
      @Override public void doUpdateVisitedHistory(android.webkit.WebView v,String u,boolean reload){production.doUpdateVisitedHistory(v,u,reload);}
      @Override public void onReceivedError(android.webkit.WebView v,android.webkit.WebResourceRequest r,android.webkit.WebResourceError e){production.onReceivedError(v,r,e);}
     });activity.web.loadUrl(oldUrl);
    });
    waitFor("Full source loaded",30000,()->oldUrl.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    ui(()->{activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.autoRecover.setChecked(true);activity.autoDeleteRetired.setChecked(cleanupMode!=0);activity.autoRollover.setChecked(true);activity.strict.setChecked(true);activity.maxSends=0;activity.durationMinutes=0;
     prefs.edit().putBoolean("qa_service_core",true).commit();activity.startSession(null);
     ServiceCoreDriver d=activity.ownedDriver;assertNotNull(d);driver.set(d);
     d.installOfflineFixtures(java.util.Map.of(oldUrl,source,"https://chatgpt.com/",localHome));
    });
    ServiceCoreDriver d=driver.get();
    waitFor("Owned service acquired",15000,d::backgroundAllowed);
    for(int hop=1;hop<=limit;hop++){
     final int expected=hop;final String route=prefix+hop;
     waitFor("Durable handoff "+hop,90000,()->d.core.handoff.rolloverCount>=expected||!d.active());
     ui(()->{
      assertEquals(expected,d.core.handoff.rolloverCount);
      assertEquals(expected,d.core.state.optInt("count"));assertEquals(expected,d.core.state.optInt("confirmed"));
      assertEquals(route,d.core.sessionRoute);assertEquals("https://chatgpt.com"+route,ProjectNotes.linkedUrl(activity,name));
      assertEquals(name,ProjectLinks.owner(ProjectNotes.links(activity),route));
      assertEquals(route,d.journal.load().optString("route"));
      assertEquals(expected,d.journal.load().optInt("rollovers"));
      assertEquals(expected,d.journal.load().optJSONObject("state").optInt("confirmed"));
      assertEquals("exact_handoff_user",d.core.state.optString("receiptEvidence"));
      android.util.Log.i("LoopChatQA","OWNED_HANDOFF_STEP "+expected+"/"+limit+" "+route);
     });
    }
    waitFor("Terminal response",30000,()->!d.active()&&newUrl.equals(d.url()));
    assertEquals("1",ownedEval(d,"window.qaSends"));
    assertEquals(org.json.JSONObject.quote(String.valueOf(limit)),ownedEval(d,"sessionStorage.getItem('qaChainHandoffs')"));
    assertEquals(org.json.JSONObject.quote("0"),ownedEval(d,"sessionStorage.getItem('qaOldHandoffClicks')"));
    assertEquals("1",ownedEval(d,"Number(sessionStorage.getItem('qaDeletionClicks')||0)"));
    assertEquals("true",ownedEval(d,"(()=>{const a=JSON.parse(sessionStorage.getItem('qaChainLedger')||'[]');return a.length==="+limit+"&&a.every((x,i)=>x.ok===true&&x.n===i+1&&x.route==="+org.json.JSONObject.quote(prefix)+"+(i+1));})()"));
    ui(()->{
     java.util.List<String> expected=new java.util.ArrayList<>();expected.add(oldRoute);for(int i=2;i<=limit;i++)expected.add(prefix+i);
     assertEquals(expected,ProjectNotes.links(activity).get(name));
     assertEquals("COMPLETED",d.core.state.optString("phase"));assertEquals(limit,d.core.state.optInt("confirmed"));
     assertFalse(d.journal.load().optBoolean("active"));
    });
    android.util.Log.i("LoopChatQA",limit==100?"OWNED_HANDOFF_HUNDRED_PASS":"OWNED_HANDOFF_PILOT_PASS");
   }finally{ui(()->{if(driver.get()!=null)driver.get().stop("QA ended");prefs.edit().remove("qa_service_core").commit();projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});}
  }
 }
 @Test public void testTwoConsecutiveHandoffsKeepNewestProjectPointer()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   final String oldRoute="/c/qa-chain-source",midRoute="/c/qa-chain-middle",newRoute="/c/qa-chain-final",oldUrl="https://chatgpt.com"+oldRoute,newUrl="https://chatgpt.com"+newRoute;
   final String name="QA Handoff "+SessionJournal.newId();
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);
   final String oldProject=projects.getString("current","LoopChat");
   final String source=FIXTURE.replace("</body>","<div role='alert'>This conversation is too long.</div><script>sessionStorage.setItem('qaOldHandoffClicks','0');sessionStorage.setItem('qaChainHandoffs','0');document.querySelector('[data-response-body] p').innerText='Verified result\\nTB_NEXT_PROMPT_BEGIN\\nVerify the handoff target.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE';window.sent=function(){window.qaSends++;sessionStorage.setItem('qaOldHandoffClicks',String(qaSends));};</script></body>");
   final String home="<html><body><form><textarea id='prompt-textarea' name='prompt'></textarea><button type='button' data-testid='send-button' onclick='sent()'>Send</button></form><script>window.qaSends=0;window.qaPayload='';function sent(){window.qaSends++;const ed=document.getElementById('prompt-textarea');qaPayload=ed.value;ed.value='';const n=Number(sessionStorage.getItem('qaChainHandoffs')||0)+1;sessionStorage.setItem('qaChainHandoffs',String(n));history.pushState({},'',n===1?"+org.json.JSONObject.quote(oldRoute)+":"+org.json.JSONObject.quote(midRoute)+");const u=document.createElement('article');u.setAttribute('data-message-author-role','user');u.setAttribute('data-message-id','qa-chain-user-'+n);u.innerText=qaPayload;document.body.insertBefore(u,document.querySelector('form'));const a=document.createElement('article');a.setAttribute('data-chatgpt-assistant-response','');a.innerHTML=\"<div data-response-body><p data-chatgpt-selection-message-id='qa-chain-placeholder'>Result</p></div><div><button>A</button><button>B</button><button>C</button></div>\";const p=a.querySelector('p');p.setAttribute('data-chatgpt-selection-message-id','qa-chain-answer-'+n);p.innerText=n===1?'Verified middle\\nTB_NEXT_PROMPT_BEGIN\\nVerify final handoff.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE':'TB_COMPLETE';document.body.insertBefore(a,document.querySelector('form'));setTimeout(()=>{history.replaceState({},'',n===1?"+org.json.JSONObject.quote(midRoute)+":"+org.json.JSONObject.quote(newRoute)+");if(n===1){const alert=document.createElement('div');alert.setAttribute('role','alert');alert.innerText='This conversation is too long.';document.body.appendChild(alert);}},12000);}</script></body></html>";
   try{
    ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();activity.web.stopLoading();
     assertTrue(ProjectNotes.createLinkedClassic(activity,name,oldUrl));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();
     android.webkit.WebViewClient production=activity.web.getWebViewClient();
     activity.web.setWebViewClient(new android.webkit.WebViewClient(){
      @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){
       String u=r.getUrl().toString(),page=r.isForMainFrame()?(oldUrl.equals(u)?source:"https://chatgpt.com/".equals(u)?home:""):"";
       return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(page.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
      }
      @Override public void onPageStarted(android.webkit.WebView v,String u,android.graphics.Bitmap icon){production.onPageStarted(v,u,icon);}
      @Override public void onPageFinished(android.webkit.WebView v,String u){production.onPageFinished(v,u);}
      @Override public void doUpdateVisitedHistory(android.webkit.WebView v,String u,boolean reload){production.doUpdateVisitedHistory(v,u,reload);}
      @Override public void onReceivedError(android.webkit.WebView v,android.webkit.WebResourceRequest r,android.webkit.WebResourceError e){production.onReceivedError(v,r,e);}
     });activity.web.loadUrl(oldUrl);
    });
    waitFor("Full source loaded",30000,()->oldUrl.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    ui(()->{activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(false);activity.autoRollover.setChecked(true);activity.strict.setChecked(true);activity.maxSends=0;activity.begin();});
    waitFor("Two handoffs and terminal response",150000,()->!activity.active()&&newUrl.equals(activity.web.getUrl()));
    assertEquals("1",eval("window.qaSends"));assertEquals("\"2\"",eval("sessionStorage.getItem('qaChainHandoffs')"));assertEquals("\"0\"",eval("sessionStorage.getItem('qaOldHandoffClicks')"));
    assertEquals("true",eval("window.qaPayload.includes('Verify final handoff.') && window.qaPayload.includes('Verified middle') && window.qaPayload.includes("+org.json.JSONObject.quote("https://chatgpt.com"+midRoute)+")"));
    ui(()->{
     assertEquals(newUrl,ProjectNotes.linkedUrl(activity,name));assertEquals(java.util.Arrays.asList(oldRoute,midRoute,newRoute),ProjectNotes.links(activity).get(name));
     assertEquals(2,activity.core.state.optInt("count"));assertEquals(2,activity.core.state.optInt("confirmed"));assertEquals(newUrl,activity.projectDestination(name));assertEquals(newUrl,activity.lastProjectChat());assertTrue(activity.journal.history().contains("HANDOFF_WAIT_SOURCE"));assertEquals("COMPLETED",activity.core.state.optString("phase"));assertEquals("exact_handoff_user",activity.core.state.optString("receiptEvidence"));assertFalse(activity.journal.load().toString().contains("Verify the handoff target."));
    });
    android.util.Log.i("LoopChatQA","DYNAMIC_TWO_HANDOFF_POINTER_PASS");
   }finally{ui(()->{activity.stop("QA ended");activity.dynamicPrompt.setChecked(false);projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});}
  }
 }
 @Test public void testFullBlockedChatRemainsReviewableWithoutSending()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);String route="/c/qa-full-blocked",name="QA Blocked "+SessionJournal.newId();
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);String oldProject=projects.getString("current","LoopChat");
   try{
    String url=loadEnduranceFixture("qa-full-blocked",false);
    eval("(()=>{document.querySelector('[data-response-body] p').innerText='Real obstacle\\nTB_BLOCKED';const n=document.createElement('div');n.setAttribute('role','alert');n.innerText='This conversation is too long.';document.body.appendChild(n);return true;})()");
    ui(()->{assertTrue(ProjectNotes.createLinkedClassic(activity,name,url));assertTrue(ProjectNotes.selectClassic(activity,name));activity.refreshProjectButton();activity.dynamicPrompt.setChecked(true);activity.background.setChecked(false);activity.autoRollover.setChecked(true);activity.begin();});
    waitFor("Blocked terminal",30000,()->!activity.active()&&activity.status.getText().toString().contains("TB_BLOCKED"));
    assertEquals("0",eval("window.qaSends"));assertTrue(onUi(()->activity.manualHandoffAllowed(name,route)));
    assertTrue(onUi(()->url.equals(activity.web.getUrl())&&url.equals(ProjectNotes.linkedUrl(activity,name))&&activity.core.state.optInt("count")==0&&"NEEDS_USER".equals(activity.core.state.optString("phase"))));
    android.util.Log.i("LoopChatQA","DYNAMIC_BLOCKED_REVIEW_PASS");
   }finally{ui(()->{activity.stop("QA ended");activity.dynamicPrompt.setChecked(false);projects.edit().putString("current",oldProject).remove("project:"+name).remove("chatlinks:"+name).commit();});}
  }
 }
 @Test public void testDynamicPromptsTwoDistinctExactSubmissions()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   try{
    loadEnduranceFixture("qa-dynamic",false);
    eval("(()=>{const body=document.querySelector('[data-response-body]'),p=body.querySelector('p');p.innerText='Result one\\nTB_NEXT_PROMPT_BEGIN\\nVerify first task.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE';window.qaPayloads=[];window.sent=function(){const ed=document.getElementById('prompt-textarea'),text=ed.value;qaPayloads.push(text);window.qaSends++;ed.value='';const u=document.createElement('article');u.setAttribute('data-message-author-role','user');u.setAttribute('data-message-id','dynamic-user-'+qaSends);u.innerText=text;document.querySelector('[data-chatgpt-assistant-response]').before(u);p.setAttribute('data-chatgpt-selection-message-id','dynamic-answer-'+qaSends);p.innerText=qaSends===1?'Result two\\nTB_NEXT_PROMPT_BEGIN\\nVerify second task.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE':'TB_COMPLETE';};return true;})()");
    ui(()->{activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(false);activity.strict.setChecked(true);activity.maxSends=0;activity.begin();});
    waitFor("Dynamic terminal",90000,()->!activity.active());
    assertEquals("2",eval("window.qaSends"));
    assertEquals("\"Verify first task.\"",eval("window.qaPayloads[0]"));
    assertEquals("\"Verify second task.\"",eval("window.qaPayloads[1]"));
    assertTrue("Two exact receipts",onUi(()->activity.core.state.optInt("count")==2&&activity.core.state.optInt("confirmed")==2));
    assertTrue("Terminal marker",onUi(()->activity.status.getText().toString().contains("TB_COMPLETE")));
    assertFalse("No raw payload in journal",onUi(()->activity.journal.load().toString().contains("Verify second task.")));
    android.util.Log.i("LoopChatQA","DYNAMIC_EXACT_TWO_SENDS_PASS");
   }finally{ui(()->{activity.stop("QA ended");activity.dynamicPrompt.setChecked(false);});}
  }
 }
 private static String batchFixture(String suffix,boolean initial){
  return "<html><body><article data-message-author-role='user' data-message-id='user-"+suffix+"'>"+(initial?"Previous task "+suffix:"Task "+suffix)+"</article>"+
   "<article data-chatgpt-assistant-response><div data-response-body><p data-chatgpt-selection-message-id='answer-"+suffix+"'>Result "+suffix+"</p></div><div><button>A</button><button>B</button><button>C</button></div></article>"+
   "<form><textarea id='prompt-textarea' name='prompt'></textarea><button type='button' data-testid='send-button' onclick='sent()'>Send</button></form>"+
   "<script>window.qaSends=0;const p=document.querySelector('[data-chatgpt-selection-message-id]');p.innerText="+(initial?"'TB_COMPLETE'":"'Result "+suffix+"\\nTB_NEXT_PROMPT_BEGIN\\nVerify "+suffix+".\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE'")+";function sent(){window.qaSends++;const ed=document.getElementById('prompt-textarea'),text=ed.value;ed.value='';const u=document.createElement('article');u.setAttribute('data-message-author-role','user');u.setAttribute('data-message-id','sent-"+suffix+"-'+qaSends);u.innerText=text;document.querySelector('[data-chatgpt-assistant-response]').before(u);p.setAttribute('data-chatgpt-selection-message-id','done-"+suffix+"-'+qaSends);p.innerText="+(initial?"text==='Task "+suffix+"'&&qaSends===1?'Result "+suffix+"\\nTB_NEXT_PROMPT_BEGIN\\nVerify "+suffix+".\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE':text==='Verify "+suffix+".'&&qaSends===2?'TB_COMPLETE':'TB_BLOCKED'":"text==='Verify "+suffix+".'&&qaSends===1?'TB_COMPLETE':'TB_BLOCKED'")+";}</script></body></html>";
 }
 @Test public void testTwoOwnedProjectsRunSeriallyWithScreenOff()throws Exception{runTwoOwnedProjects(false);}
 @Test public void testApprovedInitialTasksAndDynamicContinuationWithScreenOff()throws Exception{runTwoOwnedProjects(true);}
 private void runTwoOwnedProjects(boolean initial)throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);PowerManager pm=activity.getSystemService(PowerManager.class);
   String routeA="/c/qa-serial-a"+(initial?"-initial":""),routeB="/c/qa-serial-b"+(initial?"-initial":""),urlA="https://chatgpt.com"+routeA,urlB="https://chatgpt.com"+routeB;
   String nameA="QA Serial A "+SessionJournal.newId(),nameB="QA Serial B "+SessionJournal.newId();
   android.content.SharedPreferences projects=activity.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE),queue=activity.getSharedPreferences("loopchat_queue",Context.MODE_PRIVATE);
   String oldProject=projects.getString("current","LoopChat"),oldQueue=queue.getString("items",null);
   try{
    ui(()->{
     activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();activity.web.stopLoading();
     assertTrue(ProjectNotes.createLinkedClassic(activity,nameA,urlA));assertTrue(ProjectNotes.createLinkedClassic(activity,nameB,urlB));
     assertTrue(ProjectNotes.selectClassic(activity,nameA));activity.refreshProjectButton();
     assertTrue(queue.edit().putString("items",new org.json.JSONArray().put(ProjectQueue.item(nameA,"Task A",1)).put(ProjectQueue.item(nameB,"Task B",2)).toString()).commit());
     android.webkit.WebViewClient production=activity.web.getWebViewClient();
     activity.web.setWebViewClient(new android.webkit.WebViewClient(){
      @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){
       String u=r.getUrl().toString();String page=r.isForMainFrame()?(urlA.equals(u)?batchFixture("A",initial):urlB.equals(u)?batchFixture("B",initial):""):"";
       return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(page.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
      }
      @Override public void onPageStarted(android.webkit.WebView v,String u,android.graphics.Bitmap icon){production.onPageStarted(v,u,icon);}
      @Override public void onPageFinished(android.webkit.WebView v,String u){production.onPageFinished(v,u);}
      @Override public void onReceivedError(android.webkit.WebView v,android.webkit.WebResourceRequest r,android.webkit.WebResourceError e){production.onReceivedError(v,r,e);}
      @Override public boolean onRenderProcessGone(android.webkit.WebView v,android.webkit.RenderProcessGoneDetail d){return production.onRenderProcessGone(v,d);}
     });
     activity.web.loadUrl(urlA);
    });
    waitFor("First fixture navigation",30000,()->urlA.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
    assertEquals("true",eval("document.readyState==='complete' && typeof window.qaSends==='number'"));
    final AtomicReference<android.webkit.WebView> view=new AtomicReference<>();
    final AtomicReference<LoopService> service=new AtomicReference<>();
    ui(()->{view.set(activity.web);activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(true);activity.maxSends=0;
     activity.beginBatchPlan(ProjectQueue.batchPlan(ProjectQueue.load(activity),ProjectNotes.links(activity),System.currentTimeMillis()),true,initial);
    });
    waitFor("First serial session",30000,()->activity.active()&&activity.backgroundAllowed()&&routeA.equals(activity.core.sessionRoute));
    ui(()->service.set(LoopService.instance.get()));
    shell("input keyevent 223");waitFor("Screen off",15000,()->!pm.isInteractive());
    waitFor("Second serial session",90000,()->activity.active()&&activity.backgroundAllowed()&&routeB.equals(activity.core.sessionRoute));
    assertTrue("Same WebView and service",onUi(()->activity.web==view.get()&&LoopService.instance.get()==service.get()));
    waitFor("Both sessions terminal",90000,()->!activity.batchActive()&&!activity.active());
    assertFalse("Screen remains off",pm.isInteractive());
    assertEquals(initial?"2":"1",eval("window.qaSends"));
    ui(()->{
     for(String route:new String[]{routeA,routeB}){org.json.JSONObject saved=activity.journal.loadForRoute(route),st=saved.optJSONObject("state");
      assertNotNull(st);assertEquals("COMPLETED",st.optString("phase"));assertEquals(initial?2:1,st.optInt("count"));assertEquals(initial?2:1,st.optInt("confirmed"));assertFalse(saved.optBoolean("active"));
     }
     assertFalse(activity.backgroundAllowed());assertTrue(activity.web==view.get());
     assertEquals(0,ProjectQueue.dueCount(ProjectQueue.load(activity),System.currentTimeMillis()));
    });
    android.util.Log.i("LoopChatQA",initial?"BATCH_INITIAL_SCREEN_OFF_PASS":"BATCH_TWO_PROJECT_SCREEN_OFF_PASS");
   }finally{
    shell("input keyevent 224");shell("wm dismiss-keyguard");
    ui(()->{activity.stop("QA ended");activity.dynamicPrompt.setChecked(false);activity.background.setChecked(false);
     projects.edit().putString("current",oldProject).remove("project:"+nameA).remove("project:"+nameB).remove("chatlinks:"+nameA).remove("chatlinks:"+nameB).commit();
     if(oldQueue==null)queue.edit().remove("items").commit();else queue.edit().putString("items",oldQueue).commit();
    });
   }
  }
 }
 @Test public void testBatchScreenOffLeaseTransferWithoutReplay()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);PowerManager pm=activity.getSystemService(PowerManager.class);
   try{
    loadEnduranceFixture("qa-batch-lease",false);
    ui(()->{activity.background.setChecked(true);activity.dynamicPrompt.setChecked(true);
     // A synthetic authorized batch lease, with no pending DOM action.
     activity.batchPlan=new org.json.JSONArray().put(new org.json.JSONObject());activity.batchBackground=true;activity.batchGeneration++;
     activity.backgroundRequested=true;activity.backgroundStartAt=SystemClock.elapsedRealtime();activity.epoch++;
     activity.startForegroundService(new android.content.Intent(activity,LoopService.class).putExtra("session",activity.epoch));
    });
    waitFor("Batch lease active",15000,()->activity.backgroundAllowed());
    shell("input keyevent 223");waitFor("Screen off",15000,()->!pm.isInteractive());
    ui(()->{assertTrue(activity.batchActive());assertTrue(activity.backgroundAllowed());int old=activity.epoch;
     activity.stop("QA transfer",true);assertTrue(activity.batchActive());assertTrue(activity.backgroundAllowed());
     assertFalse(LoopService.runningFor(old));assertTrue(LoopService.runningFor(activity.epoch));
    });
    assertEquals("0",eval("window.qaSends"));
    ui(()->activity.stop("QA terminal"));waitFor("Service stopped",15000,()->!activity.batchActive()&&!activity.backgroundAllowed());
    assertEquals("0",eval("window.qaSends"));android.util.Log.i("LoopChatQA","BATCH_SCREEN_OFF_LEASE_PASS");
   }finally{shell("input keyevent 224");shell("wm dismiss-keyguard");ui(()->{activity.stop("QA ended");activity.dynamicPrompt.setChecked(false);activity.background.setChecked(false);});}
  }
 }
 @Test public void testDynamicReceiptWithoutRecognizedUserBubble()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   try{
    loadEnduranceFixture("qa-dynamic-no-user",false);
    eval("(()=>{const p=document.querySelector('[data-response-body] p');p.innerText='Result one\\nTB_NEXT_PROMPT_BEGIN\\nVerify first task.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE';window.qaPayloads=[];window.sent=function(){const ed=document.getElementById('prompt-textarea');qaPayloads.push(ed.value);window.qaSends++;ed.value='';p.setAttribute('data-chatgpt-selection-message-id','dynamic-unrecognized-'+qaSends);p.innerText=qaSends===1?'Result two\\nTB_NEXT_PROMPT_BEGIN\\nVerify second task.\\nTB_NEXT_PROMPT_END\\nTB_CONTINUE':'TB_COMPLETE';};return true;})()");
    ui(()->{activity.dynamicPrompt.setChecked(true);activity.attachProject.setChecked(false);activity.background.setChecked(false);activity.strict.setChecked(true);activity.maxSends=0;activity.begin();});
    waitFor("Dynamic terminal with unrecognized user bubble",90000,()->!activity.active());
    assertEquals("2",eval("window.qaSends"));
    assertEquals("\"Verify first task.\"",eval("window.qaPayloads[0]"));
    assertEquals("\"Verify second task.\"",eval("window.qaPayloads[1]"));
    assertTrue("Two independently observed responses",onUi(()->activity.core.state.optInt("count")==2&&activity.core.state.optInt("confirmed")==2));
    assertTrue("Response evidence",onUi(()->"same_document_response".equals(activity.core.state.optString("receiptEvidence"))));
    assertTrue("Terminal marker",onUi(()->activity.status.getText().toString().contains("TB_COMPLETE")));
    android.util.Log.i("LoopChatQA","DYNAMIC_RESPONSE_RECEIPT_PASS");
   }finally{ui(()->{activity.stop("QA ended");activity.dynamicPrompt.setChecked(false);});}
  }
 }
 // Explicit offline benchmark only; never start the production session or send.
 private static String performanceBlob(String source)throws Exception{
  byte[] bytes=source.getBytes(java.nio.charset.StandardCharsets.UTF_8);
  java.security.MessageDigest md=java.security.MessageDigest.getInstance("SHA-1");
  md.update(("blob "+bytes.length).getBytes(java.nio.charset.StandardCharsets.UTF_8));md.update((byte)0);
  byte[] digest=md.digest(bytes);StringBuilder out=new StringBuilder();
  for(byte b:digest)out.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
  return out.toString();
 }
 private org.json.JSONObject performanceResource(String phase)throws Exception{
  return new org.json.JSONObject().put("phase",phase).put("pid",android.os.Process.myPid())
   .put("pssKiB",android.os.Debug.getPss()).put("elapsedMs",SystemClock.elapsedRealtime())
   .put("cpuMs",android.os.Process.getElapsedCpuTime());
 }
 @Test public void testPairedOfflinePerformance()throws Exception{runOfflinePerformance(false);}
 @Test public void testFlatIndexOfflinePerformance()throws Exception{runOfflinePerformance(true);}
 private void runOfflinePerformance(boolean indexMode)throws Exception{
  android.os.Bundle args=InstrumentationRegistry.getArguments();
  org.junit.Assume.assumeTrue("Explicit isolated performance only",(indexMode?"index-offline":"batch-offline").equals(args.getString("performance_mode")));
  Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
  assertTrue((target.getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0);
  assertTrue(android.os.Build.FINGERPRINT.contains("generic")||android.os.Build.MODEL.contains("sdk_gphone"));
  String commit=args.getString("performance_commit","");assertTrue(commit.matches("[a-f0-9]{40}"));
  String run=SessionJournal.newId(),url="https://chatgpt.com/c/"+(indexMode?"qa-index-":"qa-performance-")+run;
  String retainedBaseline=enduranceAsset("performance-baseline.js"),harness=enduranceAsset("performance-adaptive-batch.js");
  String qualification=indexMode?enduranceAsset("performance-index-parity.js")+"\n"+enduranceAsset("performance-index-qualification.js"):"";
  String page="<!doctype html><html><head><meta http-equiv='Content-Security-Policy' content=\"default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; form-action 'none'\"></head><body><form><textarea id='prompt-textarea' name='prompt'></textarea><button type='button' data-testid='send-button' onclick='window.qaSends++'>Send</button></form><button data-testid='stop-button'>Stop generating</button><script>window.qaSends=0</script></body></html>";
  java.util.concurrent.atomic.AtomicInteger unexpected=new java.util.concurrent.atomic.AtomicInteger();
  try{
   try(ActivityScenario<MainActivity> scenario=launchRecoveryOffline()){
    scenario.onActivity(x->activity=x);
    try{
     ui(()->{
      activity.stop("Performance fixture");activity.web.stopLoading();
      activity.web.setWebViewClient(new android.webkit.WebViewClient(){
       @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest req){
        boolean local=req.isForMainFrame()&&url.equals(req.getUrl().toString());
        if(!local)unexpected.incrementAndGet();
        return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream((local?page:"").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
       }
      });activity.web.loadUrl(url);
     });
     waitFor("Isolated benchmark page",30000,()->url.equals(activity.web.getUrl())&&activity.web.getProgress()==100);
     assertTrue(recoveryStartupOffline());assertEquals("true",eval("document.readyState==='complete' && window.qaSends===0"));
     final String baseline=indexMode?activity.probe:retainedBaseline;
     final String current=indexMode?enduranceAsset("performance-index-candidate.js"):activity.probe;
     assertEquals(args.getString("performance_baseline_blob"),performanceBlob(baseline));
     assertEquals(args.getString("performance_current_blob"),performanceBlob(current));
     PowerManager power=target.getSystemService(PowerManager.class);
     android.app.ActivityManager am=target.getSystemService(android.app.ActivityManager.class);
     android.app.ActivityManager.MemoryInfo memory=new android.app.ActivityManager.MemoryInfo();am.getMemoryInfo(memory);
     android.content.pm.PackageInfo webview=android.webkit.WebView.getCurrentWebViewPackage();assertNotNull(webview);
     android.os.BatteryManager battery=target.getSystemService(android.os.BatteryManager.class);
     assertNotNull(power);assertNotNull(battery);assertTrue(android.os.Build.VERSION.SDK_INT>=29);
     double resolution=Double.parseDouble(eval("(()=>{let prev=performance.now(),min=Infinity;for(let i=0;i<100000;i++){let t=performance.now();if(t>prev)min=Math.min(min,t-prev);prev=t;}return Number.isFinite(min)?min:null;})()"));
     assertTrue(resolution>0&&Double.isFinite(resolution));
     org.json.JSONObject env=new org.json.JSONObject().put("commit",commit).put("baselineBlob",performanceBlob(baseline)).put("currentBlob",performanceBlob(current))
      .put("api",android.os.Build.VERSION.SDK_INT).put("model",android.os.Build.MODEL).put("fingerprint",android.os.Build.FINGERPRINT).put("webview",webview.versionName)
      .put("abi",android.os.Build.SUPPORTED_ABIS[0]).put("interactive",power.isInteractive()).put("foreground",onUi(()->activity.web.hasWindowFocus()))
      .put("charging",battery.isCharging()).put("thermal",power.getCurrentThermalStatus()).put("totalRamKiB",memory.totalMem/1024).put("clockResolutionMs",resolution);
     org.json.JSONArray resources=new org.json.JSONArray(),cases=new org.json.JSONArray();
     resources.put(performanceResource("before"));
     for(int pairs:new int[]{100,500,1000}){
      assertTrue(recoveryStartupOffline());assertTrue(power.isInteractive());assertTrue(onUi(()->activity.web.hasWindowFocus()));
      assertEquals("true",eval("(()=>{document.querySelectorAll('#qa-large').forEach(e=>e.remove());const v=document.createElement('div');v.id='qa-large';v.style.cssText='height:320px;overflow-y:auto';const f=document.createDocumentFragment();for(let i=0;i<"+pairs+";i++){const u=document.createElement('article');u.setAttribute('data-message-author-role','user');u.setAttribute('data-message-id','u'+i);u.textContent='continue';const a=document.createElement('article');a.setAttribute('data-message-author-role','assistant');a.setAttribute('data-message-id','a'+i);a.innerHTML='<div class=markdown><p>Example response '+i+'</p><p>TB_CONTINUE</p></div>';f.append(u,a);}v.append(f);document.body.prepend(v);return true;})()"));
      String js="(function(){"+harness+"\nconst old=(function(){"+baseline+"\nreturn ()=>inspect('continue',false).p;})();const fresh=(function(){"+current+"\nreturn {full:()=>inspect('continue',false).p,prepare:()=>sampleActivity(inspect('continue',false),false),light:()=>lightActivity(false)};})();return measureAdaptiveBatchCase("+pairs+",old,fresh.full,fresh.light,fresh.prepare,()=>performance.now(),"+resolution+");})()";
      if(indexMode)js="(function(){"+harness+"\n"+qualification+"\nconst original=(function(){"+baseline+"\nreturn inspect;})();const candidate=(function(){"+current+"\nreturn {observe:inspect,full:()=>inspect('continue',false).p,prepare:()=>sampleActivity(inspect('continue',false),false),light:()=>lightActivity(false)};})();const before=qualifyIndexCase(original,candidate.observe,"+pairs+",'before',location.pathname);const row=measureAdaptiveBatchCase("+pairs+",()=>original('continue',false).p,candidate.full,candidate.light,candidate.prepare,()=>performance.now(),"+resolution+");row.parity=before.concat(qualifyIndexCase(original,candidate.observe,"+pairs+",'after',location.pathname));return row;})()";
      // Return a bounded diagnostic object for JavaScript exceptions; never turn
      // an exception into a successful measurement or weaken the verifier.
      String guarded="(function(){try{return "+js+";}catch(e){return {qaError:String(e&&e.message||e).slice(0,240)};}})()";
      org.json.JSONObject row=benchmarkEval(guarded);
      assertFalse("Performance pairs="+pairs+" JS failure: "+row.optString("qaError"),row.has("qaError"));
      assertEquals("Performance pairs mismatch",pairs,row.optInt("pairs"));
      cases.put(row);
      if(pairs==500)resources.put(performanceResource("active"));
      assertEquals("0",eval("window.qaSends"));
     }
     resources.put(performanceResource("after"));
     assertTrue(recoveryStartupOffline());assertEquals(0,unexpected.get());assertEquals("0",eval("window.qaSends"));
     org.json.JSONObject report=new org.json.JSONObject().put("schema",2).put("method",indexMode?"flat-index-batches-v1":"bounded-batches-v2").put("scope","offline-emulator").put("run",run).put("environment",env).put("sends",0).put("externalRequests",unexpected.get()).put("warmups",3).put("cases",cases)
      .put("resources",new org.json.JSONObject().put("pid",android.os.Process.myPid()).put("samples",resources));
     if(indexMode)report.put("comparison","production-vs-flat-index-candidate");
     String json=report.toString();
     // Chunk by UTF-16 code units without splitting surrogate pairs.
     int index=0,seq=0;while(index<json.length()){int end=Math.min(json.length(),index+700);if(end<json.length()&&Character.isHighSurrogate(json.charAt(end-1)))end--;android.util.Log.i("LoopChatQA","PERFORMANCE_CHUNK "+seq+++" "+json.substring(index,end));index=end;}
     android.util.Log.i("LoopChatQA","PERFORMANCE_REPORT_PASS "+run+" "+seq);
    }finally{ui(()->activity.stop("Performance QA ended"));}
   }
  }finally{restoreRecoveryRadios();}
 }
 @Test public void testLargeConversationPerformance()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   try{
    loadEnduranceFixture("qa-performance",true);
    String baseline;
    try(java.io.InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("performance-baseline.js");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);baseline=out.toString("UTF-8");}
    for(int count:new int[]{100,500,1000}){
     eval("(()=>{document.querySelectorAll('#qa-large,article').forEach(e=>e.remove());const v=document.createElement('div');v.id='qa-large';v.style.cssText='height:320px;overflow-y:auto';const f=document.createDocumentFragment();for(let i=0;i<"+count+";i++){const u=document.createElement('article');u.setAttribute('data-message-author-role','user');u.setAttribute('data-message-id','u'+i);u.textContent='continue';const a=document.createElement('article');a.setAttribute('data-message-author-role','assistant');a.setAttribute('data-message-id','a'+i);a.innerHTML='<div class=markdown><p>Example response '+i+'</p><p>TB_CONTINUE</p></div>';f.append(u,a);}v.append(f);document.body.prepend(v);return true;})()");
     String measure="\nconst times=[];let p;for(let i=0;i<3;i++){let t=performance.now();p=inspect('continue',false).p;times.push(performance.now()-t);}times.sort((a,b)=>a-b);return {median:times[1],turnCount:p.turnCount,matches:p.commandMatches,busy:p.busy};";
     org.json.JSONObject old=benchmarkEval("(function(){"+baseline+measure+"})()");
     org.json.JSONObject fresh=benchmarkEval("(function(){"+activity.probe+measure+"})()");
     assertEquals(count*2,old.optInt("turnCount"));assertEquals(old.optInt("turnCount"),fresh.optInt("turnCount"));assertEquals(old.optInt("matches"),fresh.optInt("matches"));assertTrue(fresh.optBoolean("busy"));
     org.json.JSONObject light=benchmarkEval("(function(){"+activity.probe+"\nconst a=sampleActivity(inspect('continue',false),false);const times=[];for(let i=0;i<20;i++){const t=performance.now();if(!lightActivity(false).valid)return {valid:false};times.push(performance.now()-t);}times.sort((a,b)=>a-b);return {valid:a.valid,median:times[10]};})()");
     assertTrue(light.optBoolean("valid"));assertEquals("0",eval("window.qaSends"));
     android.util.Log.i("LoopChatQA","PERF_BENCHMARK turns="+count+" oldMs="+old.optDouble("median")+" fullMs="+fresh.optDouble("median")+" lightMs="+light.optDouble("median"));
    }
    android.util.Log.i("LoopChatQA","PERF_BENCHMARK_PASS");
   }finally{ui(()->activity.stop("QA ended"));}
  }
 }
 private org.json.JSONObject benchmarkEval(String code)throws Exception{
  AtomicReference<String> result=new AtomicReference<>("");CountDownLatch done=new CountDownLatch(1);
  ui(()->activity.web.evaluateJavascript(code,v->{result.set(v);done.countDown();}));
  assertTrue("Benchmark WebView timeout",done.await(120,TimeUnit.SECONDS));
  assertTrue("Benchmark WebView returned no JSON object",result.get()!=null&&result.get().startsWith("{"));
  return new org.json.JSONObject(result.get());
 }
 @Test public void testForcedDozeThenResumeWithoutReplay()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);PowerManager pm=activity.getSystemService(PowerManager.class);
   try{
    loadEnduranceFixture("qa-doze",true);startEnduranceFixture();
    shell("dumpsys battery unplug");shell("input keyevent 223");shell("dumpsys deviceidle force-idle");
    waitFor("Actual Android deep idle",15000,pm::isDeviceIdleMode);
    assertFalse("Screen locked",pm.isInteractive());
    assertTrue("No action during busy fixture",onUi(()->activity.core.state.optInt("count")==0));
    if(!pm.isIgnoringBatteryOptimizations(activity.getPackageName())){
     assertTrue("Non-exempt Doze blocks network gate",onUi(()->activity.idleBlocksNetwork()&&!activity.networkAvailable()));
    }
    shell("dumpsys deviceidle unforce");shell("dumpsys battery reset");
    waitFor("Exited deep idle",15000,()->!pm.isDeviceIdleMode());shell("input keyevent 224");shell("wm dismiss-keyguard");
    waitFor("Network returned",30000,()->activity.networkAvailable());releaseBusyFixture();assertOneTerminal();
    android.util.Log.i("LoopChatQA","DOZE_EXIT_NO_REPLAY_PASS");
   }finally{shell("dumpsys deviceidle unforce");shell("dumpsys battery reset");shell("input keyevent 224");shell("wm dismiss-keyguard");ui(()->activity.stop("QA ended"));}
  }
 }
 @Test public void testNetworkLossAndReturnWhileMonitoring()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   try{
    loadEnduranceFixture("qa-offline",true);startEnduranceFixture();
    shell("svc wifi disable");shell("svc data disable");
    waitFor("Android network unavailable",30000,()->!activity.networkAvailable());
    waitFor("Offline gate entered",20000,()->activity.connectivity.offline()&&activity.active());
    releaseBusyFixture();SystemClock.sleep(12000);
    assertTrue("No attempts while offline",onUi(()->activity.core.state.optInt("count")==0&&activity.active()));
    assertEquals("No click while offline","0",eval("window.qaSends"));
    shell("svc wifi enable");shell("svc data enable");
    waitFor("Network restored",45000,()->activity.networkAvailable());assertOneTerminal();
    android.util.Log.i("LoopChatQA","NETWORK_RESTORE_NO_REPLAY_PASS");
   }finally{shell("svc wifi enable");shell("svc data enable");ui(()->activity.stop("QA ended"));}
  }
 }
 @Test public void testAndroidTrimMemoryDuringActiveLoop()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   try{
    loadEnduranceFixture("qa-memory",true);startEnduranceFixture();
    shell("am send-trim-memory gr.loopchat.app RUNNING_LOW");
    waitFor("Android delivered trim-memory callback",15000,()->activity.memoryGate.waiting());
    assertTrue("Loop active and polling slowed",onUi(()->activity.active()&&activity.driverInterval()>=15000L));
    assertEquals("No click under busy fixture","0",eval("window.qaSends"));
    releaseBusyFixture();assertOneTerminal();
    android.util.Log.i("LoopChatQA","TRIM_MEMORY_NO_REPLAY_PASS");
   }finally{ui(()->activity.stop("QA ended"));}
  }
 }
 @Test public void testRendererTerminationPausesUncertainSession()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   try{
    loadEnduranceFixture("qa-renderer",true);startEnduranceFixture();
    android.webkit.WebView old=activity.web;
    // Keep the replacement offline: this is a real renderer termination, not a real ChatGPT request.
    shell("svc wifi disable");shell("svc data disable");
    waitFor("Network unavailable",30000,()->!activity.networkAvailable());
    assertTrue("No click before renderer termination",onUi(()->activity.core.state.optInt("count")==0));
    ui(()->{android.webkit.WebViewRenderProcess process=old.getWebViewRenderProcess();assertNotNull("Multiprocess renderer",process);assertTrue("Renderer terminated",process.terminate());});
    waitFor("New WebView instance created",30000,()->activity.web!=null&&activity.web!=old);
    assertTrue("Paused or guarded recovery only",onUi(()->!activity.active()||activity.core.state.optBoolean("recoveryGuard")));
    assertTrue("No recorded attempt after loss",onUi(()->activity.core.state.optInt("count")==0));
    ui(()->{activity.stop("QA ended");activity.web.stopLoading();});
    android.util.Log.i("LoopChatQA","RENDERER_LOSS_NO_REPLAY_PASS");
   }finally{ui(()->activity.stop("QA ended"));shell("svc wifi enable");shell("svc data enable");}
  }
 }
 @Test public void testLockedSameRouteRecoveryDoesNotReplayOldReply()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->activity=a);
   PowerManager pm=activity.getSystemService(PowerManager.class);
   final String url="https://chatgpt.com/c/loopchat-night-fixture";
   final String page="<html><body>"
    +"<article data-chatgpt-assistant-response><div data-response-body><p data-chatgpt-selection-message-id='night-first'>TB_CONTINUE</p></div><div><button>A</button><button>B</button><button>C</button></div></article>"
    +"<form><textarea id='prompt-textarea' name='prompt'></textarea><button type='button' data-testid='send-button' onclick='sent()'>Send</button></form>"
    +"<script>window.qaSends=Number(sessionStorage.getItem('nightSends')||0);function sent(){window.qaSends++;sessionStorage.setItem('nightSends',String(window.qaSends));document.getElementById('prompt-textarea').value='';const p=document.querySelector('[data-chatgpt-selection-message-id]');p.setAttribute('data-chatgpt-selection-message-id','night-busy');p.innerText='working';const stop=document.createElement('button');stop.setAttribute('data-testid','stop-button');stop.innerText='Stop';document.body.appendChild(stop);}</script></body></html>";
   try{
    ui(()->{activity.stop("Fixture");activity.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE).edit().clear().commit();activity.web.stopLoading();
     android.webkit.WebViewClient production=activity.web.getWebViewClient();
     activity.web.setWebViewClient(new android.webkit.WebViewClient(){
      @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v,android.webkit.WebResourceRequest r){
       byte[] bytes=(r.isForMainFrame()&&url.equals(r.getUrl().toString())?page:"").getBytes(java.nio.charset.StandardCharsets.UTF_8);
       return new android.webkit.WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream(bytes));
      }
      @Override public void onPageStarted(android.webkit.WebView v,String u,android.graphics.Bitmap icon){production.onPageStarted(v,u,icon);}
      @Override public void onPageFinished(android.webkit.WebView v,String u){production.onPageFinished(v,u);}
      @Override public void onReceivedError(android.webkit.WebView v,android.webkit.WebResourceRequest r,android.webkit.WebResourceError e){production.onReceivedError(v,r,e);}
     });
     activity.web.getSettings().setBlockNetworkLoads(false);activity.web.loadUrl(url);
    });
    long until=SystemClock.elapsedRealtime()+30000;
    boolean ready=false;
    while(SystemClock.elapsedRealtime()<until){
     if("true".equals(eval("document.readyState==='complete' && typeof window.qaSends==='number' && location.pathname==='/c/loopchat-night-fixture'"))&&onUi(()->url.equals(activity.web.getUrl()))){ready=true;break;}
     SystemClock.sleep(500);
    }
    assertTrue("Fixture ready",ready);
    eval("sessionStorage.removeItem('nightSends');window.qaSends=0");
    ui(()->{activity.background.setChecked(true);activity.autoRecover.setChecked(true);activity.strict.setChecked(true);activity.begin();});
    until=SystemClock.elapsedRealtime()+5000;
    while(SystemClock.elapsedRealtime()<until&&!onUi(()->activity.backgroundAllowed()))SystemClock.sleep(100);
    assertTrue("Service active",onUi(()->activity.backgroundAllowed()));
    shell("input keyevent 223");
    until=SystemClock.elapsedRealtime()+5000;
    while(SystemClock.elapsedRealtime()<until&&pm.isInteractive())SystemClock.sleep(100);
    assertFalse("Screen locked",pm.isInteractive());
    until=SystemClock.elapsedRealtime()+60000;
    while(SystemClock.elapsedRealtime()<until&&!onUi(()->activity.core.state.optInt("confirmed")==1&&activity.safeNightRecovery(activity.exactSessionUrl(activity.web.getUrl()))))SystemClock.sleep(250);
    assertTrue("Actual first receipt and read-only recovery eligible",onUi(()->activity.core.state.optInt("confirmed")==1&&activity.safeNightRecovery(activity.exactSessionUrl(activity.web.getUrl()))));
    // Exercise the real reload integration without waiting 15 minutes. Budget timing is separately tested.
    ui(()->{assertTrue(activity.prepareRecovery("QA_NIGHT_RELOAD"));activity.web.reload();});
    until=SystemClock.elapsedRealtime()+40000;
    while(SystemClock.elapsedRealtime()<until&&!onUi(()->activity.active()&&!activity.recoveryLoading&&activity.core.state.optBoolean("recoveryGuard")))SystemClock.sleep(250);
    assertTrue("Recovery guard preserved after reload",onUi(()->activity.active()&&!activity.recoveryLoading&&activity.core.state.optBoolean("recoveryGuard")));
    SystemClock.sleep(12000);
    assertFalse("Screen remains locked",pm.isInteractive());
    assertTrue("Old answer did not authorize another click",onUi(()->activity.active()&&activity.core.state.optInt("count")==1));
    assertEquals("Only initial click persisted","1",eval("window.qaSends"));
    eval("(()=>{const p=document.querySelector('[data-chatgpt-selection-message-id]');p.setAttribute('data-chatgpt-selection-message-id','night-final');p.innerText='TB_COMPLETE';return true;})()");
    until=SystemClock.elapsedRealtime()+40000;
    while(SystemClock.elapsedRealtime()<until&&onUi(()->activity.active()))SystemClock.sleep(250);
    assertFalse("Terminal response stopped while locked",onUi(()->activity.active()));
    assertFalse("Screen still off",pm.isInteractive());
    assertTrue("One confirmed attempt",onUi(()->activity.core.state.optInt("confirmed")==1&&activity.core.state.optInt("count")==1));
    assertTrue("Terminal marker observed",onUi(()->activity.status.getText().toString().contains("TB_COMPLETE")));
    shell("input keyevent 224");shell("wm dismiss-keyguard");SystemClock.sleep(1000);
    assertEquals("No replay after reload","1",eval("window.qaSends"));
   }finally{shell("input keyevent 224");shell("wm dismiss-keyguard");ui(()->{activity.stop("QA ended");activity.autoRecover.setChecked(false);});}
  }
 }
}
