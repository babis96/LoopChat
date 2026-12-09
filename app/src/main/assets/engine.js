function unsubmittedReservation(s){
 if(!s||s.queueId||s.queueInitialSubmission||s.operationStage!=="PREPARED"||s.count!==(s.confirmed||0)+1)return null;
 return {...s,count:s.confirmed||0,pending:false,waitingNew:false,operationStage:"NOT_SUBMITTED",stableSince:0,unknownSince:0,staleSince:0,staleHandoffAt:0,receiptCandidateAt:0,sentPromptDigest:"",phase:"VALIDATING"};
}
// A response stream interruption is not permission to submit or regenerate.
// With a verified receipt and explicit recovery authorization, request at most
// one existing read-only reload. Otherwise preserve the session for manual Retry.
function streamFailureDecision(s,p,now,cfg,out){
 const manual="Σφάλμα ροής απάντησης — έλεγξε τις εκτελεσμένες ενέργειες και πάτησε Retry αν χρειάζεται";
 const pause=()=>out({...s,running:false,stableSince:0},"none",manual);
 const stableId=x=>typeof x==="string"&&x.length>0&&!x.startsWith("mounted:");
 const f=s.streamFailure;
 const count=s.count;
 const initial=count===0&&(s.confirmed||0)===0&&!s.pending&&!s.waitingNew&&!s.operationStage;
 const acked=Number.isSafeInteger(count)&&count>0&&s.confirmed===count&&s.lastConfirmedAttempt===count&&!s.pending&&s.waitingNew===true&&s.operationStage==="ACK_OBSERVED"&&p.latestUserMatches===true&&Number.isInteger(p.commandMatches)&&p.commandMatches>0&&p.turn!==s.sentTurn&&!!s.sentRevision&&p.revision!==s.sentRevision;
 const clean=p.ok===true&&p.route===s.route&&!p.draft&&!p.alertUnconfirmed&&!p.conversationFull&&!s.queueId&&!s.queueInitial&&!s.queueInitialSubmission;
 if(p.streamError===true){
  if(!clean||p.error!==true||p.streamRetryReady!==true||p.busy||!p.documentReady||!p.documentStamp||!stableId(p.user)||!stableId(p.turn)||!p.revision||s.recoveryGuard||s.streamGuard||s.streamReloadAttempt===count||cfg.dynamic!==true||cfg.idleRollover!==true||cfg.timeoutRecovery!==true||(!initial&&!(acked&&p.documentStamp===s.sentDocument)))return pause();
  const next={at:now,document:p.documentStamp,user:p.user,turn:p.turn,revision:p.revision,attempt:count};
  if(!f)return out({...s,streamFailure:next,streamReadyAt:0,stableSince:0},"none","Σφάλμα ροής — επιβεβαίωση πριν από ασφαλή ανάγνωση");
  if(f.attempt!==count||f.document!==next.document||f.user!==next.user||f.turn!==next.turn||f.revision!==next.revision||now<f.at||now-f.at>120000)return pause();
  if(now-f.at<8000)return out({...s,stableSince:0},"none","Σφάλμα ροής — επιβεβαίωση πριν από ασφαλή ανάγνωση");
  return out({...s,streamGuard:true,streamReloadAttempt:count,streamReadyAt:0,stableSince:0},"recover","Σφάλμα ροής — μία ασφαλής ανανέωση χωρίς επανάληψη αποστολής");
 }
 if(!f&&!s.streamGuard)return null;
 if(!f||!clean||p.error||f.attempt!==count||now<f.at||now-f.at>120000||(s.streamGuard&&!s.recoveryGuard)||(!initial&&!acked))return pause();
 const docReady=p.documentReady===true&&!!p.documentStamp&&(s.streamGuard?p.documentStamp!==f.document:p.documentStamp===f.document);
 const terminal=p.marker==="TB_COMPLETE"||(p.marker==="TB_CONTINUE"&&typeof p.nextPrompt==="string"&&!!p.nextPrompt.trim()&&p.nextPrompt.length<=8000);
 const proof=docReady&&!p.busy&&p.complete===true&&p.editor===true&&p.user===f.user&&p.turn===f.turn&&!!p.revision&&p.revision!==f.revision&&terminal&&p.structure?.lastRole==="assistant";
 if(!proof)return out({...s,streamReadyAt:0,stableSince:0},"none","Ανάκτηση ροής — αναμονή ασφαλούς ολοκληρωμένης απάντησης");
 if(!s.streamReadyAt||s.streamReadyDocument!==p.documentStamp||s.streamReadyRevision!==p.revision)return out({...s,streamReadyAt:now,streamReadyDocument:p.documentStamp,streamReadyRevision:p.revision,stableSince:0},"none","Ανάκτηση ροής — επιβεβαίωση νέας απάντησης");
 if(now-s.streamReadyAt<8000)return out({...s,stableSince:0},"none","Ανάκτηση ροής — επιβεβαίωση νέας απάντησης");
 return out({...s,streamFailure:null,streamGuard:false,streamReadyAt:0,recoveryGuard:false,projectRendererRecovery:false,initialRecovery:false,waitingNew:false,pending:false,stableSince:0},"none","Ανάκτηση ροής — επιβεβαιώθηκε ολοκληρωμένη απάντηση χωρίς επανάληψη");
}
function decide(s,p,now,cfg){
  const out=(state,action,reason)=>{
    let phase="VALIDATING";
    if(!state.running)phase=reason==="TB_COMPLETE"?"COMPLETED":"PAUSED";
    else if(action==="rollover")phase="HANDOFF";
    else if(action==="recover")phase="RECOVERING";
    else if(action==="send")phase="SUBMITTING";
    else if(p.alertUnconfirmed||p.streamError||state.streamFailure||state.streamGuard)phase="RECOVERING";
    else if(p.busy)phase="GENERATING";
    else if(state.pending)phase="ACK_PENDING";
    else if(state.waitingNew&&p.turn===state.sentTurn)phase="WAITING_NEW";
    else if(state.stableSince)phase="READY";
    return {state:{...state,phase},action,reason};
  };
  if(!s.running)return out(s,"none","Παύση");
  if(!p.ok||!p.route||p.route!==s.route)return out({...s,running:false},"none","Παύση: αλλαγή συνομιλίας ή μη έγκυρη διεύθυνση");
  if(s.queueStartTurn&&s.count===0&&!s.queueInitial&&(p.turn!==s.queueStartTurn||p.revision!==s.queueStartRevision||p.documentStamp!==s.queueStartDocument||p.busy||!p.complete||!p.editor||p.draft||p.marker!=="TB_CONTINUE"))return out({...s,running:false},"none","Παύση: άλλαξε η αρχική απάντηση εργασίας");
  if(s.handoffAt&&(!p.conversationFull||p.busy||p.draft||p.error||p.alertUnconfirmed))s={...s,handoffAt:0};
  if(p.busy||p.draft||p.error||p.alertUnconfirmed||!p.complete||!p.documentReady||!p.documentStamp||p.marker==="TB_COMPLETE"||(p.marker==="TB_CONTINUE"&&typeof p.nextPrompt==="string"&&p.nextPrompt.trim()&&p.nextPrompt.length<=8000&&(p.editor||p.conversationFull)))s={...s,idleAt:0,handoffMode:""};
  if(s.fullHandoffReview&&!p.conversationFull)s={...s,fullHandoffReview:false};
  if(p.error&&p.streamError!==true)return out({...s,running:false},"none","Παύση: επιβεβαιωμένο σφάλμα ιστοσελίδας");
  if(p.hidden&&cfg.allowHidden!==true)return out({...s,running:false},"none","Παύση: μη επιτρεπόμενη λειτουργία στο παρασκήνιο");
  const stream=streamFailureDecision(s,p,now,cfg,out);if(stream)return stream;
  if(p.error)return out({...s,running:false},"none","Παύση: επιβεβαιωμένο σφάλμα ιστοσελίδας");
  if(p.alertUnconfirmed){
    const alertSince=s.alertSince||now;
    if(now-alertSince>=30000)return out({...s,running:false},"none","Παύση: επίμονη μη αναγνωρίσιμη ειδοποίηση");
    return out({...s,alertSince,stableSince:0},"none","Αναμονή εκκαθάρισης προσωρινής ειδοποίησης");
  }
  s={...s,alertSince:0};
  if(s.queueInitial&&s.count===0){
    const safe=cfg.dynamic===true&&cfg.initialAuthorized===true&&!s.recoveryGuard&&p.documentReady===true&&p.complete&&p.editor&&!p.busy&&!p.draft&&!p.conversationFull&&p.marker==="TB_COMPLETE"&&p.commandMatches===0&&p.latestUserMatches!==true&&!!p.user&&p.user===s.queueStartUser&&!!p.turn&&p.turn===s.queueStartTurn&&p.revision===s.queueStartRevision&&p.documentStamp===s.queueStartDocument;
    if(!safe)return out({...s,running:false},"none","Παύση: δεν επιβεβαιώθηκε αρχική εργασία");
    if(!s.stableSince)return out({...s,stableSince:now},"none","Επιβεβαίωση αρχικής εργασίας");
    if(now-s.stableSince<cfg.delay)return out(s,"none","Επιβεβαίωση αρχικής εργασίας");
    return out({...s,queueInitial:false,queueInitialSubmission:true,pending:true,waitingNew:false,sentAt:now,sentTurn:p.turn,sentRevision:p.revision,sentUser:p.user,sentMatches:0,sentDocument:p.documentStamp,sentDynamic:true,modernSent:!!p.structure?.modernResponses,count:1,operationStage:"PREPARED",stableSince:0},"send","Αποστολή εγκεκριμένης αρχικής εργασίας");
  }
  // A full-chat banner can replace the next assistant turn after submission.
  // Never claim an uncertain old receipt, replay it, or delete its chat.
  // HANDOFF_COMMIT acknowledges the exact user before the assistant finishes.
  // waitingNew alone is not proof of interruption when that same receipt now has
  // a complete, identified answer. Preserve the normal stable handoff/terminal path.
  const settledExactHandoff=s.sentDynamic===true&&s.waitingNew&&!s.pending&&s.count>0&&s.confirmed===s.count&&s.lastConfirmedAttempt===s.count&&s.operationStage==="ACK_OBSERVED"&&s.receiptEvidence==="exact_handoff_user"&&!!s.sentDocument&&p.documentStamp===s.sentDocument&&!!s.sentUser&&p.user===s.sentUser&&!String(p.user).startsWith("mounted:")&&p.latestUserMatches===true&&p.commandMatches===1&&p.complete===true&&!!p.turn&&!String(p.turn).startsWith("mounted:")&&p.turn!==s.sentTurn&&!!p.revision&&p.revision!==s.sentRevision&&(p.marker==="TB_COMPLETE"||(p.marker==="TB_CONTINUE"&&typeof p.nextPrompt==="string"&&!!p.nextPrompt.trim()&&p.nextPrompt.length<=8000));
  const interruptedCapacity=!settledExactHandoff&&cfg.dynamic===true&&cfg.rollover===true&&cfg.dynamicRollover===true&&cfg.idleRollover===true&&!s.queueId&&!s.recoveryGuard&&p.conversationFull&&(p.pairedCapacity===true||p.directCapacity===true)&&p.documentReady&&p.documentStamp&&!p.busy&&!p.draft&&!p.error&&!p.alertUnconfirmed&&(s.pending||s.waitingNew||!p.complete);
  if(!interruptedCapacity&&s.capacityAt)s={...s,capacityAt:0};
  if(interruptedCapacity){
    if(cfg.max>0&&s.count+(s.retiredUnconfirmed||0)>=cfg.max)return out({...s,running:false},"none","Έφτασε το όριο αποστολών");
    const same=s.capacityAt>0&&now>=s.capacityAt&&s.capacityDocument===p.documentStamp&&s.capacityTurn===(p.turn||"")&&s.capacityRevision===(p.revision||"")&&s.capacityUser===(p.user||"");
    if(!same)return out({...s,capacityAt:now,capacityDocument:p.documentStamp,capacityTurn:p.turn||"",capacityRevision:p.revision||"",capacityUser:p.user||""},"none","Όριο μήκους — επιβεβαίωση διακοπής");
    if(now-s.capacityAt<8000)return out(s,"none","Όριο μήκους — επιβεβαίωση διακοπής");
    return out({...s,handoffMode:"capacity-reconcile",handoffDocument:p.documentStamp,handoffTurn:p.turn||"",handoffRevision:p.revision||"",handoffUser:p.user||"",stableSince:0},"rollover","Όριο μήκους χωρίς νέα απάντηση — ασφαλής συνέχεια σε νέο chat");
  }
  // A live new assistant identity can survive renderer recreation even if the user bubble is absent.
  const liveAnchor=!s.recoveryGuard&&s.sentDynamic===true&&(s.pending||s.waitingNew)&&s.operationStage==="CLICK_OBSERVED"&&s.count>0&&s.confirmed===s.count-1&&!!s.sentDocument&&p.documentStamp===s.sentDocument&&p.documentReady===true&&!!s.sentTurn&&!!s.sentRevision&&!!p.turn&&!String(p.turn).startsWith("mounted:")&&p.turn!==s.sentTurn&&!!p.revision&&p.revision!==s.sentRevision&&!p.user&&!p.commandMatches&&!p.draft&&!!p.structure?.modernResponses&&p.structure?.lastRole==="assistant"&&(p.busy||p.complete);
  if(liveAnchor&&!s.liveResponseTurn)s={...s,liveResponseTurn:p.turn,liveResponseDocument:p.documentStamp};
  // A recreated renderer may have died between fill and click. Never replay that attempt.
  if(s.recoveryGuard&&s.projectRendererRecovery){
    if(!p.documentReady||!p.documentStamp||p.documentStamp===s.recoveryDocument||p.busy||p.draft||p.error||p.alertUnconfirmed)return out({...s,recoveryAt:0,stableSince:0},"none","Ανάκτηση WebView — αναμονή ασφαλούς προβολής");
    const authorized=cfg.dynamic===true&&cfg.rollover===true&&cfg.dynamicRollover===true&&cfg.idleRollover===true&&!s.queueId;
    const validTurn=!!p.turn&&!String(p.turn).startsWith("mounted:")&&!!p.revision;
    const distinctAnswer=validTurn&&p.turn!==s.sentTurn&&(!s.sentRevision||p.revision!==s.sentRevision);
    const exact=p.latestUserMatches===true&&!!p.user&&!String(p.user).startsWith("mounted:")&&Number.isInteger(p.commandMatches)&&p.commandMatches>0;
    const acked=!s.pending&&s.count>0&&s.confirmed===s.count&&s.lastConfirmedAttempt===s.count;
    const newReceipt=s.count>0&&s.confirmed===s.count-1&&["CLICK_OBSERVED","CLICK_REQUESTED"].includes(s.operationStage)&&exact&&p.user!==s.sentUser&&p.commandMatches>(s.sentMatches||0);
    const initial=s.count===0&&!s.pending&&!s.waitingNew&&validTurn&&!!s.recoveryUser&&p.user===s.recoveryUser&&!String(p.user).startsWith("mounted:")&&((p.turn!==s.recoveryTurn||p.revision!==s.recoveryRevision)||s.recoverySawBusy!==true);
    const priorObserved=!!s.receiptCandidateTurn&&s.receiptCandidateTurn===p.turn&&!!s.receiptCandidateRevision&&s.receiptCandidateRevision===p.revision&&s.operationStage==="CLICK_OBSERVED"&&!p.user&&!p.commandMatches&&s.count>0&&s.confirmed===s.count-1;
    const liveObserved=!!s.liveResponseTurn&&s.liveResponseTurn===p.turn&&!!s.liveResponseDocument&&s.liveResponseDocument===s.sentDocument&&s.operationStage==="CLICK_OBSERVED"&&!p.user&&!p.commandMatches&&s.count>0&&s.confirmed===s.count-1&&!!p.structure?.modernResponses&&p.structure?.lastRole==="assistant";
    const proof=p.complete&&distinctAnswer&&(initial||(acked&&exact)||(newReceipt)||priorObserved||liveObserved);
    const same=s.recoveryAt>0&&now>=s.recoveryAt&&s.recoveryCandidateDoc===p.documentStamp&&s.recoveryCandidateTurn===(p.turn||"")&&s.recoveryCandidateRev===(p.revision||"")&&s.recoveryCandidateUser===(p.user||"")&&s.recoveryCandidateProof===proof;
    if(!same)return out({...s,recoveryAt:now,recoveryCandidateDoc:p.documentStamp,recoveryCandidateTurn:p.turn||"",recoveryCandidateRev:p.revision||"",recoveryCandidateUser:p.user||"",recoveryCandidateProof:proof},"none","Ανάκτηση WebView — επιβεβαίωση κατάστασης");
    if(proof&&now-s.recoveryAt>=8000){
     s={...s,recoveryGuard:false,projectRendererRecovery:false,initialRecovery:false,stableSince:0,pending:false,waitingNew:false};
     if(newReceipt||priorObserved||liveObserved)s={...s,confirmed:s.count,lastConfirmedAttempt:s.count,operationStage:"ACK_OBSERVED",receiptEvidence:newReceipt?"renderer_exact_user":"renderer_anchored_response"};
     return out(s,"none","Ανάκτηση WebView — επιβεβαιώθηκε νέα απάντηση");
    }
    if(p.complete&&p.marker==="TB_COMPLETE"&&!proof&&now-s.recoveryAt>=8000)return out({...s,running:false},"none","Ανάκτηση: ολοκλήρωση χωρίς ασφαλή παραλαβή — έλεγξε τη συνεδρία");
    const settled=(validTurn&&p.complete)||(p.conversationFull&&(p.pairedCapacity||p.directCapacity));
    if(authorized&&settled&&now-s.recoveryAt>=(p.conversationFull?8000:120000)){
     if(cfg.max>0&&s.count+(s.retiredUnconfirmed||0)>=cfg.max)return out({...s,running:false},"none","Έφτασε το όριο αποστολών");
     if(p.complete&&p.marker==="TB_COMPLETE"&&proof)return out({...s,running:false},"none","TB_COMPLETE");
     return out({...s,handoffMode:"recovery-reconcile",handoffDocument:p.documentStamp,handoffTurn:p.turn||"",handoffRevision:p.revision||"",handoffUser:p.user||"",stableSince:0},"rollover","Ανάκτηση WebView — συνέχιση σε νέο chat με έλεγχο εκκρεμοτήτων");
    }
    return out(s,"none","Ανάκτηση WebView — αναμονή ασφαλούς παραλαβής");
  }
  // A reloaded document may remount the previously submitted answer with a different DOM key.
  // Recovery never authorizes a send based on that old text, incomplete hydration or an uncertain receipt.
  if(s.recoveryGuard){
    if(!p.documentReady||!p.documentStamp||p.documentStamp===s.recoveryDocument)return out({...s,stableSince:0},"none","Ανάκτηση: αναμονή νέου εγγράφου");
    if(p.draft)return out({...s,running:false},"none","Παύση: κείμενο στο πεδίο μετά την ανάκτηση");
    if(s.initialRecovery){
      const sameUser=!!s.recoveryUser&&p.user===s.recoveryUser&&!String(p.user).startsWith("mounted:");
      const answerChanged=!!p.turn&&!String(p.turn).startsWith("mounted:")&&!!p.revision&&
        (p.turn!==s.recoveryTurn||p.revision!==s.recoveryRevision);
      const sameBusyAssistant=s.recoverySawBusy===true&&(!s.recoveryUser||String(s.recoveryUser).startsWith("mounted:"))&&!!s.recoveryTurn&&p.turn===s.recoveryTurn&&
        !String(p.turn).startsWith("mounted:")&&!!s.recoveryRevision&&!!p.revision&&p.revision!==s.recoveryRevision;
      if(s.count!==0||s.pending||s.waitingNew||(!sameUser&&!sameBusyAssistant)||!answerChanged||!p.complete||!p.editor||p.busy)
        return out({...s,stableSince:0},"none","Ανάκτηση πρώτης απάντησης: αναμονή ασφαλούς ολοκλήρωσης");
      if(p.conversationFull){if(cfg.dynamic===true&&cfg.rollover===true&&cfg.dynamicRollover===true&&cfg.idleRollover===true&&!s.queueId)return out({...s,recoveryGuard:false,initialRecovery:false,stableSince:0,pending:false,waitingNew:false},"none","Ανάκτηση: επιβεβαιωμένη απάντηση — έλεγχος μετάβασης");return out({...s,running:false},"none","Ανάκτηση: όριο συνομιλίας — ασφαλής παύση");}
    }else{
    // A changed assistant node alone is not delivery evidence after a page reload.
    const exactReceipt=p.latestUserMatches===true&&!!p.user&&!String(p.user).startsWith("mounted:")&&
      p.user!==s.sentUser&&Number.isInteger(p.commandMatches)&&Number.isInteger(s.sentMatches)&&p.commandMatches>s.sentMatches;
    if(s.count>0&&s.confirmed===s.count-1&&(s.lastConfirmedAttempt||0)<s.count&&
      (s.pending||s.waitingNew)&&["CLICK_OBSERVED","CLICK_REQUESTED"].includes(s.operationStage)&&exactReceipt){
      s={...s,pending:false,waitingNew:true,confirmed:s.count,lastConfirmedAttempt:s.count,operationStage:"ACK_OBSERVED",stableSince:0};
    }
    const acknowledged=!s.pending&&s.count>0&&s.confirmed===s.count&&s.lastConfirmedAttempt===s.count;
    const proven=acknowledged&&!!p.turn&&!String(p.turn).startsWith("mounted:")&&p.turn!==s.sentTurn&&
      !!s.sentRevision&&!!p.revision&&p.revision!==s.sentRevision&&p.complete&&p.editor&&!p.busy;
    if(!proven){
      const changed=s.busyRevision!==(p.revision||"");
      return out({...s,stableSince:0,busySince:p.busy?(changed||!s.busySince?now:s.busySince):0,busyRevision:p.revision||""},"none","Ανάκτηση: αναμονή ασφαλούς παραλαβής και νέας ολοκληρωμένης απάντησης");
    }
    if(p.conversationFull){if(cfg.dynamic===true&&cfg.rollover===true&&cfg.dynamicRollover===true&&cfg.idleRollover===true&&!s.queueId)return out({...s,recoveryGuard:false,initialRecovery:false,stableSince:0,pending:false,waitingNew:false},"none","Ανάκτηση: επιβεβαιωμένη απάντηση — έλεγχος μετάβασης");return out({...s,running:false},"none","Ανάκτηση: όριο συνομιλίας — ασφαλής παύση");}
    }
  }
  // Idle recovery only for a settled, positively identified response and an authorized linked project.
  const idleFallback=()=>{
    const validPrompt=p.marker==="TB_CONTINUE"&&typeof p.nextPrompt==="string"&&!!p.nextPrompt.trim()&&p.nextPrompt.length<=8000;
    if(cfg.idleRollover!==true||cfg.dynamic!==true||cfg.rollover!==true||cfg.dynamicRollover!==true||s.queueId||s.recoveryGuard||s.pending||p.busy||p.draft||p.error||p.alertUnconfirmed||!p.complete||!p.documentReady||!p.documentStamp||!p.turn||!p.revision||String(p.turn).startsWith("mounted:")||p.marker==="TB_COMPLETE"||(validPrompt&&(p.editor||p.conversationFull))||s.count!==(s.confirmed||0)||(s.count>0&&s.lastConfirmedAttempt!==s.count)||(s.waitingNew&&(p.turn===s.sentTurn||p.revision===s.sentRevision)))return null;
    if(cfg.max>0&&s.count+(s.retiredUnconfirmed||0)>=cfg.max)return out({...s,running:false},"none","Έφτασε το όριο αποστολών");
    const same=s.idleAt>0&&now>=s.idleAt&&s.idleTurn===p.turn&&s.idleRevision===p.revision&&s.idleDocument===p.documentStamp;
    if(!same)return out({...s,idleAt:now,idleTurn:p.turn,idleRevision:p.revision,idleDocument:p.documentStamp},"none","Αδράνεια — αναμονή ασφαλούς συνέχειας");
    if(now-s.idleAt<120000)return out(s,"none","Αδράνεια — αναμονή ασφαλούς συνέχειας");
    return out({...s,handoffMode:"idle",handoffTurn:p.turn,handoffRevision:p.revision,handoffDocument:p.documentStamp,pending:false,waitingNew:false,stableSince:0},"rollover","Αδράνεια 2 λεπτών — συνέχεια σε νέο chat");
  };
  // A full-chat notice alone never authorizes a dynamic continuation.
  const fullDynamic=()=>{
    if(!p.complete||!p.turn||!p.revision||!p.documentReady)return out({...s,running:false},"none","Όριο συνομιλίας — έλεγξε και πάτησε Συνέχεια σε νέο chat");
    if(p.marker==="TB_COMPLETE")return out({...s,running:false},"none","TB_COMPLETE");
    const idle=idleFallback();if(idle)return idle;

    if(!cfg.rollover||!cfg.dynamicRollover||s.queueId||s.recoveryGuard||s.pending||p.draft||s.count!==(s.confirmed||0)||(s.count>0&&s.lastConfirmedAttempt!==s.count)||!p.documentStamp||String(p.turn).startsWith("mounted:")||p.marker!=="TB_CONTINUE"||typeof p.nextPrompt!=="string"||!p.nextPrompt.trim()||p.nextPrompt.length>8000)
      return out({...s,running:false},"none","Όριο συνομιλίας — πάτησε Συνέχεια σε νέο chat");
    if(cfg.max>0&&s.count+(s.retiredUnconfirmed||0)>=cfg.max)return out({...s,running:false},"none","Έφτασε το όριο αποστολών");
    if(s.handoffTurn!==p.turn||s.handoffRevision!==p.revision||s.handoffDocument!==p.documentStamp||!s.handoffAt||now<s.handoffAt)
      return out({...s,handoffTurn:p.turn,handoffRevision:p.revision,handoffDocument:p.documentStamp,handoffAt:now},"none","Επιβεβαίωση ασφαλούς μετάβασης σε νέο chat");
    if(now-s.handoffAt<Math.max(8000,cfg.delay||0))return out(s,"none","Επιβεβαίωση ασφαλούς μετάβασης σε νέο chat");
    return out({...s,pending:false,waitingNew:false,stableSince:0,unknownSince:0,staleSince:0},"rollover","Δυναμικός ΤΒ — συνέχεια σε νέο chat");
  };
  // Resolve outstanding dynamic receipts before trusting any terminal marker in a full chat.
  if(p.conversationFull&&!p.busy&&!(s.sentDynamic===true&&(s.pending||s.waitingNew))){
    if(cfg.dynamic===true)return fullDynamic();
    if(p.marker==="TB_COMPLETE")return out({...s,running:false},"none",p.marker);
    if(p.marker==="TB_BLOCKED")return out({...s,running:false},"none","Λείπει έγκυρη συνέχεια");
    if(cfg.rollover!==true)return out({...s,running:false},"none","Η συνομιλία έφτασε στο μέγιστο μήκος");
    if(cfg.max>0&&s.count+(s.retiredUnconfirmed||0)>=cfg.max)return out({...s,running:false},"none","Έφτασε το όριο αποστολών");
    if(p.draft&&!p.ownDraft)return out({...s,running:false},"none","Παύση: υπάρχει μη αναγνωρισμένο κείμενο στο πεδίο");
    return out({...s,pending:false,waitingNew:false,stableSince:0,unknownSince:0,staleSince:0},"rollover","Μέγιστο μήκος συνομιλίας — συνέχεια σε νέο chat");
  }
  const turnChanged=!!(p.turn&&p.turn!==s.sentTurn&&(!s.sentRevision||!p.revision||p.revision!==s.sentRevision));
  const userChanged=!!(p.user&&p.user!==s.sentUser&&!String(p.user).startsWith("mounted:"));
  const matchingCommand=Number.isInteger(p.commandMatches)&&Number.isInteger(s.sentMatches)&&p.commandMatches>s.sentMatches;
  // A modern WebView may omit the submitted user bubble from the recognized turn tree.
  // Never resend an uncertain attempt. Accept a different, completed assistant response
  // only after an observed click in the same live document and two stable samples.
  const exactDynamic=p.latestUserMatches===true&&(userChanged||matchingCommand);
  const dynamicOutstanding=s.sentDynamic===true&&(s.pending||s.waitingNew)&&(s.lastConfirmedAttempt||0)<s.count;
  const responseProof=dynamicOutstanding&&!s.recoveryGuard&&s.operationStage==="CLICK_OBSERVED"&&
    !!s.sentDocument&&p.documentStamp===s.sentDocument&&p.documentReady===true&&
    !p.draft&&!p.busy&&p.complete&&p.editor&&!!s.sentTurn&&!!s.sentRevision&&
    !!p.turn&&!String(p.turn).startsWith("mounted:")&&p.turn!==s.sentTurn&&
    !!p.revision&&p.revision!==s.sentRevision&&(!userChanged||p.latestUserMatches===true);
  let stableResponseProof=false;
  if(dynamicOutstanding){
    if(responseProof){
      const same=s.receiptCandidateTurn===p.turn&&s.receiptCandidateRevision===p.revision&&Number.isFinite(s.receiptCandidateAt)&&s.receiptCandidateAt>0&&now>=s.receiptCandidateAt;
      if(same)stableResponseProof=now-s.receiptCandidateAt>=Math.max(8000,cfg.delay||0);
      else s={...s,receiptCandidateTurn:p.turn,receiptCandidateRevision:p.revision,receiptCandidateAt:now};
    }else s={...s,receiptCandidateTurn:"",receiptCandidateRevision:"",receiptCandidateAt:0};
  }
  const newEvidence=s.sentDynamic===true?(exactDynamic||stableResponseProof):(turnChanged||userChanged||matchingCommand);
  if((s.pending||s.waitingNew)&&!p.draft&&newEvidence&&(s.lastConfirmedAttempt||0)<s.count){
    s={...s,confirmed:(s.confirmed||0)+1,lastConfirmedAttempt:s.count,operationStage:"ACK_OBSERVED",receiptEvidence:s.sentDynamic===true?(exactDynamic?"exact_user":"same_document_response"):"legacy"};
  }
  const staleSettled=cfg.dynamic===true&&cfg.rollover===true&&cfg.dynamicRollover===true&&cfg.idleRollover===true&&!s.queueId&&!s.recoveryGuard&&s.sentDynamic===true&&(s.pending||s.waitingNew)&&["CLICK_OBSERVED","CLICK_REQUESTED","ACK_OBSERVED","ACK_REVIEWED"].includes(s.operationStage)&&p.complete&&!p.busy&&!p.draft&&!p.error&&!p.alertUnconfirmed&&p.documentReady&&!!p.documentStamp&&!!p.turn&&!String(p.turn).startsWith("mounted:")&&!!p.revision&&p.marker!=="TB_COMPLETE"&&(p.turn===s.sentTurn||!p.revision||p.revision===s.sentRevision||(s.lastConfirmedAttempt||0)<s.count);
  if(staleSettled){
    if(cfg.max>0&&s.count+(s.retiredUnconfirmed||0)>=cfg.max)return out({...s,running:false},"none","Έφτασε το όριο αποστολών");
    const same=s.staleHandoffAt>0&&now>=s.staleHandoffAt&&s.staleHandoffDoc===p.documentStamp&&s.staleHandoffTurn===p.turn&&s.staleHandoffRev===p.revision&&s.staleHandoffUser===(p.user||"");
    if(!same)s={...s,staleHandoffAt:now,staleHandoffDoc:p.documentStamp,staleHandoffTurn:p.turn,staleHandoffRev:p.revision,staleHandoffUser:p.user||""};
    else if(now-s.staleHandoffAt>=120000)return out({...s,handoffMode:"recovery-reconcile",handoffDocument:p.documentStamp,handoffTurn:p.turn,handoffRevision:p.revision,handoffUser:p.user||"",stableSince:0},"rollover","Αδράνεια μετά από αποστολή — νέο chat με έλεγχο εκκρεμοτήτων");
  }else if(s.staleHandoffAt)s={...s,staleHandoffAt:0};
  if(s.pending){
    if(!p.draft&&(p.busy||newEvidence)) s={...s,pending:false,waitingNew:true,stableSince:0};
    else if(now-s.sentAt>900000)return cfg.timeoutRecovery===true?out(s,"recover","Έλεγχος ανάκτησης αμφίβολης παραλαβής"):out({...s,running:false},"none","Δεν επιβεβαιώθηκε αποστολή. Δεν γίνεται επανάληψη.");
    else return out(s,"none","Αναμονή επιβεβαίωσης αποστολής");
  }
  if(p.draft)return out({...s,running:false},"none","Παύση: υπάρχει κείμενο στο πεδίο");
  if(p.busy){
    const changed=s.busyRevision!==(p.revision||"");
    const busySince=changed||!s.busySince?now:s.busySince;
    if(now-busySince>=900000)return out({...s,sawBusy:true,busySince,busyRevision:p.revision||"",stableSince:0,unknownSince:0},"none","Παραγωγή χωρίς ορατή αλλαγή >15 λεπτά — παρακολούθηση");
    return out({...s,sawBusy:true,busySince,busyRevision:p.revision||"",stableSince:0,unknownSince:0},"none","Παραγωγή απάντησης…");
  }
  s={...s,busySince:0};
  // A full composer may disappear. Only a fresh, acknowledged answer may authorize handoff.
  if(cfg.dynamic===true&&p.conversationFull&&(!s.waitingNew||((s.lastConfirmedAttempt||0)===s.count&&s.confirmed===s.count&&!!p.turn&&p.turn!==s.sentTurn&&!!p.revision&&p.revision!==s.sentRevision)))return fullDynamic();
  if(p.complete&&p.turn&&!p.editor){const idle=idleFallback();if(idle)return idle;}
  if(!p.complete||!p.turn||!p.editor){
    const unknownSince=s.unknownSince||now;
    if(now-unknownSince>=900000)return cfg.timeoutRecovery===true?out({...s,unknownSince},"recover","Έλεγχος ανάκτησης μη αναγνωρίσιμης προβολής"):out({...s,running:false},"none","Μη αναγνωρίσιμη κατάσταση — πάτησε Διαγνωστικά");
    return out({...s,stableSince:0,unknownSince},"none",p.complete&&!p.editor?"Αναμονή αναγνώρισης πεδίου εισαγωγής":"Αναμονή επιβεβαίωσης ολοκλήρωσης");
  }
  s={...s,unknownSince:0};
  if(s.waitingNew&&(p.turn===s.sentTurn||(cfg.dynamic===true&&!!s.sentRevision&&p.revision===s.sentRevision)||(s.count>0&&(s.lastConfirmedAttempt||0)<s.count))){
    const staleSince=s.staleSince||now;
    if(now-staleSince>=900000)return cfg.timeoutRecovery===true?out({...s,staleSince},"recover","Έλεγχος ανάκτησης παλιάς απάντησης"):out({...s,running:false},"none","Δεν αναγνωρίστηκε νέα απάντηση — πάτησε Διαγνωστικά");
    return out({...s,stableSince:0,staleSince},"none","Αναμονή νέας απάντησης");
  }
  s={...s,staleSince:0};
  if(p.turn!==s.progressTurn&&p.revision){
    const same=p.revision===s.progressRevision;
    s={...s,progressTurn:p.turn,progressRevision:p.revision,identicalReplies:same?(s.identicalReplies||1)+1:1,observedCompleted:(s.observedCompleted||0)+1};
  }
  if(p.marker==="TB_COMPLETE")return out({...s,running:false},"none",p.marker);
  const idle=idleFallback();if(idle)return idle;
  if(p.marker==="TB_BLOCKED"&&cfg.dynamic!==true)return out({...s,running:false},"none","Λείπει έγκυρη συνέχεια");
  if(cfg.dynamic===true&&p.conversationFull)return fullDynamic();
  if((cfg.strict||cfg.dynamic===true)&&p.marker!=="TB_CONTINUE")return out({...s,running:false},"none","Δεν υπάρχει τελικό σήμα TB_CONTINUE");
  if(cfg.max>0&&s.count+(s.retiredUnconfirmed||0)>=cfg.max)return out({...s,running:false},"none","Έφτασε το όριο αποστολών");
  if(cfg.dynamic===true&&(typeof p.nextPrompt!=="string"||!p.nextPrompt.trim()||p.nextPrompt.length>8000))return out({...s,running:false},"none","Δυναμικός ΤΒ: λείπει έγκυρο επόμενο prompt");
  if(s.lastKey!==p.turn||s.lastRevision!==(p.revision||"")||!s.stableSince)return out({...s,lastKey:p.turn,lastRevision:p.revision||"",stableSince:now},"none","Επιβεβαίωση σταθερής κατάστασης");
  if(now-s.stableSince<cfg.delay)return out(s,"none","Επιβεβαίωση σταθερής κατάστασης");
  return out({...s,queueInitialSubmission:false,recoveryGuard:false,initialRecovery:false,recoveryDocument:"",recoveryUser:"",recoveryTurn:"",recoveryRevision:"",recoverySawBusy:false,pending:true,waitingNew:false,sentAt:now,sentTurn:p.turn,sentRevision:p.revision||"",sentUser:p.user,sentMatches:p.commandMatches??0,sentDocument:p.documentStamp||"",receiptCandidateTurn:"",receiptCandidateRevision:"",receiptCandidateAt:0,liveResponseTurn:"",liveResponseDocument:"",sentDynamic:cfg.dynamic===true,modernSent:!!p.structure?.modernResponses,count:s.count+1,operationStage:"PREPARED",stableSince:0},"send","Αποστολή εντολής");
}
if(typeof module!=='undefined'){module.exports=decide;module.exports.unsubmittedReservation=unsubmittedReservation;}
