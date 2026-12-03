'use strict';
function tests(c){
 const task=(id,deps=[],state="PENDING",approvalRequired=false)=>({id,title:"Task "+id,criterion:"C1",deps,state,approvalRequired,attempts:state==="PENDING"?0:1,maxAttempts:3,report:"Prior result"});
 const m={id:"M",revision:4,goal:"Research and design",constraints:"No extra costs",criteria:[{id:"C1",text:"Deliver evidence"}],plan:{spent:1,maxAttempts:8,tasks:[task("P",[],"USER_ACCEPTED"),task("A",["P"]),task("B",["P"]),task("C",["A"]),task("D",[], "PENDING",true)]}};
 const ids=["A","B","C","D"],pack=c.prepare(m,ids,["A","B"]);
 const report={version:1,mission:"M",revision:4,results:pack.items.map(x=>({task:x.id,attempt:x.attempt,status:"REPORTED",report:"Actual report",references:["Source"]}))};
 let n=0;const eq=(a,b)=>{if(JSON.stringify(a)!==JSON.stringify(b))throw Error(JSON.stringify({a,b}));n++};const rejects=f=>{let b=false;try{f()}catch{b=true}if(!b)throw Error("expected rejection");n++};
 eq(c.ready(m,ids),["A","B"]);eq(c.ready(m,["B"]),["B"]);eq(c.ready(m,ids,1),["A"]);eq(c.ready({...m,plan:{...m.plan,spent:7}},ids),["A"]);eq(c.ready({...m,plan:{...m.plan,spent:8}},ids),[]);
 rejects(()=>c.prepare(m,ids,["A","C"]));rejects(()=>c.prepare(m,ids,["D"]));rejects(()=>c.prepare(m,["A"],["B"]));rejects(()=>c.prepare(m,ids,["A","A"]));
 eq(c.ready({...m,plan:{...m.plan,tasks:[...m.plan.tasks,task("U",[],"UNKNOWN")]}},ids),[]);
 eq(c.ready({...m,plan:{...m.plan,tasks:m.plan.tasks.map(t=>t.id==="C"?{...t,diagnosis:{advice:{action:"STOP_AT_SERVICE_BOUNDARY"}}}:t)}},ids),[]);
 rejects(()=>c.ready({...m,restoreReviewRequired:true},ids));
 eq(pack.scope,"RESPONSE_CONTENT_ONLY");eq(pack.trust,"UNAPPROVED_PROPOSAL");eq(c.prompt(pack).includes("όχι εξωτερικές αλλαγές"),true);
 eq(c.validateReports(pack,JSON.stringify(report)).verified,0);
 eq(c.validateReports(pack,JSON.stringify(report)).reports[0].trust,"UNVERIFIED_REPORT");
 rejects(()=>c.validateReports(pack,JSON.stringify({...report,revision:3})));
 rejects(()=>c.validateReports(pack,JSON.stringify({...report,results:[report.results[0]]})));
 rejects(()=>c.validateReports(pack,JSON.stringify({...report,results:[report.results[0],report.results[0]]})));
 rejects(()=>c.validateReports(pack,JSON.stringify({...report,results:[{...report.results[0],status:"VERIFIED"},report.results[1]]})));
 rejects(()=>c.validateReports(pack,JSON.stringify({...report,results:[{...report.results[0],approved:true},report.results[1]]})));
 eq(c.validateReports(pack,JSON.stringify({...report,results:[{...report.results[0],status:"UNKNOWN",references:[]},report.results[1]]})).requiresReconciliation,true);
 eq(m.plan.spent,1);
 // Synthetic handoff comparison only: all selected tasks complete with accepted reports,
 // no retries, context capacity or model quality constraints beyond the batch cap.
 const graphs=[["wide",Array.from({length:12},(_,i)=>task("T"+i))],["chain",Array.from({length:12},(_,i)=>task("T"+i,i?["T"+(i-1)]:[]))],["three-waves",Array.from({length:12},(_,i)=>task("T"+i,i>=4?Array.from({length:4},(_,j)=>"T"+(Math.floor(i/4)*4-4+j)):[]))]];
 const benchmark=graphs.map(([name,tasks])=>{let s={...m,plan:{spent:0,maxAttempts:30,tasks:JSON.parse(JSON.stringify(tasks))}},batches=0;
  while(s.plan.tasks.some(t=>t.state!=="USER_ACCEPTED")){
   const k=c.ready(s,s.plan.tasks.map(t=>t.id),5);if(!k.length)throw Error("deadlock");
   batches++;for(const t of s.plan.tasks)if(k.includes(t.id)){t.state="USER_ACCEPTED";t.attempts++;s.plan.spent++;}
  }return {name,tasks:tasks.length,sequentialHandoffs:tasks.length,batchHandoffs:batches};
 });
 return {passed:n,failed:0,syntheticBenchmark:benchmark};
}
console.log(tests(require('./batch-pack.js')));
