'use strict';
// Dormant workflow generator. Never dispatches or writes a workflow into the repo.
const modes=['foreground','screen-off','multitasking'].flatMap(phase=>['pilot','15m','60m'].map(size=>phase+'-repeat-'+size));
function build(template,mode){
 if(!modes.includes(mode))throw Error('unknown pilot');
 const timeout=mode.endsWith('-60m')?90:mode.endsWith('-15m')?40:20;
 const path='.github/workflows/owned-endurance-repeat-qa.yml';
 function swap(s,x,y){if(s.split(x).length!==2)throw Error('template anchor '+x);return s.replace(x,y);}
 if(!template.includes("paths: ['"+path+"']")||!template.includes('branches: [road-to-4.0]')||!template.includes("github.event.repository.private == false")||!template.includes("runs-on: ubuntu-latest")||!template.includes("permissions:\n  contents: read"))throw Error('unsafe template');
 if(/workflow_dispatch:|schedule:|upload-artifact|self-hosted|matrix:/.test(template))throw Error('unexpected runner or trigger');
 let out=swap(template,'name: LoopChat 3.9 repeated-work foreground pilot QA','name: LoopChat 3.9 '+mode+' QA');
 out=swap(out,'timeout-minutes: 20','timeout-minutes: '+timeout);
 out=swap(out,'name: Three-minute production-driver repeated-work pilot on local fixture','name: Isolated '+mode+' on local fixture');
 out=swap(out,'script: bash tests/run-endurance-repeat-ci.sh','script: bash tests/run-endurance-repeat-ci.sh '+mode);
 return out;
}
function selfTest(template){
 let n=0;const ck=b=>{if(!b)throw Error('test '+n);n++;};
 for(const mode of modes){const w=build(template,mode);ck(w.includes('script: bash tests/run-endurance-repeat-ci.sh '+mode));ck(w.includes('timeout-minutes: '+(mode.endsWith('-60m')?90:mode.endsWith('-15m')?40:20)));ck(w.match(/android-emulator-runner@/g)?.length===1);}
 for(const [t,m] of [[template,'mixed'],[template,'foreground'],[template.replace('runs-on: ubuntu-latest','runs-on: self-hosted'),modes[0]],[template+'\nworkflow_dispatch:',modes[0]],[template.replace('branches: [road-to-4.0]','branches: [main]'),modes[0]],[template.replace('timeout-minutes: 20','timeout-minutes: 360'),modes[0]]]){let reject=false;try{build(t,m)}catch(e){reject=true;}ck(reject);}
 return {total:n};
}
module.exports={build,selfTest};
if(require.main===module){
 const t=require('fs').readFileSync('tests/templates/endurance-repeat-base.yml','utf8');
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest(t)));
 else if(process.argv.length===3)process.stdout.write(build(t,process.argv[2]));
 else throw Error('usage: endurance-repeat-workflow.js --self-test | MODE');
}
