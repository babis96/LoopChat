'use strict';
// LoopChat 2.0 design reference only. No network, Android or external effects.
function createCore(){
  // Offline reference model only: authenticated adapters, storage and effects are deliberately absent.
  const allowedActors={APPROVE:"user",START:"scheduler",RESULT:"executor",UNKNOWN:"executor",FAIL:"executor",VERIFY:"verifier",RECONCILE:"reconciler",REPLAN:"planner",CANCEL:"user"};
  const idOk=x=>typeof x==="string"&&/^[A-Za-z0-9_-]{1,48}$/.test(x);
  const digestOk=x=>typeof x==="string"&&/^[0-9a-f]{64}$/.test(x);
  const clone=x=>JSON.parse(JSON.stringify(x));
  const require=(v,m)=>{if(!v)throw new Error(m)};
  function init(m){
    require(m&&idOk(m.id)&&typeof m.goal==="string"&&m.goal.trim().length>0&&m.goal.length<=4000,"invalid mission");
    require(m.maxCost===0&&Number.isInteger(m.maxAttempts)&&m.maxAttempts>=1&&m.maxAttempts<=100,"invalid budget");
    require(Array.isArray(m.tasks)&&m.tasks.length>=1&&m.tasks.length<=50,"invalid tasks");
    const tasks=m.tasks.map(t=>{
      require(t&&idOk(t.id)&&Array.isArray(t.deps)&&t.deps.every(idOk)&&new Set(t.deps).size===t.deps.length,"invalid task/deps");
      require(typeof t.criterion==="string"&&t.criterion.trim().length>0&&t.criterion.length<=1000&&idOk(t.strategy),"invalid criterion or strategy");
      require(Number.isInteger(t.maxAttempts)&&t.maxAttempts>=1&&t.maxAttempts<=5,"invalid task budget");
      require(typeof t.approvalRequired==="boolean","invalid approval policy");
      return {id:t.id,deps:[...t.deps],criterion:t.criterion,strategy:t.strategy,strategies:[t.strategy],maxAttempts:t.maxAttempts,approvalRequired:t.approvalRequired,approvedAttempt:0,attempts:0,status:"PENDING",artifact:null,evidence:null};
    });
    require(new Set(tasks.map(t=>t.id)).size===tasks.length,"duplicate task");
    const byId=new Map(tasks.map(t=>[t.id,t]));
    const visiting=new Set(),done=new Set();
    function visit(id){require(byId.has(id),"missing dependency");require(!visiting.has(id),"cycle");if(done.has(id))return;visiting.add(id);for(const d of byId.get(id).deps)visit(d);visiting.delete(id);done.add(id);}
    for(const t of tasks)visit(t.id);
    return {schema:1,id:m.id,goal:m.goal,maxCost:0,maxAttempts:m.maxAttempts,spentAttempts:0,revision:0,cancelled:false,tasks};
  }
  function next(s){
    if(s.cancelled)return {type:"CANCELLED"};
    if(s.tasks.every(t=>t.status==="VERIFIED"))return {type:"COMPLETE"};
    const unknown=s.tasks.find(t=>t.status==="UNKNOWN");if(unknown)return {type:"RECONCILE",task:unknown.id};
    const running=s.tasks.find(t=>t.status==="RUNNING");if(running)return {type:"WAIT_RESULT",task:running.id};
    const review=s.tasks.find(t=>t.status==="REVIEW");if(review)return {type:"VERIFY",task:review.id};
    const ready=s.tasks.filter(t=>t.status==="PENDING"&&t.attempts<t.maxAttempts&&t.deps.every(d=>s.tasks.find(x=>x.id===d).status==="VERIFIED"));
    if(s.spentAttempts>=s.maxAttempts)return {type:"BUDGET_EXHAUSTED"};
    const go=ready.find(t=>!t.approvalRequired||t.approvedAttempt===t.attempts+1);
    if(go)return {type:"START",task:go.id};
    if(ready.length)return {type:"WAIT_APPROVAL",task:ready[0].id};
    const failed=s.tasks.find(t=>t.status==="FAILED"&&t.attempts<t.maxAttempts);
    if(failed)return {type:"REPLAN",task:failed.id};
    return {type:"BLOCKED"};
  }
  function apply(s,e,actor){
    require(e&&e.revision===s.revision&&e.mission===s.id,"stale or foreign event");
    require(Object.hasOwn(allowedActors,e.type)&&actor===allowedActors[e.type],"unauthorized event");
    require(!s.cancelled&&next(s).type!=="COMPLETE","terminal mission");
    const out=clone(s),t=out.tasks.find(x=>x.id===e.task);
    if(e.type==="CANCEL"){out.cancelled=true;out.revision++;return out;}
    require(t,"unknown task");
    const action=next(s);
    if(e.type==="APPROVE"){
      require(action.type==="WAIT_APPROVAL"&&action.task===t.id&&e.attempt===t.attempts+1,"invalid approval");
      t.approvedAttempt=e.attempt;
    }else if(e.type==="START"){
      require(action.type==="START"&&action.task===t.id&&e.attempt===t.attempts+1&&e.cost===0,"start not authorized");
      t.status="RUNNING";t.attempts++;out.spentAttempts++;
    }else if(e.type==="RESULT"||e.type==="FAIL"||e.type==="UNKNOWN"){
      require(t.status==="RUNNING"&&e.attempt===t.attempts,"invalid outcome");
      if(e.type==="RESULT"){require(digestOk(e.artifact),"missing artifact digest");t.artifact=e.artifact;t.status="REVIEW";}
      else {t.status=e.type==="UNKNOWN"?"UNKNOWN":"FAILED";}
    }else if(e.type==="VERIFY"){
      require(action.type==="VERIFY"&&action.task===t.id&&t.status==="REVIEW"&&e.attempt===t.attempts&&e.artifact===t.artifact&&e.criterion===t.criterion&&digestOk(e.evidence)&&typeof e.pass==="boolean","unbound verification");
      t.evidence=e.evidence;t.status=e.pass?"VERIFIED":"FAILED";
    }else if(e.type==="RECONCILE"){
      require(action.type==="RECONCILE"&&action.task===t.id&&t.status==="UNKNOWN"&&e.attempt===t.attempts&&digestOk(e.evidence),"unbound reconciliation");
      if(e.outcome==="NOT_APPLIED"){t.status="FAILED";t.evidence=e.evidence;}
      else if(e.outcome==="APPLIED"){require(digestOk(e.artifact),"missing recovered artifact");t.status="REVIEW";t.artifact=e.artifact;t.evidence=null;}
      else throw new Error("uncertainty must remain unresolved");
    }else if(e.type==="REPLAN"){
      require(action.type==="REPLAN"&&action.task===t.id&&t.status==="FAILED"&&t.attempts<t.maxAttempts&&idOk(e.strategy)&&!t.strategies.includes(e.strategy),"no novel strategy or exhausted budget");
      t.strategy=e.strategy;t.strategies.push(e.strategy);t.approvedAttempt=0;t.artifact=null;t.evidence=null;t.status="PENDING";
    }
    out.revision++;return out;
  }
  return {init,next,apply};
}
module.exports=createCore();
