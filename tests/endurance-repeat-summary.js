'use strict';
// Descriptive receipt intervals from already verified native evidence.
const {verify}=require('./endurance-evidence.js');
const {repeatLog}=require('./endurance-repeat-log.js');
function summarizeRepeat(instrumentation,log,mode){
 const result=repeatLog(verify,instrumentation,log,mode);
 const rows=log.split(/\r?\n/).flatMap(line=>{const m=/^\s*\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+([1-9]\d*)\s+\d+\s+I\s+LoopChatQA:\s+ENDURANCE_REPEAT_ROW (.*)$/.exec(line);return m?[{pid:Number(m[1]),row:JSON.parse(m[2])}]:[];});
 const first=rows[0].row,last=rows.at(-1).row,intervals=[];
 let lower=first.elapsed,maxGapMs=0,maxSampleGapMs=0;
 for(let i=1;i<rows.length;i++){const p=rows[i-1].row,x=rows[i].row;maxSampleGapMs=Math.max(maxSampleGapMs,x.elapsed-p.elapsed);maxGapMs=Math.max(maxGapMs,x.elapsed-lower);if(x.confirmed>p.confirmed){intervals.push({receipt:x.confirmed,earliestMs:p.elapsed-first.elapsed,latestMs:x.elapsed-first.elapsed,active:x.active});lower=p.elapsed;}}
 return {...result,pid:rows[0].pid,run:first.run,session:first.session,activeReceipts:intervals.filter(x=>x.active).length,intervals,maxGapMs,maxSampleGapMs,totalReads:last.reads-first.reads,terminal:last.terminal,limits:'Sampled offline fixture evidence, not continuous observation or live-device endurance.'};
}
module.exports={summarizeRepeat};
if(require.main===module){
 if(process.argv.length!==5)throw Error('usage: endurance-repeat-summary.js INSTRUMENTATION LOGCAT MODE');
 const fs=require('fs');console.log(JSON.stringify(summarizeRepeat(fs.readFileSync(process.argv[2],'utf8'),fs.readFileSync(process.argv[3],'utf8'),process.argv[4])));
}
