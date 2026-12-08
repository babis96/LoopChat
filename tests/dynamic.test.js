const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const ctx={};vm.createContext(ctx);vm.runInContext(fs.readFileSync('app/src/main/assets/probe.js','utf8'),ctx);
const decide=require('../app/src/main/assets/engine.js');
let n=0;const eq=(a,b)=>{assert.equal(a,b);n++};
const block=(t)=>'Result\nTB_NEXT_PROMPT_BEGIN\n'+t+'\nTB_NEXT_PROMPT_END\nTB_CONTINUE';
eq(ctx.nextPromptBlock(block('Next task\nWith QA')),'Next task\nWith QA');
eq(ctx.nextPromptBlock(block('Next task').replace(/\n/g,'\r\n')),'Next task');
for(const t of ['TB_CONTINUE',block(''),block('x')+'\nmore',block('x')+'\nTB_CONTINUE',block('x').replace('TB_NEXT_PROMPT_END',''),block('x').replace('TB_CONTINUE','TB_COMPLETE'),block('x').replace('TB_NEXT_PROMPT_END','TB_NEXT_PROMPT_END\nother'),block('TB_NEXT_PROMPT_BEGIN\nx'),block('TB_BLOCKED'),block('x'.repeat(8001)),block('x\u0000y')])eq(ctx.nextPromptBlock(t),'');
const p={ok:true,route:'/c/dynamic',complete:true,editor:true,turn:'a1',revision:'r1',user:'u1',marker:'TB_CONTINUE',nextPrompt:'Next task',commandMatches:0};
const cfg={dynamic:true,strict:true,delay:8000,max:0};
const s={running:true,route:p.route,count:0,confirmed:0};
eq(decide(s,{...p,nextPrompt:''},100,cfg).state.running,false);
eq(decide(s,{...p,marker:''},100,{...cfg,strict:false}).state.running,false);
eq(decide(s,{...p,conversationFull:true},100,{...cfg,rollover:true}).action,'none');
eq(decide(s,{...p,busy:true},100,cfg).action,'none');
let a=decide(s,p,100,cfg);eq(a.action,'none');a=decide(a.state,p,8200,cfg);eq(a.action,'send');eq(a.state.sentDynamic,true);eq(a.state.nextPrompt,undefined);
let b=decide(a.state,{...p,busy:true,turn:'a2',user:'u2',revision:'r2',latestUserMatches:false},8300,cfg);eq(b.state.confirmed,0);eq(b.action,'none');
b=decide(b.state,{...p,busy:true,turn:'a2',user:'u2',revision:'r2',latestUserMatches:true,commandMatches:1},8400,cfg);eq(b.state.confirmed,1);
b=decide(b.state,{...p,turn:'a2',user:'u2',revision:'r2',latestUserMatches:true,commandMatches:1,nextPrompt:'Different task'},8500,cfg);eq(b.action,'none');b=decide(b.state,{...p,turn:'a2',user:'u2',revision:'r2',latestUserMatches:true,commandMatches:1,nextPrompt:'Different task'},17000,cfg);eq(b.action,'send');eq(b.state.count,2);
eq(decide(s,{...p,marker:'TB_COMPLETE'},100,cfg).state.phase,'COMPLETED');
eq(decide(s,{...p,marker:'TB_BLOCKED'},100,cfg).state.phase,'PAUSED');
let clicks=0;const editor={value:'Next task',blur:()=>{}};
ctx.inspect=()=>({p:{...p,send:true},editor,send:{click:()=>clicks++},nextPrompt:()=> 'Changed'});
eq(ctx.clickFilled('Next task','a1',false,false,false,'r1','Next task').ok,false);eq(clicks,0);
ctx.inspect=()=>({p:{...p,send:true},editor,send:{click:()=>clicks++},nextPrompt:()=> 'Next task'});
eq(ctx.clickFilled('Next task','a1',false,false,false,'r1','Next task').ok,true);eq(clicks,1);

