package gr.loopchat.app;

import org.json.JSONObject;

/** Single-session mutable data. No Activity, View, Context or scheduling dependency.
 * Ownership remains with the Activity during the staged migration.
 * The existing journal format and the JS state object are unchanged.
 */
final class LoopCoreSession {
 JSONObject state=new JSONObject();
 String sessionRoute="",sessionId="",sessionProject="",sessionCommand="",receiptCommand="",journalSignature="",commandDigest="";
 boolean journalFault=false;
 CoreSettings settings;
 final CoreHandoffState handoff=new CoreHandoffState();
 int inspectSerial;
 final RuntimeState runtime=new RuntimeState();
 final ViewHealth viewHealth=new ViewHealth();
 final MemoryGate memoryGate=new MemoryGate();
 final NightRecovery nightRecovery=new NightRecovery();
 final ConnectivityGate connectivity=new ConnectivityGate();
 final DriverPulse pulse=new DriverPulse();
}
