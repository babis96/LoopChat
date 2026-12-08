'use strict';
// Integrated synthetic regression only. Never report these timings as device measurements.
const {verify}=require('./performance-evidence.js');
const {measurePairCase}=require('../app/src/androidTest/assets/performance-paired.js');
const {verifyLog}=require('./performance-log.js');
function selfTest(){
 const id='12345678-1234-1234-1234-123456789012';
 const expected={commit:'a'.repeat(40),baselineBlob:'b'.repeat(40),currentBlob:'c'.repeat(40)};
 const environment={...expected,api:34,model:'synthetic',fingerprint:'synthetic',webview:'synthetic',abi:'x86_64',interactive:true,foreground:true,charging:true,thermal:0,totalRamKiB:2000000,clockResolutionMs:1};
 const cases=[100,500,1000].map(pairs=>{
  let time=0;const read=dt=>()=>{time+=dt;return {turnCount:pairs*2,commandMatches:pairs,busy:true};};
  return measurePairCase(pairs,read(8),read(4),()=>{time+=2;return {valid:true};},()=>({valid:true}),()=>time,1);
 });
 const report={schema:1,scope:'offline-emulator',run:id,environment,sends:0,externalRequests:0,warmups:3,cases,resources:{pid:123,samples:['before','active','after'].map((phase,i)=>({phase,pid:123,pssKiB:10000+i,elapsedMs:1000+1000*i,cpuMs:10+i}))}};
 const prefix='12-08 22:00:00.123  123  456 I LoopChatQA: ';
 function run(r){
  const chunks=JSON.stringify(r).match(/.{1,700}/g);
  const log=chunks.map((x,i)=>prefix+'PERFORMANCE_CHUNK '+i+' '+x).concat(prefix+'PERFORMANCE_REPORT_PASS '+id+' '+chunks.length).join('\n');
  return verifyLog(verify,'Time: 3.14\nOK (1 test)\n',log,expected);
 }
 let positive=0,negative=0;
 const result=run(report);
 for(let i=0;i<3;i++){const c=result.results[i];if(c.pairs!==[100,500,1000][i]||c.fullVsOld!==0.5||c.lightVsFull!==0.5)throw Error('integration '+i);positive++;}
 for(const mutate of [x=>x.environment.currentBlob='d'.repeat(40),x=>x.cases[0].rounds[0].light=0,x=>x.cases[2].currentMatches=999,x=>x.resources.samples[2].cpuMs=0,x=>x.externalRequests=1]){
  const f=JSON.parse(JSON.stringify(report));mutate(f);let rejected=false;try{run(f);}catch(e){rejected=true;}if(!rejected)throw Error('negative '+negative);negative++;
 }
 return {positive,negative,total:positive+negative};
}
module.exports={selfTest};
if(require.main===module)console.log('PASS: '+JSON.stringify(selfTest()));
