package gr.loopchat.app;

import java.util.function.BooleanSupplier;

/** Release defaults to the owned driver only for fully eligible sessions.
 * Debug builds preserve the explicit offline-fixture opt-in. */
final class OwnedCoreSelection {
 static boolean allows(boolean debuggable,boolean fixtureOptIn,boolean foreground,boolean backgroundOptIn,boolean resumeAuthorized,boolean batchActive,BooleanSupplier eligible,BooleanSupplier handoffAllowed,BooleanSupplier serviceAbsent){
  return (!debuggable||fixtureOptIn)&&foreground&&backgroundOptIn&&resumeAuthorized&&!batchActive&&eligible.getAsBoolean()&&handoffAllowed.getAsBoolean()&&serviceAbsent.getAsBoolean();
 }
}
