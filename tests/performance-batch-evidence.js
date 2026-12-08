'use strict';
// Candidate schema 2: raw batch durations and counts, not fabricated single timings.
const {verify}=require('./performance-evidence.js');
function verifyBatch(report){
 const req=(b,msg)=>{if(!b)throw Error(msg);};
 req(report&&report.schema===2&&report.method==='bounded-batches-v1','schema');
 const resolution=report.environment?.clockResolutionMs,min=Math.max(20*resolution,5);
 req(Number.isFinite(resolution)&&resolution>0&&min<=5000,'clock');
 req(Array.isArray(report.cases)&&report.cases.length===3,'cases');
 const lanes=['old','full','light'];
 const valid=(b,n)=>b&&b.calls===n&&Number.isSafeInteger(n)&&n>=1&&n<=1024&&Number.isFinite(b.totalMs)&&b.totalMs>=0&&b.totalMs<=5000;
 // Reuse schema-1 identity, resource, parity and order checks with raw batch
 // totals only. Discard its timing results; derive per-call batch means below.
 const projected={...report,schema:1,cases:report.cases.map(c=>{
  const counts={};let measuredTotal=0;
  for(const k of lanes){
   const trials=c.calibration?.[k];req(Array.isArray(trials)&&trials.length>=1&&trials.length<=11,'calibration');
   trials.forEach((b,i)=>{req(valid(b,2**i),'calibration batch');measuredTotal+=b.totalMs;req(i===trials.length-1?b.totalMs>=min:b.totalMs<min,'calibration stop');});
   counts[k]=trials.at(-1).calls;
  }
  req(Array.isArray(c.rounds)&&c.rounds.length===9,'rounds');
  return {...c,rounds:c.rounds.map(v=>{const x={seq:v.seq,order:v.order};for(const k of lanes){req(valid(v[k],counts[k])&&v[k].totalMs>=min,'measured batch');x[k]=v[k].totalMs;measuredTotal+=x[k];req(measuredTotal<=90000,'case budget');}return x;})};
 })};
 const checked=verify(projected);
 function stats(a){const s=[...a].sort((a,b)=>a-b);return {medianBatchMeanMs:s[4],p90BatchMeanMs:s[8],minBatchMeanMs:s[0],maxBatchMeanMs:s[8]};}
 const cases=report.cases.map(c=>{
  const out={pairs:c.pairs};
  for(const k of lanes){out[k]={callsPerBatch:c.calibration[k].at(-1).calls,...stats(c.rounds.map(x=>x[k].totalMs/x[k].calls))};}
  out.fullVsOld=out.full.medianBatchMeanMs/out.old.medianBatchMeanMs;out.lightVsFull=out.light.medianBatchMeanMs/out.full.medianBatchMeanMs;return out;
 });
 return {scope:checked.scope,run:checked.run,method:report.method,cases,resources:checked.resources,limits:'Batch means include validation and loop overhead; not individual-call latency or bridge timing.'};
}
function selfTest(){
 const {measureBatchCase}=require('./performance-batch-candidate.js');
 const fixture=()=>({schema:2,method:'bounded-batches-v1',scope:'offline-emulator',run:'12345678-1234-1234-1234-123456789012',environment:{commit:'a'.repeat(40),baselineBlob:'b'.repeat(40),currentBlob:'c'.repeat(40),api:34,model:'fixture',fingerprint:'fixture',webview:'fixture',abi:'x86_64',interactive:true,foreground:true,charging:true,thermal:0,totalRamKiB:2000000,clockResolutionMs:1},sends:0,externalRequests:0,warmups:3,cases:[100,500,1000].map(pairs=>{let t=0;const read=ms=>()=>{t+=ms;return {turnCount:pairs*2,commandMatches:pairs,busy:true};};return measureBatchCase(pairs,read(8),read(4),()=>{t+=0.25;return {valid:true};},()=>({valid:true}),()=>Math.floor(t),1);}),resources:{pid:100,samples:['before','active','after'].map((phase,i)=>({phase,pid:100,pssKiB:10000+i,elapsedMs:1000+1000*i,cpuMs:10+i}))}});
 let total=0;const ck=b=>{if(!b)throw Error('case '+total);total++;};
 const a=verifyBatch(fixture());ck(a.cases.length===3);ck(a.cases[0].fullVsOld===0.5);ck(a.cases[0].light.medianBatchMeanMs===0.25);ck(a.cases[0].light.callsPerBatch===128);
 for(const mutate of [x=>x.schema=1,x=>x.method='',x=>x.environment.clockResolutionMs=0,x=>x.cases[0].calibration.light.pop(),x=>x.cases[0].calibration.light[0].calls=2,x=>x.cases[0].calibration.light[0].totalMs=20,x=>x.cases[0].rounds[0].light.calls=64,x=>x.cases[0].rounds[0].light.totalMs=0,x=>x.cases[0].rounds[0].light.totalMs=5001,x=>x.cases[0].rounds[0].light.totalMs=NaN,x=>x.cases[0].rounds.pop(),x=>x.cases[0].rounds[1].order='old-full-light',x=>x.cases[0].currentMatches=0,x=>x.externalRequests=1,x=>x.resources.samples[2].cpuMs=0,x=>x.cases[0].rounds.forEach(row=>['old','full','light'].forEach(k=>row[k].totalMs=5000))]){const f=fixture();mutate(f);let rejected=false;try{verifyBatch(f);}catch(e){rejected=true;}ck(rejected);}
 return {total};
}
module.exports={verifyBatch,selfTest};
if(require.main===module)console.log('PASS: '+JSON.stringify(selfTest()));
