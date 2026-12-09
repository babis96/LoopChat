package gr.loopchat.app;

/** Synthetic elapsed-time and resource-policy checks, not device endurance. */
public final class ScreenPerformancePolicyTest {
 static int checks;
 static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
 static final boolean[] BOOL={false,true};
 static void polling(){
  long[][] active={{1500,5000},{3000,10000},{2000,8000}};
  long[][] light={{4000,2000},{5000,5000},{6000,4000}};
  for(ResourcePolicy.Profile p:ResourcePolicy.Profile.values())for(boolean a:BOOL)for(boolean g:BOOL)for(boolean off:BOOL)for(boolean fg:BOOL){
   long base=ResourcePolicy.polling(p,a,g,off);
   check(base==(!a||off?5000:active[p.ordinal()][g?1:0]));
   long lane=ResourcePolicy.activityPolling(p,fg,base);
   check(lane==Math.min(base,light[p.ordinal()][fg?1:0]));
   for(int phase=0;phase<=3;phase++)for(int streak:new int[]{0,1,8}){
    long effective=ResourcePolicy.handoffPolling(base,phase,streak);
    check(effective==(phase==3?Math.max(base,streak==0?3000:6000):base));
   }
  }
 }
 static void freshness(){
  long base=1000000;
  for(long delta:new long[]{-1,0,1,3999,4000,9999,10000,10001,11999,12000,14999,15000,15001,19999,20000,20001,44999,45000,59999,60000,599999,600000}){
   long now=base+delta;
   check(ViewHealth.freshObservation(base,now)==(delta>=0&&delta<=15000));
   check(ViewHealth.recentActivitySample(base,now)==(delta>=0&&delta<=10000));
   check(ViewHealth.driverGap(base,now)==(delta>=60000));
   for(boolean safe:BOOL){check(ViewHealth.scheduledPauseDue(base,now,safe)==(safe&&delta>=0));check(!ViewHealth.scheduledPauseDue(0,now,safe));check(!ViewHealth.scheduledPauseDue(-1,now,safe));}
   for(boolean held:BOOL)check(ViewHealth.leaseDue(held,base,now)==(!held||delta<0||delta>=600000));
   for(boolean generating:BOOL)for(boolean guard:BOOL)for(boolean valid:BOOL)check(ViewHealth.useLightLane(generating,guard,valid,base,now)==(generating&&!guard&&valid&&delta>=0&&delta<20000));
   for(boolean fg:BOOL)for(boolean pressure:BOOL)check(ViewHealth.followDue(fg,pressure,base,now)==(!pressure&&(delta<0||delta>=(fg?4000:12000))));
   for(boolean auth:BOOL)for(boolean inspecting:BOOL)check(ViewHealth.retryReadOnly(auth,inspecting,base,now)==(auth&&inspecting&&delta>=45000));
  }
  for(boolean idle:BOOL)for(boolean exempt:BOOL)check(ViewHealth.idleBlocksNetwork(idle,exempt)==(idle&&!exempt));
 }
 static void resources(){
  int[] minimum={10,20,15};
  for(ResourcePolicy.Profile p:ResourcePolicy.Profile.values())for(int b:new int[]{-1,0,9,10,11,14,15,16,19,20,21,100})for(boolean charging:BOOL)for(int thermal:new int[]{0,3,4,5})for(boolean low:BOOL){
   String reason=ResourcePolicy.pauseReason(p,b,charging,thermal,low);
   boolean expected=low||thermal>=4||(!charging&&b>=0&&b<=minimum[p.ordinal()]);
   check(reason.isEmpty()!=expected);
   if(low)check(reason.startsWith("Χαμηλή διαθέσιμη μνήμη"));
   else if(thermal>=4)check(reason.startsWith("Υπερθέρμανση"));
  }
 }
 static void memory(){
  MemoryGate gate=new MemoryGate();long now=1000;
  for(int cycle=0;cycle<20;cycle++){
   check(gate.observe(false,now)==MemoryGate.Result.READY);
   check(gate.observe(true,now+1)==MemoryGate.Result.PRESSURE);check(gate.waiting());check(gate.polling(1500)==15000);check(gate.polling(20000)==20000);
   check(gate.observe(false,now+2)==MemoryGate.Result.PRESSURE);
   check(gate.observe(false,now+30001)==MemoryGate.Result.PRESSURE);
   check(gate.observe(true,now+30002)==MemoryGate.Result.PRESSURE);
   check(gate.observe(false,now+30003)==MemoryGate.Result.PRESSURE);
   check(gate.observe(false,now+60002)==MemoryGate.Result.PRESSURE);
   check(gate.observe(false,now+60003)==MemoryGate.Result.RECOVERED);
   check(!gate.waiting());check(gate.polling(1500)==1500);
   now+=70000;
  }
 }
 static void ticker(){
  for(boolean d:BOOL)for(boolean o:BOOL)for(boolean s:BOOL)for(boolean a:BOOL)for(boolean e:BOOL)for(boolean b:BOOL)
   check(ViewHealth.localTickerNeeded(d,o,s,a,e,b)==(!d&&!o&&!s&&(a||e||b)));
  for(boolean d:BOOL)for(boolean o:BOOL)for(boolean a:BOOL)for(boolean f:BOOL)for(boolean l:BOOL)
   check(ViewHealth.supervisorNeeded(d,o,a,f,l)==(!d&&!o&&(a||(f&&l))));
 }
 public static void main(String[] args){polling();freshness();resources();memory();ticker();System.out.println("PASS: "+checks+" screen/resource policy assertions");}
}
