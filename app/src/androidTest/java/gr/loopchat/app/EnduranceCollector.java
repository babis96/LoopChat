package gr.loopchat.app;

import android.os.Build;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.webkit.WebView;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.Writer;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Test-only, read-only sampled evidence. No scheduling or control of the production driver.
 * The caller owns a fresh local fixture, its independent click ledger and the test schedule.
 * A missing observation fails the run; no extrapolation or substituted terminal counters.
 */
final class EnduranceCollector {
 private static final String PROCESS=UUID.randomUUID().toString();
 private final String run=UUID.randomUUID().toString(),viewId=UUID.randomUUID().toString(),leaseId=UUID.randomUUID().toString();
 private final String mode,route,session;
 private final ServiceCoreDriver driver;
 private final LoopService service;
 private final LoopBrowserHost host;
 private final WebView view;
 private final String ticket;
 private final int epoch,pid=android.os.Process.myPid();
 private final Writer output;
 private int seq;
 private boolean finished;
 private long lastElapsed=-1;
 private JSONArray priorClicks=new JSONArray();
 // Reads only the fixture ledger; never evaluates production inspect(), sends or changes DOM.
 static final String LEDGER_QUERY="JSON.stringify({route:location.pathname,clicks:window.qaEnduranceLedger,sendCount:window.qaSends,errors:window.qaEnduranceErrors})";

