'use strict';
// Separate short repeated-work pilot native log contract; never an endurance certificate.
const {verify}=require('./endurance-evidence.js');
const {progress}=require('./endurance-progress.js');
const fullModes=['foreground','screen-off','multitasking','mixed'];
const fullReceiptCount=97,fullGapMs=360000;
function repeatLog(verify, instrumentation, logcat, mode="foreground-repeat-pilot") {
 const profile=/^(foreground|screen-off|multitasking)-repeat-(pilot|15m|60m)$/.exec(mode);
 const full=fullModes.includes(mode);
 if(!profile&&!full)throw Error("invalid repeat mode");
 const minimumSeconds=full?(mode==="mixed"?86400:28800):{pilot:180,"15m":900,"60m":3600}[profile[2]];
 const summaries=[...instrumentation.matchAll(/^\s*OK \((\d+) tests?\)\s*$/gm)].map(m=>m[1]);
 if(summaries.length!==1||summaries[0]!=="1"||/FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED|Process crashed/.test(instrumentation))throw Error("instrumentation not successful");
 const durations=[...instrumentation.matchAll(/^\s*Time: ((?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d{1,3})?)\s*$/gm)].map(m=>Number(m[1].replace(/,/g,"")));
 if(durations.length!==1||!Number.isFinite(durations[0])||durations[0]<minimumSeconds)throw Error("invalid instrumentation duration");
 const rows=[];let terminal=false,pid=null,isolated=false;
 for(const line of logcat.split(/\r?\n/)){
  const m=/^\s*\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+([1-9]\d*)\s+\d+\s+I\s+LoopChatQA:\s+(.*)$/.exec(line);
  if(!m)continue;
  const event=m[2];
  if(event.startsWith("ENDURANCE_STARTUP_ISOLATED")||event.startsWith("ENDURANCE_REPEAT_ROW")||event.startsWith("OWNED_ENDURANCE_REPEAT_PASS")){
   if(pid!==null&&pid!==m[1])throw Error("changed native process");pid=m[1];
  }
  if(event.startsWith("ENDURANCE_STARTUP_ISOLATED")){
   if(isolated||rows.length||terminal||event!=="ENDURANCE_STARTUP_ISOLATED_PASS")throw Error("invalid startup isolation receipt");
   isolated=true;continue;
  }
  if(event.startsWith("ENDURANCE_REPEAT_ROW")){
   if(!isolated)throw Error("row before startup isolation");
   if(!event.startsWith("ENDURANCE_REPEAT_ROW "))throw Error("malformed row");
   if(terminal)throw Error("row after terminal");
   const raw=event.slice("ENDURANCE_REPEAT_ROW ".length);
   const row=JSON.parse(raw);
   if(full){
    if(raw.length>=3000||!row||Object.prototype.hasOwnProperty.call(row,"_observedClicks")||!Array.isArray(row._newObservedClicks)||row._newObservedClicks.length>1)throw Error("invalid compact click evidence");
    const prior=rows.length?rows[rows.length-1]._observedClicks:[];
    if(row.clicks!==prior.length+row._newObservedClicks.length)throw Error("compact click count mismatch");
    row._observedClicks=prior.concat(row._newObservedClicks);
    delete row._newObservedClicks;
   }else if(Object.prototype.hasOwnProperty.call(row,"_newObservedClicks"))throw Error("unexpected compact evidence in pilot");
   rows.push(row);
  }else if(event.startsWith("OWNED_ENDURANCE_REPEAT_PASS")){
   if(terminal||event!=="OWNED_ENDURANCE_REPEAT_PASS")throw Error("invalid terminal marker");
   terminal=true;
  }
 }
 if(!terminal)throw Error("missing terminal marker");
 const result=verify(rows,mode);
 if(full){
  const phase=x=>!x.interactive?"screen-off":x.foreground?"foreground":"multitasking";
  for(let i=1;i<rows.length;i++){
   const p=rows[i-1],x=rows[i],delta=x.confirmed-p.confirmed;
   if(delta>1||((i===rows.length-1||phase(x)!==phase(p))&&(delta!==0||x.clicks!==p.clicks)))throw Error("ambiguous full receipt interval");
  }
  const p=progress(verify,rows,mode,fullGapMs);
  if(p.segments.some(s=>s.receipts!==fullReceiptCount)||result.confirmed!==fullReceiptCount*(mode==="mixed"?3:1))throw Error("full profile receipt count");
  result.activeProgress=p.segments;
 }
 if(rows[rows.length-1].elapsed-rows[0].elapsed>durations[0]*1000+1)throw Error("sample span exceeds instrumentation duration");
 return result;
}
function selfTest(){
 const id=n=>"12345678-1234-1234-1234-"+String(n).padStart(12,"0"),route="/c/qa-endurance-"+id(6);
 const rows=Array.from({length:8},(_,i)=>{const a=[0,1,1,2,2,3,4,4][i],c=[0,0,1,1,2,3,3,4][i],done=i===7;return {schema:1,scope:"offline-fixture",mode:"foreground-repeat-pilot",seq:i,event:i===0?"start":done?"finish":"sample",run:id(1),session:id(2),process:id(3),view:id(4),lease:id(5),route,elapsed:1000+30000*i,reads:Math.min(i,6),attempts:a,confirmed:c,clicks:a,_observedClicks:Array.from({length:a},(_,j)=>id(7+j)),manualRecoveries:0,wrongRoutes:0,duplicateClicks:0,failures:0,journalSession:id(2),journalRoute:route,journalAttempts:a,journalConfirmed:c,journalActive:!done,interactive:true,foreground:true,leaseHeld:!done,active:!done,terminal:done?"COMPLETED":""};});
 const p="12-08 20:00:00.001  100  200 I LoopChatQA: ",start=p+"ENDURANCE_STARTUP_ISOLATED_PASS",end=p+"OWNED_ENDURANCE_REPEAT_PASS",line=r=>p+"ENDURANCE_REPEAT_ROW "+JSON.stringify(r),ins="Time: 215.000\nOK (1 test)\n",log=[start,...rows.map(line),end].join("\n");
 let n=0;const ck=b=>{if(!b)throw Error('case '+n);n++;};
 const got=repeatLog(verify,ins,log);ck(got.confirmed===4&&got.elapsedMs===180000);ck(got.mode==="foreground-repeat-pilot");
 for(const [i,l] of [[ins,log.replace(start+"\n","")],[ins,log.replace(end,"")],[ins,log+"\n"+line(rows[7])],[ins,log.replace(end,end+"_SUFFIX")],[ins,log.replace(line(rows[2]),line(rows[2]).replace("  100  200 ","  101  200 "))],[ins.replace("215.000","209.998"),log],[ins+"FAILURES!!!",log],[ins,log.replaceAll("ENDURANCE_REPEAT_ROW","ENDURANCE_SMOKE_ROW")],[ins,log.replace(line(rows[5]),line({...rows[5],journalConfirmed:0}))],[ins,log.replace(line(rows[4])+"\n","")]]){let rejected=false;try{repeatLog(verify,i,l);}catch(e){rejected=true;}ck(rejected);}
 for(const phase of ["screen-off","multitasking"]){
  const mode=phase+"-repeat-pilot",changed=rows.map(r=>({...r,mode,interactive:phase!=="screen-off",foreground:false}));
  const raw=[start,...changed.map(line),end].join("\n");
  ck(repeatLog(verify,ins,raw,mode).confirmed===4);
  let rejected=false;try{repeatLog(verify,ins,raw);}catch(e){rejected=true;}ck(rejected);
 }
 for(const phase of ["foreground","screen-off","multitasking"])for(const [suffix,steps,count] of [["15m",30,4],["60m",120,13]]){
  const mode=phase+"-repeat-"+suffix;
  const extended=Array.from({length:steps+2},(_,i)=>{
   const countNow=Array.from({length:count},(_,k)=>1+Math.floor(k*(steps-2)/(count-1))).filter(step=>i>=step).length,done=i===steps+1;
   return {...rows[0],mode,seq:i,event:i===0?"start":done?"finish":"sample",elapsed:1000+30000*i,reads:Math.min(i,steps),attempts:countNow,confirmed:countNow,clicks:countNow,_observedClicks:Array.from({length:countNow},(_,j)=>id(7+j)),journalAttempts:countNow,journalConfirmed:countNow,journalActive:!done,active:!done,leaseHeld:!done,terminal:done?"COMPLETED":"",interactive:phase!=="screen-off",foreground:phase==="foreground"};
  });
  const raw=[start,...extended.map(line),end].join("\n"),duration="Time: "+(steps*30+35)+".000\nOK (1 test)\n";
  ck(repeatLog(verify,duration,raw,mode).confirmed===count);
  let rejected=false;try{repeatLog(verify,ins,raw,mode);}catch(e){rejected=true;}ck(rejected);
 }
 let rejected=false;try{repeatLog(verify,ins,log,"foreground");}catch(e){rejected=true;}ck(rejected);
 // Synthetic full-duration rows preserve the complete ledger via one new ID per sample.
 const fullRows=mode=>{
  const phases=mode==="mixed"?["foreground","screen-off","multitasking"]:[mode],out=[];
  let count=0;
  for(const kind of phases)for(let k=0;k<=960;k++){
   const added=k>=1&&k<=951&&(k-1)%10===0||k===959;
   const delta=added?[id(100+count++)]:[];
   const i=out.length;
   out.push({...rows[0],mode,seq:i,event:i===0?"start":"sample",elapsed:1000+30000*i,reads:i,attempts:count,confirmed:count,clicks:count,_newObservedClicks:delta,journalAttempts:count,journalConfirmed:count,interactive:kind!=="screen-off",foreground:kind==="foreground"});
   delete out[i]._observedClicks;
  }
  const x={...out.at(-1),seq:out.length,event:"finish",elapsed:out.at(-1).elapsed+30000,_newObservedClicks:[],journalActive:false,active:false,leaseHeld:false,terminal:"COMPLETED"};
  out.push(x);return out;
 };
 const fullNative=rs=>[start,...rs.map(line),end].join("\n");
 for(const mode of fullModes){
  const rs=fullRows(mode),duration="Time: "+(mode==="mixed"?86520:28860)+".000\nOK (1 test)\n",raw=fullNative(rs);
  const got=repeatLog(verify,duration,raw,mode);
  ck(got.confirmed===97*(mode==="mixed"?3:1));ck(got.activeProgress.every(s=>s.receipts===97&&s.maxGap<=360000));
  for(const mutate of [
   x=>x[1]._newObservedClicks=[],
   x=>x[11]._newObservedClicks=[x[1]._newObservedClicks[0]],
   x=>x[1]._newObservedClicks.push(id(999)),
   x=>x[1]._observedClicks=[],
   x=>x[1].padding="x".repeat(3000),
   x=>x.splice(50,1),
   x=>x[20].run=id(999),
   x=>x.at(-1).confirmed--,
  ]){
   const copy=JSON.parse(JSON.stringify(rs));mutate(copy);let bad=false;
   try{repeatLog(verify,duration,fullNative(copy),mode);}catch(e){bad=true;}ck(bad);
  }
 }
 return {total:n};
}
module.exports={repeatLog,selfTest};
if(require.main===module){
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest()));
 else if(process.argv.length===4||process.argv.length===5){const fs=require('fs');console.log(JSON.stringify(repeatLog(verify,fs.readFileSync(process.argv[2],'utf8'),fs.readFileSync(process.argv[3],'utf8'),process.argv[4])));}
 else throw Error('usage: endurance-repeat-log.js --self-test | INSTRUMENTATION LOGCAT [MODE]');
}
