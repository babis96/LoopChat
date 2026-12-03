'use strict';
// Offline proposal only; does not approve or execute subplans.
function splitPlan(m,proposal){
 const check=(v,msg)=>{if(!v)throw Error(msg)};
 const id=x=>typeof x==="string"&&/^[A-Za-z0-9_-]{1,48}$/.test(x);
 const copy=x=>JSON.parse(JSON.stringify(x));
 check(m&&Array.isArray(m.tasks)&&m.tasks.length<=40&&Number.isInteger(m.revision)&&Number.isInteger(m.spent)&&Number.isInteger(m.maxAttempts)&&m.spent>=0&&m.spent<=m.maxAttempts&&m.maxAttempts<=100,"invalid state");
 check(proposal&&Object.keys(proposal).sort().join(",")==="children,mission,parent,revision"&&proposal.mission===m.id&&proposal.revision===m.revision,"scope");
 check(m.tasks.every(t=>!["RUNNING","UNKNOWN","REVIEW"].includes(t.state)),"unresolved work");
 const parent=m.tasks.find(t=>t.id===proposal.parent);
 check(parent&&parent.state==="PENDING"&&parent.attempts===0,"only unattempted tasks can be decomposed");
 check((parent.depth||0)<3,"depth limit");
 check(Array.isArray(proposal.children)&&proposal.children.length>=2&&proposal.children.length<=8&&m.tasks.length+proposal.children.length-1<=40,"size");
 const used=new Set(m.tasks.map(t=>t.id)),childIds=new Set();
 const children=proposal.children.map(c=>{
  check(c&&Object.keys(c).sort().join(",")==="deps,id,maxAttempts,title"&&id(c.id)&&!used.has(c.id)&&!childIds.has(c.id)&&typeof c.title==="string"&&c.title.trim().length>0&&c.title.length<=200,"child");
  check(Array.isArray(c.deps)&&c.deps.every(id)&&new Set(c.deps).size===c.deps.length&&Number.isInteger(c.maxAttempts)&&c.maxAttempts>=1&&c.maxAttempts<=5,"child bounds");
  childIds.add(c.id);
  return {id:c.id,title:c.title,criterion:parent.criterion,deps:[...c.deps],maxAttempts:c.maxAttempts,attempts:0,state:"PENDING",approvalRequired:parent.approvalRequired===true,depth:(parent.depth||0)+1,parent:parent.id};
 });
 for(const c of children){check(c.deps.every(d=>childIds.has(d)&&d!==c.id),"child dependency scope");c.deps=[...new Set([...parent.deps,...c.deps])]}
 const out=copy(m);out.tasks=out.tasks.flatMap(t=>{
  if(t.id===parent.id)return children;
  if(t.deps.includes(parent.id)){check(t.attempts===0,"cannot rewrite attempted dependency");t.deps=[...new Set(t.deps.flatMap(d=>d===parent.id?[...childIds]:[d]))]}
  return [t];
 });
 const index=new Map(out.tasks.map(t=>[t.id,t])),vis=new Set(),done=new Set();
 function visit(k){check(index.has(k)&&!vis.has(k),"invalid graph");if(done.has(k))return;vis.add(k);for(const d of index.get(k).deps)visit(d);vis.delete(k);done.add(k)}
 out.tasks.forEach(t=>visit(t.id));
 check(out.tasks.filter(t=>t.state!=="USER_ACCEPTED").length<=out.maxAttempts-out.spent,"insufficient remaining attempts");
 out.revision++;out.decomposition={parent:parent.id,children:[...childIds],trust:"UNAPPROVED_PROPOSAL"};
 return out;
}
module.exports=splitPlan;
