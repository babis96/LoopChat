package gr.loopchat.app;

import android.content.Context;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

/** Offline capability experiment; no ChatGPT connection, sign-in or message submission. */
@RunWith(AndroidJUnit4.class)
public final class LoopBrowserHostTest {
 private void ui(Runnable r){InstrumentationRegistry.getInstrumentation().runOnMainSync(r);}
 private void shell(String command)throws Exception{
  ParcelFileDescriptor fd=InstrumentationRegistry.getInstrumentation().getUiAutomation().executeShellCommand(command);
  try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){byte[] b=new byte[512];while(in.read(b)!=-1){}}
 }
 private JSONObject observe(LoopBrowserHost host)throws Exception{
  CountDownLatch latch=new CountDownLatch(1);AtomicReference<String> raw=new AtomicReference<>();
  ui(()->host.evaluate("JSON.stringify({nonce:window.fixtureNonce,clock:Date.now(),ticks:window.fixtureTicks,visibility:document.visibilityState,ready:document.readyState})",s->{raw.set(s);latch.countDown();}));
  assertTrue("Detached JS read timed out",latch.await(20,TimeUnit.SECONDS));
  assertNotNull(raw.get());
  JSONObject o=new JSONObject(new JSONArray("["+raw.get()+"]").getString(0));
  assertEquals("core-host-offline",o.getString("nonce"));assertEquals("complete",o.getString("ready"));
  assertTrue(o.getLong("clock")>0);assertTrue(o.getInt("ticks")>=0);assertFalse(o.getString("visibility").isEmpty());
  return o;
 }
 private void interactive(PowerManager pm,boolean expected)throws Exception{
  long end=SystemClock.elapsedRealtime()+15000;
  while(pm.isInteractive()!=expected&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(200);
  assertEquals("Screen state",expected,pm.isInteractive());
 }
 @Test public void productionBrowserSettingsAndIdempotentTeardown(){
  Context app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
  ui(()->{
   LoopBrowserHost h=new LoopBrowserHost(app);WebView v=h.view();
   try{
    BrowserConfiguration.configure(v);android.webkit.WebSettings s=v.getSettings();
    assertTrue(s.getJavaScriptEnabled());assertTrue(s.getDomStorageEnabled());assertFalse(s.getAllowFileAccess());assertFalse(s.getAllowContentAccess());
    assertEquals(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW,s.getMixedContentMode());assertFalse(s.getJavaScriptCanOpenWindowsAutomatically());assertFalse(s.supportMultipleWindows());
    assertTrue(android.webkit.CookieManager.getInstance().acceptCookie());
    assertEquals(WebView.RENDERER_PRIORITY_IMPORTANT,v.getRendererRequestedPriority());assertFalse(v.getRendererPriorityWaivedWhenNotVisible());
   }finally{h.close();}
   assertTrue(h.closed());assertFalse(h.owns(v));h.close();
   try{h.view();fail("Closed host returned view");}catch(IllegalStateException expected){}
  });
 }
 @Test public void detachedViewSurvivesAttachmentChangesAndScreenOff()throws Exception{
  Context app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
  PowerManager pm=app.getSystemService(PowerManager.class);
  boolean originallyInteractive=pm.isInteractive();
  AtomicReference<LoopBrowserHost> owner=new AtomicReference<>();
  CountDownLatch loaded=new CountDownLatch(1);
  try{
   ui(()->{
    LoopBrowserHost h=new LoopBrowserHost(app);owner.set(h);WebView v=h.view();
    v.getSettings().setJavaScriptEnabled(true);v.getSettings().setBlockNetworkLoads(true);
    v.setWebViewClient(new WebViewClient(){@Override public void onPageFinished(WebView view,String url){loaded.countDown();}});
    v.loadDataWithBaseURL("https://loopchat.invalid/fixture","<!doctype html><html><body><p>Offline fixture</p><script>window.fixtureNonce='core-host-offline';window.fixtureTicks=0;setInterval(()=>window.fixtureTicks++,1000);</script></body></html>","text/html","UTF-8",null);
   });
   assertTrue("Local page load",loaded.await(30,TimeUnit.SECONDS));
   LoopBrowserHost h=owner.get();JSONObject before=observe(h);
   ui(()->{
    WebView original=h.view();FrameLayout parent=new FrameLayout(app);
    assertTrue(h.applicationContextOnly());assertTrue(h.owns(original));assertFalse(h.closed());
    android.view.View placeholder=new android.view.View(app);parent.addView(placeholder);
    h.attach(parent,0,new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
    assertSame(original,parent.getChildAt(0));assertSame(placeholder,parent.getChildAt(1));
    assertTrue(h.attached());
    try{h.attach(new FrameLayout(app),new FrameLayout.LayoutParams(1,1));fail("Double attach");}catch(IllegalStateException expected){}
    h.detach();assertFalse(h.attached());assertTrue(h.applicationContextOnly());assertSame(original,h.view());
    FrameLayout replacement=new FrameLayout(app);h.attach(replacement,new FrameLayout.LayoutParams(1,1));
    assertSame(original,replacement.getChildAt(0));h.detach();assertSame(original,h.view());
   });
   JSONObject detached=observe(h);assertTrue(detached.getLong("clock")>=before.getLong("clock"));
   shell("input keyevent 223");interactive(pm,false);
   SystemClock.sleep(2500);JSONObject off=observe(h);assertFalse(pm.isInteractive());
   assertTrue(off.getLong("clock")>=detached.getLong("clock"));
   shell("input keyevent 224");interactive(pm,true);shell("wm dismiss-keyguard");
   shell("am start -W -a android.settings.SETTINGS");SystemClock.sleep(1500);
   JSONObject other=observe(h);
   assertTrue(other.getLong("clock")>=off.getLong("clock"));
   android.util.Log.i("LoopChatQA","DETACHED_BROWSER_HOST_PASS visibility="+before.getString("visibility")+"/"+off.getString("visibility")+"/"+other.getString("visibility")+" ticks="+before.getInt("ticks")+"/"+off.getInt("ticks")+"/"+other.getInt("ticks"));
   // Timer cadence is observed, not assumed; this is not an endurance certification.
  }finally{
   LoopBrowserHost h=owner.get();if(h!=null)ui(h::close);
   shell("input keyevent "+(originallyInteractive?224:223));
   if(originallyInteractive)shell("wm dismiss-keyguard");
  }
 }
}
