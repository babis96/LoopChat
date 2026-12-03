'use strict';
function tests(c){
 const d={id:"M",revision:0,goal:"Analyze fixture data",constraints:"No costs",scope:"CONTENT_ONLY",estimatedTasks:3,interdependent:false,needsPersistentState:false,unresolved:false,stopped:false,boundary:false,requiresApproval:false};
 let passed=0;const eq=(a,b)=>{if(a!==b)throw Error(`${a} != ${b}`);passed++};const reject=f=>{let b=false;try{f()}catch{b=true}if(!b)throw Error("expected rejection");passed++};
 eq(c.recommend(d),"QUICK_CONTENT");eq(c.recommend({...d,estimatedTasks:6}),"MANAGED");eq(c.recommend({...d,interdependent:true}),"MANAGED");eq(c.recommend({...d,needsPersistentState:true}),"MANAGED");eq(c.recommend({...d,scope:"EXTERNAL_EFFECTS"}),"MANAGED");eq(c.recommend({...d,scope:"UNKNOWN"}),"MANAGED");eq(c.recommend({...d,unresolved:true}),"RECONCILE");eq(c.recommend({...d,boundary:true,unresolved:true}),"STOP");eq(c.recommend({...d,requiresApproval:true}),"WAIT_USER");eq(c.recommend({...d,stopped:true}),"STOP");
 reject(()=>c.prepare({...d,scope:"EXTERNAL_EFFECTS"}));reject(()=>c.prepare({...d,estimatedTasks:7}));
 const pack=c.prepare(d);eq(pack.maxCost,0);eq(c.prompt(pack).includes("Όχι εξωτερικές αλλαγές"),true);
 const report={version:1,mission:"M",revision:0,status:"REPORTED",summary:"Calculated fixture",artifacts:["Table"],next:""};
 eq(c.parse(pack,JSON.stringify(report)).automaticallyAccepted,false);eq(c.parse(pack,JSON.stringify(report)).trust,"UNVERIFIED_REPORT");
 reject(()=>c.parse(pack,JSON.stringify({...report,mission:"X"})));reject(()=>c.parse(pack,JSON.stringify({...report,revision:1})));reject(()=>c.parse(pack,JSON.stringify({...report,status:"COMPLETE"})));reject(()=>c.parse(pack,JSON.stringify({...report,artifacts:[]})));reject(()=>c.parse(pack,JSON.stringify({...report,status:"PARTIAL"})));reject(()=>c.parse(pack,JSON.stringify({...report,verified:true})));
 const unknown=c.parse(pack,JSON.stringify({...report,status:"UNKNOWN",next:"Inspect existing outcome"}));eq(unknown.requiresReconciliation,true);eq(unknown.automaticReplay,false);
 let combinations=0;
 for(const scope of ["CONTENT_ONLY","EXTERNAL_EFFECTS","UNKNOWN"])for(let i=0;i<64;i++){
  const input={...d,scope,unresolved:!!(i&1),stopped:!!(i&2),boundary:!!(i&4),requiresApproval:!!(i&8),interdependent:!!(i&16),needsPersistentState:!!(i&32)};
  const r=c.recommend(input);if(r==="QUICK_CONTENT"&&(scope!=="CONTENT_ONLY"||i!==0))throw Error("unsafe routing");combinations++;
 }
 return {passed,combinations,failed:0};
}
console.log(tests(require('./quick-work.js')));
