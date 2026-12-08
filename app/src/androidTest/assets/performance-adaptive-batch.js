'use strict';
// Version 2: keep every timed segment, extend a group if necessary.
// Raw sums/counts include all segments, even those shorter than resolution.
function measureAdaptiveBatchCase(pairs,oldRead,fullRead,lightRead,prepareLight,now,resolution){
 if(![100,500,1000].includes(pairs)||![oldRead,fullRead,lightRead,prepareLight,now].every(x=>typeof x==='function')||!Number.isFinite(resolution)||resolution<=0)throw Error('arguments');
 const minimum=Math.max(20*resolution,5),target=4*minimum,cap=8192,maximum=5000;
 if(target>maximum)throw Error('clock too coarse');
 let measuredTotal=0;
 function parity(p){if(!p||p.turnCount!==2*pairs||p.commandMatches!==pairs||p.busy!==true)throw Error('probe semantics');}
 function light(p){if(!p||p.valid!==true)throw Error('light invalid');}
 const lanes={old:[oldRead,parity],full:[fullRead,parity],light:[lightRead,light]};
 function segment(lane,n){
  if(lane==='light')light(prepareLight());
  const [fn,check]=lanes[lane],t=now();
  if(!Number.isFinite(t))throw Error('clock');
  for(let i=0;i<n;i++)check(fn());
  const end=now(),totalMs=end-t;
  if(!Number.isFinite(end)||!Number.isFinite(totalMs)||totalMs<0||totalMs>maximum)throw Error('segment clock or budget');
  measuredTotal+=totalMs;if(measuredTotal>90000)throw Error('case budget');
  return {calls:n,totalMs};
 }
 for(let i=0;i<3;i++){parity(oldRead());parity(fullRead());light(prepareLight());light(lightRead());}
 const calibration={};
 for(const lane of Object.keys(lanes)){
  const trials=[];
  for(let n=1;n<=cap;n*=2){const b=segment(lane,n);trials.push(b);if(b.totalMs>=target)break;}
  if(trials.at(-1).totalMs<target)throw Error('unresolved calibration '+lane+' last='+trials.at(-1).totalMs+' target='+target);
  calibration[lane]=trials;
 }
 const rounds=[];
 for(let seq=0;seq<9;seq++){
  const order=seq%2?'full-old-light':'old-full-light',row={seq,order};
  for(const lane of order.split('-')){
   const segments=[];let calls=0,totalMs=0;
   for(let n=calibration[lane].at(-1).calls;n<=cap;n*=2){
    const b=segment(lane,n);segments.push(b);calls+=b.calls;totalMs+=b.totalMs;
    if(totalMs>maximum)throw Error('group budget');
    if(totalMs>=Math.max(minimum,20*resolution*segments.length))break;
   }
   if(totalMs<Math.max(minimum,20*resolution*segments.length))throw Error('unresolved measured group '+lane+' round='+seq+' total='+totalMs+' minimum='+minimum);
   row[lane]={calls,totalMs,segments};
  }
  rounds.push(row);
 }
 return {pairs,articles:pairs*2,baselineMatches:pairs,currentMatches:pairs,busy:true,lightValid:true,calibration,rounds};
}
function selfTest(){
 let total=0;const ck=b=>{if(!b)throw Error('case '+total);total++;};
 function trial(mode='ok'){
  let time=0,lightCalls=0;const read=ms=>()=>{time+=ms;return {turnCount:200,commandMatches:100,busy:true};};
  const lite=()=>{lightCalls++;time+=mode==='zero'?0:mode==='vary'&&lightCalls>1026?0.015625:0.25;return {valid:mode!=='invalid'};};
  return measureAdaptiveBatchCase(100,read(8),read(4),lite,()=>({valid:true}),()=>mode==='clock'?NaN:Math.floor(time),mode==='coarse'?300:1);
 }
 const a=trial();ck(a.rounds.length===9);ck(a.calibration.old.at(-1).calls===16);ck(a.calibration.full.at(-1).calls===32);ck(a.calibration.light.at(-1).calls===512);ck(a.rounds.every(r=>r.light.totalMs===128&&r.light.segments.length===1));ck(a.rounds[1].order==='full-old-light');
 const b=trial('vary');ck(b.rounds.some(r=>r.light.segments.length>1));ck(b.rounds.every(r=>r.light.totalMs>=20*r.light.segments.length&&r.light.calls===r.light.segments.reduce((n,s)=>n+s.calls,0)&&r.light.totalMs===r.light.segments.reduce((n,s)=>n+s.totalMs,0)));
 for(const mode of ['zero','invalid','clock','coarse']){let rejected=false;try{trial(mode);}catch(e){rejected=true;}ck(rejected);}
 return {total};
}
if(typeof module!=='undefined'){module.exports={measureAdaptiveBatchCase,selfTest};if(typeof require!=='undefined'&&require.main===module)console.log('PASS: '+JSON.stringify(selfTest()));}
