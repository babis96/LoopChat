'use strict';
function runTests(core){
  const {init,next,apply}=core;
  const h="a".repeat(64),k="b".repeat(64),q="c".repeat(64);
  const task=(id,deps=[],approvalRequired=false)=>({id,deps,approvalRequired,criterion:"accept-"+id,strategy:"initial",maxAttempts:3});
  const mission=(tasks=[task("A"),task("B",["A"])],maxAttempts=8)=>({id:"M",goal:"synthetic goal",maxCost:0,maxAttempts,tasks});
  const ev=(s,type,actor,fields={})=>apply(s,{mission:s.id,revision:s.revision,type,...fields},actor);
  const eq=(x,y)=>{if(JSON.stringify(x)!==JSON.stringify(y))throw Error("expected "+JSON.stringify(y)+" got "+JSON.stringify(x))};
  const rejects=(fn)=>{let blocked=false;try{fn()}catch{blocked=true}if(!blocked)throw Error("expected rejection")};
  const start=(s,task="A")=>ev(s,"START","scheduler",{task,attempt:s.tasks.find(t=>t.id===task).attempts+1,cost:0});
  const result=(s,task="A")=>ev(s,"RESULT","executor",{task,attempt:s.tasks.find(t=>t.id===task).attempts,artifact:h});
  const verify=(s,task="A",pass=true)=>ev(s,"VERIFY","verifier",{task,attempt:s.tasks.find(t=>t.id===task).attempts,artifact:h,criterion:"accept-"+task,evidence:k,pass});
  let n=0;const cases=[];
  function test(name,fn){fn();n++;cases.push(name)}
  test("dependency order and verified completion",()=>{let s=init(mission());eq(next(s),{type:"START",task:"A"});s=start(s);s=result(s);eq(next(s).type,"VERIFY");s=verify(s);eq(next(s),{type:"START",task:"B"});s=verify(result(start(s,"B"),"B"),"B");eq(next(s).type,"COMPLETE")});
  test("cycle rejected",()=>rejects(()=>init(mission([task("A",["B"]),task("B",["A"])]))));
  test("missing dependency rejected",()=>rejects(()=>init(mission([task("A",["X"])]))));
  test("duplicate task rejected",()=>rejects(()=>init(mission([task("A"),task("A")]))));
  test("cost budget zero",()=>rejects(()=>init({...mission(),maxCost:1})));
  test("positive cost blocked",()=>{const s=init(mission());rejects(()=>ev(s,"START","scheduler",{task:"A",attempt:1,cost:1}))});
  test("out of order blocked",()=>rejects(()=>start(init(mission()),"B")));
  test("duplicate or stale event rejected",()=>{const s=init(mission());const e={mission:s.id,revision:0,type:"START",task:"A",attempt:1,cost:0};rejects(()=>apply(apply(s,e,"scheduler"),e,"scheduler"))});
  test("foreign event rejected",()=>{const s=init(mission());rejects(()=>ev(s,"START","scheduler",{mission:"X",task:"A",attempt:1,cost:0}))});
  test("result alone not completion",()=>eq(next(result(start(init(mission([task("A")]))))).type,"VERIFY"));
  test("executor cannot verify",()=>{const s=result(start(init(mission())));rejects(()=>ev(s,"VERIFY","executor",{task:"A",attempt:1,artifact:h,criterion:"accept-A",evidence:k,pass:true}))});
  test("wrong artifact rejected",()=>{const s=result(start(init(mission())));rejects(()=>ev(s,"VERIFY","verifier",{task:"A",attempt:1,artifact:q,criterion:"accept-A",evidence:k,pass:true}))});
  test("wrong criterion rejected",()=>{const s=result(start(init(mission())));rejects(()=>ev(s,"VERIFY","verifier",{task:"A",attempt:1,artifact:h,criterion:"different",evidence:k,pass:true}))});
  test("invalid proof rejected",()=>{const s=result(start(init(mission())));rejects(()=>ev(s,"VERIFY","verifier",{task:"A",attempt:1,artifact:h,criterion:"accept-A",evidence:"PASS",pass:true}))});
  test("unknown outcome prevents new start",()=>{let s=start(init(mission([task("A"),task("B")])));s=ev(s,"UNKNOWN","executor",{task:"A",attempt:1});eq(next(s).type,"RECONCILE");rejects(()=>start(s,"B"));rejects(()=>start(s))});
  test("unknown cannot be guessed away",()=>{let s=start(init(mission()));s=ev(s,"UNKNOWN","executor",{task:"A",attempt:1});rejects(()=>ev(s,"RECONCILE","reconciler",{task:"A",attempt:1,evidence:k,outcome:"MAYBE"}))});
  test("recovered result still needs verifier",()=>{let s=start(init(mission()));s=ev(s,"UNKNOWN","executor",{task:"A",attempt:1});s=ev(s,"RECONCILE","reconciler",{task:"A",attempt:1,evidence:k,outcome:"APPLIED",artifact:h});eq(next(s).type,"VERIFY")});
  test("retry must use different strategy",()=>{let s=verify(result(start(init(mission()))),"A",false);eq(next(s).type,"REPLAN");rejects(()=>ev(s,"REPLAN","planner",{task:"A",strategy:"initial"}));s=ev(s,"REPLAN","planner",{task:"A",strategy:"alternative"});eq(next(s).type,"START")});
  test("budget stops after failed attempt",()=>{let s=verify(result(start(init(mission([task("A")],1)))),"A",false);eq(next(s).type,"BUDGET_EXHAUSTED")});
  test("approval must be user-authorized",()=>{let s=init(mission([task("A",[],true)]));eq(next(s).type,"WAIT_APPROVAL");rejects(()=>start(s));rejects(()=>ev(s,"APPROVE","planner",{task:"A",attempt:1}));s=ev(s,"APPROVE","user",{task:"A",attempt:1});eq(next(s).type,"START")});
  test("approval expires on replan",()=>{let s=init(mission([task("A",[],true)]));s=ev(s,"APPROVE","user",{task:"A",attempt:1});s=verify(result(start(s)),"A",false);s=ev(s,"REPLAN","planner",{task:"A",strategy:"alt"});eq(next(s).type,"WAIT_APPROVAL")});
  test("cancel rejects late result",()=>{let s=start(init(mission()));s=ev(s,"CANCEL","user");eq(next(s).type,"CANCELLED");rejects(()=>result(s))});
  test("state immutable",()=>{let s=init(mission()),before=JSON.stringify(s);start(s);eq(JSON.stringify(s),before)});
  test("serialized state restores next decision",()=>{let s=result(start(init(mission())));eq(next(JSON.parse(JSON.stringify(s))),next(s))});
  test("no changes to verified terminal mission",()=>{let s=verify(result(start(init(mission([task("A")])))));rejects(()=>ev(s,"CANCEL","user"))});
  let traces=0,transitions=0;
  // 3 outcomes per task, 6 tasks, 729 deterministic traces; stop on unresolved outcome.
  for(let i=0;i<729;i++){
    let s=init(mission(Array.from({length:6},(_,j)=>task("T"+j,j?["T"+(j-1)]:[])),18)),x=i;
    for(let j=0;j<6;j++){
      const id="T"+j;
      eq(next(s),{type:"START",task:id});
      s=start(s,id);transitions++;
      const kind=x%3;x=Math.floor(x/3);
      if(kind===0){s=result(s,id);s=verify(s,id);transitions+=2;}
      if(kind===1){s=ev(s,"FAIL","executor",{task:id,attempt:1});transitions++;eq(next(s).type,"REPLAN");break;}
      if(kind===2){s=ev(s,"UNKNOWN","executor",{task:id,attempt:1});transitions++;eq(next(s).type,"RECONCILE");break;}
    }
    eq(next(s).type==="COMPLETE",s.tasks.every(t=>t.status==="VERIFIED"));traces++;
  }
  return {unitCases:n,traceCases:traces,transitions,failed:0,names:cases};
}
console.log(JSON.stringify(runTests(require('./mission-core.js')),null,2));
