'use strict';
// Proposed offline evidence contract, not authentication or proof of continuous observation.
function verifier(){
 const durations={foreground:28800000,"screen-off":28800000,multitasking:28800000,mixed:86400000,"foreground-smoke":60000,"screen-off-smoke":60000,"multitasking-smoke":60000,"foreground-repeat-pilot":180000};
 // Separate pilot profiles; full 8h/24h gates are unchanged.
 const stages=["foreground","screen-off","multitasking"];
 const profiles={};
 for(const phase of stages)for(const [suffix,ms,receipts,gap] of [["pilot",180000,4,90000],["15m",900000,4,360000],["60m",3600000,13,360000]]){
  const key=phase+"-repeat-"+suffix;
  profiles[key]=Object.freeze({phase,ms,receipts,gap});durations[key]=ms;
 }
 const targetPhase=mode=>profiles[mode]?.phase||(mode==="foreground-smoke"?"foreground":mode==="screen-off-smoke"?"screen-off":mode==="multitasking-smoke"?"multitasking":mode);
 const maxGap=30000;
 const uuid=/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
 const identity=["run","session","process","view","lease"];
 const counts=["reads","attempts","confirmed","clicks","manualRecoveries","wrongRoutes","duplicateClicks","failures"];
 function requireTrue(ok,msg){if(!ok)throw Error(msg);}
 function phase(x){return !x.interactive?"screen-off":x.foreground?"foreground":"multitasking";}
 function verify(rows,mode){
  requireTrue(Object.prototype.hasOwnProperty.call(durations,mode)&&Array.isArray(rows)&&rows.length>=3,"mode or samples");
  const first=rows[0],last=rows[rows.length-1],lastActive=rows[rows.length-2];
  requireTrue(first&&last&&identity.every(k=>typeof first[k]==="string"&&uuid.test(first[k])),"identity");
  requireTrue(new Set(identity.map(k=>first[k])).size===identity.length,"identity collision");
  requireTrue(typeof first.route==="string"&&first.route.startsWith("/c/qa-endurance-")&&uuid.test(first.route.slice(16)),"fixture route");
  let segment=0,segmentMs=0;
  for(let i=0;i<rows.length;i++){
   const x=rows[i],p=rows[i-1];
   requireTrue(x&&x.schema===1&&x.scope==="offline-fixture"&&x.mode===mode&&x.seq===i&&x.event===(i===0?"start":i===rows.length-1?"finish":"sample"),"sequence");
   requireTrue(identity.every(k=>x[k]===first[k])&&x.route===first.route,"changed identity");
   requireTrue(["elapsed",...counts].every(k=>Number.isSafeInteger(x[k])&&x[k]>=0),"counter");
   requireTrue(["manualRecoveries","wrongRoutes","duplicateClicks","failures"].every(k=>x[k]===0),"failure");
   requireTrue(x.attempts===x.clicks&&x.confirmed<=x.attempts&&x.attempts-x.confirmed<=1,"click ledger");
   requireTrue(Array.isArray(x._observedClicks)&&x._observedClicks.length===x.clicks&&x._observedClicks.every(id=>typeof id==="string"&&uuid.test(id))&&new Set(x._observedClicks).size===x.clicks,"click identities");
   if(p)requireTrue(p._observedClicks.every((id,j)=>x._observedClicks[j]===id),"rewritten click history");
   requireTrue(x.journalSession===x.session&&x.journalRoute===x.route&&x.journalAttempts===x.attempts&&x.journalConfirmed===x.confirmed,"journal mismatch");
   requireTrue(typeof x.interactive==="boolean"&&typeof x.foreground==="boolean"&&x.leaseHeld===(i!==rows.length-1)&&x.active===(i!==rows.length-1)&&x.journalActive===x.active,"observation");
   requireTrue(mode==="mixed"||phase(x)===targetPhase(mode),"wrong phase");
   requireTrue(i===rows.length-1?x.terminal==="COMPLETED":x.terminal==="","premature terminal");
   if(p){
    const dt=x.elapsed-p.elapsed;
    requireTrue(dt>0&&dt<=maxGap,"sample gap");
    requireTrue(x.reads>=p.reads&&(i===rows.length-1||x.reads>p.reads)&&["attempts","confirmed","clicks"].every(k=>x[k]>=p[k]),"stale read or rollback");
    if(i===rows.length-1){requireTrue(phase(x)===phase(p),"terminal phase");continue;}
    if(mode==="mixed"){
     requireTrue(phase(p)===stages[segment],"mixed phase");
     // Transition time is unknown between samples; do not credit it to either phase.
     if(phase(x)===phase(p))segmentMs+=dt;
     else{
      requireTrue(segment<2&&phase(x)===stages[segment+1]&&segmentMs>=durations.foreground,"mixed segment");
      segment++;segmentMs=0;
     }
    }
   }else{
    requireTrue(x.attempts===0&&x.confirmed===0&&x.clicks===0,"nonzero start");
    requireTrue(mode!=="mixed"||phase(x)===stages[0],"mixed start");
   }
  }
  requireTrue(lastActive.elapsed-first.elapsed>=durations[mode],"duration");
  requireTrue(mode!=="mixed"||(segment===2&&segmentMs>=durations.foreground),"mixed duration");
  requireTrue(last.terminal==="COMPLETED"&&last.confirmed>=1&&last.attempts===last.confirmed,"terminal receipt");
  requireTrue(!mode.endsWith("-smoke")||last.confirmed===1,"smoke requires exactly one receipt");
  if(profiles[mode]){
   const profile=profiles[mode];
   requireTrue(last.confirmed===profile.receipts&&lastActive.confirmed>=profile.receipts-1,"repeat pilot receipts");
   let lower=first.elapsed,activeReceipts=0;
   for(let i=1;i<rows.length;i++){
    const x=rows[i],p=rows[i-1],delta=x.confirmed-p.confirmed;
    requireTrue(delta<=1,"repeat pilot ambiguous receipt interval");
    requireTrue(x.elapsed-lower<=profile.gap,"repeat pilot progress gap");
    if(delta){lower=p.elapsed;if(i<rows.length-1)activeReceipts++;}
   }
   requireTrue(activeReceipts>=profile.receipts-1,"repeat pilot active progress");
  }
  return {mode,elapsedMs:lastActive.elapsed-first.elapsed,samples:rows.length,confirmed:last.confirmed,scope:first.scope};
 }
 function selfTest(){
  const id=n=>"12345678-1234-1234-1234-"+String(n).padStart(12,"0");
  function fixture(mode){
   const rows=[],steps=durations[mode]/maxGap+(mode==="mixed"?2:0);
   for(let i=0;i<=steps+1;i++){
    const m=mode==="mixed"?stages[Math.min(2,Math.floor(i/961))]:targetPhase(mode);
    const done=i===steps+1,profile=profiles[mode],short=profile?.ms===180000;
    const planned=profile&&!short?Array.from({length:profile.receipts},(_,k)=>1+Math.floor(k*(steps-2)/(profile.receipts-1))).filter(step=>i>=step).length:0;
    const attempts=short?[0,1,1,2,2,3,4,4][i]:profile?planned:i===0?0:1,confirmed=short?[0,0,1,1,2,3,3,4][i]:profile?planned:i<=1?0:1;
    rows.push({schema:1,scope:"offline-fixture",mode,seq:i,event:i===0?"start":done?"finish":"sample",run:id(1),session:id(2),process:id(3),view:id(4),lease:id(5),route:"/c/qa-endurance-"+id(6),elapsed:1000+i*maxGap,reads:Math.min(i,steps),attempts,confirmed,clicks:attempts,_observedClicks:Array.from({length:attempts},(_,j)=>id(7+j)),manualRecoveries:0,wrongRoutes:0,duplicateClicks:0,failures:0,journalSession:id(2),journalRoute:"/c/qa-endurance-"+id(6),journalAttempts:attempts,journalConfirmed:confirmed,interactive:m!=="screen-off",foreground:m==="foreground",leaseHeld:!done,active:!done,journalActive:!done,terminal:done?"COMPLETED":""});
   }
   return rows;
  }
  let positive=0,negative=0;
  for(const mode of Object.keys(durations)){requireTrue(verify(fixture(mode),mode).mode===mode,"positive");positive++;}
  const bad=[
   x=>x.pop(),x=>x.shift(),x=>x.splice(8,1),
   ...identity.map(k=>x=>x[3][k]=id(9)),
   x=>delete x[3]._observedClicks,x=>x[3]._observedClicks=[],x=>x[3]._observedClicks=["invalid"],x=>x[3]._observedClicks=[id(8)],x=>{Object.assign(x[3],{attempts:2,clicks:2,journalAttempts:2,_observedClicks:[id(7),id(7)]});},
   x=>x[3].route="/c/foreign",x=>x[3].elapsed=x[2].elapsed,x=>x[3].elapsed+=1,
   x=>x[3].reads=x[2].reads,x=>x[3].clicks=2,x=>x[3].confirmed=2,x=>x[3].journalConfirmed=0,
   x=>x[3].journalSession=id(9),x=>x[3].journalRoute="/c/foreign",
   ...["manualRecoveries","wrongRoutes","duplicateClicks","failures"].map(k=>x=>x[3][k]=1),
   x=>x[3].interactive=false,x=>x[3].foreground=false,x=>x[3].leaseHeld=false,x=>x[3].active=false,
   x=>x[3].scope="live",x=>x[3].schema=2,x=>x[3].reads=NaN,
   x=>x[x.length-1].terminal="PAUSED",x=>x[x.length-1].active=true,x=>x[x.length-1].leaseHeld=true,x=>x[3].journalActive=false,x=>x[3].terminal="COMPLETED",x=>x[x.length-1].reads=0,
   x=>{x.pop();let z=x[x.length-1];z.event="finish";z.active=false;z.leaseHeld=false;z.journalActive=false;z.terminal="COMPLETED";}
  ];
  function reject(mode,mutate){const x=fixture(mode);mutate(x);let rejected=false;try{verify(x,mode);}catch(e){rejected=true;}requireTrue(rejected,"negative accepted "+negative);negative++;}
  for(const mutate of bad)reject("foreground",mutate);
  reject("mixed",x=>{x[961].interactive=true;x[961].foreground=true;});
  reject("mixed",x=>{x[960].interactive=false;x[960].foreground=false;});
  reject("mixed",x=>{x[1922].interactive=false;x[1922].foreground=false;});
  // Old contract credited transition intervals, despite insufficient same-phase evidence.
  reject("mixed",x=>{for(let i=0;i<x.length;i++){let m=stages[Math.min(2,Math.floor(i/960))];x[i].interactive=m!=="screen-off";x[i].foreground=m==="foreground";}});
  reject("mixed",x=>{x[1921].interactive=true;x[1921].foreground=false;});
  reject("mixed",x=>{x[2882].elapsed-=1;});
  reject("foreground-smoke",x=>{x[2].elapsed-=1;});
  reject("foreground-smoke",x=>{x[3].attempts=2;x[3].confirmed=2;x[3].clicks=2;x[3].journalAttempts=2;x[3].journalConfirmed=2;x[3]._observedClicks=[id(7),id(8)];});
  reject("foreground",x=>{x.forEach(r=>r.mode="foreground-smoke");});
  reject("screen-off-smoke",x=>{x[1].interactive=true;});
  reject("screen-off-smoke",x=>{x[2].elapsed-=1;});
  reject("multitasking-smoke",x=>{x[1].interactive=false;});
  reject("multitasking-smoke",x=>{x[1].foreground=true;});
  reject("multitasking-smoke",x=>{x[2].elapsed-=1;});
  reject("screen-off-smoke",x=>{x[3].attempts=2;x[3].confirmed=2;x[3].clicks=2;x[3].journalAttempts=2;x[3].journalConfirmed=2;x[3]._observedClicks=[id(7),id(8)];});
  reject("foreground-repeat-pilot",x=>{x.forEach((r,i)=>{const a=[0,1,1,1,1,2,3,4][i],c=[0,0,0,0,1,2,3,4][i];r.attempts=r.clicks=r.journalAttempts=a;r.confirmed=r.journalConfirmed=c;r._observedClicks=Array.from({length:a},(_,j)=>id(7+j));});});
  reject("foreground-repeat-pilot",x=>{x[7].confirmed=3;x[7].journalConfirmed=3;});
  reject("foreground-repeat-pilot",x=>{x[5].confirmed=2;x[5].journalConfirmed=2;x[6].confirmed=2;x[6].journalConfirmed=2;});
  reject("foreground-repeat-pilot",x=>{x.forEach(r=>{r.attempts=r.clicks=r.journalAttempts=0;r.confirmed=r.journalConfirmed=0;r._observedClicks=[];});});
  reject("foreground-repeat-pilot",x=>{x[3].foreground=false;});
  reject("foreground-repeat-pilot",x=>{x[6].elapsed-=1;});
  for(const mode of Object.keys(profiles).filter(x=>x!=="foreground-repeat-pilot")){
   reject(mode,x=>{x[2].interactive=!x[2].interactive;});
   reject(mode,x=>{x[x.length-2].elapsed-=1;});
   reject(mode,x=>{for(const r of x){r.attempts=r.confirmed=r.clicks=r.journalAttempts=r.journalConfirmed=0;r._observedClicks=[];}});
   reject(mode,x=>{const r=x[3];r.leaseHeld=false;});
  }
  return {positive,negative,total:positive+negative};
 }
 return {verify,selfTest};
}
const api=verifier();
if(typeof module!=='undefined'){
 module.exports=api;
 if(require.main===module){
  if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(api.selfTest()));
  else if(process.argv.length===4)console.log(JSON.stringify(api.verify(require('fs').readFileSync(process.argv[3],'utf8').trim().split(/\r?\n/).map(JSON.parse),process.argv[2])));
  else throw Error('usage: endurance-evidence.js --self-test | MODE FILE.jsonl');
 }
}