// Reproduce device failure: click observed, no new recognized user, a different completed response.
const prepared={...a.state,operationStage:'CLICK_OBSERVED',sentDocument:'doc-a',sentUser:'u1',sentTurn:'a1',sentRevision:'r1'};
const next={...p,documentStamp:'doc-a',documentReady:true,turn:'a2',revision:'r2',user:'u1',latestUserMatches:false,nextPrompt:'Different task'};
let c=decide(prepared,next,9000,cfg);eq(c.state.confirmed,0);eq(c.action,'none');
c=decide(c.state,next,16999,cfg);eq(c.state.confirmed,0);
c=decide(c.state,next,17000,cfg);eq(c.state.confirmed,1);eq(c.state.receiptEvidence,'same_document_response');eq(c.action,'none');
c=decide(c.state,next,25000,cfg);eq(c.action,'send');eq(c.state.count,2);
for(const [state,observation] of [[{...prepared,operationStage:'CLICK_REQUESTED'},next],[prepared,{...next,documentStamp:'doc-b'}],[prepared,{...next,user:'u2'}],[prepared,{...next,turn:'mounted:2'}],[prepared,{...next,revision:'r1'}],[prepared,{...next,complete:false}],[prepared,{...next,draft:true}]]){
 let t=decide(state,observation,9000,cfg);t=decide(t.state,observation,18000,cfg);eq(t.state.confirmed,0);eq(t.action,'none');
}
let changed=decide(prepared,next,9000,cfg);changed=decide(changed.state,{...next,revision:'r3'},18000,cfg);eq(changed.state.confirmed,0);
changed=decide(changed.state,{...next,revision:'r3'},26000,cfg);eq(changed.state.confirmed,1);

const queued={...s,queueStartTurn:'a1',queueStartRevision:'r1',queueStartDocument:'d1'};
const initial={...p,documentStamp:'d1'};
let q=decide(queued,initial,100,cfg);eq(q.action,'none');q=decide(q.state,initial,8200,cfg);eq(q.action,'send');
for(const change of [{turn:'a2'},{revision:'r2'},{documentStamp:'d2'},{busy:true},{draft:true},{complete:false},{marker:'TB_COMPLETE'}]){let t=decide(queued,{...initial,...change},100,cfg);eq(t.state.running,false);eq(t.action,'none');}
const qi={...queued,queueInitial:true,queueStartUser:'u1'};
const pi={...initial,marker:'TB_COMPLETE',documentReady:true,latestUserMatches:false};
const ci={...cfg,initialAuthorized:true};
let ii=decide(qi,pi,100,ci);eq(ii.action,'none');ii=decide(ii.state,pi,8200,ci);eq(ii.action,'send');eq(ii.state.count,1);eq(ii.state.queueInitial,false);eq(ii.state.queueInitialSubmission,true);
for(const [ob,config] of [[pi,cfg],[{...pi,commandMatches:1},ci],[{...pi,latestUserMatches:true},ci],[{...pi,user:'u2'},ci],[{...pi,documentStamp:'other'},ci],[{...pi,marker:'TB_CONTINUE'},ci],[{...pi,draft:true},ci],[{...pi,complete:false},ci]]){const z=decide(qi,ob,100,config);eq(z.action,'none');eq(z.state.running,false);}
let j=decide(ii.state,pi,9000,ci);eq(j.action,'none');eq(j.state.confirmed,0);
const ig={route:pi.route,documentStamp:'d1',user:'u1'};
let initialClicks=0;ctx.inspect=()=>({p:{...pi,send:true},editor,send:{click:()=>initialClicks++}});
eq(ctx.clickFilled('Next task','a1',false,false,false,'r1','',ig).ok,true);eq(initialClicks,1);
ctx.inspect=()=>({p:{...pi,send:true,commandMatches:1},editor,send:{click:()=>initialClicks++}});
eq(ctx.clickFilled('Next task','a1',false,false,false,'r1','',ig).ok,false);eq(initialClicks,1);
// A stale terminal marker in a full chat cannot certify an outstanding receipt.
const fullOld={...pi,conversationFull:true};
let full=decide({...ii.state,operationStage:'CLICK_OBSERVED'},fullOld,9000,ci);
eq(full.state.running,true);eq(full.state.confirmed,0);eq(full.action,'none');
const freshFull={...fullOld,documentReady:true,documentStamp:'d1',turn:'a2',revision:'r2',user:'u2',commandMatches:1,latestUserMatches:true};
full=decide({...ii.state,operationStage:'CLICK_OBSERVED'},freshFull,10000,ci);
eq(full.state.confirmed,1);eq(full.state.phase,'COMPLETED');
full=decide({...ii.state,operationStage:'CLICK_OBSERVED'},{...freshFull,marker:'TB_CONTINUE',nextPrompt:'Next'},10000,ci);
eq(full.state.running,false);eq(full.state.confirmed,1);eq(full.action,'none');eq(full.state.phase,'PAUSED');
let path=decide({...ii.state,operationStage:'CLICK_OBSERVED'},{...freshFull,conversationFull:false,marker:'TB_CONTINUE',nextPrompt:'Verify'},10000,ci);
eq(path.state.confirmed,1);path=decide(path.state,{...freshFull,conversationFull:false,marker:'TB_CONTINUE',nextPrompt:'Verify'},18100,ci);
eq(path.action,'send');eq(path.state.queueInitialSubmission,false);
path=decide({...path.state,operationStage:'CLICK_OBSERVED'},{...freshFull,conversationFull:false,turn:'a3',revision:'r3',user:'u3'},20000,ci);
eq(path.state.phase,'COMPLETED');eq(path.state.confirmed,2);
ctx.inspect=()=>({p:{...pi,complete:false,send:true},editor,send:{click:()=>initialClicks++}});
eq(ctx.clickFilled('Next task','a1',false,false,false,'r1','',ig).ok,false);eq(initialClicks,1);
console.log(n+' dynamic prompt assertions PASS');

