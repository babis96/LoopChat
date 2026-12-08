package gr.loopchat.app;

/** Transient handoff data belongs to the session, not the presentation.
 * Durable receipt evidence remains in the existing journal state.
 */
final class CoreHandoffState {
 int rolloverCount,rolloverReadySamples;
 long rolloverDeadline;
 String rolloverOldRoute="",rolloverText="",rolloverNewRoute="",rolloverAckUser="",rolloverAckDocument="";
 final ClassicBrowser.HandoffTarget handoffTarget=new ClassicBrowser.HandoffTarget();
 void resetEvidence(){rolloverReadySamples=0;rolloverAckUser="";rolloverAckDocument="";}
 boolean observeReceipt(String key,String document){
  if(key==null||key.isEmpty()||document==null||document.isEmpty()){resetEvidence();return false;}
  if(!rolloverAckUser.equals(key)||!rolloverAckDocument.equals(document)){resetEvidence();rolloverAckUser=key;rolloverAckDocument=document;}
  return ++rolloverReadySamples>=2;
 }
}
