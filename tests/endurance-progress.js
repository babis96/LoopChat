'use strict';
// Candidate offline-fixture acceptance gate. Never infer live service progress.
// Explicit caller-supplied maxGapMs; no default or modification of smoke contract.
function progress(verify, rows, mode, maxGapMs){
 if(!['foreground','screen-off','multitasking','mixed'].includes(mode))throw Error('full endurance modes only');
 if(!Number.isSafeInteger(maxGapMs)||maxGapMs<=0)throw Error('explicit positive gap budget required');
 const verified=verify(rows,mode);
 const phase=x=>!x.interactive?'screen-off':x.foreground?'foreground':'multitasking';
 const segments=[];
 let s=null;
 for(let i=0;i<rows.length-1;i++){
  const x=rows[i],p=rows[i-1],kind=phase(x);
  if(!s||s.phase!==kind){s={phase:kind,start:x.elapsed,end:x.elapsed,receipts:0,lastLower:null,maxGap:0};segments.push(s);continue;}
  s.end=x.elapsed;
  if(x.confirmed>p.confirmed){
   // Confirmation happened somewhere between p and x. Use the conservative upper bound.
   s.maxGap=Math.max(s.maxGap,x.elapsed-(s.lastLower===null?s.start:s.lastLower));
   s.lastLower=p.elapsed;s.receipts+=x.confirmed-p.confirmed;
  }
 }
 for(const s of segments){
  s.maxGap=Math.max(s.maxGap,s.end-(s.lastLower===null?s.start:s.lastLower));
  if(!s.receipts||s.maxGap>maxGapMs)throw Error('insufficient active receipt progress: '+s.phase);
 }
 return {verified,maxGapMs,segments:segments.map(({phase,receipts,maxGap})=>({phase,receipts,maxGap}))};
}
function selfTest(verify){
 const id=n=>'12345678-1234-1234-1234-'+String(n).padStart(12,'0'),route='/c/qa-endurance-'+id(6);
 const budget=3600000;
 function fixture(mode,variant){
  const steps=mode==='mixed'?2882:960;let n=0;
  return Array.from({length:steps+2},(_,i)=>{
   const done=i===steps+1,part=mode==='mixed'?Math.min(2,Math.floor(i/961)):0,kind=mode==='mixed'?['foreground','screen-off','multitasking'][part]:mode,offset=mode==='mixed'?i-part*961:i;
   if(variant==='periodic'&&!done&&offset>0&&offset%60===0)n++;
   if(variant==='boundary'&&mode==='mixed'&&!done&&(i===961||i===1922))n++;
   if(done&&n===0)n=1;
   return {schema:1,scope:'offline-fixture',mode,seq:i,event:i===0?'start':done?'finish':'sample',run:id(1),session:id(2),process:id(3),view:id(4),lease:id(5),route,elapsed:1000+30000*i,reads:Math.min(i,steps),attempts:n,confirmed:n,clicks:n,_observedClicks:Array.from({length:n},(_,j)=>id(100+j)),manualRecoveries:0,wrongRoutes:0,duplicateClicks:0,failures:0,journalSession:id(2),journalRoute:route,journalAttempts:n,journalConfirmed:n,journalActive:!done,interactive:kind!=='screen-off',foreground:kind==='foreground',leaseHeld:!done,active:!done,terminal:done?'COMPLETED':''};
  });
 }
 let positive=0,negative=0;
 function rejects(fn){let rejected=false;try{fn();}catch(e){rejected=true;}if(!rejected)throw Error('negative accepted '+negative);negative++;}
 for(const mode of ['foreground','screen-off','multitasking','mixed']){
  const rows=fixture(mode,'periodic');const got=progress(verify,rows,mode,budget);
  if(got.segments.length!==(mode==='mixed'?3:1)||got.segments.some(s=>s.receipts<1||s.maxGap>budget))throw Error('periodic fixture failed');positive++;
  const terminalOnly=fixture(mode,'terminal');
  if(verify(terminalOnly,mode).confirmed!==1)throw Error('baseline behavior changed');
  rejects(()=>progress(verify,terminalOnly,mode,budget));
  rejects(()=>progress(verify,rows,mode,1800000));
  rejects(()=>progress(verify,rows,mode,undefined));
 }
 rejects(()=>progress(verify,fixture('mixed','boundary'),'mixed',budget));
 rejects(()=>progress(verify,fixture('foreground','periodic'),'foreground-smoke',budget));
 rejects(()=>progress(verify,fixture('foreground','periodic'),'foreground',Infinity));
 return {positive,negative,total:positive+negative};
}
if(typeof module!=='undefined'){
 const {verify}=require('./endurance-evidence.js');
 module.exports={progress,selfTest};
 if(require.main===module){
  if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest(verify)));
  else if(process.argv.length===5)console.log(JSON.stringify(progress(verify,require('fs').readFileSync(process.argv[4],'utf8').trim().split(/\r?\n/).map(JSON.parse),process.argv[2],Number(process.argv[3]))));
  else throw Error('usage: endurance-progress.js --self-test | MODE MAX_GAP_MS FILE.jsonl');
 }
}