// Dynamic rollover is allowed only with an independently recognized capacity notice,
// stable completed response, exact continuation, linked project and settled receipt.
const hp={...p,conversationFull:true,documentReady:true,documentStamp:'doc-full',nextPrompt:'Continue only authorized work'};
const hc={...cfg,rollover:true,dynamicRollover:true};
let h=decide(s,hp,100,hc);eq(h.state.running,true);eq(h.action,'none');
h=decide(h.state,hp,8099,hc);eq(h.action,'none');
h=decide(h.state,hp,8100,hc);eq(h.action,'rollover');eq(h.state.phase,'HANDOFF');
for(const ob of [{marker:'TB_BLOCKED'},{marker:'TB_COMPLETE'},{nextPrompt:''},{draft:true},{documentReady:false},{turn:'mounted:1'},{error:true},{alertUnconfirmed:true}]){let z=decide(s,{...hp,...ob},100,hc);eq(z.action,'none');}
eq(decide(s,{...hp,marker:'TB_BLOCKED'},100,hc).state.fullHandoffReview,undefined);
eq(decide(s,{...hp,marker:'TB_COMPLETE'},100,hc).state.phase,'COMPLETED');
for(const c of [{rollover:false},{dynamicRollover:false}])eq(decide(s,hp,100,{...hc,...c}).state.running,false);
eq(decide({...s,queueId:'reserved'},hp,100,hc).state.running,false);
eq(decide({...s,count:1,confirmed:0},hp,100,hc).action,'none');
eq(decide({...s,count:1,confirmed:1,lastConfirmedAttempt:1},hp,100,{...hc,max:1}).state.running,false);
let changedFull=decide(s,hp,100,hc);changedFull=decide(changedFull.state,{...hp,revision:'changed'},8100,hc);eq(changedFull.action,'none');
let noNotice=decide(s,{...hp,conversationFull:false,marker:'TB_BLOCKED'},100,hc);eq(noNotice.state.phase,'PAUSED');eq(noNotice.state.fullHandoffReview,undefined);
let receipt={...hp,route:'/c/new',user:'dom:user-new',latestUserMatches:true,commandMatches:1};
eq(ctx.dynamicHandoffReceipt(receipt,'/c/new'),true);
for(const ob of [{latestUserMatches:false},{commandMatches:2},{user:'mounted:1'},{draft:true},{documentReady:false},{route:'/c/other'}])eq(ctx.dynamicHandoffReceipt({...receipt,...ob},'/c/new'),false);
eq(ctx.handoffSource(hp,hp.route,hp.turn,hp.revision,hp.documentStamp),true);
eq(ctx.handoffSource({...hp,revision:'changed'},hp.route,hp.turn,hp.revision,hp.documentStamp),false);
console.log(n+' total dynamic and handoff assertions PASS');

