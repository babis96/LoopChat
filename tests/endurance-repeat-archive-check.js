'use strict';
// Recheck the retained registry with the raw archives. Provenance is not authentication.
const {verifyRegistry}=require('./endurance-repeat-registry.js');
function checkArchivedRegistry(manifest,read){
 if(!manifest||!Array.isArray(manifest.expected)||!manifest.expected.length||typeof read!=='function')throw Error('manifest');
 const records=manifest.expected.map(e=>{
  if(!e||!Number.isSafeInteger(e.workflowRun)||e.workflowRun<=0)throw Error('run identity');
  return JSON.parse(read('docs/endurance-repeat-'+e.workflowRun+'.json'));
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
 return {total};
}
module.exports={checkArchivedRegistry,selfTest};
if(require.main===module){
 const fs=require('fs'),read=p=>fs.readFileSync(p,'utf8'),manifest=JSON.parse(read('docs/endurance-repeat-registry.json'));
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest(manifest,read)));
 else if(process.argv.length===2)console.log(JSON.stringify(checkArchivedRegistry(manifest,read)));
 else throw Error('usage: endurance-repeat-archive-check.js [--self-test]');
}
