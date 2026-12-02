'use strict';
function testPlan(c,core){
 const m={id:"M",revision:4,goal:"Test project",criteria:[{id:"C1",text:"Deliver software"},{id:"C2",text:"Test result"}]};
 const task=(id,criterion,deps=[])=>({id,title:"Task "+id,criterion,deps,strategy:"initial",maxAttempts:3,approvalRequired:false});
 const plan={version:1,mission:"M",revision:4,tasks:[task("B","C2",["A"]),task("A","C1")]};
 const raw=p=>JSON.stringify(p);
 const decision=p=>({accepted:true,mission:m.id,revision:m.revision,raw:raw(p),maxAttempts:6,forceApproval:["B"]});
 const eq=(x,y)=>{if(JSON.stringify(x)!==JSON.stringify(y))throw Error("unexpected "+JSON.stringify(x))};
 const rejects=f=>{let b=false;try{f()}catch{b=true}if(!b)throw Error("expected rejection")};
 let n=0;const t=(f)=>{f();n++};
 t(()=>eq(c.validate(m,raw(plan)).tasks.map(x=>x.id),["A","B"]));
 t(()=>eq(c.validate(m,raw(plan)).trust,"UNAPPROVED_PLAN"));
 t(()=>rejects(()=>c.validate(m,raw({...plan,revision:3}))));
 t(()=>rejects(()=>c.validate(m,raw({...plan,mission:"X"}))));
 t(()=>rejects(()=>c.validate(m,raw({...plan,maxCost:10}))));
 t(()=>rejects(()=>c.validate(m,raw({...plan,tasks:[task("A","C1")]}))));
 t(()=>rejects(()=>c.validate(m,raw({...plan,tasks:[task("A","C1"),task("A","C2")]}))));
 t(()=>rejects(()=>c.validate(m,raw({...plan,tasks:[task("A","C1",["B"]),task("B","C2",["A"])]}))));
 t(()=>rejects(()=>c.validate(m,raw({...plan,tasks:[task("A","C1",["X"]),task("B","C2")]}))));
 t(()=>rejects(()=>c.validate(m,raw({...plan,tasks:[task("A","C1",["A"]),task("B","C2")]}))));
 t(()=>rejects(()=>c.validate(m,raw({...plan,tasks:[task("A","C1"),task("B","C9")]}))));
 t(()=>rejects(()=>c.validate(m,raw({...plan,tasks:[{...task("A","C1"),approved:true},task("B","C2")]}))));
 t(()=>rejects(()=>c.validate(m,raw({...plan,tasks:[{...task("A","C1"),maxAttempts:99},task("B","C2")]}))));
 t(()=>rejects(()=>c.materialize(m,raw(plan),{...decision(plan),accepted:false})));
 t(()=>rejects(()=>c.materialize(m,raw(plan),{...decision(plan),revision:3})));
 t(()=>rejects(()=>c.materialize(m,raw({...plan,tasks:[...plan.tasks].reverse()}),decision(plan))));
 t(()=>rejects(()=>c.materialize(m,raw(plan),{...decision(plan),maxAttempts:101})));
 t(()=>rejects(()=>c.materialize(m,raw(plan),{...decision(plan),forceApproval:["X"]})));
 t(()=>{const s=core.init(c.materialize(m,raw(plan),decision(plan)));eq(s.maxCost,0);eq(core.next(s),{type:"START",task:"A"});eq(s.tasks.find(t=>t.id==="B").approvalRequired,true);});
 t(()=>{const p={...plan,tasks:[{...plan.tasks[0],approvalRequired:true},plan.tasks[1]]};eq(c.materialize(m,raw(p),{...decision(p),forceApproval:[]}).tasks[1].approvalRequired,true)});
 // Deterministic generated DAGs and invalid back-edges.
 let graphs=0;for(let i=1;i<=128;i++){
  const tasks=Array.from({length:8},(_,k)=>task("T"+k,k%2?"C2":"C1",Array.from({length:k},(_,j)=>j).filter(j=>((i>>(j%7))&1)===1).map(j=>"T"+j)));
  const p={...plan,tasks:tasks.reverse()};const out=c.validate(m,raw(p));const order=out.tasks.map(t=>t.id);for(const task of out.tasks)for(const d of task.deps)if(order.indexOf(d)>=order.indexOf(task.id))throw Error("invalid topology");graphs++;
 }
 return {unitCases:n,generatedGraphs:graphs,failed:0};
}
console.log(testPlan(require('./plan-contract.js'),require('./mission-core.js')));
