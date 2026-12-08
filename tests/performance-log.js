'use strict';
// Reconstruct exact report from same-PID native logcat chunks and validate using
// checkout-bound expected Git objects supplied by the CI runner.
function verifyLog(verify,instrumentation,log,expected){
 if(!expected||!['commit','baselineBlob','currentBlob'].every(k=>/^[a-f0-9]{40}$/.test(expected[k]||'')))throw Error('missing expected source identity');
 const ok=[...instrumentation.matchAll(/^\s*OK \((\d+) tests?\)\s*$/gm)];
 const time=[...instrumentation.matchAll(/^\s*Time: ([\d,]+(?:\.\d+)?)\s*$/gm)];
 if(ok.length!==1||ok[0][1]!=='1'||time.length!==1||!(Number(time[0][1].replace(/,/g,''))>0)||/FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED|Process crashed/.test(instrumentation))throw Error('instrumentation');
 let pid=null,terminal=null;const chunks=[];
 for(const line of log.split(/\r?\n/)){
  const m=/^\s*\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+([1-9]\d*)\s+\d+\s+I\s+LoopChatQA: (.*)$/.exec(line);if(!m)continue;
  const event=m[2];if(!event.startsWith('PERFORMANCE_CHUNK')&&!event.startsWith('PERFORMANCE_REPORT_PASS'))continue;
  if(terminal||pid!==null&&pid!==m[1])throw Error('terminal or PID');pid=m[1];
  if(event.startsWith('PERFORMANCE_CHUNK')){
   const c=/^PERFORMANCE_CHUNK (0|[1-9]\d*) (.+)$/.exec(event);
   if(!c||Number(c[1])!==chunks.length||c[2].length>700||chunks.length>=100)throw Error('chunk');
   chunks.push(c[2]);
  }else{
   const t=/^PERFORMANCE_REPORT_PASS ([a-f0-9-]{36}) ([1-9]\d*)$/.exec(event);
   if(!t||Number(t[2])!==chunks.length)throw Error('terminal');terminal=t[1];
  }
 }
 if(!terminal||!chunks.length)throw Error('missing terminal');
 const report=JSON.parse(chunks.join(''));
 if(report.run!==terminal||String(report.resources?.pid)!==pid||!Object.keys(expected).every(k=>report.environment?.[k]===expected[k]))throw Error('report identity');
 return verify(report);
}
function selfTest(){
 const expected={commit:'a'.repeat(40),baselineBlob:'b'.repeat(40),currentBlob:'c'.repeat(40)},id='12345678-1234-1234-1234-123456789012';
 const report={run:id,resources:{pid:123},environment:expected,payload:'x'.repeat(800)};
 const data=JSON.stringify(report),prefix='12-08 22:00:00.123  123  456 I LoopChatQA: ';
 const log=[prefix+'PERFORMANCE_CHUNK 0 '+data.slice(0,700),prefix+'PERFORMANCE_CHUNK 1 '+data.slice(700),prefix+'PERFORMANCE_REPORT_PASS '+id+' 2'].join('\n');
 const ins='Time: 3.14\nOK (1 test)\n';let positive=0,negative=0;
 const verify=x=>x.payload===report.payload?x:(()=>{throw Error('payload');})();
 if(verifyLog(verify,ins,log,expected).run!==id)throw Error('positive');positive++;
 const bad=[[ins,log.replace('CHUNK 1','CHUNK 2'),expected],[ins,log.split('\n').slice(0,2).join('\n'),expected],[ins,log+'\n'+log.split('\n')[0],expected],[ins,log.replace('123  456','124  456'),expected],[ins,log.replace(id+' 2',id+' 3'),expected],[ins,log.replace(id+' 2','12345678-1234-1234-1234-123456789013 2'),expected],[ins.replace('1 test','2 tests'),log,expected],[ins+'FAILURES!!!',log,expected],[ins,log,{...expected,commit:'d'.repeat(40)}],[ins,log,{}],[ins,log.replace('PERFORMANCE_CHUNK 0','PERFORMANCE_CHUNK_SUFFIX 0'),expected],[ins,log.replace('I LoopChatQA:','I OtherTag:'),expected]];
 for(const [a,b,c] of bad){let rejected=false;try{verifyLog(verify,a,b,c);}catch(e){rejected=true;}if(!rejected)throw Error('negative '+negative);negative++;}
 return {positive,negative,total:positive+negative};
}
if(typeof module!=='undefined'){
 module.exports={verifyLog,selfTest};
 if(typeof require!=='undefined'&&require.main===module){
  if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest()));
  else if(process.argv.length===7){const fs=require('fs');console.log(JSON.stringify(verifyLog(require('./performance-evidence.js').verify,fs.readFileSync(process.argv[2],'utf8'),fs.readFileSync(process.argv[3],'utf8'),{commit:process.argv[4],baselineBlob:process.argv[5],currentBlob:process.argv[6]})));}
  else throw Error('usage: performance-log.js --self-test | INSTRUMENTATION LOGCAT COMMIT BASELINE_BLOB CURRENT_BLOB');
 }
}
