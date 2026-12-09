'use strict';
// Recheck the retained registry with the raw archives. Provenance is not authentication.
const {verifyRegistry}=require('./endurance-repeat-registry.js');
function archivePath(e){
 if(!e||!Number.isSafeInteger(e.workflowRun)||e.workflowRun<=0||!Number.isSafeInteger(e.job)||e.job<=0||(e.multiJob!==undefined&&e.multiJob!==true))throw Error('run identity');
 return 'docs/endurance-repeat-'+e.workflowRun+(e.multiJob===true?'-'+e.job:'')+'.json';
}
function checkArchivedRegistry(manifest,read){
 if(!manifest||!Array.isArray(manifest.expected)||!manifest.expected.length||typeof read!=='function')throw Error('manifest');
 const records=manifest.expected.map(e=>{
  return JSON.parse(read(archivePath(e)));
 });
 const result=verifyRegistry(records,manifest.expected);
 function canonical(x){return x===null||typeof x!=='object'?JSON.stringify(x):Array.isArray(x)?'['+x.map(canonical).join(',')+']':'{'+Object.keys(x).sort().map(k=>JSON.stringify(k)+':'+canonical(x[k])).join(',')+'}';}
 if(canonical(result)!==canonical(manifest.registry))throw Error('saved registry mismatch');
 return result;
}
function selfTest(manifest,read){
 let total=0;const ck=b=>{if(!b)throw Error('case '+total);total++;};
 const clone=x=>JSON.parse(JSON.stringify(x));
 const result=checkArchivedRegistry(manifest,read);
 ck(result.distinctProfiles>=2);ck(result.pilots.length===manifest.expected.length);ck(result.continuousEnduranceCertified===false);
 for(const mutate of [x=>x.expected[0].workflowRun='../../foreign',x=>x.expected[0].job++,x=>x.registry.continuousEnduranceCertified=true,x=>x.registry.distinctProfiles++,x=>x.registry.pilots[0].confirmed++,x=>x.expected.push(x.expected[0]),x=>x.expected=[]]){
  const m=clone(manifest);mutate(m);let reject=false;try{checkArchivedRegistry(m,read)}catch(e){reject=true;}ck(reject);
 }
 let reject=false;try{checkArchivedRegistry(manifest,()=>'{invalid')}catch(e){reject=true;}ck(reject);
 const reversed=clone(manifest);reversed.expected.reverse();reversed.registry.pilots.reverse();ck(checkArchivedRegistry(reversed,read).pilots[0].workflowRun===reversed.expected[0].workflowRun);
 // Synthetic metadata exercise using two distinct retained log fixtures.
 // The altered identities are not claims about the original executions.
 const first=manifest.expected[0],second=manifest.expected.find(e=>e.mode!==first.mode);
 if(!second)throw Error('distinct fixtures required');
 const expected=[first,second].map((e,i)=>({workflowRun:900000001,job:900000010+i,commit:'a'.repeat(40),mode:e.mode,multiJob:true}));
 const records=[first,second].map((e,i)=>({...JSON.parse(read(archivePath(e))),workflowRun:expected[i].workflowRun,job:expected[i].job,commit:expected[i].commit,multiJob:true}));
 const grouped={expected,registry:verifyRegistry(records,expected)};
 const fakeRead=p=>{const i=expected.findIndex(e=>archivePath(e)===p);if(i<0)throw Error('unknown synthetic archive');return JSON.stringify(records[i]);};
 ck(checkArchivedRegistry(grouped,fakeRead).distinctProfiles===2);ck(grouped.registry.pilots.every(p=>p.multiJob===true));ck(archivePath(expected[0])!==archivePath(expected[1]));
 for(const mutate of [(r,e)=>{r[1].job=e[1].job=e[0].job;},(r,e)=>{r[1].commit=e[1].commit='b'.repeat(40);},(r,e)=>{delete r[1].multiJob;delete e[1].multiJob;},(r,e)=>{delete r[0].multiJob;},(r,e)=>{r[1].summary.mode=e[1].mode=e[0].mode;},(r,e)=>{r[1].multiJob=e[1].multiJob=false;}]){
  const rs=clone(records),es=clone(expected);mutate(rs,es);let rejected=false;try{verifyRegistry(rs,es)}catch(err){rejected=true;}ck(rejected);
 }
 let badPath=false;try{archivePath({...expected[0],job:'../foreign'})}catch(err){badPath=true;}ck(badPath);
 return {total};
}
module.exports={archivePath,checkArchivedRegistry,selfTest};
if(require.main===module){
 const fs=require('fs'),read=p=>fs.readFileSync(p,'utf8'),manifest=JSON.parse(read('docs/endurance-repeat-registry.json'));
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest(manifest,read)));
 else if(process.argv.length===2)console.log(JSON.stringify(checkArchivedRegistry(manifest,read)));
 else throw Error('usage: endurance-repeat-archive-check.js [--self-test]');
}
