'use strict';
// Test-only differential observation. Neither closure may send, scroll or clean up.
function compareProbeObservations(original,candidate,command,diagnostics,handoffReceipt){
 if(typeof original!=='function'||typeof candidate!=='function')throw Error('probe closures');
 const a=original(command,diagnostics,handoffReceipt),b=candidate(command,diagnostics,handoffReceipt);
 function same(x,y,path){
  if(Object.is(x,y))return;
  if(!x||!y||typeof x!=='object'||typeof y!=='object'||Array.isArray(x)!==Array.isArray(y))throw Error('parity '+path);
  const keys=Object.keys(x).sort(),other=Object.keys(y).sort();
  if(keys.length!==other.length||keys.some((k,i)=>k!==other[i]))throw Error('parity keys '+path);
  for(const k of keys)same(x[k],y[k],path+'.'+k);
 }
 if(!a?.p||!b?.p||typeof a.nextPrompt!=='function'||typeof b.nextPrompt!=='function'||typeof a.checkpoint!=='function'||typeof b.checkpoint!=='function')throw Error('snapshot shape');
 same(a.p,b.p,'p');
 for(const k of ['editor','send','stop','followTarget'])if(a[k]!==b[k])throw Error('node parity '+k);
 same(a.nextPrompt(),b.nextPrompt(),'nextPrompt');
 same(a.checkpoint(),b.checkpoint(),'checkpoint');
 return {equal:true,diagnostics:!!diagnostics,handoffReceipt:!!handoffReceipt,fields:Object.keys(a.p).length};
}
function selfTest(){
 const editor={},send={},stop={},followTarget={};
 const fixture=()=>({p:{route:'/c/fixture',busy:true,commandMatches:1,structure:{roles:['user','assistant'],frames:0}},editor,send,stop,followTarget,nextPrompt:()=>'',checkpoint:()=>({route:'/c/fixture'})});
 let n=0;const ck=b=>{if(!b)throw Error('test '+n);n++;};
 for(const diagnostics of [false,true])for(const handoff of [false,true]){let args=[];const a=(...x)=>{args=x;return fixture();};const b=(...x)=>{if(JSON.stringify(x)!==JSON.stringify(args))throw Error('args');return fixture();};ck(compareProbeObservations(a,b,'continue',diagnostics,handoff).equal);}
 for(const mutate of [x=>x.p.busy=false,x=>x.p.commandMatches=0,x=>x.p.structure.roles.reverse(),x=>x.p.structure.frames=1,x=>delete x.p.route,x=>x.p.extra=true,x=>x.editor={},x=>x.send={},x=>x.stop={},x=>x.followTarget={},x=>x.nextPrompt=()=> 'different',x=>x.checkpoint=()=>({route:'/c/other'}),x=>delete x.checkpoint]){
  let rejected=false;try{compareProbeObservations(fixture,()=>{const f=fixture();mutate(f);return f;},'continue',true,true);}catch(e){rejected=true;}ck(rejected);
 }
 return {total:n};
}
if(typeof module!=='undefined'){module.exports={compareProbeObservations,selfTest};if(typeof require!=='undefined'&&require.main===module)console.log('PASS: '+JSON.stringify(selfTest()));}
