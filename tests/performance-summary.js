'use strict';
// Descriptive paired timings, not inferential statistics or device certification.
const {verify}=require('./performance-evidence.js');
function summarize(report){
 const checked=verify(report);
 const median=a=>[...a].sort((a,b)=>a-b)[Math.floor(a.length/2)];
 function paired(rows,a,b){
  const ratios=rows.map(x=>x[a]/x[b]);
  const orders=['old-full-light','full-old-light'].map(order=>{
   const subset=rows.filter(x=>x.order===order).map(x=>x[a]/x[b]);
   const sorted=[...subset].sort((x,y)=>x-y),mid=Math.floor(sorted.length/2);
   return {order,count:subset.length,median:sorted.length%2?sorted[mid]:(sorted[mid-1]+sorted[mid])/2};
  });
  return {medianRatio:median(ratios),minRatio:Math.min(...ratios),maxRatio:Math.max(...ratios),faster:ratios.filter(x=>x<1).length,equal:ratios.filter(x=>x===1).length,slower:ratios.filter(x=>x>1).length,orders};
 }
 const first=report.resources.samples[0],last=report.resources.samples.at(-1);
 return {scope:checked.scope,run:checked.run,commit:report.environment.commit,api:report.environment.api,webview:report.environment.webview,comparison:report.cases.map((c,i)=>({pairs:c.pairs,fullVsOld:paired(c.rounds,'full','old'),lightVsFull:paired(c.rounds,'light','full'),medianOfLanes:checked.results[i]})),resourceCheckpoint:{pid:first.pid,elapsedMs:last.elapsedMs-first.elapsedMs,cpuDeltaMs:last.cpuMs-first.cpuMs,pssDeltaKiB:last.pssKiB-first.pssKiB,samples:checked.resources},limits:'Descriptive single-run JS timings; light is not a full inspection. App-process checkpoints are not renderer peak, battery use or device-wide memory.'};
}
function selfTest(){
 const fixture=()=>({schema:1,scope:'offline-emulator',run:'12345678-1234-1234-1234-123456789012',environment:{commit:'a'.repeat(40),baselineBlob:'b'.repeat(40),currentBlob:'c'.repeat(40),api:34,model:'fixture',fingerprint:'fixture',webview:'fixture',abi:'x86_64',interactive:true,foreground:true,charging:true,thermal:0,totalRamKiB:2000000,clockResolutionMs:0.1},sends:0,externalRequests:0,warmups:3,cases:[100,500,1000].map(pairs=>({pairs,articles:pairs*2,baselineMatches:pairs,currentMatches:pairs,busy:true,lightValid:true,rounds:Array.from({length:9},(_,seq)=>({seq,order:seq%2?'full-old-light':'old-full-light',old:10,full:5,light:1}))})),resources:{pid:100,samples:['before','active','after'].map((phase,i)=>({phase,pid:100,pssKiB:10000-i,elapsedMs:1000+1000*i,cpuMs:10+i}))}});
 let n=0;function ck(b){if(!b)throw Error('case '+n);n++;}
 let a=summarize(fixture());ck(a.comparison.length===3);ck(a.comparison[0].fullVsOld.medianRatio===0.5);ck(a.comparison[2].lightVsFull.medianRatio===0.2);ck(a.comparison[1].fullVsOld.faster===9);ck(a.comparison[1].fullVsOld.slower===0);ck(a.resourceCheckpoint.pssDeltaKiB===-2);ck(a.resourceCheckpoint.cpuDeltaMs===2);ck(a.resourceCheckpoint.elapsedMs===2000);
 let f=fixture();f.cases[0].rounds.forEach((x,i)=>x.full=i%2?20:5);a=summarize(f);let c=a.comparison[0].fullVsOld;ck(c.faster===5&&c.slower===4);ck(c.orders[0].median===0.5&&c.orders[1].median===2);ck(c.medianRatio===0.5&&c.maxRatio===2);
 f=fixture();f.cases[0].rounds.forEach(x=>x.full=x.old);ck(summarize(f).comparison[0].fullVsOld.equal===9);
 f=fixture();f.cases[0].rounds.forEach((x,i)=>{x.old=10+i*10;x.full=2*x.old});ck(summarize(f).comparison[0].fullVsOld.slower===9);
 for(const mutate of [x=>x.externalRequests=1,x=>x.cases[0].rounds.pop(),x=>x.resources.samples[2].cpuMs=0,x=>x.cases[1].rounds[0].full=0]){f=fixture();mutate(f);let rejected=false;try{summarize(f)}catch(e){rejected=true;}ck(rejected);}
 return {total:n};
}
module.exports={summarize,selfTest};
if(require.main===module){
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest()));
 else if(process.argv.length===3)console.log(JSON.stringify(summarize(JSON.parse(require('fs').readFileSync(process.argv[2],'utf8')))));
 else throw Error('usage: performance-summary.js --self-test | REPORT.json');
}
