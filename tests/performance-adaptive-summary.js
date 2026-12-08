'use strict';
// Descriptive statistics for schema-2 batches, never individual-read latency.
const {verifyAdaptive}=require('./performance-adaptive-evidence.js');
function summarizeAdaptive(report){
 const checked=verifyAdaptive(report);
 const median=values=>{const s=[...values].sort((a,b)=>a-b),i=Math.floor(s.length/2);return s.length%2?s[i]:(s[i-1]+s[i])/2;};
 function compare(rows,a,b){
  const ratio=r=>(r[a].totalMs/r[a].calls)/(r[b].totalMs/r[b].calls);
  const values=rows.map(ratio);
  return {medianRatio:median(values),minRatio:Math.min(...values),maxRatio:Math.max(...values),faster:values.filter(x=>x<1).length,equal:values.filter(x=>x===1).length,slower:values.filter(x=>x>1).length,orders:['old-full-light','full-old-light'].map(order=>{const s=rows.filter(r=>r.order===order).map(ratio);return {order,count:s.length,medianRatio:median(s)};})};
 }
 const first=checked.resources[0],last=checked.resources.at(-1);
 return {scope:checked.scope,run:checked.run,method:checked.method,environment:report.environment,cases:report.cases.map((c,i)=>({pairs:c.pairs,statistics:checked.cases[i],fullVsOld:compare(c.rounds,'full','old'),lightVsFull:compare(c.rounds,'light','full'),measuredCalls:Object.fromEntries(['old','full','light'].map(k=>[k,c.rounds.reduce((n,r)=>n+r[k].calls,0)])),measuredBatchTotalMs:c.rounds.reduce((n,r)=>n+r.old.totalMs+r.full.totalMs+r.light.totalMs,0)})),resourceCheckpoint:{pid:first.pid,elapsedMs:last.elapsedMs-first.elapsedMs,cpuDeltaMs:last.cpuMs-first.cpuMs,pssDeltaKiB:last.pssKiB-first.pssKiB,samples:checked.resources},limits:'Single-run batch means include validation and loop overhead. No individual latency, statistical significance, renderer peak, battery use or live-device speed claim.'};
}
function selfTest(){
 const {measureAdaptiveBatchCase}=require('./performance-adaptive-batch.js');
 const fixture=()=>({schema:2,method:'bounded-batches-v2',scope:'offline-emulator',run:'12345678-1234-1234-1234-123456789012',environment:{commit:'a'.repeat(40),baselineBlob:'b'.repeat(40),currentBlob:'c'.repeat(40),api:34,model:'fixture',fingerprint:'fixture',webview:'fixture',abi:'x86_64',interactive:true,foreground:true,charging:true,thermal:0,totalRamKiB:2000000,clockResolutionMs:1},sends:0,externalRequests:0,warmups:3,cases:[100,500,1000].map(pairs=>{let t=0;const read=ms=>()=>{t+=ms;return {turnCount:pairs*2,commandMatches:pairs,busy:true};};return measureAdaptiveBatchCase(pairs,read(8),read(4),()=>{t+=0.25;return {valid:true};},()=>({valid:true}),()=>Math.floor(t),1);}),resources:{pid:100,samples:['before','active','after'].map((phase,i)=>({phase,pid:100,pssKiB:10000-i,elapsedMs:1000+1000*i,cpuMs:10+i}))}});
 let total=0;const ck=b=>{if(!b)throw Error('case '+total);total++;};
 let a=summarizeAdaptive(fixture());ck(a.cases.length===3);ck(a.cases[0].fullVsOld.medianRatio===0.5);ck(a.cases[0].lightVsFull.medianRatio===0.0625);ck(a.cases[2].measuredCalls.light===4608);ck(a.cases[1].fullVsOld.faster===9);ck(a.resourceCheckpoint.cpuDeltaMs===2);ck(a.resourceCheckpoint.pssDeltaKiB===-2);ck(a.resourceCheckpoint.elapsedMs===2000);
 let f=fixture();f.cases[0].rounds.forEach((r,i)=>{if(i%2){r.full.totalMs*=4;r.full.segments.forEach(s=>s.totalMs*=4);}});a=summarizeAdaptive(f);ck(a.cases[0].fullVsOld.faster===5);ck(a.cases[0].fullVsOld.slower===4);ck(a.cases[0].fullVsOld.orders[1].medianRatio===2);
 for(const mutate of [x=>x.schema=1,x=>x.cases[0].rounds[0].light.calls=1,x=>x.cases[1].rounds[0].old.totalMs=0,x=>x.resources.samples[2].cpuMs=0,x=>x.externalRequests=1]){f=fixture();mutate(f);let rejected=false;try{summarizeAdaptive(f);}catch(e){rejected=true;}ck(rejected);}
 return {total};
}
module.exports={summarizeAdaptive,selfTest};
if(require.main===module){
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest()));
 else if(process.argv.length===3)console.log(JSON.stringify(summarizeAdaptive(JSON.parse(require('fs').readFileSync(process.argv[2],'utf8')))));
 else throw Error('usage: performance-adaptive-summary.js --self-test | REPORT.json');
}
