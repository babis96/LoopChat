package gr.loopchat.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.view.ViewGroup;

/** Debug-only, entirely local fixture. No live account, prompts, or network. */
public final class CoreFixtureActivity extends Activity {
 FrameLayout root;
 FixtureDriver driver;
 @Override protected void onCreate(Bundle saved){
  super.onCreate(saved);root=new FrameLayout(this);setContentView(root);
  LoopService s=LoopService.instance.get();
  if(s!=null&&s.lease.owner() instanceof FixtureDriver){
   FixtureDriver existing=(FixtureDriver)s.lease.owner();
   if(s.lease.current(existing,existing.epoch())){driver=existing;attach();}
  }
 }
 void attach(){if(driver!=null&&!driver.host.closed()&&!driver.host.attached())driver.host.attach(root,new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));}
 void startFixture(){
  if(driver!=null||LoopService.instance.get()!=null)throw new IllegalStateException("Fixture already running");
  driver=new FixtureDriver(getApplicationContext());attach();LoopService.attach(driver);
  try{startForegroundService(new Intent(this,LoopService.class).putExtra("session",driver.epoch()));}
  catch(RuntimeException e){driver.stop("Fixture start failed");throw e;}
 }
 @Override protected void onDestroy(){
  if(driver!=null&&!driver.host.closed()&&driver.host.view().getParent()==root)driver.host.detach();
  driver=null;super.onDestroy();
 }
 static final class FixtureDriver implements LoopDriverPort {
  final LoopCoreSession core=new LoopCoreSession();
  final LoopBrowserHost host;
  boolean running=true,loaded=false,reading=false,armed=false,controllerMode=false;int reads,dispatches;String failure="";final java.util.ArrayList<String> events=new java.util.ArrayList<>();final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
  FixtureDriver(Context app){
   core.sessionId="offline-service-fixture";core.sessionRoute="/c/offline-fixture";core.sessionProject="QA fixture";
   core.runtime.move(RuntimeState.Phase.MONITOR);
   host=new LoopBrowserHost(app);WebView v=host.view();v.getSettings().setJavaScriptEnabled(true);v.getSettings().setBlockNetworkLoads(true);
   v.setWebViewClient(new WebViewClient(){@Override public void onPageFinished(WebView web,String url){if(host.owns(web))loaded=true;}});
   v.loadDataWithBaseURL("https://loopchat.invalid/c/offline-fixture","<!doctype html><html><body><p>Offline fixture</p><script>window.qaDispatches=0;window.qaIdentity='fixture-document';function fillAndSend(){return {ok:true,user:'fixture-user',turn:'fixture-turn',commandMatches:1}}function clickFilled(){window.qaDispatches++;return {ok:true}}</script></body></html>","text/html","UTF-8",null);
  }
  public int epoch(){return 1701;}
  public boolean requested(){return running;}
  public boolean hasWork(){return running;}
  public boolean active(){return running;}
  public boolean evaluating(){return reading||core.runtime.evaluating();}
  public boolean pulse(){return core.pulse.run(this);}
  public void tick(){
   if(!running||!loaded||reading||core.runtime.evaluating())return;
   if(controllerMode){
    if(!armed)return;
    if(core.state.optInt("count")==0){CoreJournalWriter.put(core.state,"count",1);sender.performSend(false,"fixture-turn","Offline fixture only");return;}
    if(!"CLICK_OBSERVED".equals(core.state.optString("operationStage")))return;
   }
   reading=true;
   // Exactly one local simulated dispatch; no DOM click or network call.
   boolean first=!controllerMode&&core.state.optInt("count")==0;
   if(first)CoreJournalWriter.put(core.state,"count",1);
   host.evaluate(first?"(++window.qaDispatches).toString()":"window.qaDispatches.toString()",raw->{
    reading=false;if(!running)return;
    if(!"\"1\"".equals(raw)){failure="Fixture dispatch identity changed";stop(failure);return;}
    dispatches=1;CoreJournalWriter.put(core.state,"confirmed",1);reads++;
   });
  }
  final CoreSendController sender=new CoreSendController(core,new CoreSendController.Port(){
   public boolean busyElsewhere(){return LoopService.busyElsewhere(FixtureDriver.this);}public boolean foreground(){return host.attached();}public boolean canRun(){return running;}public boolean active(){return running;}public boolean conversation(){return true;}public boolean evaluating(){return FixtureDriver.this.evaluating();}public boolean pendingProject(){return false;}public boolean projectRouteAllowed(){return true;}
   public boolean resourceGate(){return true;}public boolean queueBound(){return false;}public boolean networkAvailable(){return true;}public boolean rollbackUnsubmitted(String event){return false;}public boolean batchActive(){return false;}public boolean batchInitial(){return false;}public boolean dynamic(){return true;}public boolean backgroundAllowed(){return LoopService.runningFor(FixtureDriver.this,epoch());}
   public int epoch(){return FixtureDriver.this.epoch();}public long deadline(){return 0;}public Object browserIdentity(){return host;}public String route(){return core.sessionRoute;}public String initialTask(){return "";}public String activeCommand(){return "Offline fixture only";}public String dynamicCommand(String next){return next;}public ProjectPolicy manualPolicy(){return policy();}public ProjectPolicy policy(){return new ProjectPolicy(true,true,true,true);}
   public void move(RuntimeState.Phase phase){core.runtime.move(phase);}public void sending(boolean manual){}public void status(String message){}public void matches(int matches){}public void clearInitialTask(){}public void resetFollow(){}public void hideSubmittedKeyboard(){}public void stop(String reason){failure=reason;FixtureDriver.this.stop(reason);}
   public boolean persist(String event,boolean running,boolean force){events.add(event);return true;}public boolean requireJournal(String event){events.add(event);return true;}
   public void eval(String script,android.webkit.ValueCallback<String> cb){host.evaluate("(function(){"+script+"})()",cb);}public void post(Runnable work,long delay){handler.postDelayed(work,delay);}
  });
  public void fault(){failure="Fixture driver exception";stop(failure);}
  public void stop(String reason){if(!running)return;running=false;reading=false;handler.removeCallbacksAndMessages(null);core.runtime.reset();host.close();LoopService.detach(this);}
  public void serviceStopped(int epoch){if(epoch==epoch())stop("Service stopped");}
  public void serviceOwnsTicker(){}
  public long interval(){return 250;}
  public String notification(){return "Offline QA fixture";}
 }
}
