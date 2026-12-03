'use strict';
function tests(intake,core){
 const d=intake.draft({id:"M",goal:"Develop a tested app",constraints:"No extra costs"});
 const p={version:1,mission:"M",revision:0,title:"App",criteria:[{id:"C1",text:"Build the app"},{id:"C2",text:"Run tests"}],tasks:[{id:"A",title:"Build",criterion:"C1",deps:[],strategy:"initial",maxAttempts:2,approvalRequired:false},{id:"B",title:"Test",criterion:"C2",deps:["A"],strategy:"initial",maxAttempts:2,approvalRequired:false}]};
 const raw=JSON.stringify(p),decision={accepted:true,mission:"M",revision:0,raw,goal:d.goal,constraints:d.constraints,maxAttempts:4,forceApproval:["B"]};
 let n=0;const eq=(a,b)=>{if(a!==b)throw Error("unexpected "+a+" != "+b);n++};const reject=f=>{let b=false;try{f()}catch{b=true}if(!b)throw Error("expected rejection");n++};
 eq(intake.prompt(d).includes(d.goal),true);
 eq(intake.preview(d,raw).trust,"UNAPPROVED_PROPOSAL");
 eq(intake.preview(d,raw).goal,d.goal);
 reject(()=>intake.preview(d,JSON.stringify({...p,goal:"Changed"})));
 reject(()=>intake.preview(d,JSON.stringify({...p,maxCost:9})));
 reject(()=>intake.preview(d,JSON.stringify({...p,revision:1})));
 reject(()=>intake.preview(d,JSON.stringify({...p,mission:"X"})));
 reject(()=>intake.preview(d,JSON.stringify({...p,criteria:[p.criteria[0],{id:"C2",text:"Build the app"}]})));
 reject(()=>intake.preview(d,JSON.stringify({...p,tasks:[p.tasks[0]]})));
 reject(()=>intake.approve(d,raw,{...decision,accepted:false}));
 reject(()=>intake.approve(d,raw,{...decision,raw:"altered"}));
 reject(()=>intake.approve(d,raw,{...decision,goal:"Changed"}));
 reject(()=>intake.approve(d,raw,{...decision,maxAttempts:0}));
 reject(()=>intake.approve(d,raw,{...decision,forceApproval:["X"]}));
 const approved=intake.approve(d,raw,decision);eq(approved.constraints,d.constraints);eq(approved.criteria.length,2);
 const s=core.init(approved.plan);eq(s.maxCost,0);eq(core.next(s).task,"A");eq(s.tasks.find(t=>t.id==="B").approvalRequired,true);
 return {passed:n,failed:0};
}
console.log(tests(require('./goal-intake.js'),require('./mission-core.js')));
