'use strict';
// Verify raw native smoke logcat records, never infer an 8h endurance result.
function smokeLog(verify, instrumentation, logcat) {
 const summaries=[...instrumentation.matchAll(/^\s*OK \((\d+) tests?\)\s*$/gm)].map(m=>m[1]);
 if(summaries.length!==1||summaries[0]!=="1"||/FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED|Process crashed/.test(instrumentation))throw Error("instrumentation not successful");
 const rows=[];let terminal=false;
 for(const line of logcat.split(/\r?\n/)){
  const m=/^\s*\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+\d+\s+\d+\s+I\s+LoopChatQA:\s+(.*)$/.exec(line);
  if(!m)continue;
  const event=m[1];
  if(event.startsWith("ENDURANCE_SMOKE_ROW ")){
   if(terminal)throw Error("row after terminal");
   rows.push(JSON.parse(event.slice("ENDURANCE_SMOKE_ROW ".length)));
  }else if(event.startsWith("OWNED_ENDURANCE_SMOKE_PASS")){
   if(terminal||event!=="OWNED_ENDURANCE_SMOKE_PASS")throw Error("invalid terminal marker");
   terminal=true;
  }
 }
 if(!terminal)throw Error("missing terminal marker");
 return verify(rows,"foreground-smoke");
}
function selfTest(verify){
 const id=n=>"12345678-1234-1234-1234-"+String(n).padStart(12,"0");
 const route="/c/qa-endurance-"+id(6),prefix="12-08 20:00:00.001  100  200 I LoopChatQA: ",t="OK (1 test)\n";
 const rows=[0,30000,60000,75000,90000].map((elapsed,i)=>{
  const done=i===4,attempts=i>=3?1:0,confirmed=done?1:0;
  return {schema:1,scope:"offline-fixture",mode:"foreground-smoke",seq:i,event:i===0?"start":done?"finish":"sample",run:id(1),session:id(2),process:id(3),view:id(4),lease:id(5),route,elapsed:1000+elapsed,reads:Math.min(i,3),attempts,confirmed,clicks:attempts,_observedClicks:attempts?[id(7)]:[],manualRecoveries:0,wrongRoutes:0,duplicateClicks:0,failures:0,journalSession:id(2),journalRoute:route,journalAttempts:attempts,journalConfirmed:confirmed,interactive:true,foreground:true,leaseHeld:!done,active:!done,journalActive:!done,terminal:done?"COMPLETED":""};
 });
 const line=r=>prefix+"ENDURANCE_SMOKE_ROW "+JSON.stringify(r),last=prefix+"OWNED_ENDURANCE_SMOKE_PASS";
 const good=[...rows.map(line),last].join("\n");
 const actual=smokeLog(verify,t,good);if(actual.confirmed!==1||actual.elapsedMs!==75000)throw Error("positive");
 const bad=[[t,good.replace(last,"")],[t,good+"\n"+last],[t,good+"\n"+line(rows[4])],[t,good.replace(last,last+"_SUFFIX")],[t,good.replaceAll("I LoopChatQA:","I OtherTag:")],[t,good.replace(line(rows[2]),prefix+"ENDURANCE_SMOKE_ROW {")],[t,good.replace(line(rows[2]),"")],[t,good.replace(line(rows[2]),line({...rows[2],elapsed:1001}))],[t,good.replace(line(rows[1]),line({...rows[1],session:id(9)}))],["OK (2 tests)\n",good],[t+t,good],[t+"FAILURES!!!",good],[t+"INSTRUMENTATION_ABORTED",good],[t,good.replace(line(rows[4]),line({...rows[4],mode:"foreground"}))]];
 let passed=0;
 for(const [instrumentation,logcat] of bad){let rejected=false;try{smokeLog(verify,instrumentation,logcat);}catch(e){rejected=true;}if(!rejected)throw Error("negative "+passed);passed++;}
 return {positive:1,negative:passed,total:passed+1};
}
if(typeof module!=='undefined'){
 const {verify}=require('./endurance-evidence.js');
 module.exports={smokeLog,selfTest};
 if(require.main===module){
  if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest(verify)));
  else if(process.argv.length===4){const fs=require('fs');console.log(JSON.stringify(smokeLog(verify,fs.readFileSync(process.argv[2],'utf8'),fs.readFileSync(process.argv[3],'utf8'))));}
  else throw Error('usage: endurance-smoke-log.js --self-test | INSTRUMENTATION LOGCAT');
 }
}
