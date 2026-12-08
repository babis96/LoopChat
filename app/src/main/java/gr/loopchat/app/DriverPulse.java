package gr.loopchat.app;

/** Shared serial tick boundary. A fault is reported to the existing supervisor.
 * This class never schedules a second tick or retries a remote operation.
 */
final class DriverPulse {
 private boolean inFlight;
 boolean run(LoopDriverPort driver){
  if(driver==null||inFlight)return false;
  inFlight=true;
  try{try{driver.tick();}catch(RuntimeException fault){driver.fault();}return true;}
  finally{inFlight=false;}
 }
}
