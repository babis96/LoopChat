'use strict';
// Offline, user-approved proposal validation; no execution or provider bridge.
function createPlanContract(){
 const check=(v,m)=>{if(!v)throw Error(m)};
 const id=x=>typeof x==="string"&&/^[A-Za-z0-9_-]{1,48}$/.test(x);
 const text=(x,n)=>typeof x==="string"&&x.trim().length>0&&x.length<=n;
 const exact=(o,keys)=>o&&typeof o==="object"&&!Array.isArray(o)&&Object.keys(o).sort().join(",")===keys.slice().sort().join(",");
 const copy=x=>JSON.parse(JSON.stringify(x));
 function validate(m,raw){
  check(m&&id(m.id)&&Number.isSafeInteger(m.revision)&&m.revision>=0&&text(m.goal,4000),"mission identity");
  check(Array.isArray(m.criteria)&&m.criteria.length>0&&m.criteria.length<=20&&m.criteria.every(c=>c&&id(c.id)&&text(c.text,1000))&&new Set(m.criteria.map(c=>c.id)).size===m.criteria.length,"mission criteria");
  check(typeof raw==="string"&&raw.length<=32000,"plan size");
  const p=JSON.parse(raw);
  check(exact(p,["version","mission","revision","tasks"])&&p.version===1&&p.mission===m.id&&p.revision===m.revision,"stale, foreign or extra fields");
  check(Array.isArray(p.tasks)&&p.tasks.length>=1&&p.tasks.length<=40,"task count");
  const criteria=new Map(m.criteria.map(c=>[c.id,c.text])),covered=new Set(),ids=new Set();
  const tasks=p.tasks.map(t=>{
   check(exact(t,["id","title","criterion","deps","strategy","maxAttempts","approvalRequired"]),"task fields");
   check(id(t.id)&&!ids.has(t.id)&&text(t.title,200)&&criteria.has(t.criterion)&&id(t.strategy),"task identity");
   check(Array.isArray(t.deps)&&t.deps.length<=39&&t.deps.every(id)&&new Set(t.deps).size===t.deps.length&&!t.deps.includes(t.id),"dependencies");
   check(Number.isInteger(t.maxAttempts)&&t.maxAttempts>=1&&t.maxAttempts<=5&&typeof t.approvalRequired==="boolean","attempt/approval");
   ids.add(t.id);covered.add(t.criterion);
   return {...copy(t),criterionText:criteria.get(t.criterion)};
  });
  check(covered.size===criteria.size,"uncovered acceptance criterion");
  const map=new Map(tasks.map(t=>[t.id,t])),visiting=new Set(),done=new Set(),order=[];
  function visit(id){check(map.has(id),"unknown dependency");check(!visiting.has(id),"cycle");if(done.has(id))return;visiting.add(id);for(const d of map.get(id).deps)visit(d);visiting.delete(id);done.add(id);order.push(id);}
  for(const t of tasks)visit(t.id);
  return {version:1,mission:m.id,revision:m.revision,goal:m.goal,trust:"UNAPPROVED_PLAN",maxCost:0,tasks:order.map(id=>map.get(id))};
 }
 // This is a conversion of an explicit local user decision, not actor authentication.
 function materialize(m,raw,userDecision){
  check(userDecision&&userDecision.accepted===true&&userDecision.mission===m.id&&userDecision.revision===m.revision&&userDecision.raw===raw,"exact plan approval required");
  check(Number.isInteger(userDecision.maxAttempts)&&userDecision.maxAttempts>=1&&userDecision.maxAttempts<=100,"user budget");
  const plan=validate(m,raw);
  const forcedApproval=new Set(userDecision.forceApproval||[]);
  check([...forcedApproval].every(x=>plan.tasks.some(t=>t.id===x)),"unknown approval scope");
  return {id:m.id,goal:m.goal,maxCost:0,maxAttempts:userDecision.maxAttempts,tasks:plan.tasks.map(t=>({id:t.id,deps:t.deps,criterion:t.criterion+": "+t.criterionText,strategy:t.strategy,maxAttempts:t.maxAttempts,approvalRequired:t.approvalRequired||forcedApproval.has(t.id)}))};
 }
 return {validate,materialize};
}
module.exports=createPlanContract();
