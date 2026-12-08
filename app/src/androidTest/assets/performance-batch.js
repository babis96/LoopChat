'use strict';
// Separate schema-2 candidate. Not a replacement for the active single-read test.
// A batch measures real repeated calls and includes validation overhead.
function measureBatchCase(pairs,oldRead,fullRead,lightRead,prepareLight,now,resolution){
 if(![100,500,1000].includes(pairs)||![oldRead,fullRead,lightRead,prepareLight,now].every(x=>typeof x==='function')||!Number.isFinite(resolution)||resolution<=0)throw Error('arguments');
 const minimum=Math.max(20*resolution,5),cap=1024,maximum=5000;
 if(minimum>maximum)throw Error('clock too coarse');
 function parity(p){if(!p||p.turnCount!==2*pairs||p.commandMatches!==pairs||p.busy!==true)throw Error('probe semantics');}
 function light(p){if(!p||p.valid!==true)throw Error('light invalid');}
 function ready(){light(prepareLight());}
 const lanes={old:[oldRead,parity],full:[fullRead,parity],light:[lightRead,light]};
 function batch(lane,n){
  if(lane==='light')ready();
  const [fn,check]=lanes[lane],t=now();
  if(!Number.isFinite(t))throw Error('clock');
  for(let i=0;i<n;i++)check(fn());
  const end=now(),totalMs=end-t;
  if(!Number.isFinite(end)||!Number.isFinite(totalMs)||totalMs<0||totalMs>maximum)throw Error('batch clock or budget');
  return {calls:n,totalMs};
 }
 for(let i=0;i<3;i++){parity(oldRead());parity(fullRead());ready();light(lightRead());}
 const calibration={};let measuredTotal=0;
 for(const lane of Object.keys(lanes)){
  const trials=[];
  for(let n=1;n<=cap;n*=2){const b=batch(lane,n);trials.push(b);measuredTotal+=b.totalMs;if(measuredTotal>90000)throw Error('case budget');if(b.totalMs>=minimum)break;}
  if(trials.at(-1).totalMs<minimum)throw Error('unresolved batch '+lane);
  calibration[lane]=trials;
 }
 const rounds=[];
 for(let seq=0;seq<9;seq++){
  const order=seq%2?'full-old-light':'old-full-light',row={seq,order};
  for(const lane of order.split('-')){const b=batch(lane,calibration[lane].at(-1).calls);if(b.totalMs<minimum)throw Error('unresolved measured batch '+lane);row[lane]=b;measuredTotal+=b.totalMs;if(measuredTotal>90000)throw Error('case budget');}
  rounds.push(row);
 }
 return {pairs,articles:pairs*2,baselineMatches:pairs,currentMatches:pairs,busy:true,lightValid:true,calibration,rounds};
}
function selfTest(){
 let total=0;const ck=b=>{if(!b)throw Error('case '+total);total++;};
 function trial(mode='ok'){
  let time=0;const read=ms=>()=>{time+=ms;return {turnCount:200,commandMatches:100,busy:true};};
  const lite=()=>{time+=mode==='zero'?0:0.25;return {valid:mode!=='invalid'};};
  return measureBatchCase(100,read(8),read(4),lite,()=>({valid:true}),()=>mode==='clock'?NaN:Math.floor(time),mode==='coarse'?300:1);
 }
 const a=trial();ck(a.rounds.length===9);ck(a.calibration.old.at(-1).calls===4);ck(a.calibration.full.at(-1).calls===8);ck(a.calibration.light.at(-1).calls===128);ck(a.rounds.every(x=>x.light.totalMs===32));ck(a.rounds[1].order==='full-old-light');
 for(const mode of ['zero','invalid','clock','coarse']){let rejected=false;try{trial(mode);}catch(e){rejected=true;}ck(rejected);}
 return {total};
}
if(typeof module!=='undefined'){module.exports={measureBatchCase,selfTest};if(typeof require!=='undefined'&&require.main===module)console.log('PASS: '+JSON.stringify(selfTest()));}
