'use strict';
// Offline advisory policy. Failure labels are inputs, not independently verified facts. Never executes an action.
function advise(input){
 const need=(v,msg)=>{if(!v)throw Error(msg)};
 const types=["QA_FAILED","CAPABILITY_MISSING","EVIDENCE_MISSING","STALE_APPROACH","UNKNOWN_EFFECT","ACCESS_DENIED","USAGE_LIMIT","USER_APPROVAL_REQUIRED","RESOURCE_LIMIT"];
 const modes=["READ_ONLY","LOCAL_ANALYSIS","DOCUMENTATION","ALTERNATIVE_IMPLEMENTATION","CONTROLLED_TEST"];
 need(input&&types.includes(input.failure),"invalid failure classification");
 need(Number.isInteger(input.remaining)&&input.remaining>=0&&input.remaining<=100,"invalid remaining budget");
 need(typeof input.unresolved==="boolean"&&typeof input.stopped==="boolean","invalid flags");
 need(Array.isArray(input.available)&&input.available.every(x=>modes.includes(x)),"invalid available modes");
 need(Array.isArray(input.tried)&&input.tried.every(x=>modes.includes(x)),"invalid tried modes");
 const result=(action,mode=null)=>({action,mode,trust:"ADVISORY_ONLY"});
 if(input.stopped)return result("STOP");
 if(input.failure==="USAGE_LIMIT"||input.failure==="ACCESS_DENIED")return result("STOP_AT_SERVICE_BOUNDARY");
 if(input.unresolved||input.failure==="UNKNOWN_EFFECT")return result("RECONCILE_FIRST");
 if(input.failure==="USER_APPROVAL_REQUIRED")return result("WAIT_USER");
 if(input.remaining===0)return result("ATTEMPT_LIMIT");
 const order={
 QA_FAILED:["CONTROLLED_TEST","LOCAL_ANALYSIS","ALTERNATIVE_IMPLEMENTATION"],
 CAPABILITY_MISSING:["LOCAL_ANALYSIS","DOCUMENTATION","READ_ONLY"],
 EVIDENCE_MISSING:["READ_ONLY","CONTROLLED_TEST","LOCAL_ANALYSIS"],
 STALE_APPROACH:["LOCAL_ANALYSIS","ALTERNATIVE_IMPLEMENTATION","CONTROLLED_TEST"],
 RESOURCE_LIMIT:["LOCAL_ANALYSIS","DOCUMENTATION","READ_ONLY"]
 }[input.failure];
 const next=order.find(x=>input.available.includes(x)&&!input.tried.includes(x));
 return next?result("PROPOSE_ALTERNATIVE",next):result("BLOCKED");
}
module.exports=advise;
