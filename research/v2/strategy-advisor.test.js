'use strict';
function tests(advise){
 const base={failure:"QA_FAILED",remaining:3,unresolved:false,stopped:false,available:["READ_ONLY","LOCAL_ANALYSIS","DOCUMENTATION","ALTERNATIVE_IMPLEMENTATION","CONTROLLED_TEST"],tried:[]};
 const eq=(x,y)=>{if(x!==y)throw Error(`${x} != ${y}`)};
 let n=0;const test=(delta,action,mode=null)=>{const a=advise({...base,...delta});eq(a.action,action);eq(a.mode,mode);eq(a.trust,"ADVISORY_ONLY");n++};
 test({},"PROPOSE_ALTERNATIVE","CONTROLLED_TEST");
 test({tried:["CONTROLLED_TEST"]},"PROPOSE_ALTERNATIVE","LOCAL_ANALYSIS");
 test({failure:"CAPABILITY_MISSING"},"PROPOSE_ALTERNATIVE","LOCAL_ANALYSIS");
 test({failure:"EVIDENCE_MISSING"},"PROPOSE_ALTERNATIVE","READ_ONLY");
 test({failure:"STALE_APPROACH"},"PROPOSE_ALTERNATIVE","LOCAL_ANALYSIS");
 test({failure:"RESOURCE_LIMIT"},"PROPOSE_ALTERNATIVE","LOCAL_ANALYSIS");
 test({failure:"UNKNOWN_EFFECT"},"RECONCILE_FIRST");
 test({unresolved:true},"RECONCILE_FIRST");
 test({failure:"USAGE_LIMIT",unresolved:true},"STOP_AT_SERVICE_BOUNDARY");
 test({failure:"ACCESS_DENIED"},"STOP_AT_SERVICE_BOUNDARY");
 test({failure:"USER_APPROVAL_REQUIRED"},"WAIT_USER");
 test({remaining:0},"ATTEMPT_LIMIT");
 test({stopped:true,unresolved:true},"STOP");
 test({available:[]},"BLOCKED");
 test({tried:base.available},"BLOCKED");
 test({available:["DOCUMENTATION"],failure:"QA_FAILED"},"BLOCKED");
 let combinations=0;
 for(const failure of ["QA_FAILED","CAPABILITY_MISSING","EVIDENCE_MISSING","STALE_APPROACH","UNKNOWN_EFFECT","ACCESS_DENIED","USAGE_LIMIT","USER_APPROVAL_REQUIRED","RESOURCE_LIMIT"]){
  for(let mask=0;mask<32;mask++)for(let prior=0;prior<32;prior++)for(let flags=0;flags<8;flags++){
   const input={...base,failure,available:base.available.filter((_,i)=>mask&(1<<i)),tried:base.available.filter((_,i)=>prior&(1<<i)),unresolved:!!(flags&1),stopped:!!(flags&2),remaining:flags&4?0:3};
   const a=advise(input);
   if(a.action==="PROPOSE_ALTERNATIVE"){
    eq(input.stopped,false);eq(input.unresolved,false);eq(input.remaining>0,true);eq(input.available.includes(a.mode),true);eq(input.tried.includes(a.mode),false);eq(["UNKNOWN_EFFECT","ACCESS_DENIED","USAGE_LIMIT","USER_APPROVAL_REQUIRED"].includes(failure),false);
   }
   combinations++;
  }
 }
 return {targeted:n,combinations,failed:0};
}
console.log(tests(require('./strategy-advisor.js')));
