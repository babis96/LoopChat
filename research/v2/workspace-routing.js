'use strict';
// Offline V1 workspace routing reference; no chat automation.
function workspace(m){
 const p=m.plan||null;
 const c=Array.isArray(m.criteria)?m.criteria:[];
 const reviews=m.reviews||{};
 const acceptedCriteria=c.filter(x=>reviews[x.id]?.state==="USER_ACCEPTED").length;
 const acceptedTasks=p?p.tasks.filter(t=>t.state==="USER_ACCEPTED").length:0;
 const base={acceptedCriteria,totalCriteria:c.length,acceptedTasks,totalTasks:p?p.tasks.length:0,independentlyVerified:null};
 function result(action,task=""){return {...base,action,task}}
 if(m.restoreReviewRequired)return result("REVIEW_ARCHIVE");
 if(!p)return result("PLAN_REQUIRED");
 const tasks=p.tasks;
 if(!tasks.length)return result("INVALID_PLAN");
 for(const state of ["UNKNOWN","RUNNING","REVIEW"]){
  const t=tasks.find(t=>t.state===state);
  if(t)return result({UNKNOWN:"RECONCILE",RUNNING:"WAIT_RESULT",REVIEW:"REVIEW_TASK"}[state],t.id);
 }
 if(tasks.every(t=>t.state==="USER_ACCEPTED")){
  return result(c.length&&acceptedCriteria===c.length?"USER_ACCEPTED_SUMMARY":"REVIEW_CRITERIA");
 }
 if(p.spent>=p.maxAttempts)return result("ATTEMPT_LIMIT");
 const eligible=t=>t.attempts<t.maxAttempts&&t.deps.every(id=>tasks.some(d=>d.id===id&&d.state==="USER_ACCEPTED"));
 for(const state of ["PENDING","FAILED"]){
  const t=tasks.find(t=>t.state===state&&eligible(t));if(t)return result(state==="PENDING"?"READY_TASK":"REPLAN_TASK",t.id);
 }
 return result("BLOCKED");
}
module.exports=workspace;
