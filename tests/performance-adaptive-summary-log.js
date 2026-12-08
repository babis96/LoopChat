'use strict';
// Accept only a complete schema-2 native report bound to actual checkout identities.
const {verifyLog}=require('./performance-log.js');
const {summarizeAdaptive}=require('./performance-adaptive-summary.js');
function summarizeLog(instrumentation,log,expected){return verifyLog(summarizeAdaptive,instrumentation,log,expected);}
function selfTest(){
 const {measureAdaptiveBatchCase}=require('./performance-adaptive-batch.js');
 const id='12345678-1234-1234-1234-123456789012',expected={commit:'a'.repeat(40),baselineBlob:'b'.repeat(40),currentBlob:'c'.repeat(40)};
 const fixture=()=>({schema:2,method:'bounded-batches-v2',scope:'offline-emulator',run:id,environment:{...expected,api:34,model:'fixture',fingerprint:'fixture',webview:'fixture',abi:'x86_64',interactive:true,foreground:true,charging:true,thermal:0,totalRamKiB:2000000,clockResolutionMs:1},sends:0,externalRequests:0,warmups:3,cases:[100,500,1000].map(pairs=>{let t=0;const read=ms=>()=>{t+=ms;return {turnCount:pairs*2,commandMatches:pairs,busy:true};};return measureAdaptiveBatchCase(pairs,read(8),read(4),()=>{t+=0.25;return {valid:true};},()=>({valid:true}),()=>Math.floor(t),1);}),resources:{pid:123,samples:['before','active','after'].map((phase,i)=>({phase,pid:123,pssKiB:10000+i,elapsedMs:1000+1000*i,cpuMs:10+i}))}});
 const prefix='12-08 22:00:00.123  123  456 I LoopChatQA: ',ins='Time: 3.14\nOK (1 test)\n';
 function log(r){const chunks=JSON.stringify(r).match(/.{1,700}/g);return chunks.map((c,i)=>prefix+'PERFORMANCE_CHUNK '+i+' '+c).concat(prefix+'PERFORMANCE_REPORT_PASS '+id+' '+chunks.length).join('\n');}
 let total=0;const ck=b=>{if(!b)throw Error('case '+total);total++;};
 const report=fixture(),raw=log(report),result=summarizeLog(ins,raw,expected);ck(result.cases.length===3);ck(result.cases[2].fullVsOld.medianRatio===0.5);ck(result.cases[0].measuredCalls.light===4608);
 const bad=[()=>summarizeLog(ins,raw,{...expected,commit:'d'.repeat(40)}),()=>summarizeLog(ins,raw.split('\n').slice(0,-1).join('\n'),expected),()=>summarizeLog(ins+'FAILURES!!!',raw,expected),()=>summarizeLog(ins,raw.replace('123  456','124  456'),expected),()=>{const f=fixture();f.cases[1].rounds[0].light.totalMs=0;return summarizeLog(ins,log(f),expected);},()=>{const f=fixture();f.schema=1;return summarizeLog(ins,log(f),expected);}];
 for(const fn of bad){let rejected=false;try{fn();}catch(e){rejected=true;}ck(rejected);}
 return {total};
}
module.exports={summarizeLog,selfTest};
if(require.main===module){
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest()));
 else if(process.argv.length===7){const fs=require('fs');console.log(JSON.stringify(summarizeLog(fs.readFileSync(process.argv[2],'utf8'),fs.readFileSync(process.argv[3],'utf8'),{commit:process.argv[4],baselineBlob:process.argv[5],currentBlob:process.argv[6]})));}
 else throw Error('usage: performance-adaptive-summary-log.js --self-test | INSTRUMENTATION LOGCAT COMMIT BASELINE_BLOB CURRENT_BLOB');
}
