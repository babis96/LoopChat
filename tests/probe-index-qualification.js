'use strict';
const {compareProbeObservations}=require('./probe-index-parity.js');
// A flat-fixture pilot, not the complete complex-root release parity matrix.
function qualifyIndexCase(original,candidate,pairs,phase,route){
 if(![100,500,1000].includes(pairs)||!['before','after'].includes(phase)||!/^\/c\/qa-index-[a-f0-9-]{36}$/.test(route))throw Error('fixture identity');
 const rows=[];
 for(const order of ['original-first','candidate-first'])for(const diagnostics of [false,true])for(const handoffReceipt of [false,true]){
  const [first,second]=order==='original-first'?[original,candidate]:[candidate,original];
  const parity=compareProbeObservations(first,second,'continue',diagnostics,handoffReceipt);
  const p=first('continue',diagnostics,handoffReceipt).p;
  if(p.route!==route||p.ok!==true||p.turnCount!==2*pairs||p.commandMatches!==pairs||p.latestUserMatches!==true||p.busy!==true||p.draft!==false||p.complete!==false||p.error!==false||p.alertUnconfirmed!==false||p.stop!==true||p.user!=='dom:u'+(pairs-1)||p.turn!=='dom:a'+(pairs-1))throw Error('fixture expectation '+phase+' '+order);
  rows.push({...parity,phase,order,route,turnCount:p.turnCount,commandMatches:p.commandMatches,busy:p.busy,draft:p.draft,complete:p.complete,latestUserMatches:p.latestUserMatches,user:p.user,turn:p.turn});
 }
 return rows;
}
if(typeof module!=='undefined')module.exports={qualifyIndexCase};
