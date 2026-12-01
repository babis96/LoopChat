const assert=require("node:assert/strict");
const decide=require("../app/src/main/assets/engine.js");
function run(decide,assert){
 const cfg={strict:true,max:0,delay:8000,rollover:true};
 let s={running:true,route:"/c/fixture",count:0,confirmed:0}, now=100;
 const snapshot=(i,extra={})=>({ok:true,route:s.route,error:false,hidden:false,draft:false,busy:false,complete:true,turn:"t"+i,user:"u"+i,revision:"r"+i,editor:true,marker:"TB_CONTINUE",...extra});
 let checks=0,sendCount=0;
 const check=(v,m)=>{assert(v,m);checks++;};
 for(let i=0;i<1000;i++){
   let p=snapshot(i);
   let r=decide(s,p,now,cfg);check(r.action==="none","stable first "+i);
   r=decide(r.state,p,now+8100,cfg);check(r.action==="send","send once "+i);sendCount++;s=r.state;
   const durable=JSON.parse(JSON.stringify(s));
   check(decide(durable,p,now+8200,cfg).action==="none","no duplicate after restore "+i);
   let fault=decide(durable,{...p,alertUnconfirmed:true},now+8300,cfg);
   check(fault.state.running&&fault.action==="none","transient unknown alert "+i);
   r=decide(fault.state,{...p,busy:true,complete:false},now+8500,cfg);
   check(r.state.confirmed===i,"busy not a delivery receipt "+i);
   s=r.state;
   r=decide(s,snapshot(i+1,{busy:true,complete:false}),now+10000,cfg);s=r.state;
   check(s.confirmed===i+1,"confirmed once "+i);
   check(s.count===i+1,"attempt count "+i);
   now+=20000;
 }
 check(sendCount===1000&&s.confirmed===1000,"1000-cycle counts");
 let handoffs=0;
 for(let i=0;i<100;i++){
   const p=snapshot(1000+i,{conversationFull:true});
   const r=decide(s,p,now,cfg);check(r.action==="rollover","explicit full notice "+i);
   const count=s.count+1,confirmed=s.confirmed,lastConfirmedAttempt=s.lastConfirmedAttempt;
   // Synthetic post-handoff state: does not test Android navigation.
   s={running:true,route:"/c/handoff-"+i,count,confirmed,lastConfirmedAttempt,pending:true,sentAt:now,sentTurn:"",sentUser:"",sentMatches:0};
   const fresh=snapshot(2000+i,{busy:true,complete:false,turn:"",user:""});
   const a=decide(s,fresh,now+1000,cfg);check(a.action==="none","no duplicate on handoff "+i);
   s=decide(a.state,snapshot(3000+i,{busy:true,complete:false}),now+3000,cfg).state;
   check(s.confirmed===confirmed+1&&s.count===count,"handoff receipt "+i);
   handoffs++;now+=20000;
 }
 const current=snapshot(9999);
 check(decide(s,{...current,route:"/c/wrong"},now,cfg).action==="none","route isolation");
 check(!decide(s,{...current,error:true},now,cfg).state.running,"real error stops");
 check(!decide(s,{...current,draft:true},now,cfg).state.running,"draft protected");
 check(!decide(s,{...current,marker:"TB_COMPLETE"},now,cfg).state.running,"terminal complete");
 return {checks,syntheticCycles:sendCount,syntheticHandoffs:handoffs,confirmed:s.confirmed};
}
console.log(JSON.stringify(run(decide,assert)));
