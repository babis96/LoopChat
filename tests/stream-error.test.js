'use strict';
// Pure policy regression. No browser actions or real clock mutation.
function selfTest(decide){
 let total=0;const ck=(b,label)=>{if(!b)throw Error(label||'case '+total);total++;};
 const s={running:true,route:'/c/stream-fixture',count:1,confirmed:1,lastConfirmedAttempt:1,waitingNew:true,operationStage:'ACK_OBSERVED',sentTurn:'message:old',sentRevision:'old-r',sentDocument:'doc1'};
 const p={ok:true,route:s.route,error:true,streamError:true,streamRetryReady:true,documentReady:true,documentStamp:'doc1',turn:'message:answer',user:'message:user',revision:'partial',latestUserMatches:true,commandMatches:1,structure:{lastRole:'assistant'}};
 const cfg={dynamic:true,idleRollover:true,timeoutRecovery:true,allowHidden:true,strict:true,delay:8000,max:0};
 const clean={...p,error:false,streamError:false,streamRetryReady:false,documentStamp:'doc2',revision:'final',complete:true,editor:true,marker:'TB_CONTINUE',nextPrompt:'Verify checkpoint.'};
 function guarded(){
  let a=decide(s,p,100,cfg);ck(a.action==='none'&&a.state.running&&a.state.phase==='RECOVERING','first observation');
  a=decide(a.state,p,8099,cfg);ck(a.action==='none'&&a.state.running,'before stability');
  a=decide(a.state,p,8100,cfg);ck(a.action==='recover'&&a.state.streamGuard===true&&a.state.streamReloadAttempt===1,'one read-only recovery');
  ck(a.state.count===1&&a.state.confirmed===1&&!a.state.pending&&a.state.waitingNew,'unchanged receipt');
  return {...a.state,recoveryGuard:true,projectRendererRecovery:true};
 }
 const g=guarded();
 for(const delta of [{streamRetryReady:false},{busy:true},{draft:true},{documentReady:false},{documentStamp:''},{user:''},{user:'mounted:1'},{turn:''},{turn:'mounted:2'},{revision:''},{latestUserMatches:false},{commandMatches:0},{alertUnconfirmed:true},{conversationFull:true},{route:'/c/foreign'},{documentStamp:'wrong'}]){
  const a=decide(s,{...p,...delta},100,cfg);ck(a.action==='none'&&!a.state.running,'unsafe page '+JSON.stringify(delta));
 }
 for(const delta of [{timeoutRecovery:false},{dynamic:false},{idleRollover:false}]){
  const a=decide(s,p,100,{...cfg,...delta});ck(a.action==='none'&&!a.state.running,'authorization');
 }
 for(const delta of [{queueId:'q'},{queueInitial:true},{queueInitialSubmission:true},{pending:true},{confirmed:0},{lastConfirmedAttempt:0},{waitingNew:false},{operationStage:'CLICK_REQUESTED'},{recoveryGuard:true},{streamReloadAttempt:1}]){
  const a=decide({...s,...delta},p,100,cfg);ck(a.action==='none'&&!a.state.running,'unsafe state '+JSON.stringify(delta));
 }
 ck(!decide(s,{...p,hidden:true},100,{...cfg,allowHidden:false}).state.running,'hidden');
 ck(!decide(s,{...p,streamError:false},100,cfg).state.running,'ordinary error');
 ck(!decide(g,p,9000,cfg).state.running,'persistent stream error');
 ck(!decide(g,{...clean,error:true,streamError:true},9000,cfg).state.running,'repeat failure');
 for(const delta of [{documentStamp:'doc1'},{documentReady:false},{revision:'partial'},{user:'message:other'},{turn:'message:other'},{busy:true},{complete:false},{editor:false},{marker:''},{nextPrompt:''},{structure:{lastRole:'user'}}]){
  let a=decide(g,{...clean,...delta},9000,cfg);ck(a.action==='none'&&a.state.streamGuard,'no unsafe progress '+JSON.stringify(delta));
  a=decide(a.state,{...clean,...delta},17000,cfg);ck(a.action==='none'&&a.state.streamGuard,'no unsafe second progress');
 }
 for(const delta of [{draft:true},{alertUnconfirmed:true},{conversationFull:true},{error:true},{latestUserMatches:false}]){
  const a=decide(g,{...clean,...delta},9000,cfg);ck(a.action==='none'&&!a.state.running,'unsafe recovered state');
 }
 let a=decide(g,clean,9000,cfg);ck(a.action==='none'&&a.state.streamGuard,'first fresh proof');
 a=decide(a.state,clean,16999,cfg);ck(a.state.streamGuard&&a.action==='none','stability required');
 a=decide(a.state,clean,17000,cfg);ck(!a.state.streamGuard&&!a.state.recoveryGuard&&a.state.count===1&&a.state.confirmed===1&&a.action==='none','recovered, not sent');
 const first=decide(a.state,clean,18000,cfg);ck(first.action==='none','normal stable check');
 const next=decide(first.state,clean,26000,cfg);ck(next.action==='send'&&next.state.count===2,'next verified prompt only');
 ck(decide(next.state,clean,27000,cfg).action==='none','no duplicate next prompt');
 ck(!decide(g,{...clean,revision:'partial'},120101,cfg).state.running,'bounded recovery');
 ck(!decide(g,clean,99,cfg).state.running,'elapsed rollback');
 const observed=decide(s,p,100,cfg);
 ck(!decide(observed.state,{...p,revision:'different'},8100,cfg).state.running,'changed failure identity');
 let gone=decide(observed.state,{...clean,documentStamp:'doc1'},9000,cfg);
 gone=decide(gone.state,{...clean,documentStamp:'doc1'},17000,cfg);
 ck(gone.action==='none'&&!gone.state.streamFailure,'spontaneous completion with proof');
 const initial={running:true,route:s.route,count:0,confirmed:0};
 let b=decide(initial,p,100,cfg);b=decide(b.state,p,8100,cfg);ck(b.action==='recover'&&b.state.count===0,'initial user anchor');
 b=decide({...b.state,recoveryGuard:true}, {...clean,marker:'TB_COMPLETE'},9000,cfg);
 b=decide(b.state,{...clean,marker:'TB_COMPLETE'},17000,cfg);
 ck(b.action==='none'&&!b.state.streamGuard&&b.state.count===0,'initial proof no send');
 ck(decide(b.state,{...clean,marker:'TB_COMPLETE'},18000,cfg).state.phase==='COMPLETED','terminal completion');
 return {total};
}
module.exports={selfTest};
