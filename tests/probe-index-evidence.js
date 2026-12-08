'use strict';
const {verifyAdaptive}=require('./performance-adaptive-evidence.js');
function verifyIndexComparison(report){
 const req=(b,msg)=>{if(!b)throw Error(msg);};
 req(report&&report.schema===2&&report.method==='flat-index-batches-v1','method');
 req(report.environment?.baselineBlob==='e77e7406fe5965a59a14dc37440dc60375580b39','production baseline');
 req(report.comparison==='production-vs-flat-index-candidate','comparison');
 const route='/c/qa-index-'+report.run;
 req(Array.isArray(report.cases)&&report.cases.length===3,'cases');
 for(const c of report.cases){
  req(Array.isArray(c.parity)&&c.parity.length===16,'parity rows');
  let i=0;
  for(const phase of ['before','after'])for(const order of ['original-first','candidate-first'])for(const diagnostics of [false,true])for(const handoffReceipt of [false,true]){
   const p=c.parity[i++];
   req(p&&p.equal===true&&p.phase===phase&&p.order===order&&p.diagnostics===diagnostics&&p.handoffReceipt===handoffReceipt&&p.route===route&&Number.isSafeInteger(p.fields)&&p.fields>0,'parity identity');
   req(p.turnCount===2*c.pairs&&p.commandMatches===c.pairs&&p.busy===true&&p.draft===false&&p.complete===false&&p.latestUserMatches===true&&p.user==='dom:u'+(c.pairs-1)&&p.turn==='dom:a'+(c.pairs-1),'fixture expectation');
  }
 }
 const checked=verifyAdaptive({...report,method:'bounded-batches-v2'});
 return {...checked,method:report.method,comparison:report.comparison,parityRows:48,limits:'Flat synthetic busy fixture only. old=production full read, full=candidate full read, light=ancillary candidate watcher. No complex-root or release certification.'};
}
module.exports={verifyIndexComparison};
