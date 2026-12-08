package gr.loopchat.app;
import java.util.*;

/** Pure local registry stress; no browser, network, send or deletion operation. */
public final class HandoffHistoryTest {
 static int checks;
 static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
 static void run(boolean retire){
  Map<String,List<String>> all=new LinkedHashMap<>();
  String active="/c/start";
  all.put("P",Collections.singletonList(active));
  all.put("Q",Collections.singletonList("/c/foreign"));
  int transitions=retire?1000:99;
  for(int i=1;i<=transitions;i++){
   String next="/c/next_"+i;
   List<String> before=new ArrayList<>(all.get("P"));
   check(ProjectLinks.freshHandoffTarget(all,next,active));
   check(!ProjectLinks.freshHandoffTarget(all,"/c/foreign",active));
   check(ProjectLinks.recoveryDestination(all,"P",active,next).equals(next));
   check(ProjectLinks.confirmedTransition(all,"P",active,"/c/foreign")==null);
   List<String> after=ProjectLinks.confirmedTransition(all,"P",active,next);
   check(after!=null&&after.size()==before.size()+1);
   check(all.get("P").equals(before));
   check(after.subList(0,before.size()).equals(before));
   all.put("P",after);
   check(ProjectLinks.confirmedTransition(all,"P",active,next).equals(after));
   check(ProjectLinks.active(after).equals(next));
   check(ProjectLinks.owner(all,next).equals("P"));
   check(ProjectLinks.owner(all,"/c/foreign").equals("Q"));
   check(ProjectLinks.retire(all,"P",next,next)==null);
   check(ProjectLinks.retire(all,"P","/c/foreign",next)==null);
   if(retire){
    // Simulate local registry pruning only, after independently assumed authorization.
    List<String> pruned=ProjectLinks.retire(all,"P",active,next);
    check(pruned.equals(Collections.singletonList(next)));
    check(all.get("P").equals(after));
    all.put("P",pruned);
    check(ProjectLinks.confirmedTransition(all,"P",active,next)==null);
   }
   active=next;
  }
  if(!retire){
   List<String> before=new ArrayList<>(all.get("P"));
   check(before.size()==100);
   boolean rejected=false;
   try{ProjectLinks.confirmedTransition(all,"P",active,"/c/overflow");}catch(IllegalArgumentException expected){rejected=true;}
   check(rejected);
   check(all.get("P").equals(before));
  }
 }
 public static void main(String[] args){
  run(false);run(true);
  System.out.println("PASS: "+checks+" local registry checks; 99 retained and 1000 simulated-pruning transitions");
 }
}
