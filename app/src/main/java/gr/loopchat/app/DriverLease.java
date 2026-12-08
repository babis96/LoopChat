package gr.loopchat.app;

/** A lease is bound to the exact driver object AND its current epoch.
 * All calls are serialized on the Android main thread; no remote side effects.
 */
final class DriverLease {
 private LoopDriverPort owner;
 private int epoch=-1;
 boolean start(LoopDriverPort candidate,int requested){
  if(owner!=null||!eligible(candidate,requested))return false;
  owner=candidate;epoch=requested;return true;
 }
 static boolean eligible(LoopDriverPort candidate,int requested){
  return candidate!=null&&requested>=0&&candidate.epoch()==requested&&candidate.requested()&&candidate.hasWork();
 }
 boolean current(LoopDriverPort candidate,int expected){
  return candidate!=null&&owner==candidate&&epoch==expected&&eligible(candidate,expected);
 }
 boolean owns(LoopDriverPort candidate,int expected){return candidate!=null&&owner==candidate&&epoch==expected;}
 boolean transfer(LoopDriverPort candidate,int oldEpoch,int nextEpoch){
  if(!owns(candidate,oldEpoch)||oldEpoch==nextEpoch||!eligible(candidate,nextEpoch))return false;
  epoch=nextEpoch;return true;
 }
 int epoch(){return owner==null?-1:epoch;}
 LoopDriverPort owner(){return owner;}
 void clear(){owner=null;epoch=-1;}
}
