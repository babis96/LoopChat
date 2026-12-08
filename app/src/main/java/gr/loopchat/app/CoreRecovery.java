package gr.loopchat.app;

/** Preserve receipt anchors across actual renderer loss, including repeated loss. */
final class CoreRecovery {
 static void prepareEvidence(LoopCoreSession core,String event,boolean project,String document,String user,String turn,String revision){
  boolean repeated=core.state.optBoolean("recoveryGuard")&&core.state.optBoolean("projectRendererRecovery")&&"NIGHT_PROJECT_RENDERER_LOST".equals(event);
  CoreJournalWriter.put(core.state,"recoveryGuard",true);CoreJournalWriter.put(core.state,"projectRendererRecovery",project);
  CoreJournalWriter.put(core.state,"recoveryAt",0);
  if(!repeated||!document.isEmpty())CoreJournalWriter.put(core.state,"recoveryDocument",document);
  if(!repeated){
   CoreJournalWriter.put(core.state,"initialRecovery",core.state.optInt("count")==0);
   CoreJournalWriter.put(core.state,"recoveryUser",user);CoreJournalWriter.put(core.state,"recoveryTurn",turn);CoreJournalWriter.put(core.state,"recoveryRevision",revision);CoreJournalWriter.put(core.state,"recoverySawBusy",core.state.optBoolean("sawBusy"));
  }
  for(String key:new String[]{"stableSince","unknownSince","staleSince","busySince"})CoreJournalWriter.put(core.state,key,0);
 }
 static boolean handoffReadExpired(LoopCoreSession core,long since,long now){return ViewHealth.readWatchdog(since,now)&&(core.runtime.phase()==RuntimeState.Phase.HANDOFF_INSPECT||core.runtime.phase()==RuntimeState.Phase.HANDOFF_HOME_INSPECT||core.runtime.phase()==RuntimeState.Phase.HANDOFF_ACK_INSPECT);}
}
