package gr.loopchat.app;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.webkit.WebView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ServiceOwnedCoreTest {
 private void ui(Runnable r){InstrumentationRegistry.getInstrumentation().runOnMainSync(r);}
 private void waitReads(CoreFixtureActivity.FixtureDriver d,int count)throws Exception{
  long end=SystemClock.elapsedRealtime()+30000;AtomicBoolean ready=new AtomicBoolean();
  do{
   ui(()->{assertTrue(d.failure,d.running);ready.set(d.reads>=count&&LoopService.runningFor(d,d.epoch()));});
   if(ready.get())return;SystemClock.sleep(200);
  }while(SystemClock.elapsedRealtime()<end);
  fail("Service did not continue fixture reads");
 }
 @Test public void actualSubmissionControllerRunsAfterActivityDestroyed()throws Exception{
  Context app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
  AtomicReference<CoreFixtureActivity.FixtureDriver> ref=new AtomicReference<>();AtomicReference<WebView> view=new AtomicReference<>();
  try(ActivityScenario<CoreFixtureActivity> scenario=ActivityScenario.launch(CoreFixtureActivity.class)){
   scenario.onActivity(a->{a.startFixture();a.driver.controllerMode=true;ref.set(a.driver);view.set(a.driver.host.view());});
   CoreFixtureActivity.FixtureDriver d=ref.get();
   long end=SystemClock.elapsedRealtime()+15000;AtomicBoolean ready=new AtomicBoolean();
   do{ui(()->ready.set(d.loaded&&LoopService.runningFor(d,d.epoch())));if(ready.get())break;SystemClock.sleep(100);}while(SystemClock.elapsedRealtime()<end);
   assertTrue("Service fixture ready",ready.get());
   scenario.moveToState(androidx.lifecycle.Lifecycle.State.DESTROYED);
   ui(()->{assertFalse(d.host.attached());assertEquals(0,d.dispatches);d.armed=true;});
   waitReads(d,5);
   ui(()->{assertEquals(1,d.dispatches);assertSame(view.get(),d.host.view());assertFalse(d.host.attached());assertEquals(1,d.core.state.optInt("count"));assertEquals(1,d.core.state.optInt("confirmed"));assertEquals(java.util.Arrays.asList("SUBMISSION_INTENT","DYNAMIC_FILL_VERIFIED","CLICK_INTENT","CLICK_OBSERVED"),d.events);});
   android.util.Log.i("LoopChatQA","SERVICE_OWNED_PRODUCTION_SEND_CONTROLLER_PASS");
  }finally{
   ui(()->{CoreFixtureActivity.FixtureDriver d=ref.get();if(d!=null)d.stop("QA finished");app.stopService(new Intent(app,LoopService.class));});
   long end=SystemClock.elapsedRealtime()+10000;AtomicBoolean stopped=new AtomicBoolean();
   do{ui(()->stopped.set(LoopService.instance.get()==null));if(stopped.get())break;SystemClock.sleep(100);}while(SystemClock.elapsedRealtime()<end);
   assertTrue("Fixture service stopped",stopped.get());
  }
 }
 @Test public void actualServiceKeepsOneCoreAndBrowserAcrossActivityRecreation()throws Exception{
  Context app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
  AtomicReference<CoreFixtureActivity.FixtureDriver> driver=new AtomicReference<>();
  AtomicReference<CoreFixtureActivity> original=new AtomicReference<>();
  AtomicReference<WebView> view=new AtomicReference<>();
  AtomicReference<LoopService> service=new AtomicReference<>();
  try(ActivityScenario<CoreFixtureActivity> scenario=ActivityScenario.launch(CoreFixtureActivity.class)){
   scenario.onActivity(a->{a.startFixture();original.set(a);driver.set(a.driver);view.set(a.driver.host.view());});
   CoreFixtureActivity.FixtureDriver d=driver.get();
   waitReads(d,3);
   int[] before={0};
   ui(()->{service.set(LoopService.instance.get());assertNotNull(service.get());assertSame(d,service.get().lease.owner());before[0]=d.reads;assertEquals(1,d.dispatches);});
   scenario.recreate();
   scenario.onActivity(a->{
    assertNotSame(original.get(),a);assertSame(d,a.driver);assertSame(view.get(),a.driver.host.view());
    assertSame(a.root,view.get().getParent());assertSame(service.get(),LoopService.instance.get());
    assertSame(d,service.get().lease.owner());assertEquals("/c/offline-fixture",d.core.sessionRoute);
   });
   waitReads(d,before[0]+3);
   ui(()->{assertEquals(1,d.dispatches);assertEquals(1,d.core.state.optInt("count"));assertEquals(1,d.core.state.optInt("confirmed"));assertSame(view.get(),d.host.view());assertSame(service.get(),LoopService.instance.get());});
   // Removing the actual Activity must leave the fixture running, with no view parent.
   scenario.moveToState(androidx.lifecycle.Lifecycle.State.DESTROYED);
   ui(()->{assertFalse(d.host.attached());assertTrue(d.host.applicationContextOnly());before[0]=d.reads;});
   waitReads(d,before[0]+3);
   ui(()->{assertSame(service.get(),LoopService.instance.get());assertSame(view.get(),d.host.view());assertEquals(1,d.dispatches);assertEquals("/c/offline-fixture",d.core.sessionRoute);});
   android.util.Log.i("LoopChatQA","SERVICE_OWNED_OFFLINE_CORE_PASS");
  }finally{
   ui(()->{CoreFixtureActivity.FixtureDriver d=driver.get();if(d!=null)d.stop("QA finished");app.stopService(new Intent(app,LoopService.class));});
   long end=SystemClock.elapsedRealtime()+10000;AtomicBoolean stopped=new AtomicBoolean();
   do{ui(()->stopped.set(LoopService.instance.get()==null));if(stopped.get())break;SystemClock.sleep(100);}while(SystemClock.elapsedRealtime()<end);
   assertTrue("Fixture service stopped",stopped.get());
  }
 }
}