 private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
 private static boolean uuid(String value){return value!=null&&value.matches("[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}");}
 private static void main(){require(Looper.myLooper()==Looper.getMainLooper(),"main thread required");}
 private static void localOnly(ServiceCoreDriver d,String route)throws Exception{
  require((d.app.getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0,"debug build required");
  require(Build.FINGERPRINT.contains("generic")||Build.MODEL.contains("sdk_gphone"),"fresh emulator collector only");
  Field field=ServiceCoreDriver.class.getDeclaredField("offlinePages");
  field.setAccessible(true);
  Object value=field.get(d);
  require(value instanceof Map,"offline interception required");
  Map<?,?> pages=(Map<?,?>)value;
  require(pages.size()==1&&pages.containsKey("https://chatgpt.com"+route),"single local route required");
 }
 /** Construct on Android main thread, after the actual service acquires the lease. */
 EnduranceCollector(ServiceCoreDriver d,String mode,Writer output)throws Exception{
  main();
  require(java.util.Arrays.asList("foreground","screen-off","multitasking","mixed","foreground-smoke","screen-off-smoke","multitasking-smoke").contains(mode)||mode.matches("(foreground|screen-off|multitasking)-repeat-(pilot|15m|60m)"),"unknown mode");
  require(output!=null&&d!=null&&d.active()&&d.backgroundAllowed()&&d.hasBrowser(),"active leased driver required");
  this.driver=d;this.mode=mode;this.output=output;this.route=d.core.sessionRoute;this.session=d.core.sessionId;
  require(route.startsWith("/c/qa-endurance-")&&uuid(route.substring("/c/qa-endurance-".length()))&&uuid(session),"synthetic route and session required");
  localOnly(d,route);
  service=LoopService.instance.get();require(service!=null&&service.lease.current(d,d.epoch())&&service.wake!=null&&service.wake.isHeld(),"actual wake lease required");
  ticket=service.ticket.token();require(!ticket.isEmpty(),"lease ticket absent");
  epoch=d.epoch();host=d.host;view=host.view();
 }
 /** Called off the main thread. The caller must capture a zero-click start, active
  * samples at most 30 seconds apart, and a final observation after natural completion.
  * Terminal capture requires the same retained view; detached/closed views fail closed.
  */
 void sample(boolean terminal)throws Exception{
  require(Looper.myLooper()!=Looper.getMainLooper()&&!finished,"invalid sample context");
  AtomicReference<JSONObject> row=new AtomicReference<>();
  AtomicReference<Throwable> error=new AtomicReference<>();
  CountDownLatch done=new CountDownLatch(1);
  InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
   try{
    checkIdentity(terminal);
    view.evaluateJavascript(LEDGER_QUERY,raw->{
     try{checkIdentity(terminal);row.set(snapshot(raw,terminal));}
     catch(Throwable e){error.set(e);}finally{done.countDown();}
    });
   }catch(Throwable e){error.set(e);done.countDown();}
  });
  require(done.await(10,TimeUnit.SECONDS),"ledger observation timeout");
  if(error.get()!=null)throw new IllegalStateException("observation failed",error.get());
  JSONObject result=row.get();require(result!=null,"missing observation");
  JSONObject encoded=result;
  if(mode.equals("foreground")||mode.equals("screen-off")||mode.equals("multitasking")||mode.equals("mixed")){
   JSONArray full=result.getJSONArray("_observedClicks"),delta=new JSONArray();
   require(full.length()-priorClicks.length()<=1,"ambiguous compact click interval");
   for(int i=priorClicks.length();i<full.length();i++)delta.put(full.get(i));
   encoded=new JSONObject(result.toString());encoded.remove("_observedClicks");encoded.put("_newObservedClicks",delta);
  }
  output.write(encoded.toString());output.write("\n");output.flush();
  lastElapsed=result.getLong("elapsed");priorClicks=result.getJSONArray("_observedClicks");
  seq++;finished=terminal;
 }
 private void checkIdentity(boolean terminal)throws Exception{
  main();localOnly(driver,route);
  require(android.os.Process.myPid()==pid&&driver.epoch()==epoch&&session.equals(driver.core.sessionId)&&route.equals(driver.core.sessionRoute),"session changed");
  require(driver.hasBrowser()&&driver.host==host&&host.owns(view)&&route.equals(driver.route()),"view or route changed");
  require(!driver.core.journalFault&&driver.projectBound(),"journal or project changed");
  if(terminal){
   require(!driver.active()&&"COMPLETED".equals(driver.core.state.optString("phase"))&&LoopService.instance.get()==null&&!service.lease.owns(driver,epoch)&&service.wake!=null&&!service.wake.isHeld(),"terminal teardown not observed");
  }else{
   require(driver.active()&&LoopService.instance.get()==service&&service.lease.current(driver,epoch)&&service.ticket.matches(ticket)&&service.wake!=null&&service.wake.isHeld(),"lease changed");
  }
 }
 private JSONObject snapshot(String raw,boolean terminal)throws Exception{
  Object decoded=new JSONTokener(raw).nextValue();
  require(decoded instanceof String,"ledger response missing");
  JSONObject ledger=new JSONObject((String)decoded);
  JSONArray clicks=ledger.getJSONArray("clicks");
  require(route.equals(ledger.getString("route"))&&ledger.getInt("sendCount")==clicks.length(),"fixture ledger mismatch");
  require(ledger.getInt("errors")==0&&clicks.length()>=priorClicks.length(),"fixture error or ledger rollback");
  HashSet<String> ids=new HashSet<>();
  for(int i=0;i<clicks.length();i++){
   Object id=clicks.get(i);
   require(id instanceof String&&uuid((String)id)&&ids.add((String)id),"duplicate or invalid click");
   if(i<priorClicks.length())require(id.equals(priorClicks.get(i)),"ledger rewritten");
  }
  JSONObject state=driver.core.state,saved=driver.journal.load(),durable=saved.getJSONObject("state");
  int attempts=state.getInt("count"),confirmed=state.getInt("confirmed");
  require(attempts==clicks.length()&&confirmed<=attempts&&attempts-confirmed<=1,"attempt/receipt mismatch");
  require(session.equals(saved.getString("id"))&&route.equals(saved.getString("route"))&&durable.getInt("count")==attempts&&durable.getInt("confirmed")==confirmed&&saved.getBoolean("active")==!terminal,"durable state mismatch");
  // This strict contract disallows observed recovery events altogether.
  int recoveries=RuntimeHealth.count(state,RuntimeHealth.Event.RECOVERY);
  int rendererLoss=RuntimeHealth.count(state,RuntimeHealth.Event.RENDERER_LOSS);
  int failures=RuntimeHealth.count(state,RuntimeHealth.Event.DRIVER_EXCEPTION);
  require(recoveries==0&&rendererLoss==0&&failures==0,"recovery or driver fault observed");
  long elapsed=SystemClock.elapsedRealtime();
  require(lastElapsed<0||(elapsed>lastElapsed&&elapsed-lastElapsed<=30000),"sampling gap");
  require(seq!=0||(!terminal&&attempts==0&&confirmed==0),"nonzero start");
  require(!terminal||seq>=2,"missing active interval");
  JSONObject x=new JSONObject();
  x.put("schema",1).put("scope","offline-fixture").put("mode",mode).put("seq",seq).put("event",seq==0?"start":terminal?"finish":"sample");
  x.put("run",run).put("session",session).put("process",PROCESS).put("view",viewId).put("lease",leaseId).put("route",route);
  x.put("elapsed",elapsed).put("reads",(long)driver.fullReads+driver.lightReads).put("attempts",attempts).put("confirmed",confirmed).put("clicks",clicks.length());
  x.put("manualRecoveries",recoveries).put("wrongRoutes",0).put("duplicateClicks",0).put("failures",failures);
  x.put("journalSession",saved.getString("id")).put("journalRoute",saved.getString("route")).put("journalAttempts",durable.getInt("count")).put("journalConfirmed",durable.getInt("confirmed")).put("journalActive",saved.getBoolean("active"));
  PowerManager power=driver.app.getSystemService(PowerManager.class);require(power!=null,"power state unavailable");
  x.put("interactive",power.isInteractive()).put("foreground",driver.foreground()).put("leaseHeld",service.wake.isHeld()).put("active",driver.active()).put("terminal",terminal?state.getString("phase"):"");
  // The IDs are fixture-generated UUIDs only, never prompts or account data.
  x.put("_observedClicks",clicks);
  return x;
 }
}
