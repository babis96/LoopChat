'use strict';
// Verify raw native smoke logcat records, never infer an 8h endurance result.
function smokeLog(verify, instrumentation, logcat, mode="foreground-smoke") {
 if(!["foreground-smoke","screen-off-smoke","multitasking-smoke"].includes(mode))throw Error("invalid smoke mode");
 const summaries=[...instrumentation.matchAll(/^\s*OK \((\d+) tests?\)\s*$/gm)].map(m=>m[1]);
 if(summaries.length!==1||summaries[0]!=="1"||/FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED|Process crashed/.test(instrumentation))throw Error("instrumentation not successful");
 const durations=[...instrumentation.matchAll(/^\s*Time: ((?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d{1,3})?)\s*$/gm)].map(m=>Number(m[1].replace(/,/g,"")));
 if(durations.length!==1||!Number.isFinite(durations[0])||durations[0]<60)throw Error("invalid instrumentation duration");
 const rows=[];let terminal=false,pid=null,isolated=false;
 for(const line of logcat.split(/\r?\n/)){
  const m=/^\s*\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+([1-9]\d*)\s+\d+\s+I\s+LoopChatQA:\s+(.*)$/.exec(line);
  if(!m)continue;
  const event=m[2];
  if(event.startsWith("ENDURANCE_STARTUP_ISOLATED")||event.startsWith("ENDURANCE_SMOKE_ROW")||event.startsWith("OWNED_ENDURANCE_SMOKE_PASS")){
   if(pid!==null&&pid!==m[1])throw Error("changed native process");pid=m[1];
  }
  if(event.startsWith("ENDURANCE_STARTUP_ISOLATED")){
   if(isolated||rows.length||terminal||event!=="ENDURANCE_STARTUP_ISOLATED_PASS")throw Error("invalid startup isolation receipt");
   isolated=true;continue;
  }
  if(event.startsWith("ENDURANCE_SMOKE_ROW")){
   if(!isolated)throw Error("row before startup isolation");
   if(!event.startsWith("ENDURANCE_SMOKE_ROW "))throw Error("malformed row");
   if(terminal)throw Error("row after terminal");
   rows.push(JSON.parse(event.slice("ENDURANCE_SMOKE_ROW ".length)));
  }else if(event.startsWith("OWNED_ENDURANCE_SMOKE_PASS")){
   if(terminal||event!=="OWNED_ENDURANCE_SMOKE_PASS")throw Error("invalid terminal marker");
   terminal=true;
  }
 }
 if(!terminal)throw Error("missing terminal marker");
 const result=verify(rows,mode);
 if(rows[rows.length-1].elapsed-rows[0].elapsed>durations[0]*1000+1)throw Error("sample span exceeds instrumentation duration");
 return result;
}
function selfTest(verify){
 const id=n=>"12345678-1234-1234-1234-"+String(n).padStart(12,"0");
 const route="/c/qa-endurance-"+id(6),prefix="12-08 20:00:00.001  100  200 I LoopChatQA: ",t="Time: 95.000\nOK (1 test)\n";
 const rows=[0,30000,60000,75000,90000].map((elapsed,i)=>{
  const done=i===4,attempts=i>=3?1:0,confirmed=done?1:0;
  return {schema:1,scope:"offline-fixture",mode:"foreground-smoke",seq:i,event:i===0?"start":done?"finish":"sample",run:id(1),session:id(2),process:id(3),view:id(4),lease:id(5),route,elapsed:1000+elapsed,reads:Math.min(i,3),attempts,confirmed,clicks:attempts,_observedClicks:attempts?[id(7)]:[],manualRecoveries:0,wrongRoutes:0,duplicateClicks:0,failures:0,journalSession:id(2),journalRoute:route,journalAttempts:attempts,journalConfirmed:confirmed,interactive:true,foreground:true,leaseHeld:!done,active:!done,journalActive:!done,terminal:done?"COMPLETED":""};
 });
 const line=r=>prefix+"ENDURANCE_SMOKE_ROW "+JSON.stringify(r),last=prefix+"OWNED_ENDURANCE_SMOKE_PASS";
 const startup=prefix+"ENDURANCE_STARTUP_ISOLATED_PASS";
 const good=[startup,...rows.map(line),last].join("\n");
 const actual=smokeLog(verify,t,good);if(actual.confirmed!==1||actual.elapsedMs!==75000)throw Error("positive");
 const bad=[[t,good.replace(last,"")],[t,good+"\n"+last],[t,good+"\n"+line(rows[4])],[t,good.replace(last,last+"_SUFFIX")],[t,good.replaceAll("I LoopChatQA:","I OtherTag:")],[t,good.replace(line(rows[2]),prefix+"ENDURANCE_SMOKE_ROW {")],[t,good.replace(line(rows[2]),"")],[t,good.replace(line(rows[2]),line({...rows[2],elapsed:1001}))],[t,good.replace(line(rows[1]),line({...rows[1],session:id(9)}))],["OK (2 tests)\n",good],[t+t,good],[t+"FAILURES!!!",good],[t+"INSTRUMENTATION_ABORTED",good],[t,good.replace(line(rows[4]),line({...rows[4],mode:"foreground"}))]];
 bad.push(
  ["OK (1 test)\n",good],
  [t.replace("95.000","59.999"),good],
  [t.replace("95.000","89.998"),good],
  [t.replace("95.000","9,5.000"),good],
  [t+"Time: 95.000\n",good],
  [t,good.replace(line(rows[2]),line(rows[2]).replace("  100  200 ","  101  200 "))],
  [t,good.replace(last,last.replace("  100  200 ","  101  200 "))],
  [t,good.replace(line(rows[2]),line(rows[2]).replace("ENDURANCE_SMOKE_ROW ","ENDURANCE_SMOKE_ROW_SUFFIX "))],
  [t,good.replace(line(rows[0]),line(rows[0]).replace("  100  200 ","  0  200 "))]
 );
 if(smokeLog(verify,t.replace("95.000","1,095.000"),good).confirmed!==1)throw Error("grouped duration");
 if(smokeLog(verify,t,good.replaceAll("  100  200 ","  100  201 ")).confirmed!==1)throw Error("different thread");
 bad.push(
 [t,good.replace(startup+"\n","")],
 [t,good+"\n"+startup],
 [t,good.replace(startup,startup+"_SUFFIX")],
 [t,good.replace(startup+"\n","")+"\n"+startup],
 [t,good.replace(startup,startup.replace("  100  200 ","  101  200 "))]
 );
 const screenRows=rows.map(r=>({...r,mode:"screen-off-smoke",interactive:false,foreground:false}));
 const screen=[startup,...screenRows.map(line),last].join("\n");
 if(smokeLog(verify,t,screen,"screen-off-smoke").confirmed!==1)throw Error("screen smoke");
 let extra=0;for(const [log,mode] of [[screen,"foreground-smoke"],[good,"screen-off-smoke"],[screen.replace(line(screenRows[1]),line({...screenRows[1],interactive:true})),"screen-off-smoke"],[good,"mixed"]]){let rejected=false;try{smokeLog(verify,t,log,mode);}catch(e){rejected=true;}if(!rejected)throw Error("screen negative "+extra);extra++;}
 let passed=0;
 for(const [instrumentation,logcat] of bad){let rejected=false;try{smokeLog(verify,instrumentation,logcat);}catch(e){rejected=true;}if(!rejected)throw Error("negative "+passed);passed++;}
 const multiRows=rows.map(r=>({...r,mode:"multitasking-smoke",interactive:true,foreground:false}));
 const multi=[startup,...multiRows.map(line),last].join("\n");
 if(smokeLog(verify,t,multi,"multitasking-smoke").confirmed!==1)throw Error("multitasking smoke");
 for(const [log,mode] of [[multi,"foreground-smoke"],[multi,"screen-off-smoke"],[good,"multitasking-smoke"],[multi.replace(line(multiRows[1]),line({...multiRows[1],foreground:true})),"multitasking-smoke"],[multi.replace(line(multiRows[1]),line({...multiRows[1],interactive:false})),"multitasking-smoke"]]){let rejected=false;try{smokeLog(verify,t,log,mode);}catch(e){rejected=true;}if(!rejected)throw Error("multi negative "+extra);extra++;}
 return {positive:5,negative:passed+extra,total:passed+extra+5};
}
if(typeof module!=='undefined'){
 const {verify}=require('./endurance-evidence.js');
 module.exports={smokeLog,selfTest};
 if(require.main===module){
  if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest(verify)));
  else if(process.argv.length===4||process.argv.length===5){const fs=require('fs');console.log(JSON.stringify(smokeLog(verify,fs.readFileSync(process.argv[2],'utf8'),fs.readFileSync(process.argv[3],'utf8'),process.argv[4])));}
  else throw Error('usage: endurance-smoke-log.js --self-test | INSTRUMENTATION LOGCAT');
 }
}
