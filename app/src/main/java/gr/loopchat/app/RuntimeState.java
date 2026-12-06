package gr.loopchat.app;

/** Main-thread lifecycle of the Android execution driver, not the remote service. */
final class RuntimeState {
 enum Phase {
  IDLE(false,false,0), MONITOR(true,false,0), INSPECT(true,true,0),
  AUTO_FILL(true,true,0), AUTO_CLICK(true,true,0),
  HANDOFF_INSPECT(true,true,0), HANDOFF_HOME(true,false,1), HANDOFF_HOME_INSPECT(true,true,1),
  HANDOFF_FILL(true,true,2), HANDOFF_ACK(true,false,3), HANDOFF_ACK_INSPECT(true,true,3),
  MANUAL_FILL(false,true,0), MANUAL_CLICK(false,true,0), MANUAL_ACK(false,true,0);
  final boolean active,evaluating;final int handoff;
  Phase(boolean active,boolean evaluating,int handoff){this.active=active;this.evaluating=evaluating;this.handoff=handoff;}
 }
 static boolean canRollbackReservation(boolean dynamic,boolean queue,boolean initial,String stage,int count,int confirmed){
  return dynamic&&!queue&&!initial&&"PREPARED".equals(stage)&&confirmed>=0&&count==confirmed+1;
 }
 private Phase phase=Phase.IDLE;
 Phase phase(){return phase;}
 boolean active(){return phase.active;}
 boolean evaluating(){return phase.evaluating;}
 int handoff(){return phase.handoff;}
 void reset(){phase=Phase.IDLE;}
 void move(Phase next){
  if(next==Phase.IDLE){reset();return;}
  boolean ok;
  switch(phase){
   case IDLE: ok=next==Phase.MONITOR||next==Phase.MANUAL_FILL;break;
   case MONITOR: ok=next==Phase.INSPECT||next==Phase.AUTO_FILL||next==Phase.HANDOFF_INSPECT;break;
   case INSPECT: ok=next==Phase.MONITOR;break;
   case AUTO_FILL: ok=next==Phase.AUTO_CLICK||next==Phase.MONITOR;break;
   case AUTO_CLICK: ok=next==Phase.AUTO_CLICK||next==Phase.MONITOR;break;
   case HANDOFF_INSPECT: ok=next==Phase.HANDOFF_HOME||next==Phase.MONITOR;break;
   case HANDOFF_HOME: ok=next==Phase.HANDOFF_HOME_INSPECT;break;
   case HANDOFF_HOME_INSPECT: ok=next==Phase.HANDOFF_HOME||next==Phase.HANDOFF_FILL;break;
   case HANDOFF_FILL: ok=next==Phase.HANDOFF_ACK||next==Phase.HANDOFF_HOME;break;
   case HANDOFF_ACK: ok=next==Phase.HANDOFF_ACK_INSPECT;break;
   case HANDOFF_ACK_INSPECT: ok=next==Phase.HANDOFF_ACK||next==Phase.MONITOR;break;
   case MANUAL_FILL: ok=next==Phase.MANUAL_CLICK;break;
   case MANUAL_CLICK: ok=next==Phase.MANUAL_CLICK||next==Phase.MANUAL_ACK;break;
   case MANUAL_ACK: ok=false;break;
   default: ok=false;
  }
  if(!ok)throw new IllegalStateException("Illegal runtime transition "+phase+" -> "+next);
  phase=next;
 }
}