let broken=decide(s,hp,100,hc);broken=decide(broken.state,{...hp,busy:true},9000,hc);broken=decide(broken.state,hp,10000,hc);eq(broken.action,'none');eq(broken.state.handoffAt,10000);broken=decide(broken.state,hp,18000,hc);eq(broken.action,'rollover');
console.log(n+' dynamic assertions including interrupted handoff PASS');

// Idle rollover requires stable, settled evidence; no rollover during generation or errors.
const ic={...hc,idleRollover:true};
const ip={...hp,conversationFull:false,marker:'TB_BLOCKED',nextPrompt:''};
let it=decide(s,ip,100,ic);eq(it.state.running,true);eq(it.action,'none');
it=decide(it.state,ip,120099,ic);eq(it.action,'none');
it=decide(it.state,ip,120100,ic);eq(it.action,'rollover');eq(it.state.handoffMode,'idle');
for(const ob of [{busy:true},{draft:true},{error:true},{alertUnconfirmed:true},{documentReady:false},{turn:'mounted:1'},{marker:'TB_COMPLETE'},{marker:'TB_CONTINUE',nextPrompt:'Next'}]){let z=decide(s,{...ip,...ob},100,ic);z=decide(z.state,{...ip,...ob},120100,ic);eq(z.action==='rollover',false);}
let restarted=decide(s,ip,100,ic);restarted=decide(restarted.state,{...ip,busy:true},120100,ic);restarted=decide(restarted.state,ip,120200,ic);eq(restarted.action,'none');eq(restarted.state.idleAt,120200);
let revised=decide(s,ip,100,ic);revised=decide(revised.state,{...ip,revision:'new'},120100,ic);eq(revised.action,'none');
eq(decide({...s,count:1,confirmed:0},ip,120100,ic).action,'none');
eq(decide(s,ip,100,{...ic,max:0,rollover:false}).action,'none');
console.log(n+' dynamic assertions including idle rollover PASS');

const cp={...hp,route:'/c/new',user:'u-new',turn:'a-new',latestUserMatches:true,commandMatches:1,marker:'TB_CONTINUE',nextPrompt:'Continue'};
eq(ctx.cleanupReady(cp,'/c/old','/c/new'),true);
for(const ob of [{busy:true},{draft:true},{error:true},{alertUnconfirmed:true},{latestUserMatches:false},{commandMatches:2},{complete:false},{marker:'TB_BLOCKED'},{nextPrompt:''},{route:'/c/other'}])eq(ctx.cleanupReady({...cp,...ob},'/c/old','/c/new'),false);
for(const route of ['/c/new','https://evil.example/c/old','/c/old?x=1','/share/old',''])eq(ctx.cleanupReady(cp,route,'/c/new'),false);
console.log(n+' dynamic, idle and cleanup guard assertions PASS');

const lostEditor={...hp,conversationFull:false,editor:false,marker:'TB_CONTINUE',nextPrompt:'Continue'};
let le=decide(s,lostEditor,100,ic);eq(le.action,'none');eq(le.state.running,true);
le=decide(le.state,lostEditor,120100,ic);eq(le.action,'rollover');eq(le.state.handoffMode,'idle');
let restored=decide(s,lostEditor,100,ic);restored=decide(restored.state,{...lostEditor,editor:true},120100,ic);eq(restored.action,'none');eq(restored.state.idleAt,0);
console.log(n+' dynamic, idle and cleanup assertions including missing editor PASS');

