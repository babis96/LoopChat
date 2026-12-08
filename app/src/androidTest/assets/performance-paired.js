'use strict';
// Test-only timing harness; callers supply real probe closures and monotonic clock.
function measurePairCase(pairs,oldRead,fullRead,lightRead,prepareLight,now,resolution){
 if(![100,500,1000].includes(pairs)||![oldRead,fullRead,lightRead,prepareLight,now].every(x=>typeof x==='function')||!Number.isFinite(resolution)||resolution<=0)throw Error('arguments');
 function parity(p){if(!p||p.turnCount!==2*pairs||p.commandMatches!==pairs||p.busy!==true)throw Error('probe semantics: pairs='+pairs+' turns='+p?.turnCount+' matches='+p?.commandMatches+' busy='+p?.busy);}
 function light(p){if(!p||p.valid!==true)throw Error('light sample invalid');}
 function timed(fn,check,lane){const t=now(),value=fn(),end=now();check(value);const dt=end-t;if(!Number.isFinite(t)||!Number.isFinite(end)||!Number.isFinite(dt)||dt<resolution)throw Error('unresolved timing: pairs='+pairs+' lane='+lane+' delta='+dt+' resolution='+resolution);return dt;}
 function ready(){const p=prepareLight();if(!p||p.valid!==true)throw Error('light preparation invalid');}
 for(let i=0;i<3;i++){parity(oldRead());parity(fullRead());ready();light(lightRead());}
 const rounds=[];
 for(let seq=0;seq<9;seq++){
  const order=seq%2?'full-old-light':'old-full-light';let old,full;
  if(seq%2){full=timed(fullRead,parity,'full');old=timed(oldRead,parity,'old');}
  else{old=timed(oldRead,parity,'old');full=timed(fullRead,parity,'full');}
  ready();const l=timed(lightRead,light,'light');
  rounds.push({seq,order,old,full,light:l});
 }
 return {pairs,articles:pairs*2,baselineMatches:pairs,currentMatches:pairs,busy:true,lightValid:true,rounds};
}
function selfTest(){
 let positive=0,negative=0;
 function trial(pairs,mode='ok'){
  let time=0,trace=[];
  const read=(name,dt)=>()=>{trace.push(name);time+=dt;return {turnCount:pairs*2,commandMatches:mode==='bad-parity'?0:pairs,busy:true};};
  const prep=()=>{trace.push('prepare');time+=10;return {valid:mode!=='bad-prep'};};
  const lite=()=>{trace.push('light');time+=mode==='zero'?0:2;return {valid:mode!=='bad-light'};};
  const output=measurePairCase(pairs,read('old',8),read('full',4),lite,prep,()=>mode==='clock'?NaN:time,mode==='resolution'?3:1);
  return {output,trace};
 }
 for(const pairs of [100,500,1000]){const {output,trace}=trial(pairs);if(output.rounds.length!==9||output.rounds.some(r=>r.old!==8||r.full!==4||r.light!==2)||trace.slice(12,20).join(',')!=='old,full,prepare,light,full,old,prepare,light')throw Error('positive');positive++;}
 for(const mode of ['bad-parity','bad-prep','bad-light','zero','clock','resolution']){let rejected=false;try{trial(100,mode);}catch(e){rejected=true;}if(!rejected)throw Error('negative '+mode);negative++;}
 return {positive,negative,total:positive+negative};
}
if(typeof module!=='undefined'){
 module.exports={measurePairCase,selfTest};
 if(typeof require!=='undefined'&&require.main===module)console.log('PASS: '+JSON.stringify(selfTest()));
}
