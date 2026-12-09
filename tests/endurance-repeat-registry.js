'use strict';
// A registry of independent pilot records, never a concatenated endurance certificate.
const {summarizeRepeat}=require('./endurance-repeat-summary.js');
function verifyRegistry(entries,expected){
 if(!Array.isArray(entries)||!Array.isArray(expected)||entries.length!==expected.length||!entries.length)throw Error('registry size');
 const runs=new Map(),jobs=new Set(),sessions=new Set(),uuids=new Set(),modes=new Set();
 const pilots=entries.map((record,i)=>{
  const e=expected[i];
  if(!e||!Number.isSafeInteger(e.workflowRun)||e.workflowRun<=0||!Number.isSafeInteger(e.job)||e.job<=0||!/^\w{40}$/.test(e.commit)||! /^[a-f0-9]{40}$/.test(e.commit))throw Error('expected identity');
  if(!record||record.workflowRun!==e.workflowRun||record.job!==e.job||record.commit!==e.commit||record.summary?.mode!==e.mode)throw Error('archive identity');
  // Multi-job workflows are explicitly marked in independently supplied metadata.
  // A run ID alone is not an execution identity for that case.
  if((e.multiJob!==undefined&&e.multiJob!==true)||(record.multiJob!==undefined&&record.multiJob!==true)||e.multiJob!==record.multiJob)throw Error('multi-job identity');
  if(jobs.has(e.job))throw Error('repeated execution');
  const group=runs.get(e.workflowRun);
  if(group){
   if(e.multiJob!==true||!group.multiJob||group.commit!==e.commit||group.modes.has(e.mode))throw Error('repeated execution');
   group.modes.add(e.mode);
  }else runs.set(e.workflowRun,{multiJob:e.multiJob===true,commit:e.commit,modes:new Set([e.mode])});
  jobs.add(e.job);
  const s=summarizeRepeat(record.instrumentation,record.nativeLog,e.mode);
  // Compare all JSON fields independently of insertion order.
  function canonical(x){return x===null||typeof x!=='object'?JSON.stringify(x):Array.isArray(x)?'['+x.map(canonical).join(',')+']':'{'+Object.keys(x).sort().map(k=>JSON.stringify(k)+':'+canonical(x[k])).join(',')+'}';}
  if(canonical(s)!==canonical(record.summary))throw Error('summary mismatch');
  if(sessions.has(s.session)||uuids.has(s.run))throw Error('reused pilot identity');
  sessions.add(s.session);uuids.add(s.run);modes.add(s.mode);
  return {workflowRun:e.workflowRun,job:e.job,commit:e.commit,...(e.multiJob===true?{multiJob:true}:{}),...s};
 });
 return {pilots,distinctProfiles:modes.size,scope:'independent offline pilots',continuousEnduranceCertified:false};
}
function selfTest(record){
 const e={workflowRun:48186929795,job:147904340438,commit:'38aa2f2b85153dd69411ee337a2e7a6efed15b45',mode:'foreground-repeat-pilot'};
 let n=0;const ck=b=>{if(!b)throw Error('case '+n);n++;};
 const clone=x=>JSON.parse(JSON.stringify(x));
 const good=verifyRegistry([record],[e]);ck(good.pilots[0].confirmed===4);ck(good.distinctProfiles===1);ck(!good.continuousEnduranceCertified);
 const bad=[r=>r.workflowRun++,r=>r.job++,r=>r.commit='a'.repeat(40),r=>r.summary.mode='screen-off-repeat-pilot',r=>r.summary.confirmed=5,r=>r.summary.maxGapMs=0,r=>r.nativeLog=r.nativeLog.replace('OWNED_ENDURANCE_REPEAT_PASS','missing'),r=>r.instrumentation='OK (1 test)'];
 for(const mutate of bad){const r=clone(record);mutate(r);let rejected=false;try{verifyRegistry([r],[e]);}catch(err){rejected=true;}ck(rejected);}
 for(const [rs,es] of [[[record,record],[e,e]],[[record],[]],[[],[]],[[record],[{...e,mode:'foreground'}]]]){let rejected=false;try{verifyRegistry(rs,es);}catch(err){rejected=true;}ck(rejected);}
 const copy={...record,workflowRun:e.workflowRun+1,job:e.job+1};
 let rejected=false;try{verifyRegistry([record,copy],[e,{...e,workflowRun:copy.workflowRun,job:copy.job}]);}catch(err){rejected=true;}ck(rejected);
 return {total:n};
}
module.exports={verifyRegistry,selfTest};
if(require.main===module){
 const fs=require('fs');
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest(JSON.parse(fs.readFileSync('docs/endurance-repeat-48186929795.json','utf8')))));
 else throw Error('usage: endurance-repeat-registry.js --self-test');
}
