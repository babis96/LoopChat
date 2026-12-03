'use strict';
function test(split){
 const task=(id,deps=[],state="PENDING",attempts=0)=>({id,title:id,criterion:"C1",deps,state,attempts,maxAttempts:3,approvalRequired:true});
 const m={id:"M",revision:2,spent:1,maxAttempts:8,tasks:[task("P",[],"USER_ACCEPTED",1),task("A",["P"]),task("B",["A"]),task("D")]};
 const p={mission:"M",revision:2,parent:"A",children:[{id:"X",title:"First",deps:[],maxAttempts:2},{id:"Y",title:"Second",deps:["X"],maxAttempts:2}]};
 let n=0;const eq=(a,b)=>{if(JSON.stringify(a)!==JSON.stringify(b))throw Error("unexpected");n++};const reject=f=>{let b=false;try{f()}catch{b=true}if(!b)throw Error("expected rejection");n++};
 const out=split(m,p);eq(out.tasks.find(t=>t.id==="B").deps,["X","Y"]);eq(out.tasks.find(t=>t.id==="X").deps,["P"]);eq(out.tasks.find(t=>t.id==="Y").deps,["P","X"]);eq(out.tasks.find(t=>t.id==="P"),m.tasks[0]);eq(out.tasks.find(t=>t.id==="D"),m.tasks[3]);eq(out.spent,1);eq(out.maxAttempts,8);eq(out.decomposition.trust,"UNAPPROVED_PROPOSAL");eq(out.tasks.find(t=>t.id==="X").approvalRequired,true);eq(m.tasks.length,4);
 reject(()=>split(m,{...p,revision:1}));reject(()=>split(m,{...p,mission:"X"}));reject(()=>split(m,{...p,parent:"P"}));reject(()=>split({...m,maxAttempts:3},p));reject(()=>split({...m,tasks:m.tasks.map(t=>t.id==="D"?{...t,state:"UNKNOWN"}:t)},p));reject(()=>split({...m,tasks:m.tasks.map(t=>t.id==="A"?{...t,depth:3}:t)},p));reject(()=>split(m,{...p,children:[{...p.children[0],deps:["Y"]},p.children[1]]}));reject(()=>split(m,{...p,children:[{...p.children[0],id:"B"},p.children[1]]}));reject(()=>split(m,{...p,children:[{...p.children[0],approvalRequired:false},p.children[1]]}));reject(()=>split({...m,tasks:m.tasks.map(t=>t.id==="B"?{...t,attempts:1}:t)},p));
 return {passed:n,failed:0};
}
console.log(test(require('./hierarchical-plan.js')));
