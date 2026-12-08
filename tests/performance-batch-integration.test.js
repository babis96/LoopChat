'use strict';
// Candidate schema-2 end-to-end synthetic regression, not actual timings.
const {measureBatchCase}=require('./performance-batch-candidate.js');
const {verifyBatch}=require('./performance-batch-evidence.js');
const {verifyLog}=require('./performance-log.js');
function selfTest(){
 const expected={commit:'a'.repeat(40),baselineBlob:'b'.repeat(40),currentBlob:'c'.repeat(40)},id='12345678-1234-1234-1234-123456789012';
 const fixture=()=>({schema:2,method:'bounded-batches-v1',scope:'offline-emulator',run:id,environment:{...expected,api:34,model:'synthetic',fingerprint:'synthetic',webview:'synthetic',abi:'x86_64',interactive:true,foreground:true,charging:true,thermal:0,totalRamKiB:2000000,clockResolutionMs:1},sends:0,externalRequests:0,warmups:3,cases:[100,500,1000].map(pairs=>{let t=0;const read=ms=>()=>{t+=ms;return {turnCount:pairs*2,commandMatches:pairs,busy:true};};return measureBatchCase(pairs,read(8),read(4),()=>{t+=0.25;return {valid:true};},()=>({valid:true}),()=>Math.floor(t),1);}),resources:{pid:123,samples:['before','active','after'].map((phase,i)=>({phase,pid:123,pssKiB:10000+i,elapsedMs:1000+1000*i,cpuMs:10+i}))}});
 const prefix='12-08 22:00:00.123  123  456 I LoopChatQA: ',ins='Time: 3.14\nOK (1 test)\n';
 function log(r){const chunks=JSON.stringify(r).match(/.{1,700}/g);return chunks.map((c,i)=>prefix+'PERFORMANCE_CHUNK '+i+' '+c).concat(prefix+'PERFORMANCE_REPORT_PASS '+id+' '+chunks.length).join('\n');}
 function run(r,l=log(r),i=ins){return verifyLog(verifyBatch,i,l,expected);}
 let positive=0,negative=0;
 const r=fixture(),a=run(r);
 for(const c of a.cases){if(c.light.callsPerBatch!==128||c.fullVsOld!==0.5||c.light.medianBatchMeanMs!==0.25)throw Error('positive');positive++;}
 const cases=[x=>x.schema=1,x=>x.environment.currentBlob='d'.repeat(40),x=>x.cases[0].rounds[0].light.calls=1,x=>x.cases[1].rounds[8].light.totalMs=0,x=>x.cases[2].calibration.light.pop(),x=>x.resources.samples[1].pid=456,x=>x.externalRequests=1];
 function reject(fn){let rejected=false;try{fn();}catch(e){rejected=true;}if(!rejected)throw Error('negative '+negative);negative++;}
 for(const mutate of cases){const f=fixture();mutate(f);reject(()=>run(f));}
 reject(()=>run(r,log(r).replace('PERFORMANCE_CHUNK 1 ','PERFORMANCE_CHUNK 2 ')));
 reject(()=>run(r,log(r).split('\n').slice(0,-1).join('\n')));
 reject(()=>run(r,log(r),ins+'FAILURES!!!'));
 return {positive,negative,total:positive+negative};
}
module.exports={selfTest};
if(require.main===module)console.log('PASS: '+JSON.stringify(selfTest()));
