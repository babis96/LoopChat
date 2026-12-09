'use strict';
// Independent verification of the isolated Android stream-recovery test.
// The markers certify the assertions of the specific instrumentation source,
// not a live-service recovery or proof of arbitrary external tool outcomes.
const markers=['RECOVERY_STARTUP_ISOLATED_PASS','STREAM_ALERT_CLASSIFIED_PASS','STREAM_READ_ONLY_NO_RETRY_NO_SEND_PASS'];
function verifyStream(instrumentation,logcat,mode='initial'){
 if(mode!=='initial'&&mode!=='ack')throw Error('unknown stream mode');
 const expected=mode==='initial'?markers:[markers[0],markers[1],'STREAM_ACK_READ_ONLY_NO_RETRY_NO_RESEND_PASS'];
 const ok=[...instrumentation.matchAll(/^\s*OK \((\d+) tests?\)\s*$/gm)];
 const times=[...instrumentation.matchAll(/^\s*Time: ((?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d{1,3})?)\s*$/gm)];
 if(ok.length!==1||ok[0][1]!=='1'||/FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED|Process crashed/.test(instrumentation))throw Error('instrumentation failed');
 if(times.length!==1)throw Error('missing duration');
 const seconds=Number(times[0][1].replace(/,/g,''));
 if(!Number.isFinite(seconds)||seconds<=0)throw Error('invalid duration');
 let pid=null,index=0;const receipts=[];
 for(const line of logcat.split(/\r?\n/)){
  const m=/^\s*(\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+)\s+([1-9]\d*)\s+\d+\s+I\s+LoopChatQA:\s+(.*)$/.exec(line);
  if(!m)continue;
  const event=m[3].trimEnd();
  if(!/^(RECOVERY_STARTUP_ISOLATED|STREAM_ALERT_CLASSIFIED|STREAM_READ_ONLY|STREAM_ACK_READ_ONLY)/.test(event))continue;
  if(index>=expected.length||event!==expected[index])throw Error('missing, malformed or out-of-order marker');
  if(pid!==null&&pid!==m[2])throw Error('native process changed');
  pid=m[2];index++;receipts.push({marker:event,stamp:m[1]});
 }
 if(index!==expected.length)throw Error('incomplete evidence');
 return {scope:'offline-fixture',pid:Number(pid),seconds,receipts,assertedRecoveryCount:1,assertedSendCount:mode==='ack'?1:0,assertedResendCount:0,assertedRetryClicks:0,liveServiceCertified:false};
}
function selfTest(){
 const ins='Time: 45.123\nOK (1 test)\n',lines=markers.map((m,i)=>'12-09 00:01:0'+i+'.000  123  456 I LoopChatQA: '+m),log=lines.join('\n');
 let total=0;const ck=b=>{if(!b)throw Error('case '+total);total++;};
 const got=verifyStream(ins,log);ck(got.pid===123);ck(got.seconds===45.123);ck(got.assertedRecoveryCount===1&&got.assertedSendCount===0&&got.assertedRetryClicks===0);ck(!got.liveServiceCertified);
 for(const [i,l] of [[ins+'FAILURES!!!',log],[ins+'OK (1 test)',log],[ins.replace('1 test','0 tests'),log],[ins.replace('45.123','0'),log],['OK (1 test)',log],[ins,lines.slice(1).join('\n')],[ins,lines.slice(0,2).join('\n')],[ins,[lines[1],lines[0],lines[2]].join('\n')],[ins,log+'\n'+lines[2]],[ins,log.replace(lines[1],lines[1]+'_EXTRA')],[ins,log.replace(lines[2],lines[2].replace('  123  ','  124  '))],[ins,log.replace(' I LoopChatQA:',' W LoopChatQA:')],[ins,'echo '+markers.join(' ')]]){
  let rejected=false;try{verifyStream(i,l)}catch(e){rejected=true;}ck(rejected);
 }
 const ack=log.replace(markers[2],'STREAM_ACK_READ_ONLY_NO_RETRY_NO_RESEND_PASS');
 const v=verifyStream(ins,ack,'ack');ck(v.assertedSendCount===1&&v.assertedResendCount===0&&v.assertedRetryClicks===0);
 for(const [l,mode] of [[ack,'initial'],[log,'ack'],[log,'wrong'],[ack+'\n'+lines[2],'ack']]){let rejected=false;try{verifyStream(ins,l,mode)}catch(e){rejected=true;}ck(rejected);}
 return {total};
}
module.exports={verifyStream,selfTest};
if(require.main===module){
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest()));
 else if(process.argv.length===4||process.argv.length===5){const fs=require('fs');console.log(JSON.stringify(verifyStream(fs.readFileSync(process.argv[2],'utf8'),fs.readFileSync(process.argv[3],'utf8'),process.argv[4])));}
 else throw Error('usage: stream-interruption-log.js --self-test | INSTRUMENTATION LOGCAT [initial|ack]');
}
