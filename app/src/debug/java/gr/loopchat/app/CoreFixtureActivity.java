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
  boolean running=true,loaded=false,reading=false;int reads,dispatches;String failure="";
  FixtureDriver(Context app){
   core.sessionId="offline-service-fixture";core.sessionRoute="/c/offline-fixture";core.sessionProject="QA fixture";
   core.runtime.move(RuntimeState.Phase.MONITOR);
   host=new LoopBrowserHost(app);WebView v=host.view();v.getSettings().setJavaScriptEnabled(true);v.getSettings().setBlockNetworkLoads(true);
   v.setWebViewClient(new WebViewClient(){@Override public void onPageFinished(WebView web,String url){if(host.owns(web))loaded=true;}});
   v.loadDataWithBaseURL("https://loopchat.invalid/c/offline-fixture","<!doctype html><html><body><p>Offline fixture</p><script>window.qaDispatches=0;window.qaIdentity='fixture-document';</script></body></html>","text/html","UTF-8",null);
  }
  public int epoch(){return 1701;}
  public boolean requested(){return running;}
  public boolean hasWork(){return running;}
  public boolean active(){return running;}
  public boolean evaluating(){return reading;}
  public boolean pulse(){return core.pulse.run(this);}
  public void tick(){
   if(!running||!loaded||reading)return;
   reading=true;
   // Exactly one local simulated dispatch; no DOM click or network call.
   boolean first=core.state.optInt("count")==0;
   if(first)CoreJournalWriter.put(core.state,"count",1);
   host.evaluate(first?"(++window.qaDispatches).toString()":"window.qaDispatches.toString()",raw->{
    reading=false;if(!running)return;
    if(!"\"1\"".equals(raw)){failure="Fixture dispatch identity changed";stop(failure);return;}
    dispatches=1;CoreJournalWriter.put(core.state,"confirmed",1);reads++;
   });
  }
  public void fault(){failure="Fixture driver exception";stop(failure);}
  public void stop(String reason){if(!running)return;running=false;reading=false;core.runtime.reset();host.close();LoopService.detach(this);}
  public void serviceStopped(int epoch){if(epoch==epoch())stop("Service stopped");}
  public void serviceOwnsTicker(){}
  public long interval(){return 250;}
  public String notification(){return "Offline QA fixture";}
 }
}