// Device recording: capacity notice replaces the answer after a click. No fabricated receipt.
const cap={...hp,pairedCapacity:true,complete:false,marker:'',nextPrompt:'',user:'u2'};
const outstanding={...s,count:1,confirmed:0,lastConfirmedAttempt:0,waitingNew:true,pending:false,sentDynamic:true,operationStage:'CLICK_OBSERVED',sentTurn:cap.turn,sentRevision:cap.revision};
let cr=decide(outstanding,cap,100,ic);eq(cr.action,'none');eq(cr.state.confirmed,0);
cr=decide(cr.state,cap,8100,ic);eq(cr.action,'rollover');eq(cr.state.handoffMode,'capacity-reconcile');eq(cr.state.confirmed,0);eq(cr.state.count,1);
for(const ob of [{busy:true},{draft:true},{error:true},{alertUnconfirmed:true},{pairedCapacity:false},{conversationFull:false},{documentReady:false}]){let z=decide(outstanding,{...cap,...ob},100,ic);z=decide(z.state,{...cap,...ob},8100,ic);eq(z.action==='rollover',false);}
let cc=decide(outstanding,cap,100,ic);cc=decide(cc.state,{...cap,user:'u3'},8100,ic);eq(cc.action,'none');
console.log(n+' dynamic assertions including interrupted capacity PASS');

let limitCap=decide({...outstanding,retiredUnconfirmed:1},cap,100,{...ic,max:2});
eq(limitCap.state.running,false);eq(limitCap.action,'none');
console.log(n+' dynamic assertions including retained uncertain attempt limit PASS');

const noCta={...cap,pairedCapacity:false,directCapacity:true};let nc=decide(outstanding,noCta,100,ic);nc=decide(nc.state,noCta,8100,ic);eq(nc.action,'rollover');eq(nc.state.handoffMode,'capacity-reconcile');
const rec={...outstanding,recoveryGuard:true,projectRendererRecovery:true,recoveryDocument:'old-doc',sentMatches:0,sentUser:'old-user',sentTurn:'old-turn',sentRevision:'old-rev'};
const recoveredView={...hp,conversationFull:false,documentStamp:'new-doc',turn:'new-turn',revision:'new-rev',user:'new-user',latestUserMatches:true,commandMatches:1,complete:true};
let rr2=decide(rec,recoveredView,100,ic);eq(rr2.action,'none');rr2=decide(rr2.state,recoveredView,8100,ic);eq(rr2.state.recoveryGuard,false);eq(rr2.state.confirmed,1);eq(rr2.action,'none');
const uncertainView={...recoveredView,latestUserMatches:false,commandMatches:0};let rv=decide(rec,uncertainView,100,ic);rv=decide(rv.state,uncertainView,120100,ic);eq(rv.action,'rollover');eq(rv.state.handoffMode,'recovery-reconcile');eq(rv.state.confirmed,0);
for(const ob of [{busy:true},{draft:true},{error:true},{alertUnconfirmed:true},{documentReady:false}]){let z=decide(rec,{...uncertainView,...ob},100,ic);z=decide(z.state,{...uncertainView,...ob},120100,ic);eq(z.action==='rollover',false);}
console.log(n+' dynamic assertions including renderer loss and no-CTA capacity PASS');

// A stale, positively identified answer after a click must not trigger the same prompt again.
const staleAttempt={...outstanding,sentTurn:'old-answer',sentRevision:'old-revision',sentDocument:'doc',operationStage:'CLICK_OBSERVED'};
const staleView={...hp,conversationFull:false,pairedCapacity:false,documentStamp:'doc',turn:'old-answer',revision:'old-revision',user:'old-user',latestUserMatches:false,commandMatches:0,complete:true,marker:'TB_CONTINUE',nextPrompt:'Continue'};
let sta=decide(staleAttempt,staleView,100,ic);eq(sta.action,'none');sta=decide(sta.state,staleView,120100,ic);eq(sta.action,'rollover');eq(sta.state.handoffMode,'recovery-reconcile');eq(sta.state.confirmed,0);
for(const ob of [{busy:true},{draft:true},{error:true},{alertUnconfirmed:true},{documentReady:false}]){let z=decide(staleAttempt,{...staleView,...ob},100,ic);z=decide(z.state,{...staleView,...ob},120100,ic);eq(z.action==='rollover',false);}
let changedStale=decide(staleAttempt,staleView,100,ic);changedStale=decide(changedStale.state,{...staleView,documentStamp:'other'},120100,ic);eq(changedStale.action,'none');
console.log(n+' dynamic assertions including stale-send reconciliation PASS');

