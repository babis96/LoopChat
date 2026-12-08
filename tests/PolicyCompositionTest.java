package gr.loopchat.app;
public final class PolicyCompositionTest {
 static long checks;
 static void ck(boolean ok,String msg){if(!ok)throw new AssertionError(msg);checks++;}
 static long virtualDay(){
  long totalRenewals=0;
  for(ResourcePolicy.Profile profile:ResourcePolicy.Profile.values()){
   long now=1000,start=now,renewed=now,lastFull=now;int renewals=1;MemoryGate memory=new MemoryGate();
   long end=start+86400000L;
   while(now<end){
    long elapsed=now-start;boolean fg=elapsed<28800000L;
    boolean generating=(elapsed/60000L)%2==0;
    long pressurePhase=elapsed%3600000L;boolean low=pressurePhase>=1200000L&&pressurePhase<1230000L;
    memory.observe(low,now);
    if(ViewHealth.leaseDue(true,renewed,now)){ck(now-renewed>=600000L&&now-renewed<1200000L,"renew before expiry");renewed=now;renewals++;}
    ck(now-renewed<1200000L,"lease remains within nominal expiry");
    long base=ResourcePolicy.polling(profile,true,generating,false);
    boolean light=ViewHealth.useLightLane(generating,false,true,lastFull,now);
    if(!light)lastFull=now;
    long interval=memory.polling(light?ResourcePolicy.activityPolling(profile,fg,base):base);
    ck(interval>0&&interval<=15000L,"polling bounded in modeled online healthy/pressure loop");
    ck(!light||now-lastFull<20000L,"fresh full read before light lane");
    ck(!memory.waiting()||interval>=15000L,"pressure floor");
    now+=interval+((elapsed/1000)%251); // bounded simulated scheduling jitter
   }
   ck(renewals>=140&&renewals<=145,"day lease cadence");totalRenewals+=renewals;
  }
  return totalRenewals;
 }
 static void outageComposition(){
  for(int scenario=0;scenario<256;scenario++){
   long now=1000L,base=now,onlineAge=0;
   for(int i=1;i<=20;i++){
    long online=1+((scenario*37L+i*127L)%60000L),off=1+((scenario*719L+i*3571L)%900000L);
    now+=online;onlineAge+=online;now+=off;base=ViewHealth.shiftDeadlineBase(base,off,now);
    ck(now-base==onlineAge,"offline exclusion accumulates across 20 outages");
    ck(base<=now&&base>=1000L,"valid shifted base");
   }
  }
 }
 static void pressureRollback(){
  for(int i=1;i<=100;i++){
   long base=100000L*i;MemoryGate g=new MemoryGate();g.signal(base);g.observe(false,base+1000);
   ck(g.observe(false,base+30999)==MemoryGate.Result.PRESSURE,"not yet healthy");
   long rollback=base-500;
   ck(g.observe(false,rollback)==MemoryGate.Result.PRESSURE,"clock rollback resets pressure");
   ck(g.observe(false,rollback+29999)==MemoryGate.Result.PRESSURE,"no early recovery after rollback");
   ck(g.observe(false,rollback+30000)==MemoryGate.Result.RECOVERED,"recovery after new full window");
   ck(g.polling(1500)==1500&&!g.waiting(),"pressure cleared");
  }
 }
 public static void main(String[] args){long before=checks;long leases=virtualDay();System.out.println("Virtual policy day: "+(checks-before)+" assertions; "+leases+" modeled lease acquisitions across 3 profiles");before=checks;outageComposition();System.out.println("Offline clock composition: "+(checks-before)+" assertions");before=checks;pressureRollback();System.out.println("Memory rollback: "+(checks-before)+" assertions");System.out.println("PASS: "+checks+" synthetic policy composition assertions");}
}
