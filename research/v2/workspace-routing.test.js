'use strict';
const workspace=require('./workspace-routing');
function test(){
 let n=0;const eq=(a,b)=>{if(a!==b)throw Error(`${a} != ${b}`);n++};
 const t=(state="PENDING",id="A",deps=[])=>({id,state,deps,attempts:state==="PENDING"?0:1,maxAttempts:3});
 const m=(tasks=[t()],reviews={})=>({criteria:[{id:"C1"}],reviews,plan:{tasks,spent:0,maxAttempts:20}});
 eq(workspace({...m(),restoreReviewRequired:true}).action,"REVIEW_ARCHIVE");
 eq(workspace({...m(),plan:null}).action,"PLAN_REQUIRED");
 eq(workspace(m([])).action,"INVALID_PLAN");
 eq(workspace(m([t("RUNNING"),t("UNKNOWN","B")])).action,"RECONCILE");
 eq(workspace(m([t("RUNNING")])).action,"WAIT_RESULT");
 eq(workspace(m([t("REVIEW")])).action,"REVIEW_TASK");
 eq(workspace(m([t("USER_ACCEPTED")])).action,"REVIEW_CRITERIA");
 eq(workspace(m([t("USER_ACCEPTED")],{C1:{state:"USER_ACCEPTED"}})).action,"USER_ACCEPTED_SUMMARY");
 eq(workspace(m([t("USER_ACCEPTED")],{C1:{state:"USER_ACCEPTED"}})).independentlyVerified,null);
 eq(workspace(m([t("PENDING")],{C1:{state:"USER_ACCEPTED"}})).action,"READY_TASK");
 eq(workspace(m([t("PENDING","A",["B"]),t("PENDING","B")])).task,"B");
 eq(workspace(m([t("FAILED")])).action,"REPLAN_TASK");
 eq(workspace(m([t("PENDING","A",["MISSING"])] )).action,"BLOCKED");
 const capped=m();capped.plan.spent=20;eq(workspace(capped).action,"ATTEMPT_LIMIT");
 const cappedReview=m([t("REVIEW")]);cappedReview.plan.spent=20;eq(workspace(cappedReview).action,"REVIEW_TASK");
 const exhausted=m([{...t("FAILED"),attempts:3}]);eq(workspace(exhausted).action,"BLOCKED");
 return n;
}
console.log({passed:test()});
