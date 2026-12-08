package gr.loopchat.app;

/** Pure local boundary tests, not Android or delivery evidence. */
public final class RecoveryBoundaryTest {
 static int checks;
 static void check(boolean b){if(!b)throw new AssertionError("check "+(checks+1));checks++;}
 static void renderer(){
  NightRecovery n=new NightRecovery();long now=1000,total=0;
  long[] delays={1000,2000,4000,8000,16000,32000,64000,120000};
  for(int i=0;i<20;i++){
   long expected=delays[Math.min(i,7)];
   check(n.deadRendererDelay(now)==expected);
   check(n.deadRendererStreak()==Math.min(i+1,8));
   total+=expected;now+=expected+1000;
  }
  check(total==1687000);
  check(n.deadRendererDelay(now+300000)==1000);
  check(n.deadRendererDelay(now-1)==1000);
  n.reset();check(n.deadRendererStreak()==0);check(n.deadRendererDelay(0)==1000);
 }
 static void connectivity(){
  for(boolean keep:new boolean[]{false,true}){
   ConnectivityGate g=new ConnectivityGate();long now=1000;
   for(int i=0;i<20;i++){
    check(g.observe(true,now,keep)==ConnectivityGate.Result.READY);
    check(g.observe(false,now+1,keep)==ConnectivityGate.Result.WAIT);check(g.offline());
    check(g.observe(false,now+900000,keep)==ConnectivityGate.Result.WAIT);
    check(g.observe(false,now+900001,keep)==(keep?ConnectivityGate.Result.WAIT:ConnectivityGate.Result.TIMEOUT));
    check(g.observe(true,now+900002,keep)==ConnectivityGate.Result.REVALIDATE);check(!g.offline());
    check(g.observe(true,now+900003,keep)==ConnectivityGate.Result.READY);
    now+=1000000;
   }
   check(g.observe(false,now,keep)==ConnectivityGate.Result.WAIT);
   check(g.observe(false,now-1,keep)==ConnectivityGate.Result.WAIT);
   g.reset();check(!g.offline());check(g.observe(true,now,keep)==ConnectivityGate.Result.READY);
  }
 }
 static void budgets(){
  NightRecovery n=new NightRecovery();long c=NightRecovery.COOLDOWN_MS,w=NightRecovery.WINDOW_MS,s=NightRecovery.STALE_MS;
  check(!n.reload(-1,s,0));check(!n.reload(0,s-1,0));check(n.reload(0,s,0));check(!n.reload(0,s,c));
  check(!n.reload(1,s,c-1));check(n.reload(1,s,c));check(n.reload(2,s,2*c));check(!n.reload(3,s,3*c));
  check(!n.reload(3,s,w-1));check(n.reload(3,s,w));
  check(n.recreate(0));check(!n.recreate(c-1));check(n.recreate(c));check(!n.recreate(2*c));check(n.recreate(w));
  n.reset();check(!n.hungReload(1,1,180000,45000,0));check(!n.hungReload(1,2,179999,45000,0));check(!n.hungReload(1,2,180000,44999,0));check(n.hungReload(1,2,180000,45000,0));
  check(!NightRecovery.loadTimedOut(-1,Long.MAX_VALUE));check(!NightRecovery.loadTimedOut(0,119999));check(NightRecovery.loadTimedOut(0,120000));
 }
 public static void main(String[] args){renderer();connectivity();budgets();System.out.println("PASS: "+checks+" recovery backoff, connectivity and budget checks");}
}
