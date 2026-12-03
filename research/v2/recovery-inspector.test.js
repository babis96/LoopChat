'use strict';
function tests(inspect){
 const t=(id,state="PENDING",deps=[])=>({id,state,deps,attempts:state==="PENDING"?0:1,maxAttempts:3,history:state==="PENDING"?[]:[{action:"START"}]});
 const m=tasks=>({id:"M",revision:4,plan:{tasks,spent:tasks.reduce((n,t)=>n+t.attempts,0),maxAttempts:10}});
 const batch=()=>{const x=m([t("A","RUNNING"),t("B","RUNNING")]);x.plan.batch={id:"BATCH",scope:"RESPONSE_CONTENT_ONLY",items:[{task:"A",attempt:1},{task:"B",attempt:1}]};return x};
 let n=0;const eq=(a,b)=>{if(a!==b)throw Error(`${a} != ${b}`);n++};
 eq(inspect(m([t("A")])).action,"ROUTE_WORKSPACE");eq(inspect(m([t("A","RUNNING")])).action,"RESOLVE_TASK");
 eq(inspect(m([t("A","REVIEW"),t("B","UNKNOWN")])).action,"RECONCILE_FIRST");
 eq(inspect(m([t("A","REVIEW")])).action,"REVIEW_EXISTING");eq(inspect(batch()).action,"RESOLVE_BATCH");
 eq(inspect({...m([t("A")]),restoreReviewRequired:true}).action,"REVIEW_ARCHIVE");
 eq(inspect({id:"M",revision:0}).action,"PLAN_REQUIRED");
 eq(inspect(m([t("A","RUNNING"),t("B","RUNNING")])).action,"QUARANTINE");
 eq(inspect(m([t("A","RUNNING"),t("B","REVIEW")])).action,"QUARANTINE");
 eq(inspect(m([t("A","PENDING",["B"]),t("B","PENDING",["A"])] )).action,"QUARANTINE");
 eq(inspect(m([t("A","PENDING",["X"])] )).action,"QUARANTINE");
 eq(inspect(m([t("A"),t("A")])).action,"QUARANTINE");
 const b=batch();b.plan.batch.items[1].attempt=2;eq(inspect(b).action,"QUARANTINE");
 const b2=batch();b2.plan.batch.items[1].task="A";eq(inspect(b2).action,"QUARANTINE");
 const b3=batch();b3.plan.spent=1;eq(inspect(b3).action,"QUARANTINE");
 const b4=batch();b4.plan.tasks[0].history=[];eq(inspect(b4).action,"QUARANTINE");
 eq(inspect(batch()).automaticReplay,false);
 const x=batch(),before=JSON.stringify(x);inspect(x);eq(JSON.stringify(x),before);
 eq(inspect(JSON.parse(before)).action,inspect(x).action);
 let cases=0;
 const states=["PENDING","RUNNING","UNKNOWN","REVIEW","FAILED","USER_ACCEPTED"];
 for(const a of states)for(const b of states)for(const c of states){const r=inspect(m([t("A",a),t("B",b),t("C",c)]));if(r.automaticReplay!==false)throw Error("replay");if([a,b,c].includes("UNKNOWN")&&!["QUARANTINE","RECONCILE_FIRST"].includes(r.action))throw Error("unknown outcome ignored");cases++;}
 return {passed:n,combinations:cases,failed:0};
}
console.log(tests(require('./recovery-inspector.js')));
