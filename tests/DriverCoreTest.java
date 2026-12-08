package gr.loopchat.app;

public final class DriverCoreTest {
 static int n;
 static void check(boolean ok){n++;if(!ok)throw new AssertionError("check "+n);}
 static final class Fake implements LoopDriverPort {
  int epoch=1,ticks,faults,stops;boolean requested=true,work=true,fail=false;Runnable nested;
  final DriverPulse pulse=new DriverPulse();
  public int epoch(){return epoch;}
  public boolean requested(){return requested;}
  public boolean hasWork(){return work;}
  public boolean active(){return work;}
  public boolean evaluating(){return false;}
  public void tick(){ticks++;if(nested!=null)nested.run();if(fail)throw new IllegalStateException("fixture");}
  public boolean pulse(){return pulse.run(this);}
  public void fault(){faults++;work=false;}
  public void stop(String reason){stops++;work=false;}
  public void serviceStopped(int epoch){}
  public void serviceOwnsTicker(){}
  public long interval(){return 1000;}
  public String notification(){return "";}
 }
 public static void main(String[] args){
  Fake a=new Fake(),b=new Fake();DriverLease l=new DriverLease();
  check(!l.current(a,1));check(!l.start(null,1));check(!l.start(a,0));check(l.start(a,1));
  check(l.current(a,1));check(!l.current(b,1));check(!l.start(b,1));check(!l.transfer(b,1,2));
  check(!l.transfer(a,1,1));check(!l.transfer(a,1,2));a.epoch=2;
  check(!l.current(a,1));check(l.transfer(a,1,2));check(l.current(a,2));check(!l.current(a,1));
  a.requested=false;check(!l.current(a,2));check(l.owns(a,2));a.requested=true;
  a.work=false;check(!l.current(a,2));l.clear();check(l.epoch()==-1);check(l.owner()==null);check(l.start(b,1));
  check(!l.owns(a,2));check(l.owns(b,1));l.clear();b.requested=false;check(!l.start(b,1));b.requested=true;
  check(b.pulse());check(b.ticks==1);b.nested=()->check(!b.pulse());check(b.pulse());check(b.ticks==2);
  b.nested=null;b.fail=true;check(b.pulse());check(b.faults==1);check(b.ticks==3);check(!b.work);
  b.fail=false;check(b.pulse());check(b.ticks==4);check(!b.pulse.run(null));
  check(DriverStatus.message(false,true,true,true,true,true,true,true,1,2).startsWith("Σειρά"));
  check(DriverStatus.message(true,false,true,true,true,true,true,true,1,2).startsWith("Ανάκτηση"));
  check(DriverStatus.message(true,false,false,true,true,true,true,true,1,2).startsWith("Αναμονή"));
  check(DriverStatus.message(true,false,false,false,true,true,true,true,1,2).startsWith("Doze"));
  check(DriverStatus.message(true,false,false,false,false,true,true,true,1,2).startsWith("Χωρίς"));
  check(DriverStatus.message(true,false,false,false,false,false,true,false,1,2)==null);
  check(DriverStatus.message(true,false,false,false,false,false,false,true,1,2)==null);
  check(DriverStatus.message(true,false,false,false,false,false,false,false,1,2).endsWith("1 / 2"));
  DriverTicket ticket=new DriverTicket();check(!ticket.matches(""));ticket.renew();String first=ticket.token();check(ticket.matches(first));check(!ticket.matches(null));ticket.renew();check(!ticket.matches(first));check(ticket.matches(ticket.token()));ticket.clear();check(!ticket.matches(first));check(!ticket.matches(""));
  // Repeated same-epoch Activities must never adopt the previous owner's lease.
  for(int i=0;i<1000;i++){Fake old=new Fake(),next=new Fake();DriverLease one=new DriverLease();check(one.start(old,1));check(!one.current(next,1));old.epoch=2;check(one.transfer(old,1,2));check(!one.current(old,1));one.clear();check(one.start(next,1));check(!one.current(old,2));}
  System.out.println("PASS: "+n+" driver boundary, lease, pulse and notification checks");
 }
}
