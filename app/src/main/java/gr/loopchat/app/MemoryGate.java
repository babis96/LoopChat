package gr.loopchat.app;

/** System-wide RAM pressure is advisory. Real renderer loss is handled separately. */
final class MemoryGate {
 enum Result { READY, PRESSURE, RECOVERED }
 static final long HEALTHY_MS=30000L, PRESSURE_POLL_MS=15000L;
 private long since=-1, healthySince=-1;
 boolean waiting(){return since>=0;}
 long age(long now){return waiting()?Math.max(0,now-since):0;}
 void reset(){since=-1;healthySince=-1;}
 void signal(long now){if(since<0||now<since)since=now;healthySince=-1;}
 Result observe(boolean lowMemory,long now){
  if(lowMemory)signal(now);
  if(!waiting())return Result.READY;
  if(now<since)signal(now);
  if(!lowMemory){
   if(healthySince<0||now<healthySince)healthySince=now;
   if(now-healthySince>=HEALTHY_MS){reset();return Result.RECOVERED;}
  }
  return Result.PRESSURE;
 }
 long polling(long normal){return waiting()?Math.max(normal,PRESSURE_POLL_MS):normal;}
}
