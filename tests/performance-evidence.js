'use strict';
// Candidate measurement contract, not device evidence or proof of authenticity.
function verify(report){
 const req=(b,msg)=>{if(!b)throw Error(msg);};
 const nonempty=x=>typeof x==='string'&&x.trim().length>0;
 const num=x=>typeof x==='number'&&Number.isFinite(x)&&x>0;
 const integer=x=>Number.isSafeInteger(x)&&x>=0;
 const hash=x=>typeof x==='string'&&/^[a-f0-9]{40}$/.test(x);
 const uuid=x=>typeof x==='string'&&/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/.test(x);
 req(report&&report.schema===1&&report.scope==='offline-emulator'&&uuid(report.run),'identity');
 const e=report.environment;
 req(e&&hash(e.commit)&&hash(e.baselineBlob)&&hash(e.currentBlob)&&e.baselineBlob!==e.currentBlob,'source identity');
 req(integer(e.api)&&e.api>=26&&nonempty(e.model)&&nonempty(e.fingerprint)&&nonempty(e.webview)&&nonempty(e.abi),'environment');
 req(e.interactive===true&&e.foreground===true&&typeof e.charging==='boolean'&&integer(e.thermal)&&e.thermal<=6,'resource state');
 req(num(e.totalRamKiB)&&num(e.clockResolutionMs),'resource metadata');
 req(report.sends===0&&report.externalRequests===0&&report.warmups===3,'isolation or warmup');
 req(Array.isArray(report.cases)&&report.cases.length===3,'cases');
 function stats(a){const s=[...a].sort((a,b)=>a-b);return {median:s[4],p90:s[8],min:s[0],max:s[8]};}
 const results=report.cases.map((c,i)=>{
  req(c&&c.pairs===[100,500,1000][i]&&c.articles===2*c.pairs,'fixture size');
  req(c.baselineMatches===c.currentMatches&&integer(c.currentMatches)&&c.currentMatches===c.pairs&&c.busy===true&&c.lightValid===true,'semantic parity');
  req(Array.isArray(c.rounds)&&c.rounds.length===9,'rounds');
  const arrays={old:[],full:[],light:[]};
  c.rounds.forEach((v,j)=>{
   req(v&&v.seq===j&&v.order===(j%2?'full-old-light':'old-full-light'),'paired order');
   for(const k of Object.keys(arrays)){req(num(v[k])&&v[k]>=e.clockResolutionMs,'invalid timing '+k);arrays[k].push(v[k]);}
  });
  const old=stats(arrays.old),full=stats(arrays.full),light=stats(arrays.light);
  return {pairs:c.pairs,old,full,light,fullVsOld:full.median/old.median,lightVsFull:light.median/full.median};
 });
 // PSS and process CPU are separate observations, not JS read costs.
 const resource=report.resources;
 req(resource&&integer(resource.pid)&&resource.pid>0&&Array.isArray(resource.samples)&&resource.samples.length===3,'resource samples');
 resource.samples.forEach((x,i)=>{
  req(x&&x.phase===['before','active','after'][i]&&x.pid===resource.pid&&num(x.pssKiB)&&num(x.elapsedMs)&&integer(x.cpuMs),'resource sample');
  if(i)req(x.elapsedMs>resource.samples[i-1].elapsedMs&&x.cpuMs>=resource.samples[i-1].cpuMs,'resource rollback');
 });
 return {scope:report.scope,run:report.run,results,resources:resource.samples};
}
function selfTest(){
 const fixture=()=>({schema:1,scope:'offline-emulator',run:'12345678-1234-1234-1234-123456789012',environment:{commit:'a'.repeat(40),baselineBlob:'b'.repeat(40),currentBlob:'c'.repeat(40),api:34,model:'fixture',fingerprint:'fixture',webview:'fixture',abi:'x86_64',interactive:true,foreground:true,charging:true,thermal:0,totalRamKiB:2000000,clockResolutionMs:0.1},sends:0,externalRequests:0,warmups:3,cases:[100,500,1000].map(pairs=>({pairs,articles:pairs*2,baselineMatches:pairs,currentMatches:pairs,busy:true,lightValid:true,rounds:Array.from({length:9},(_,seq)=>({seq,order:seq%2?'full-old-light':'old-full-light',old:10+seq,full:5+seq,light:1+seq}))})),resources:{pid:100,samples:['before','active','after'].map((phase,i)=>({phase,pid:100,pssKiB:10000+i,elapsedMs:1000+1000*i,cpuMs:10+i}))}});
 let positive=0,negative=0;
 const a=verify(fixture());if(a.results[0].old.median!==14||a.results[0].old.p90!==18||a.results[0].fullVsOld!==9/14)throw Error('stats');positive++;
 const bad=[x=>x.scope='live',x=>x.run='',x=>x.environment.commit='',x=>x.environment.currentBlob=x.environment.baselineBlob,x=>x.environment.api=NaN,x=>x.environment.webview='',x=>x.environment.interactive=false,x=>x.environment.foreground=false,x=>x.environment.thermal=7,x=>x.environment.clockResolutionMs=0,x=>x.sends=1,x=>x.externalRequests=1,x=>x.warmups=2,x=>x.cases.pop(),x=>x.cases.reverse(),x=>x.cases[0].articles=100,x=>x.cases[0].currentMatches=0,x=>x.cases[0].baselineMatches=99,x=>x.cases[0].busy=false,x=>x.cases[0].lightValid=false,x=>x.cases[0].rounds.pop(),x=>x.cases[0].rounds[1].seq=0,x=>x.cases[0].rounds[1].order='old-full-light',x=>x.cases[0].rounds[0].old=NaN,x=>x.cases[0].rounds[0].full=Infinity,x=>x.cases[0].rounds[0].light=0,x=>x.cases[0].rounds[0].light=0.01,x=>x.resources.samples.pop(),x=>x.resources.samples[1].pid=101,x=>x.resources.samples[1].phase='after',x=>x.resources.samples[1].pssKiB=-1,x=>x.resources.samples[1].elapsedMs=1000,x=>x.resources.samples[1].cpuMs=9];
 for(const mutate of bad){const f=fixture();mutate(f);let rejected=false;try{verify(f);}catch(e){rejected=true;}if(!rejected)throw Error('negative '+negative);negative++;}
 // Slower current code is a valid measurement, not a passing performance target.
 const slower=fixture();slower.cases[0].rounds.forEach(x=>x.full=x.old*2);if(verify(slower).results[0].fullVsOld!==2)throw Error('slow measurement');positive++;
 return {positive,negative,total:positive+negative};
}
if(typeof module!=='undefined'){
 module.exports={verify,selfTest};
 if(require.main===module){
  if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest()));
  else if(process.argv.length===3)console.log(JSON.stringify(verify(JSON.parse(require('fs').readFileSync(process.argv[2],'utf8')))));
  else throw Error('usage: performance-evidence.js --self-test | REPORT.json');
 }
}
