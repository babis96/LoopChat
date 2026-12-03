'use strict';
// Offline read-only consistency prototype; never authorizes or replays an action.
function inspectRecovery(m){
 const result=(action,reason,items=[])=>({action,reason,items,automaticReplay:false,trust:"LOCAL_STATE_ONLY"});
 const corrupt=reason=>result("QUARANTINE",reason);
 if(!m||typeof m.id!=="string"||!Number.isSafeInteger(m.revision)||m.revision<0)return corrupt("invalid identity");
 if(m.restoreReviewRequired)return result("REVIEW_ARCHIVE","imported archive is not active execution");
 if(!m.plan)return result("PLAN_REQUIRED","no active plan");
 const p=m.plan,tasks=p.tasks;
 if(!Array.isArray(tasks)||tasks.length<1||tasks.length>40||!Number.isInteger(p.spent)||!Number.isInteger(p.maxAttempts)||p.spent<0||p.spent>p.maxAttempts||p.maxAttempts>100)return corrupt("invalid plan or budget");
 const by=new Map();let total=0;
 for(const t of tasks){
  if(!t||typeof t.id!=="string"||!t.id||by.has(t.id)||!Array.isArray(t.deps)||!Number.isInteger(t.attempts)||!Number.isInteger(t.maxAttempts)||t.attempts<0||t.attempts>t.maxAttempts||t.maxAttempts<1||t.maxAttempts>5||!["PENDING","RUNNING","UNKNOWN","REVIEW","FAILED","USER_ACCEPTED"].includes(t.state))return corrupt("invalid task");
  if(t.state!=="PENDING"&&t.attempts===0)return corrupt("state lacks attempt");
  if(!Array.isArray(t.history)||t.history.filter(e=>e&&e.action==="START").length!==t.attempts)return corrupt("attempt history mismatch");
  total+=t.attempts;by.set(t.id,t);
 }
 if(total!==p.spent)return corrupt("spent attempts mismatch");
 const visiting=new Set(),done=new Set();
 function visit(id){
  if(!by.has(id)||visiting.has(id))return false;
  if(done.has(id))return true;
  visiting.add(id);const t=by.get(id);
  if(new Set(t.deps).size!==t.deps.length||!t.deps.every(visit))return false;
  visiting.delete(id);done.add(id);return true;
 }
 if(!tasks.every(t=>visit(t.id)))return corrupt("invalid dependency graph");
 const itemsFor=state=>tasks.filter(t=>t.state===state).map(t=>({task:t.id,attempt:t.attempts}));
 const running=itemsFor("RUNNING"),unknown=itemsFor("UNKNOWN"),review=itemsFor("REVIEW");
 if(p.batch){
  const b=p.batch;
  if(typeof b.id!=="string"||b.scope!=="RESPONSE_CONTENT_ONLY"||!Array.isArray(b.items)||b.items.length<2||b.items.length>5||b.items.length!==running.length||unknown.length||review.length)return corrupt("inconsistent batch");
  if(new Set(b.items.map(i=>i.task)).size!==b.items.length||!b.items.every(i=>running.some(r=>r.task===i.task&&r.attempt===i.attempt)))return corrupt("batch identity mismatch");
  return result("RESOLVE_BATCH","check whether the exact prompt was sent; import existing results or mark uncertain",running);
 }
 if(running.length>1||running.length&&(unknown.length||review.length))return corrupt("competing active attempts");
 if(unknown.length)return result("RECONCILE_FIRST","verify actual previous outcome",unknown);
 if(running.length)return result("RESOLVE_TASK","inspect existing conversation before deciding whether to send",running);
 if(review.length)return result("REVIEW_EXISTING","evaluate existing reports, not a new attempt",review);
 return result("ROUTE_WORKSPACE","no in-flight attempt");
}
module.exports=inspectRecovery;
