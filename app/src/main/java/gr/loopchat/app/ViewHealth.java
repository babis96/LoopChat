package gr.loopchat.app;

/** Observes local freshness only. A stale page is never proof of a completed remote answer. */
final class ViewHealth {
 static final long STALE_MS=300000L, INSPECTION_RETRY_MS=45000L, MAX_OBSERVATION_AGE_MS=15000L;
 private long lastInspection=-1;
 void reset(){lastInspection=-1;}
 void observed(long now){lastInspection=now;}
 long inspectionAge(long now){return lastInspection<0?-1:Math.max(0,now-lastInspection);}
 static long age(long since,long now){return since<=0?-1:Math.max(0,now-since);}
 static boolean freshObservation(long requested,long received){return requested>=0&&received>=requested&&received-requested<=MAX_OBSERVATION_AGE_MS;}
 static boolean retryReadOnly(boolean authorized,boolean inspecting,long since,long now){
  return authorized&&inspecting&&age(since,now)>=INSPECTION_RETRY_MS;
 }
 static boolean followDue(boolean foreground,boolean memoryPressure,long previous,long now){
  return !memoryPressure&&(previous<0||now<previous||now-previous>=(foreground?4000L:12000L));
 }
 static boolean useLightLane(boolean generating,boolean recoveryGuard,boolean valid,long fullAt,long now){return generating&&!recoveryGuard&&valid&&fullAt>=0&&now>=fullAt&&now-fullAt<20000L;}
 static boolean recentActivitySample(long at,long now){return at>=0&&now>=at&&now-at<=10000L;}
 static boolean driverGap(long previous,long now){return previous>=0&&now>=previous&&now-previous>=60000L;}
 static boolean leaseDue(boolean held,long previous,long now){
  return !held||previous<0||now<previous||now-previous>=600000L;
 }
 static long shiftDeadlineBase(long base,long offlineMillis,long now){
  if(base<0||offlineMillis<=0||now<base)return base;
  return base+Math.min(offlineMillis,now-base);
 }
 static boolean idleBlocksNetwork(boolean idle,boolean exempt){return idle&&!exempt;}
 static boolean delayedReadLimit(int failures,long age){return failures>=4&&age>=180000L;}
 static boolean transientLoadError(int code){return code==-2||code==-6||code==-7||code==-8;}
 static boolean transientHttpError(int code){return code==502||code==503||code==504;}
 static boolean readWatchdog(long since,long now){return age(since,now)>=45000L;}
 static boolean clickWaitExpired(long deadline,long now){return now>=deadline;}
 static boolean localTickerNeeded(boolean destroying,boolean owned,boolean service,boolean active,boolean evaluating,boolean batch){
  return !destroying&&!owned&&!service&&(active||evaluating||batch);
 }
 static boolean supervisorNeeded(boolean destroying,boolean owned,boolean active,boolean foreground,boolean launchPending){
  return !destroying&&!owned&&(active||(foreground&&launchPending));
 }
 static boolean scheduledPauseDue(long deadline,long now,boolean safeToStop){return safeToStop&&deadline>0&&now>=deadline;}
 static boolean retryInvalidRead(int failures){return failures>0&&failures<=3;}
 static boolean possiblyStale(boolean generating,long busySince,long now){
  return generating&&age(busySince,now)>=STALE_MS;
 }
 static String notice(boolean generating,long busySince,long now){
  return possiblyStale(generating,busySince,now)?"Η σελίδα δεν δείχνει αλλαγή για ≥5 λεπτά. Ίσως εκτελείται ακόμη εργασία. Ο βρόχος ελέγχει την προβολή.":"";
 }
}
