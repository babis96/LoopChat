'use strict';
const {verify}=require('./performance-evidence.js');
function verifyAdaptive(report){
 const req=(b,msg)=>{if(!b)throw Error(msg);};
 req(report&&report.schema===2&&report.method==='bounded-batches-v2','method');
 const res=report.environment?.clockResolutionMs,min=Math.max(20*res,5),target=4*min;
 req(Number.isFinite(res)&&res>0&&target<=5000,'clock');
 req(Array.isArray(report.cases)&&report.cases.length===3,'cases');
 const lanes=['old','full','light'];
 const valid=(s,n)=>s&&s.calls===n&&Number.isSafeInteger(n)&&n>=1&&n<=8192&&Number.isFinite(s.totalMs)&&s.totalMs>=0&&s.totalMs<=5000;
 const enough=(total,n)=>total>=Math.max(min,20*res*n);
 const projected={...report,schema:1,cases:report.cases.map(c=>{
  const counts={};let budget=0;
  for(const k of lanes){
   const trials=c.calibration?.[k];req(Array.isArray(trials)&&trials.length>=1&&trials.length<=14,'calibration');
   trials.forEach((s,i)=>{req(valid(s,2**i),'calibration segment');req(i===trials.length-1?s.totalMs>=target:s.totalMs<target,'calibration stop');budget+=s.totalMs;});
   counts[k]=trials.at(-1).calls;
  }
  req(Array.isArray(c.rounds)&&c.rounds.length===9,'rounds');
  return {...c,rounds:c.rounds.map(v=>{const out={seq:v.seq,order:v.order};for(const k of lanes){
   const group=v[k],s=group?.segments;req(Array.isArray(s)&&s.length>=1&&s.length<=14,'segments');
   let calls=0,total=0;
   s.forEach((x,i)=>{req(valid(x,counts[k]*2**i),'segment');calls+=x.calls;total+=x.totalMs;req(total<=5000,'group budget');req(i===s.length-1?enough(total,i+1):!enough(total,i+1),'group stop');});
   req(group.calls===calls&&group.totalMs===total,'group totals');budget+=total;req(budget<=90000,'case budget');out[k]=total;
  }return out;})};
 })};
 const checked=verify(projected);
 function stats(a){const s=[...a].sort((a,b)=>a-b);return {medianBatchMeanMs:s[4],p90BatchMeanMs:s[8],minBatchMeanMs:s[0],maxBatchMeanMs:s[8]};}
 const cases=report.cases.map(c=>{const out={pairs:c.pairs};for(const k of lanes){out[k]={calibratedCalls:c.calibration[k].at(-1).calls,measuredCalls:c.rounds.reduce((n,r)=>n+r[k].calls,0),segments:c.rounds.reduce((n,r)=>n+r[k].segments.length,0),...stats(c.rounds.map(r=>r[k].totalMs/r[k].calls))};}out.fullVsOld=out.full.medianBatchMeanMs/out.old.medianBatchMeanMs;out.lightVsFull=out.light.medianBatchMeanMs/out.full.medianBatchMeanMs;return out;});
 return {scope:checked.scope,run:checked.run,method:report.method,cases,resources:checked.resources,limits:'All timed segments included; batch means include validation and loop overhead, not individual latency or bridge timing.'};
}
function selfTest(){
 const {measureAdaptiveBatchCase}=require('./performance-adaptive-batch.js');
 const {verifyLog}=require('./performance-log.js');
 const expected={commit:'a'.repeat(40),baselineBlob:'b'.repeat(40),currentBlob:'c'.repeat(40)},id='12345678-1234-1234-1234-123456789012';
 const fixture=(vary=false)=>({schema:2,method:'bounded-batches-v2',scope:'offline-emulator',run:id,environment:{...expected,api:34,model:'fixture',fingerprint:'fixture',webview:'fixture',abi:'x86_64',interactive:true,foreground:true,charging:true,thermal:0,totalRamKiB:2000000,clockResolutionMs:1},sends:0,externalRequests:0,warmups:3,cases:[100,500,1000].map(pairs=>{let t=0,n=0;const read=ms=>()=>{t+=ms;return {turnCount:pairs*2,commandMatches:pairs,busy:true};};return measureAdaptiveBatchCase(pairs,read(8),read(4),()=>{n++;t+=vary&&n>1026?0.015625:0.25;return {valid:true};},()=>({valid:true}),()=>Math.floor(t),1);}),resources:{pid:123,samples:['before','active','after'].map((phase,i)=>({phase,pid:123,pssKiB:10000+i,elapsedMs:1000+1000*i,cpuMs:10+i}))}});
 let total=0;const ck=b=>{if(!b)throw Error('case '+total);total++;};
 const a=verifyAdaptive(fixture());ck(a.cases.length===3);ck(a.cases[0].fullVsOld===0.5);ck(a.cases[0].light.medianBatchMeanMs===0.25);ck(verifyAdaptive(fixture(true)).cases[0].light.segments>9);
 const r=fixture(true),chunks=JSON.stringify(r).match(/.{1,700}/g),prefix='12-08 22:00:00.123  123  456 I LoopChatQA: ',log=chunks.map((s,i)=>prefix+'PERFORMANCE_CHUNK '+i+' '+s).concat(prefix+'PERFORMANCE_REPORT_PASS '+id+' '+chunks.length).join('\n');
 ck(verifyLog(verifyAdaptive,'Time: 3.14\nOK (1 test)\n',log,expected).run===id);
 for(const mutate of [x=>x.method='bounded-batches-v1',x=>x.schema=1,x=>x.environment.clockResolutionMs=0,x=>x.cases[0].calibration.light.pop(),x=>x.cases[0].calibration.light[0].totalMs=80,x=>x.cases[0].rounds[0].light.segments.pop(),x=>x.cases[0].rounds[0].light.calls++,x=>x.cases[0].rounds[0].light.totalMs++,x=>x.cases[0].rounds[0].light.segments[0].calls++,x=>x.cases[0].rounds[0].light.segments[0].totalMs=NaN,x=>x.cases[0].rounds.pop(),x=>x.cases[0].rounds[1].order='old-full-light',x=>x.cases[0].currentMatches=0,x=>x.externalRequests=1,x=>x.resources.samples[2].cpuMs=0]){const f=fixture(true);mutate(f);let rejected=false;try{verifyAdaptive(f);}catch(e){rejected=true;}ck(rejected);}
 return {total};
}
module.exports={verifyAdaptive,selfTest};
if(require.main===module)console.log('PASS: '+JSON.stringify(selfTest()));