const reserve={...outstanding,operationStage:'PREPARED',count:3,confirmed:2,pending:true,waitingNew:false};
const rolled=decide.unsubmittedReservation(reserve);eq(rolled.count,2);eq(rolled.confirmed,2);eq(rolled.pending,false);eq(rolled.operationStage,'NOT_SUBMITTED');eq(rolled.stableSince,0);
for(const ob of [{operationStage:'CLICK_REQUESTED'},{operationStage:'CLICK_OBSERVED'},{queueId:'q'},{queueInitialSubmission:true},{count:4}])eq(decide.unsubmittedReservation({...reserve,...ob}),null);
console.log(n+' dynamic assertions including pre-click reservations PASS');

// A second renderer death while reconciliation is pending must preserve the original live identity.
const liveState={...outstanding,sentTurn:'old-answer',sentRevision:'old-rev',sentDocument:'original-doc',sentUser:'',sentMatches:0};
const livePage={...hp,conversationFull:false,documentStamp:'original-doc',turn:'message:live-new',revision:'partial',user:'',commandMatches:0,latestUserMatches:false,complete:false,busy:true,structure:{modernResponses:2,lastRole:'assistant'}};
let anchored=decide(liveState,livePage,100,ic);eq(anchored.state.liveResponseTurn,'message:live-new');eq(anchored.state.confirmed,0);eq(anchored.action,'none');
let again={...anchored.state,recoveryGuard:true,projectRendererRecovery:true,recoveryDocument:'second-doc',recoveryAt:0};
const finalPage={...livePage,documentStamp:'third-doc',revision:'finished',busy:false,complete:true,marker:'TB_CONTINUE',nextPrompt:'Continue'};
let done=decide(again,finalPage,1000,ic);eq(done.action,'none');done=decide(done.state,finalPage,9000,ic);eq(done.state.confirmed,1);eq(done.state.recoveryGuard,false);eq(done.state.receiptEvidence,'renderer_anchored_response');eq(done.action,'none');
for(const ob of [{turn:'message:other'},{user:'message:foreign',commandMatches:0},{structure:{modernResponses:2,lastRole:'user'}},{busy:true,complete:false},{draft:true}]){let z=decide(again,{...finalPage,...ob},1000,ic);z=decide(z.state,{...finalPage,...ob},9000,ic);eq(z.state.confirmed,0);eq(z.action==='send',false);}
for(const ob of [{documentStamp:'other-doc'},{turn:'mounted:2'},{user:'message:foreign'},{structure:{modernResponses:0,lastRole:'assistant'}}])eq(!!decide(liveState,{...livePage,...ob},100,ic).state.liveResponseTurn,false);
console.log(n+' dynamic assertions including repeated renderer recovery PASS');

 // Receipt must prove absence, not failure to select one unique visible anchor.
 // Stub only DOM queries; execute the actual clicked-stage cleanup probe.
 {
  const old='/c/old',next='/c/new';
  function receiptCase(remaining,hasReceipt=true,priorReceipt=false,dialogOpen=false){
   const element=(label,href='',visible=true)=>({isConnected:true,disabled:false,innerText:label,getClientRects:()=>visible?[{}]:[],getAttribute:k=>k==='href'?href:null});
   const anchors=remaining.map(visible=>element('Old',old,visible));
   const receipt=element('Chat deleted');
   const dialog=element('Delete');
   ctx.document={querySelectorAll:q=>q==='nav a[href],aside a[href]'?anchors:q==='[role="status"],[role="alert"]'?(hasReceipt?[receipt]:[]):q==='[role="alertdialog"],[role="dialog"]'?(dialogOpen?[dialog]:[]):[]};
   ctx.location={href:'https://chatgpt.com'+next};
   ctx.getComputedStyle=()=>({visibility:'visible'});
   ctx.window={performance:{timeOrigin:123},__loopchatCleanup:{oldRoute:old,newRoute:next,document:'123',stage:'clicked',started:Date.now(),before:new Set(priorReceipt?['Chat deleted']:[])}};
   return ctx.cleanupStep('command').status;
  }
  eq(receiptCase([]),'deleted');
  eq(receiptCase([true]),'wait');
  eq(receiptCase([true,true]),'wait');
  eq(receiptCase([false]),'wait');
  eq(receiptCase([true,false]),'wait');
  eq(receiptCase([],false),'wait');
  eq(receiptCase([],true,true),'wait');
  eq(receiptCase([],true,false,true),'wait');
  delete ctx.document;delete ctx.location;delete ctx.getComputedStyle;delete ctx.window;
  console.log('8 cleanup absence/receipt assertions PASS');
 }

 // Aborting a stale transaction must never click controls on another route/document.
 {
  function abortCase(route,stamp,stage,operation){
   let clicks=0;
   const button={isConnected:true,disabled:false,getClientRects:()=>[{}],getAttribute:k=>k==='aria-expanded'?'true':null,click:()=>clicks++};
   const cancel={isConnected:true,disabled:false,innerText:'Cancel',getClientRects:()=>[{}],getAttribute:()=>null,click:()=>clicks++};
   const dialog={isConnected:true,disabled:false,innerText:'Delete Old conversation?',getClientRects:()=>[{}],getAttribute:()=>null,querySelectorAll:()=>[cancel]};
   ctx.document={querySelectorAll:q=>q==='[role="alertdialog"],[role="dialog"]'&&stage==='dialog'?[dialog]:[]};
   ctx.location={href:'https://chatgpt.com'+route};ctx.getComputedStyle=()=>({visibility:'visible'});
   ctx.window={performance:{timeOrigin:stamp},__loopchatCleanup:{newRoute:'/c/new',document:'123',stage,button,title:'Old conversation',started:Date.now()}};
   if(operation==='step')ctx.cleanupStep('command');else ctx.cleanupAbort();
   eq(ctx.window.__loopchatCleanup,null);
   return clicks;
  }
  eq(abortCase('/c/new',123,'menu','abort'),1);
  eq(abortCase('/c/new',123,'dialog','abort'),1);
  eq(abortCase('/c/other',123,'menu','abort'),0);
  eq(abortCase('/c/new',456,'menu','abort'),0);
  eq(abortCase('/c/other',123,'dialog','abort'),0);
  eq(abortCase('/c/new',456,'dialog','abort'),0);
  eq(abortCase('/c/other',123,'menu','step'),0);
  eq(abortCase('/c/new',456,'dialog','step'),0);
  delete ctx.document;delete ctx.location;delete ctx.getComputedStyle;delete ctx.window;
  console.log('16 cleanup abort identity assertions PASS');
 }

 // A dialog must still belong to the exact original sidebar row before a destructive click.
 {
  function dialogCase(change){
   let deletes=0,cancels=0;
   const node=(label,href,click)=>({isConnected:true,disabled:false,innerText:label,getClientRects:()=>[{}],getAttribute:k=>k==='href'?href:null,click});
   const original=node('Old conversation','/c/old');
   const button=node('Options',null);
   const other=node('Old conversation','/c/old');
   const del=node('Delete',null,()=>deletes++),cancel=node('Cancel',null,()=>cancels++);
   const dialog=node('Delete Old conversation?',null);
   dialog.querySelectorAll=()=>[del,cancel];
   const row={isConnected:true,contains:e=>e===original||e===button};
   let anchors=[original];
   if(change==='missing')anchors=[];
   if(change==='replaced')anchors=[other];
   if(change==='duplicate')anchors=[original,other];
   if(change==='renamed')original.innerText='Different conversation';
   if(change==='detached')row.isConnected=false;
   if(change==='button_detached')button.isConnected=false;
   ctx.document={querySelectorAll:q=>q==='nav a[href],aside a[href]'?anchors:q==='[role="alertdialog"],[role="dialog"]'?[dialog]:[]};
   ctx.location={href:'https://chatgpt.com/c/new'};ctx.getComputedStyle=()=>({visibility:'visible'});
   ctx.inspect=()=>({p:{ok:true,route:'/c/new',documentReady:true,documentStamp:'123',complete:true,busy:false,draft:false,error:false,alertUnconfirmed:false,latestUserMatches:true,commandMatches:1,user:'dom:u',turn:'message:t',revision:'r',marker:'TB_COMPLETE'},nextPrompt:()=>''});
   ctx.window={performance:{timeOrigin:123},__loopchatCleanup:{oldRoute:'/c/old',newRoute:'/c/new',document:'123',turn:'message:t',revision:'r',stage:'dialog',title:'Old conversation',row,button,anchor:original,started:Date.now()}};
   const result=ctx.cleanupStep('command');
   eq(result.status,change==='none'?'clicked':'skip');
   eq(deletes,change==='none'?1:0);
   eq(cancels,0);
   if(change!=='none')eq(ctx.window.__loopchatCleanup,null);
  }
  for(const change of ['none','missing','replaced','duplicate','renamed','detached','button_detached'])dialogCase(change);
  delete ctx.document;delete ctx.location;delete ctx.getComputedStyle;delete ctx.window;
  console.log('27 cleanup final row identity assertions PASS');
 }

 // Exact HANDOFF_COMMIT leaves waitingNew true. A completed response plus capacity
 // notice must still follow the normal stable handoff lane, not reconciliation.
 {
  const page={...hp,pairedCapacity:false,directCapacity:true,user:'message:handoff-user',turn:'message:middle-answer',revision:'middle-revision',latestUserMatches:true,commandMatches:1,marker:'TB_CONTINUE',nextPrompt:'Verify final handoff.'};
  const committed={...s,count:1,confirmed:1,lastConfirmedAttempt:1,pending:false,waitingNew:true,sentDynamic:true,operationStage:'ACK_OBSERVED',receiptEvidence:'exact_handoff_user',sentDocument:page.documentStamp,sentUser:page.user,sentTurn:'',sentRevision:'',sentMatches:1};
  let x=decide(committed,page,100,ic);
  eq(x.action,'none');eq(x.state.handoffAt,100);eq(x.state.capacityAt||0,0);
  x=decide(x.state,page,8100,ic);
  eq(x.action,'rollover');eq(x.state.handoffMode||'','');eq(x.state.confirmed,1);eq(x.state.waitingNew,false);
  const terminal=decide(committed,{...page,marker:'TB_COMPLETE',nextPrompt:''},100,ic);
  eq(terminal.state.phase,'COMPLETED');eq(terminal.action,'none');
  for(const ob of [{complete:false},{latestUserMatches:false},{commandMatches:2},{user:'message:foreign'},{documentStamp:'other-doc'},{turn:'mounted:1'},{revision:''},{marker:'TB_CONTINUE',nextPrompt:''}]){
   let y=decide(committed,{...page,...ob},100,ic);y=decide(y.state,{...page,...ob},8100,ic);
   eq(y.action,'rollover');eq(y.state.handoffMode,'capacity-reconcile');eq(y.state.confirmed,1);
  }
  for(const change of [{confirmed:0,lastConfirmedAttempt:0},{receiptEvidence:'handoff_response_anchor'},{pending:true},{sentUser:'other'}]){
   let y=decide({...committed,...change},page,100,ic);y=decide(y.state,page,8100,ic);
   eq(y.action,'rollover');eq(y.state.handoffMode,'capacity-reconcile');
  }
  for(const ob of [{busy:true},{draft:true},{error:true},{alertUnconfirmed:true}]){
   let y=decide(committed,{...page,...ob},100,ic);y=decide(y.state,{...page,...ob},8100,ic);
   eq(y.action==='rollover',false);
  }
  console.log('45 exact-handoff capacity classification assertions PASS');
 }
