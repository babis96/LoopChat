function decide(s,p,now,cfg){
  const out=(state,action,reason)=>({state,action,reason});
  if(!s.running)return out(s,"none","Παύση");
  if(!p.ok||!p.route||p.route!==s.route)return out({...s,running:false},"none","Παύση: αλλαγή συνομιλίας ή μη έγκυρη διεύθυνση");
  if(p.error)return out({...s,running:false},"none","Παύση: επιβεβαιωμένο σφάλμα ιστοσελίδας");
  if(p.hidden&&cfg.allowHidden!==true)return out({...s,running:false},"none","Παύση: μη επιτρεπόμενη λειτουργία στο παρασκήνιο");
  if(p.alertUnconfirmed){
    const alertSince=s.alertSince||now;
    if(now-alertSince>=30000)return out({...s,running:false},"none","Παύση: επίμονη μη αναγνωρίσιμη ειδοποίηση");
    return out({...s,alertSince,stableSince:0},"none","Αναμονή εκκαθάρισης προσωρινής ειδοποίησης");
  }
  s={...s,alertSince:0};
  if(p.conversationFull&&!p.busy){
    if(p.marker==="TB_COMPLETE"||p.marker==="TB_BLOCKED")return out({...s,running:false},"none",p.marker);
    if(cfg.rollover!==true)return out({...s,running:false},"none","Η συνομιλία έφτασε στο μέγιστο μήκος");
    if(cfg.max>0&&s.count>=cfg.max)return out({...s,running:false},"none","Έφτασε το όριο αποστολών");
    if(p.draft&&!p.ownDraft)return out({...s,running:false},"none","Παύση: υπάρχει μη αναγνωρισμένο κείμενο στο πεδίο");
    return out({...s,pending:false,waitingNew:false,stableSince:0,unknownSince:0,staleSince:0},"rollover","Μέγιστο μήκος συνομιλίας — συνέχεια σε νέο chat");
  }
  if(s.pending){
    if(!p.draft&&(p.busy||(p.turn&&p.turn!==s.sentTurn)||(p.user&&p.user!==s.sentUser)||(Number.isInteger(p.commandMatches)&&Number.isInteger(s.sentMatches)&&p.commandMatches>s.sentMatches))) s={...s,pending:false,waitingNew:true,stableSince:0};
    else if(now-s.sentAt>900000)return out({...s,running:false},"none","Δεν επιβεβαιώθηκε αποστολή. Δεν γίνεται επανάληψη.");
    else return out(s,"none","Αναμονή επιβεβαίωσης αποστολής");
  }
  if(p.draft)return out({...s,running:false},"none","Παύση: υπάρχει κείμενο στο πεδίο");
  if(p.busy)return out({...s,sawBusy:true,stableSince:0,unknownSince:0},"none","Παραγωγή απάντησης…");
  if(!p.complete||!p.turn||!p.editor){
    const unknownSince=s.unknownSince||now;
    if(now-unknownSince>=900000)return out({...s,running:false},"none","Μη αναγνωρίσιμη κατάσταση — πάτησε Διαγνωστικά");
    return out({...s,stableSince:0,unknownSince},"none",p.complete&&!p.editor?"Αναμονή αναγνώρισης πεδίου εισαγωγής":"Αναμονή επιβεβαίωσης ολοκλήρωσης");
  }
  s={...s,unknownSince:0};
  if(s.waitingNew&&p.turn===s.sentTurn){
    const staleSince=s.staleSince||now;
    if(now-staleSince>=900000)return out({...s,running:false},"none","Δεν αναγνωρίστηκε νέα απάντηση — πάτησε Διαγνωστικά");
    return out({...s,stableSince:0,staleSince},"none","Αναμονή νέας απάντησης");
  }
  s={...s,staleSince:0};
  if(p.marker==="TB_COMPLETE"||p.marker==="TB_BLOCKED")return out({...s,running:false},"none",p.marker);
  if(cfg.strict&&p.marker!=="TB_CONTINUE")return out({...s,running:false},"none","Δεν υπάρχει τελικό σήμα TB_CONTINUE");
  if(cfg.max>0&&s.count>=cfg.max)return out({...s,running:false},"none","Έφτασε το όριο αποστολών");
  if(s.lastKey!==p.turn||!s.stableSince)return out({...s,lastKey:p.turn,stableSince:now},"none","Επιβεβαίωση σταθερής κατάστασης");
  if(now-s.stableSince<cfg.delay)return out(s,"none","Επιβεβαίωση σταθερής κατάστασης");
  return out({...s,pending:true,waitingNew:false,sentAt:now,sentTurn:p.turn,sentUser:p.user,sentMatches:p.commandMatches??0,modernSent:!!p.structure?.modernResponses,count:s.count+1,stableSince:0},"send","Αποστολή εντολής");
}
if(typeof module!=='undefined')module.exports=decide;
