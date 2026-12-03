'use strict';
// Offline fixture, not a live ChatGPT comparison. All workflows use the same deterministic solver.
function benchmark(batch){
 const assert=(x,m)=>{if(!x)throw Error(m)};
 // Fixed local data and independently specified expected results.
 const rows=[{id:"A",store:"Coop",price:125,qty:2},{id:"B",store:"Pam",price:80,qty:3},{id:"C",store:"Coop",price:220,qty:1},{id:"D",store:"Pam",price:110,qty:2},{id:"E",store:"Eurospin",price:75,qty:4},{id:"F",store:"Eurospin",price:180,qty:1}];
 const tasks=[
  ["T1","Total cents",()=>rows.reduce((s,r)=>s+r.price*r.qty,0),1410],
  ["T2","Total quantity",()=>rows.reduce((s,r)=>s+r.qty,0),13],
  ["T3","Minimum unit price",()=>Math.min(...rows.map(r=>r.price)),75],
  ["T4","Maximum unit price",()=>Math.max(...rows.map(r=>r.price)),220],
  ["T5","Coop total",()=>rows.filter(r=>r.store==="Coop").reduce((s,r)=>s+r.price*r.qty,0),470],
  ["T6","Pam total",()=>rows.filter(r=>r.store==="Pam").reduce((s,r)=>s+r.price*r.qty,0),460],
  ["T7","Eurospin total",()=>rows.filter(r=>r.store==="Eurospin").reduce((s,r)=>s+r.price*r.qty,0),480],
  ["T8","Distinct stores",()=>new Set(rows.map(r=>r.store)).size,3],
  ["T9","Rows cheaper than 100 cents",()=>rows.filter(r=>r.price<100).length,2],
  ["T10","Largest quantity",()=>Math.max(...rows.map(r=>r.qty)),4],
  ["T11","Sorted item IDs by price",()=>[...rows].sort((a,b)=>a.price-b.price).map(r=>r.id).join(","),"E,B,D,A,F,C"],
  ["T12","Rows with quantity 1",()=>rows.filter(r=>r.qty===1).length,2]
 ];
 const by=new Map(tasks.map(t=>[t[0],t]));
 const make=shape=>({id:"BENCH",revision:0,goal:"Compute the twelve fixture results",constraints:"No external effects or costs",criteria:[{id:"C1",text:"Correct fixture result"}],plan:{spent:0,maxAttempts:30,tasks:tasks.map(([id,title],i)=>({id,title,criterion:"C1",state:"PENDING",approvalRequired:false,attempts:0,maxAttempts:2,deps:shape==="chain"&&i?[tasks[i-1][0]]:shape==="waves"&&i>=4?tasks.slice(Math.floor(i/4)*4-4,Math.floor(i/4)*4).map(t=>t[0]):[]}))}});
 const evaluate=ids=>ids.map(id=>({id,value:by.get(id)[2]()}));
 const verified=artifacts=>artifacts.filter(x=>Object.is(x.value,by.get(x.id)[3])).length;
 const flat=evaluate(tasks.map(t=>t[0]));assert(verified(flat)===12,"fixture oracle mismatch");
 function simulate(shape,max){
  const m=make(shape);let handoffs=0,artifacts=[],imports=0,reviews=0;
  while(m.plan.tasks.some(t=>t.state!=="USER_ACCEPTED")){
   const ids=batch.ready(m,m.plan.tasks.map(t=>t.id),max);
   assert(ids.length>0,"deadlock");
   const pack=batch.prepare(m,ids,ids,max);const outputs=evaluate(ids);
   const report={version:1,mission:pack.mission,revision:pack.revision,results:pack.items.map(item=>({task:item.id,attempt:item.attempt,status:"REPORTED",report:JSON.stringify(outputs.find(x=>x.id===item.id)),references:[]}))};
   const imported=batch.validateReports(pack,JSON.stringify(report));assert(imported.verified===0,"self verification");
   handoffs++;imports++;
   for(const a of outputs){assert(verified([a])===1,"artifact failed oracle");const t=m.plan.tasks.find(x=>x.id===a.id);t.state="USER_ACCEPTED";t.attempts++;m.plan.spent++;reviews++;artifacts.push(a);}
   m.revision++;
  }
  assert(verified(artifacts)===12,"outputs");
  return {shape,max,verified:verified(artifacts),handoffs,imports,reviews,logicalInteractions:handoffs*2+reviews};
 }
 const sequential=simulate("wide",1),batched=simulate("wide",5),chain=simulate("chain",5),waves=simulate("waves",5);
 // Plain one-shot is a legitimate baseline. It may solve every independent task
 // in one message; here the same deterministic solver does so. No live LLM claim.
 const oneShot={verified:verified(flat),handoffs:1,imports:0,reviews:12,logicalInteractions:13,persistentState:false};
 const m=make("wide"),pack=batch.prepare(m,["T1","T2"],["T1","T2"]);
 const full={version:1,mission:pack.mission,revision:pack.revision,results:pack.items.map(x=>({task:x.id,attempt:x.attempt,status:"REPORTED",report:"fixture report",references:[]}))};
 let failuresRejected=0;
 for(const altered of [{...full,revision:99},{...full,results:[full.results[0]]},{...full,results:[full.results[0],full.results[0]]}]){
  let rejected=false;try{batch.validateReports(pack,JSON.stringify(altered));}catch(e){rejected=true;}assert(rejected,"malformed pack accepted");failuresRejected++;
 }
 assert(sequential.handoffs===12&&batched.handoffs===3&&chain.handoffs===12&&waves.handoffs===3,"handoff counts");
 return {type:"DETERMINISTIC_OFFLINE_FIXTURE_NOT_LLM_BENCHMARK",oneShot,sequential,batched,chain,waves,failuresRejected,artifactCount:flat.length,artifacts:flat};
}
console.log(JSON.stringify(benchmark(require('./batch-pack.js')),null,2));
