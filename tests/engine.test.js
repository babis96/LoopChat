const decide=require('../app/src/main/assets/engine.js');
const tests=function(decide){
 const assert=(x,m)=>{if(!x)throw Error(m)};
 const p={ok:true,route:"/c/a",error:false,hidden:false,draft:false,busy:false,complete:true,turn:"a",user:"u",editor:true,marker:"TB_CONTINUE"};
 const cfg={strict:true,max:2,delay:8000};
 const s={running:true,route:p.route,count:0};
 let a=decide(s,p,100,cfg);assert(a.action==="none","stable first");
 a=decide(a.state,p,8200,cfg);assert(a.action==="send","stable send");
 const sent=a.state;
 assert(decide(sent,p,9000,cfg).action==="none","duplicate");
 assert(!decide(sent,p,910000,cfg).state.running,"timeout");
 let b=decide(sent,{...p,busy:true},9000,cfg);assert(b.action==="none","busy");
 b=decide(b.state,p,18000,cfg);assert(b.action==="none","old answer");
 b=decide(b.state,{...p,turn:"b"},19000,cfg);assert(b.action==="none","new stable");
 b=decide(b.state,{...p,turn:"b"},28000,cfg);assert(b.action==="send","second");
 assert(!decide(s,{...p,marker:"TB_COMPLETE"},100,cfg).state.running,"complete");
 assert(!decide(s,{...p,marker:"TB_BLOCKED"},100,cfg).state.running,"blocked");
 assert(!decide(s,{...p,marker:""},100,cfg).state.running,"missing marker");
 assert(!decide(s,{...p,draft:true},100,cfg).state.running,"draft");
 assert(!decide(s,{...p,route:"/c/b"},100,cfg).state.running,"navigation");
 assert(!decide(s,{...p,error:true},100,cfg).state.running,"error");
 assert(!decide({...s,count:2},p,100,cfg).state.running,"limit");
 assert(!decide(s,{...p,hidden:true},100,cfg).state.running,"hidden");
 assert(decide(s,{...p,complete:false},100,cfg).action==="none","uncertain");
 let unknown=decide(s,{...p,complete:false},100,cfg);
 assert(unknown.state.running,"unknown temporary");
 assert(!decide(unknown.state,{...p,complete:false},900101,cfg).state.running,"unknown timeout");
 assert(decide(unknown.state,{...p,busy:true},120101,cfg).state.unknownSince===0,"busy resets unknown");
 assert(decide(sent,{...p,draft:true},9000,cfg).state.running,"pending own draft transient");
 assert(decide(sent,{...p,draft:true},9000,cfg).action==="none","pending draft no repeat");
 assert(!decide(sent,{...p,draft:true},910000,cfg).state.running,"pending draft timeout");
 assert(decide(sent,{...p,turn:"",user:""},9000,cfg).state.pending,"missing IDs not acknowledgment");
 const sc={...sent,sentMatches:2};
 assert(decide(sc,{...p,commandMatches:3},9000,cfg).state.pending===false,"new exact command acknowledgment");
 assert(decide(sc,{...p,commandMatches:2},9000,cfg).state.pending,"same command count not ack");
 assert(decide(sc,{...p,commandMatches:1},9000,cfg).state.pending,"older count not ack");
 assert(decide(sc,{...p,draft:true,commandMatches:3},9000,cfg).state.pending,"draft not cleared");
 const modernSent={...sent,modernSent:true};
 assert(decide(modernSent,p,55000,cfg).state.pending,"modern waits for new response if user ID unrecognized");
 assert(!decide(modernSent,p,910000,cfg).state.running,"modern times out without resend");
 assert(decide(modernSent,{...p,turn:"new"},80000,cfg).state.pending===false,"new response acknowledges click");
 assert(decide(sent,p,899000,cfg).state.pending,"legacy acknowledges for 15 minutes");
 assert(decide(modernSent,p,899000,cfg).state.pending,"modern acknowledges for 15 minutes");
 assert(decide(unknown.state,{...p,complete:false},899000,cfg).state.running,"unknown waits 15 minutes");
 assert(decide(s,{...p,editor:false},100,cfg).reason==="Αναμονή αναγνώρισης πεδίου εισαγωγής","precise editor status");
 // Device diagnostic regression: completion and composer are valid, terminal text is authoritative.
 const device={...p,structure:{modernResponses:3,modernToolbar:true,terminalLineMarker:"TB_CONTINUE",latestMarkerNodes:0},user:""};
 const limit3={...cfg,max:3};
 let cycle=decide(s,device,100,limit3);
 cycle=decide(cycle.state,device,8200,limit3);assert(cycle.action==="send","device first send");
 cycle=decide(cycle.state,{...device,turn:"b"},9000,limit3);
 cycle=decide(cycle.state,{...device,turn:"b"},17100,limit3);assert(cycle.action==="send","device second send");
 cycle=decide(cycle.state,{...device,turn:"c"},18000,limit3);
 cycle=decide(cycle.state,{...device,turn:"c"},26100,limit3);assert(cycle.action==="send","device third send");
 cycle=decide(cycle.state,{...device,turn:"d",marker:"TB_COMPLETE"},27000,limit3);
 assert(!cycle.state.running&&cycle.state.count===3&&cycle.action==="none","device terminal stop");
 const unlimited={...cfg,max:0};
 let infinite={...s,count:20};
 for(let i=0;i<101;i++){
  const current={...p,turn:"unlimited"+i,user:"user"+i};
  const now=100000+i*20000;
  let a=decide(infinite,current,now,unlimited);
  a=decide(a.state,current,now+8100,unlimited);
  assert(a.action==="send","unlimited send "+i);
  infinite=decide(a.state,{...current,busy:true,turn:"next"+i},now+9000,unlimited).state;
 }
 assert(infinite.count===121,"unlimited count above 100");
 assert(!decide(infinite,{...p,marker:"TB_COMPLETE"},3000000,unlimited).state.running,"unlimited still stops on terminal");
 assert(decide(s,{...p,hidden:true},100,{...unlimited,allowHidden:true}).state.running,"explicit background permits hidden");
 assert(!decide(s,{...p,hidden:true,error:true},100,{...unlimited,allowHidden:true}).state.running,"background still stops on error");
 assert(!decide(s,{...p,hidden:true,route:"/c/other"},100,{...unlimited,allowHidden:true}).state.running,"background route guard");
 const full={...p,conversationFull:true};
 const roll={...cfg,rollover:true};
 assert(decide(s,full,100,roll).action==="rollover","explicit full conversation rolls over");
 assert(decide(sent,full,100,roll).action==="rollover","length failure after send rolls over");
 assert(decide(s,{...full,draft:true,ownDraft:true},100,roll).action==="rollover","own retained command can roll over");
 assert(decide(s,{...full,draft:true,ownDraft:false},100,roll).action==="none","protect unrelated draft");
 assert(!decide(s,{...full,draft:true,ownDraft:false},100,roll).state.running,"stop on unrelated draft");
 assert(decide(s,{...full,error:true},100,roll).action==="none","other error blocks rollover");
 assert(decide(s,{...full,busy:true},100,roll).action==="none","no rollover while generating");
 assert(decide(s,{...full,marker:"TB_COMPLETE"},100,roll).action==="none","completed work does not roll over");
 assert(decide(s,{...full,marker:"TB_BLOCKED"},100,roll).action==="none","blocked work does not roll over");
 assert(decide({...s,count:2},full,100,roll).action==="none","rollover honors total budget");
 assert(decide(s,full,100,cfg).action==="none","rollover option off");
 assert(decide(s,{...full,route:"/c/other"},100,roll).action==="none","route isolation");
 assert(decide(s,{...full,hidden:true},100,roll).action==="none","hidden state requires permission");
 assert(decide(s,{...full,hidden:true},100,{...roll,allowHidden:true}).action==="rollover","explicit background rollover");
 assert(decide({...s,count:125},full,100,{...roll,max:0}).action==="rollover","unlimited total count");
 const newRoute="/c/new";
 const afterHandoff={running:true,route:newRoute,count:7,pending:true,sentAt:1000,sentTurn:"",sentUser:"",sentMatches:0};
 const newChat={...p,route:newRoute,turn:"",user:"",busy:true,complete:false,marker:""};
 let transition=decide(afterHandoff,{...newChat,alertUnconfirmed:true},2000,unlimited);
 assert(transition.state.running&&transition.action==="none","temporary rollover notification does not stop or send");
 transition=decide(transition.state,newChat,3500,unlimited);
 assert(transition.state.running&&!transition.state.pending&&transition.action==="none","continue monitoring first response");
 transition=decide(transition.state,{...newChat,busy:false,complete:true,turn:"first",marker:"TB_CONTINUE"},12000,unlimited);
 assert(transition.state.running&&transition.action==="none","first response stabilizes");
 transition=decide(transition.state,{...newChat,busy:false,complete:true,turn:"first",marker:"TB_CONTINUE"},20100,unlimited);
 assert(transition.action==="send"&&transition.state.count===8,"send next command without resetting budget");
 const unknownAlert=decide(s,{...p,alertUnconfirmed:true},100,unlimited);
 assert(unknownAlert.state.running&&unknownAlert.action==="none","unrecognized alert waits");
 assert(!decide(unknownAlert.state,{...p,alertUnconfirmed:true},30100,unlimited).state.running,"persistent unknown alert stops");
 assert(decide(unknownAlert.state,p,2000,unlimited).state.alertSince===0,"clear transient alert state");
 assert(!decide(s,{...p,error:true,alertUnconfirmed:true},100,unlimited).state.running,"real error stops immediately");
 assert(!decide(afterHandoff,{...newChat,route:"/c/wrong"},2000,unlimited).state.running,"wrong conversation still stops");
 // V0.2 reliability gates: attempted vs verified, revision changes, restored state.
 const first=decide(decide(s,{...p,revision:"r1"},100,unlimited).state,{...p,revision:"r1"},8200,unlimited);
 assert(first.action==="send"&&first.state.count===1&&!first.state.confirmed,"intent is not confirmed delivery");
 let pending=decide(first.state,{...p,revision:"r1",busy:true},9000,unlimited);
 assert(!pending.state.confirmed,"busy alone is not delivery proof");
 let received=decide(pending.state,{...p,turn:"t2",revision:"r2",busy:false},10000,unlimited);
 assert(received.state.confirmed===1,"new turn confirms delivery");
 received=decide(received.state,{...p,turn:"t2",revision:"r2"},11000,unlimited);
 assert(received.state.confirmed===1,"delivery counted only once");
 let changing=decide(s,{...p,revision:"r1"},100,unlimited);
 changing=decide(changing.state,{...p,revision:"r2"},8200,unlimited);
 assert(changing.action==="none","changed text resets stable time even with same turn");
 changing=decide(changing.state,{...p,revision:"r2"},16300,unlimited);
 assert(changing.action==="send","stable revision can proceed");
 const restored=JSON.parse(JSON.stringify(first.state));
 assert(decide(restored,{...p,revision:"r1"},9000,unlimited).action==="none","restored pending submission not repeated");
 assert(decide(restored,{...p,revision:"r1"},910000,unlimited).state.running===false,"uncertain restored submission stops without resend");
 const busyStart=decide(s,{...p,busy:true,revision:"b1"},100,unlimited);
 assert(decide(busyStart.state,{...p,busy:true,revision:"b2"},910000,unlimited).state.running,"observed progress resets busy watchdog");
 assert(decide(busyStart.state,{...p,busy:true,revision:"b1"},910000,unlimited).state.running===true,"long active generation remains observable");
 assert(first.state.phase==="SUBMITTING","submission phase");
 assert(pending.state.phase==="GENERATING","generation phase");
 assert(decide(s,{...p,marker:"TB_COMPLETE"},100,unlimited).state.phase==="COMPLETED","completion phase");
 assert(decide(s,{...p,marker:"TB_BLOCKED"},100,unlimited).state.phase==="PAUSED","legacy marker without recovery authorization");
 assert(decide(s,{...p,alertUnconfirmed:true},100,unlimited).state.phase==="RECOVERING","recovering phase");
 assert(decide(s,{...p,conversationFull:true},100,{...unlimited,rollover:true}).state.phase==="HANDOFF","handoff phase");
 assert(first.state.sentRevision==="r1","expected revision carried to submission");
 const stale=decide(first.state,{...p,turn:"remounted",revision:"r1"},9000,unlimited);
 assert(stale.action==="none"&&stale.state.pending&&!stale.state.confirmed,"same-content remount is not a receipt");
 const busyUncertain=decide(first.state,{...p,revision:"r1",busy:true},9000,unlimited);
 const staleAfterBusy=decide(busyUncertain.state,{...p,turn:"remounted",revision:"r1"},10000,unlimited);
 assert(staleAfterBusy.action==="none"&&!staleAfterBusy.state.confirmed,"ambiguous post-busy identity cannot authorize another send");
 const stillStale=decide(staleAfterBusy.state,{...p,turn:"remounted",revision:"r1"},30000,unlimited);
 assert(stillStale.action==="none","wait for fresh evidence");
 const mountedUser=decide(first.state,{...p,revision:"r1",user:"mounted:5"},9000,unlimited);
 assert(!mountedUser.state.confirmed&&mountedUser.state.pending,"ephemeral user identity is not receipt");
 const exact=decide(first.state,{...p,revision:"r1",commandMatches:1},9000,unlimited);
 assert(exact.state.confirmed===1&&exact.state.operationStage==="ACK_OBSERVED","observed matching command");
 const observed=decide(s,{...p,revision:"same"},100,unlimited);
 const repeated=decide(observed.state,{...p,turn:"b",revision:"same"},200,unlimited);
 assert(repeated.state.identicalReplies===2&&repeated.state.observedCompleted===2,"identical reply telemetry");
 assert(decide(repeated.state,{...p,turn:"b",revision:"same"},300,unlimited).state.observedCompleted===2,"same observed answer not counted twice");
 assert(decide(repeated.state,{...p,turn:"c",revision:"different"},400,unlimited).state.identicalReplies===1,"different answer resets repeat streak");

 const recovery={...s,count:1,confirmed:1,lastConfirmedAttempt:1,waitingNew:true,pending:false,sentTurn:"message:old",sentRevision:"r1",recoveryGuard:true,recoveryDocument:"old-doc"};
 const fresh={...p,turn:"message:new",revision:"r2",documentReady:true,documentStamp:"new-doc"};
 const recoverCfg={...unlimited,allowHidden:true};
 for(const [name,delta] of Object.entries({
  oldDocument:{documentStamp:"old-doc"},missingDocument:{documentStamp:""},notReady:{documentReady:false},
  oldResponse:{turn:"message:old"},oldContent:{revision:"r1"},mounted:{turn:"mounted:9"},
  incomplete:{complete:false},busy:{busy:true},noEditor:{editor:false}
 })){
  const a=decide(recovery,{...fresh,...delta},100,recoverCfg);
  const b=decide(a.state,{...fresh,...delta},9000,recoverCfg);
  assert(a.action==="none"&&b.action==="none",name+" cannot send after recovery");
 }
 assert(decide({...recovery,confirmed:0},fresh,100,recoverCfg).action==="none","uncertain previous receipt");
 assert(!decide(recovery,{...fresh,draft:true},100,recoverCfg).state.running,"foreign draft stops recovery");
 assert(!decide(recovery,{...fresh,marker:"TB_COMPLETE"},100,recoverCfg).state.running,"terminal marker stops recovered session");
 const ready=decide(recovery,{...fresh,hidden:true},100,recoverCfg);
 assert(ready.action==="none"&&ready.state.recoveryGuard,"first fresh sample only");
 const resumed=decide(ready.state,{...fresh,hidden:true},9000,recoverCfg);
 assert(resumed.action==="send"&&!resumed.state.recoveryGuard,"fresh stable response can advance once while locked");
 assert(decide(resumed.state,{...fresh,hidden:true},10000,recoverCfg).action==="none","no duplicate after recovery");

 const uncertain={...recovery,confirmed:0,lastConfirmedAttempt:0,pending:true,waitingNew:false,sentUser:"user:old",sentMatches:1,operationStage:"CLICK_OBSERVED"};
 const receipt={...fresh,user:"user:new",latestUserMatches:true,commandMatches:2};
 for(const [name,delta] of Object.entries({
  onlyAssistantChanged:{latestUserMatches:false},sameUser:{user:"user:old"},mountedUser:{user:"mounted:9"},oldCount:{commandMatches:1},unknownCount:{commandMatches:undefined}
 })){
  const a=decide(uncertain,{...receipt,...delta,busy:true},100,recoverCfg);
  const b=decide(a.state,{...receipt,...delta},9000,recoverCfg);
  assert(a.state.confirmed===0&&b.state.confirmed===0&&b.action==="none","uncertain recovery: "+name);
 }
 const prepared=decide({...uncertain,operationStage:"PREPARED"},receipt,100,recoverCfg);
 assert(prepared.state.confirmed===0&&prepared.action==="none","prepared but not clicked never acknowledged");
 const recoveredReceipt=decide(uncertain,{...receipt,busy:true},100,recoverCfg);
 assert(recoveredReceipt.state.confirmed===1&&!recoveredReceipt.state.pending&&recoveredReceipt.action==="none","exact receipt reconciled while busy");
 const recoveredReady=decide(recoveredReceipt.state,receipt,200,recoverCfg);
 assert(recoveredReady.action==="none","fresh recovered answer first sample");
 const recoveredSend=decide(recoveredReady.state,receipt,8400,recoverCfg);
 assert(recoveredSend.action==="send"&&recoveredSend.state.count===2,"confirmed recovered answer advances once");
 assert(decide(recoveredSend.state,receipt,8500,recoverCfg).action==="none","recovered answer cannot repeat");
 assert(decide(uncertain,{...receipt,documentStamp:"old-doc"},100,recoverCfg).state.confirmed===0,"old document cannot reconcile");
 assert(decide(uncertain,{...receipt,conversationFull:true,latestUserMatches:false},100,recoverCfg).action==="none","uncertain reload cannot handoff");

 const initial={...s,count:0,confirmed:0,recoveryGuard:true,initialRecovery:true,recoveryDocument:"old-doc",recoveryUser:"user:initial",recoveryTurn:"message:initial",recoveryRevision:"partial",recoverySawBusy:true};
 const initialReply={...fresh,user:"user:initial",turn:"message:initial",revision:"complete"};
 for(const [name,delta] of Object.entries({oldDoc:{documentStamp:"old-doc"},wrongUser:{user:"user:different"},unchanged:{revision:"partial"},busy:{busy:true},incomplete:{complete:false},mounted:{turn:"mounted:9"},noEditor:{editor:false}})){
  const one=decide(initial,{...initialReply,...delta},100,recoverCfg);
  const two=decide(one.state,{...initialReply,...delta},9000,recoverCfg);
  assert(one.action==="none"&&two.action==="none","initial recovery "+name);
 }
 const initialReady=decide(initial,initialReply,100,recoverCfg);
 assert(initialReady.action==="none","initial recovery stable first");
 const initialSend=decide(initialReady.state,initialReply,9000,recoverCfg);
 assert(initialSend.action==="send"&&initialSend.state.count===1&&!initialSend.state.initialRecovery,"initial recovery first send");
 const assistantOnly={...initial,recoveryUser:""};
 const sameAssistantReady=decide(assistantOnly,{...initialReply,user:""},100,recoverCfg);
 assert(decide(sameAssistantReady.state,{...initialReply,user:""},9000,recoverCfg).action==="send","same previously busy assistant revision after reload");
 assert(decide(assistantOnly,{...initialReply,user:"",turn:"message:other"},100,recoverCfg).state.stableSince===0,"unknown user and changed assistant blocked");
 assert(decide({...assistantOnly,recoverySawBusy:false},{...initialReply,user:""},100,recoverCfg).state.stableSince===0,"assistant fallback requires previously busy observation");
 assert(decide(initial,{...initialReply,marker:"TB_COMPLETE"},100,recoverCfg).state.phase==="COMPLETED","initial recovery terminal stop");
 const timeoutCfg={...unlimited,timeoutRecovery:true};
 assert(decide(sent,p,910000,timeoutCfg).action==="recover","timeout requests guarded native recovery instead of send");
 const unknownNight=decide(s,{...p,complete:false},100,timeoutCfg);
 assert(decide(unknownNight.state,{...p,complete:false},900100,timeoutCfg).action==="recover","unknown completion timeout can request native recovery");
 return 236;
};
console.log(tests(decide)+' engine assertions PASS');

console.log('PASS: '+JSON.stringify(require('./stream-error.test.js').selfTest(decide))+' stream failure assertions');
