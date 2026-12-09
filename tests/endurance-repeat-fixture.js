'use strict';
// Test-only local fixture state machine; no production driver, network, or timer.
const {fixtureLedger}=require('../app/src/androidTest/assets/endurance-ledger.js');
function repeatedFixture(limit=4,ledger=fixtureLedger()){
 if(!Number.isSafeInteger(limit)||limit<2||limit>291)throw Error('fixture limit');
 let stage='held',errors=0;
 function invalid(){errors++;return false;}
 function release(){if(stage!=='held'||errors||ledger.errors)return invalid();stage='ready';return true;}
 function click(payload){
  const valid=ledger.click(payload);
  if(!valid||stage!=='ready'||errors||ledger.sendCount>limit)return invalid();
  stage='working';return true;
 }
 function settle(){
  if(stage!=='working'||errors||ledger.errors)return invalid();
  stage=ledger.sendCount===limit?'complete':'held';return true;
 }
 function prompt(){if(stage!=='held'&&stage!=='ready')throw Error('prompt unavailable');return ledger.prompt(ledger.sendCount+1);}
 return {release,click,settle,prompt,get stage(){return stage;},get errors(){return errors+ledger.errors;},get sends(){return ledger.sendCount;},get observed(){return ledger.ledger.slice();}};
}
function selfTest(){
 let n=0;const ck=b=>{if(!b)throw Error('case '+n);n++;};
 for(const limit of [2,4,20,97,291]){
  const f=repeatedFixture(limit);
  for(let i=1;i<=limit;i++){
   ck(f.stage==='held');const p=f.prompt();ck(f.release());ck(f.stage==='ready');ck(f.click(p));ck(f.stage==='working');ck(f.sends===i);ck(f.settle());ck(f.errors===0);
  }
  ck(f.stage==='complete');ck(new Set(f.observed).size===limit);const a=f.observed;a.pop();ck(f.observed.length===limit);ck(!f.release());
 }
 for(const invalid of [f=>f.click(f.prompt()),f=>f.settle(),f=>{f.release();return f.release();},f=>{f.release();return f.click('foreign');},f=>{const p=f.prompt();f.release();f.click(p);return f.click(p);}]){
  const f=repeatedFixture();ck(!invalid(f));ck(f.errors>0);ck(!f.release());
 }
 for(const limit of [0,1,292,Infinity,2.5]){
  let rejected=false;try{repeatedFixture(limit);}catch(e){rejected=true;}ck(rejected);
 }
 return {total:n};
}
module.exports={repeatedFixture,selfTest};
if(require.main===module)console.log('PASS: '+JSON.stringify(selfTest()));
