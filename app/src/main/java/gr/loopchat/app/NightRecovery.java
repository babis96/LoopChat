package gr.loopchat.app;
import java.util.ArrayDeque;

/** Bounded, read-only recovery. All decisions use elapsed realtime. */
final class NightRecovery {
 static final long STALE_MS=15*60*1000L, HUNG_MS=180000L, WINDOW_MS=60*60*1000L, COOLDOWN_MS=5*60*1000L, LOAD_TIMEOUT_MS=120000L;
 private final ArrayDeque<Long> reloads=new ArrayDeque<>(), recreates=new ArrayDeque<>();
 private int lastReloadAttempt=-1,deadStreak=0;private long lastDeadAt=-1;
 void reset(){reloads.clear();recreates.clear();lastReloadAttempt=-1;deadStreak=0;lastDeadAt=-1;}
 /** A dead renderer cannot be kept alive by a voluntary-reload cooldown. Pace read-only recreation instead. */
 long deadRendererDelay(long now){
  if(lastDeadAt<0||now<lastDeadAt||now-lastDeadAt>=COOLDOWN_MS)deadStreak=0;
  lastDeadAt=now;deadStreak=Math.min(8,deadStreak+1);
  return Math.min(120000L,1000L<<(deadStreak-1));
 }
 int deadRendererStreak(){return deadStreak;}
 private boolean room(ArrayDeque<Long> q,long now,int cap){
  while(!q.isEmpty()&&now-q.peekFirst()>=WINDOW_MS)q.removeFirst();
  return q.size()<cap&&(q.isEmpty()||now-q.peekLast()>=COOLDOWN_MS);
 }
 static boolean safe(boolean enabled,boolean sameRoute,boolean observedNoDraft,boolean pending,int handoff,int attempts,int confirmed,int lastConfirmed){
  return enabled&&sameRoute&&observedNoDraft&&!pending&&handoff==0&&attempts>0&&attempts==confirmed&&attempts==lastConfirmed;
 }
 static boolean readOnlyUncertain(boolean enabled,boolean sameRoute,boolean observedNoDraft,int handoff,int attempts,int confirmed,boolean pendingOrWaiting,String stage){
  return enabled&&sameRoute&&observedNoDraft&&handoff==0&&attempts>0&&confirmed==attempts-1&&pendingOrWaiting&&("CLICK_OBSERVED".equals(stage)||"CLICK_REQUESTED".equals(stage));
 }
 static boolean stableIdentity(String value){return value!=null&&!value.isEmpty()&&!value.startsWith("mounted:");}
 static boolean initial(boolean enabled,boolean sameRoute,boolean observedNoDraft,int handoff,int attempts,int confirmed,boolean pendingOrWaiting,String stage,String user,String turn,String revision,boolean sawBusy){
  return enabled&&sameRoute&&observedNoDraft&&handoff==0&&attempts==0&&confirmed==0&&!pendingOrWaiting&&(stage==null||stage.isEmpty())&&(stableIdentity(user)||(sawBusy&&stableIdentity(turn)&&revision!=null&&!revision.isEmpty()));
 }
 boolean reload(int attempt,long busyAge,long now){
  if(attempt<0||attempt==lastReloadAttempt||busyAge<STALE_MS||!room(reloads,now,3))return false;
  lastReloadAttempt=attempt;reloads.addLast(now);return true;
 }
 boolean hungReload(int attempt,int retries,long age,long currentAge,long now){
  if(retries<2||age<HUNG_MS||currentAge<45000L)return false;
  return reload(attempt,STALE_MS,now);
 }
 boolean recreate(long now){
  if(!room(recreates,now,2))return false;
  recreates.addLast(now);return true;
 }
 static boolean loadTimedOut(long since,long now){return since>=0&&now-since>=LOAD_TIMEOUT_MS;}
}
