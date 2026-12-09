'use strict';
// Check schedule headroom for the existing offline pilot; not a runtime guarantee.
function plan(mode){
 const m=/^(foreground|screen-off|multitasking)-repeat-(pilot|15m|60m)$/.exec(mode);
 const full=['foreground','screen-off','multitasking','mixed'].includes(mode);
 if(!m&&!full)throw Error('mode');
 const duration=full?28800000:{pilot:180000,'15m':900000,'60m':3600000}[m[2]],limit=full?97:m[2]==='60m'?13:4,gap=!full&&m[2]==='pilot'?90000:360000;
 const offsets=Array.from({length:limit},(_,i)=>15000+Math.floor((duration-45000)*i/(limit-1)));
 const releaseSpacing=Math.max(...offsets.slice(1).map((t,i)=>t-offsets[i]));
 // Conservative illustrative budget: up to 35s receipt observation plus
 // up to 10s earlier sample uncertainty, excluding unforeseen scheduling stalls.
 const assumedReceiptDelay=35000,assumedSampleUncertainty=10000;
 const illustrativeGap=releaseSpacing+assumedReceiptDelay+assumedSampleUncertainty;
 return {mode,duration,limit,gap,offsets,releaseSpacing,illustrativeGap,headroom:gap-illustrativeGap,...(full?{segments:mode==='mixed'?3:1,totalMinimumDuration:duration*(mode==='mixed'?3:1),totalReceipts:limit*(mode==='mixed'?3:1)}:{}),limits:'Planning arithmetic only; actual elapsed samples and verifier decide pass.'};
}
function selfTest(java,evidence){
 for(const fragment of ['15000L+(duration-45000L)*(n-1)/(limit-1)','duration==3600000L?13:4','SystemClock.elapsedRealtime()+35000L','Math.min(10000L,remaining)','mode.endsWith("-60m")?3600000L:mode.endsWith("-15m")?900000L:180000L'])if(!java.includes(fragment))throw Error('Java schedule drift: '+fragment);
 if(!evidence.includes('[["pilot",180000,4,90000],["15m",900000,4,360000],["60m",3600000,13,360000]]'))throw Error('evidence profile drift');
 if(!java.includes('if(remaining<=10000L)break;\n        repeatSample(c,evidence,false,phaseMultitasking);'))throw Error('fractional sample guard');
 let total=7;const ck=b=>{if(!b)throw Error('case '+total);total++;};
 for(const phase of ['foreground','screen-off','multitasking'])for(const suffix of ['pilot','15m','60m']){
  const p=plan(phase+'-repeat-'+suffix);ck(p.offsets.length===p.limit);ck(p.offsets[0]===15000);ck(p.offsets.at(-1)===p.duration-30000);ck(p.offsets.every((t,i)=>i===0||t>p.offsets[i-1]));ck(p.headroom>=0);
 }
 for(const mode of ['foreground','screen-off','multitasking','mixed']){
  const p=plan(mode);ck(p.duration===28800000);ck(p.limit===97);ck(p.offsets[0]===15000);ck(p.offsets.at(-1)===p.duration-30000);ck(p.headroom>0);ck(p.totalMinimumDuration===(mode==='mixed'?86400000:28800000));ck(p.totalReceipts===(mode==='mixed'?291:97));
 }
 for(const bad of ['mixed-repeat-60m','foreground-repeat-8h','foreground-repeat-','unknown']){let rejected=false;try{plan(bad);}catch(e){rejected=true;}ck(rejected);}
 return {total};
}
module.exports={plan,selfTest};
if(require.main===module){
 const fs=require('fs');
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest(fs.readFileSync('app/src/androidTest/java/gr/loopchat/app/ScreenOffTest.java','utf8'),fs.readFileSync('tests/endurance-evidence.js','utf8'))));
 else if(process.argv.length===3)console.log(JSON.stringify(plan(process.argv[2])));
 else throw Error('usage: endurance-repeat-plan.js --self-test | MODE');
}
