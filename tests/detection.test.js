const fs=require('node:fs');const vm=require('node:vm');const assert=require('node:assert/strict');const ctx={};vm.createContext(ctx);vm.runInContext(fs.readFileSync('app/src/main/assets/probe.js','utf8'),ctx);
let n=0;const eq=(a,b)=>{assert.equal(a,b);n++};
eq(ctx.editorText({value:"",innerText:"Ask ChatGPT"}),"");
eq(ctx.editorText({value:"\u200b\u200e\u2060\ufeff \n"}),"");
eq(ctx.editorText({value:"Ask ChatGPT"}),"Ask ChatGPT");
eq(ctx.editorText({value:" manual "}),"manual");
eq(ctx.editorText({cloneNode:()=>({textContent:"\u200b",querySelectorAll:()=>[]})}),"");
eq(ctx.editorText({cloneNode:()=>({textContent:"real draft",querySelectorAll:()=>[]})}),"real draft");
eq(ctx.markerLine("answer\nTB_CONTINUE"),"TB_CONTINUE");
eq(ctx.markerLine("answer\nTB_COMPLETE"),"TB_COMPLETE");
eq(ctx.markerLine("answer\nTB_BLOCKED"),"TB_BLOCKED");
eq(ctx.markerLine("TB_CONTINUE\nmore text"),"");
const p={latestAssistant:true,lastAssistant:true,key:"id",busy:false,feedback:true,marker:"TB_CONTINUE",idleVoice:false};
eq(ctx.completedEvidence(p),true);
eq(ctx.completedEvidence({...p,feedback:false,idleVoice:true}),true);
eq(ctx.completedEvidence({...p,feedback:false,idleVoice:false}),false);
eq(ctx.completedEvidence({...p,busy:true}),false);
eq(ctx.completedEvidence({...p,lastAssistant:false}),false);
eq(ctx.completedEvidence({...p,key:""}),false);
eq(ctx.completedEvidence({...p,feedback:false,idleVoice:true,marker:""}),false);
const a={turn:"id",busy:false,complete:false,marker:"TB_CONTINUE",structure:{lastRole:"assistant"}};
eq(ctx.sameAnswerForClick(a,"id"),true);
eq(ctx.sameAnswerForClick({...a,busy:true},"id"),false);
eq(ctx.sameAnswerForClick(a,"other"),false);
eq(ctx.sameAnswerForClick({...a,marker:"TB_BLOCKED"},"id"),false);
eq(ctx.sameAnswerForClick({...a,structure:{lastRole:"user"}},"id"),false);
eq(ctx.sameAnswerForClick({...a,marker:"",complete:true},"id"),true);
eq(ctx.semanticRole("You said:"),"user");
eq(ctx.semanticRole("ChatGPT said:"),"assistant");
eq(ctx.semanticRole("ChatGPT ha detto:"),"assistant");
eq(ctx.semanticRole("unrelated heading"),"");
eq(ctx.commandMatchCount("test command",["test command","test\n command","other"]),2);
eq(ctx.commandMatchCount("test command",["prefix test command","test command suffix"]),0);
eq(ctx.commandMatchCount("",[""]),0);
const root=(elements=[])=>({querySelectorAll:()=>elements});
const shadow=root([]);
const frame=root([]);
const doc=root([{tagName:"DIV",shadowRoot:shadow},{tagName:"IFRAME",contentDocument:frame},{tagName:"IFRAME",contentDocument:null}]);
const found=ctx.collectRoots(doc);
eq(found.roots.length,3);eq(found.shadows,1);eq(found.frames,2);eq(found.unreadableFrames,1);
const mock=(attrs)=>({getAttribute:n=>attrs[n]||null});
eq(ctx.roleFromAttributes(mock({"data-message-role":"assistant"})),"assistant");
eq(ctx.roleFromAttributes(mock({"data-sender":"user"})),"user");
eq(ctx.roleFromAttributes(mock({"data-testid":"assistant-message"})),"assistant");
eq(ctx.roleFromAttributes(mock({"data-testid":"unrelated"})),"");
const parent={};const host={parentElement:parent};const child={getRootNode:()=>({host})};
eq(ctx.composedParent(child),host);eq(ctx.composedContains(parent,child),true);eq(ctx.composedContains(child,parent),false);
const p2={latestAssistant:false,lastAssistant:false,key:"id",busy:false,feedback:true,marker:"TB_CONTINUE",idleVoice:true};
eq(ctx.completedEvidence(p2),false);
const modernMock={hasAttribute:n=>n==="data-chatgpt-assistant-response",getAttribute:n=>n==="data-chatgpt-search-unit-key"?"unit-1":null,querySelectorAll:()=>[]};
eq(ctx.roleFromAttributes(modernMock),"assistant");
eq(ctx.responseKey(modernMock),"response:unit-1");
eq(ctx.responseKey({...modernMock,querySelectorAll:()=>[{getAttribute:()=>"msg-1"}]}),"message:msg-1");
eq(ctx.roleFromAttributes({hasAttribute:n=>n==="data-chatgpt-user-message",getAttribute:()=>null}),"user");
eq(ctx.sameAnswerForClick({...a,structure:{lastRole:"assistant",modernResponses:1}},"id"),false);
eq(ctx.sameAnswerForClick({...a,complete:true,structure:{lastRole:"assistant",modernResponses:1}},"id"),true);
const leaf={children:[],textContent:"TB_CONTINUE",matches:()=>false};
const body={innerText:"answer\nTB_CONTINUE",querySelectorAll:()=>[leaf]};
const wr={},bd={parentElement:wr},bar={parentElement:wr},b1={parentElement:bar},b2={parentElement:bar},b3={parentElement:bar},internal={parentElement:bd};
eq(ctx.responseToolbar(wr,bd,()=>[b1,b2,b3,internal],()=>true),true);
eq(ctx.responseToolbar(wr,bd,()=>[b1,b2,internal],()=>true),false);
eq(ctx.responseToolbar(wr,bd,()=>[b1,b2,b3],e=>e!==b3),false);
const direct=[{parentElement:wr},{parentElement:wr},{parentElement:wr}];
eq(ctx.responseToolbar(wr,bd,()=>direct,()=>true),true);
const outer={tagName:"DIV"},latest={parentElement:outer},body2={parentElement:latest},actions=[{parentElement:outer},{parentElement:outer},{parentElement:outer}];
const scoped=(q,scope)=>q==='button,[role="button"]'?(scope===outer?actions:[]):[];
eq(ctx.responseToolbar(latest,body2,scoped,()=>true),true);
eq(ctx.responseToolbar(latest,body2,(q,scope)=>q==='[data-chatgpt-assistant-response]'&&scope===outer?[latest,{}]:scoped(q,scope),()=>true),false);
eq(ctx.responseToolbar(latest,body2,(q,scope)=>q.startsWith('form,')&&scope===outer?[{}]:scoped(q,scope),()=>true),false);
const paragraph={children:[{}],innerText:"TB_CONTINUE",matches:q=>q==="p,li"};
const contentsSpan={...leaf,parentElement:paragraph};
const composer={matches:q=>q.startsWith("form,")},message={matches:q=>q.includes("data-chatgpt-assistant-response")};
const edit1={parentElement:composer},edit2={parentElement:message};
eq(ctx.selectEditor([edit1,edit2]),edit1);
eq(ctx.selectEditor([edit1,{}]),edit1);
eq(ctx.selectEditor([edit1,{parentElement:composer}]),null);
const nestedEdit={parentElement:edit1};
eq(ctx.selectEditor([edit1,nestedEdit]),nestedEdit);
const identified={id:"prompt-textarea",parentElement:composer};
eq(ctx.selectEditor([edit1,identified]),identified);
// Actual diagnostic fixture: terminalLineMarker is present even with zero marker nodes.
eq(ctx.terminalResponseMarker({innerText:"answer\n\nTB_CONTINUE",querySelectorAll:()=>[]}),"TB_CONTINUE");
eq(ctx.terminalResponseMarker({innerText:"answer\nTB_CONTINUE\u200b"}),"TB_CONTINUE");
eq(ctx.terminalResponseMarker({innerText:"answer\nTB_COMPLETE"}),"TB_COMPLETE");
eq(ctx.terminalResponseMarker({innerText:"answer\nTB_BLOCKED"}),"TB_BLOCKED");
eq(ctx.terminalResponseMarker({innerText:"TB_CONTINUE\nmore text"}),"");
eq(ctx.terminalResponseMarker({innerText:"example TB_CONTINUE"}),"");
eq(ctx.terminalResponseMarker({innerText:"TB_CONTINUE and more"}),"");
eq(ctx.terminalResponseMarker(null),"");
eq(ctx.terminalResponseMarker({innerText:""}),"");
eq(ctx.terminalResponseMarker({innerText:"TB_CONTINUE\nTB_COMPLETE"}),"TB_COMPLETE");
eq(ctx.completedEvidence({...p,feedback:true,marker:ctx.terminalResponseMarker({innerText:"answer\nTB_CONTINUE"})}),true);
eq(ctx.completedEvidence({...p,busy:true,marker:ctx.terminalResponseMarker({innerText:"answer\nTB_CONTINUE"})}),false);
// Actual contenteditable layout: paragraphs and BR nodes instead of literal newlines.
const txt=nodeValue=>({nodeType:3,nodeValue});
const el=(tagName,...childNodes)=>({tagName,childNodes});
const editorOf=(...children)=>({cloneNode:()=>({...el("DIV",...children),querySelectorAll:()=>[]})});
const multiline=editorOf(el("P",txt("Εκτέλεσε το prompt.")),el("P",el("BR")),el("P",txt("Κάνε QA.")),el("P",txt("Τελευταία γραμμή: TB_CONTINUE")));
eq(ctx.draftMatches(multiline,"Εκτέλεσε το prompt.\n\nΚάνε QA.\nΤελευταία γραμμή: TB_CONTINUE"),true);
eq(ctx.draftMatches(multiline,"Εκτέλεσε το prompt.\n\nΚάνε QA.\nΤελευταία γραμμή: TB_COMPLETE"),false);
eq(ctx.draftMatches(multiline,"Εκτέλεσε το prompt."),false);
eq(ctx.draftMatches(multiline,"Εκτέλεσε το prompt.Κάνε QA.\nΤελευταία γραμμή: TB_CONTINUE"),false);
eq(ctx.editorText(editorOf(el("DIV",txt("first")),el("DIV",txt("second")))),"first\nsecond");
eq(ctx.editorText(editorOf(txt("first"),el("BR"),txt("second"))),"first\nsecond");
eq(ctx.editorText(editorOf(el("P",el("SPAN",txt("first")),el("SPAN",txt("second"))))),"firstsecond");
eq(ctx.draftMatches(editorOf(el("P",txt("first")),el("P",txt("second"))),"first\n\nsecond"),true);
eq(ctx.draftMatches(editorOf(el("BR")),"hello"),false);
eq(ctx.draftMatches({value:"hello\r\nworld"},"hello\nworld"),true);
eq(ctx.draftMatches({value:"hello world!"},"hello world"),false);
eq(ctx.conversationFullNotice("You've reached the maximum length for this conversation, but you can keep talking by starting a new chat."),true);
eq(ctx.conversationFullNotice("This conversation has reached its maximum length."),true);
eq(ctx.conversationFullNotice("This conversation is too long."),true);
eq(ctx.conversationFullNotice("Έχεις φτάσει στο μέγιστο μήκος της συνομιλίας."),true);
eq(ctx.conversationFullNotice("Hai raggiunto la lunghezza massima di questa conversazione."),true);
eq(ctx.conversationFullNotice("You've reached your usage limit. Try again tomorrow."),false);
eq(ctx.conversationFullNotice("Something went wrong."),false);
eq(ctx.conversationFullNotice("Example: this conversation is too long."),false);
const fresh={home:true,editor:true,busy:false,error:false,turn:"",user:"",turnCount:0};
eq(ctx.freshChatReady(fresh),true);
eq(ctx.freshChatReady({...fresh,turn:"old"}),false);
eq(ctx.freshChatReady({...fresh,turnCount:1}),false);
eq(ctx.freshChatReady({...fresh,home:false}),false);
eq(ctx.freshChatReady({...fresh,busy:true}),false);
eq(ctx.freshChatReady({...fresh,error:true}),false);
const handoff=ctx.rolloverCheckpoint("classic command","/c/abc","latest prompt");
eq(handoff.startsWith("classic command"),true);
eq(handoff.includes("https://chatgpt.com/c/abc"),true);
eq(handoff.endsWith("latest prompt"),true);
eq(ctx.rolloverCheckpoint("classic","/c/abc","").includes("TB_BLOCKED"),false);
eq(ctx.rolloverCheckpoint("classic","/c/abc","").includes("μην μαντέψεις"),true);
eq(ctx.rolloverCheckpoint("classic","/c/abc","x".repeat(15000)).endsWith("x".repeat(12000)),true);
eq(ctx.rolloverCheckpoint("classic","/c/abc","x".repeat(15000)).includes("x".repeat(12001)),false);
eq(ctx.alertKind("Message sent."),"status");
eq(ctx.alertKind("Response started"),"status");
eq(ctx.alertKind("New chat created"),"status");
eq(ctx.alertKind("Something went wrong."),"error");
eq(ctx.alertKind("Network error"),"error");
eq(ctx.alertKind("Error in message stream"),"stream");
eq(ctx.alertKind("Error in message stream\nRetry"),"stream");
eq(ctx.alertKind("Error in message stream. Retry"),"stream");
eq(ctx.alertKind("Error in message stream — rate limit"),"error");
eq(ctx.alertKind("Error in message stream Retry Retry"),"unknown");
eq(ctx.alertKind("Example: Error in message stream"),"unknown");
eq(ctx.alertKind("You've reached the maximum length for this conversation."),"none");
eq(ctx.alertKind("unrecognized announcement"),"unknown");
eq(ctx.alertKind(""),"none");
const handoffState={ok:true,route:"/c/new",draft:false,busy:true,error:false,alertUnconfirmed:false,turn:"",user:""};
eq(ctx.rolloverReady(handoffState,"/c/new"),true);
eq(ctx.rolloverReady({...handoffState,route:"/"},"/c/new"),false);
eq(ctx.rolloverReady({...handoffState,route:"/c/old"},"/c/new"),false);
eq(ctx.rolloverReady({...handoffState,busy:false},"/c/new"),false);
eq(ctx.rolloverReady({...handoffState,busy:false,turn:"new-response"},"/c/new"),true);
eq(ctx.rolloverReady({...handoffState,error:true},"/c/new"),false);
eq(ctx.rolloverReady({...handoffState,alertUnconfirmed:true},"/c/new"),false);
eq(ctx.rolloverReady({...handoffState,draft:true},"/c/new"),false);
const finalNode=v=>({hasAttribute:n=>n==="data-final-response",getAttribute:()=>v});
eq(ctx.finalResponseFlag(finalNode("")),true);
eq(ctx.finalResponseFlag(finalNode("true")),true);
eq(ctx.finalResponseFlag(finalNode("1")),true);
eq(ctx.finalResponseFlag(finalNode("false")),false);
eq(ctx.finalResponseFlag(finalNode("0")),false);
eq(ctx.finalResponseFlag({hasAttribute:()=>false}),false);
const actualFinal={latestAssistant:true,lastAssistant:true,key:"id",busy:false,feedback:false,marker:"TB_CONTINUE",idleVoice:false,finalResponse:ctx.finalResponseFlag(finalNode(""))};
eq(ctx.completedEvidence(actualFinal),true);
eq(ctx.completedEvidence({...actualFinal,busy:true}),false);
eq(ctx.completedEvidence({...actualFinal,lastAssistant:false}),false);
eq(ctx.completedEvidence({...actualFinal,key:""}),false);
eq(ctx.completedEvidence({...actualFinal,marker:""}),false);
eq(ctx.completedEvidence({...actualFinal,finalResponse:false}),false);
eq(ctx.completedEvidence({...actualFinal,marker:"TB_COMPLETE"}),true);
eq(ctx.completedEvidence({...actualFinal,marker:"TB_BLOCKED"}),true);
eq(ctx.sameAnswerForClick({turn:"id",busy:false,complete:ctx.completedEvidence(actualFinal),structure:{modernResponses:2}},"id"),true);
eq(ctx.responseRevision("αβ"),ctx.responseRevision("αβ"));
eq(ctx.responseRevision("αβ")===ctx.responseRevision("αγ"),false);
eq(ctx.responseRevision("a")===ctx.responseRevision("a\n"),false);
const revisionProbe={turn:"id",revision:"r1",busy:false,complete:true,structure:{modernResponses:2}};
eq(ctx.sameAnswerForClick(revisionProbe,"id","r1"),true);
eq(ctx.sameAnswerForClick(revisionProbe,"id","r2"),false);
eq(ctx.classify({id:"",testid:"send-button",label:"",title:"",type:"button"},false),0);
eq(ctx.classify({id:"",testid:"send-button",label:"",title:"",type:"button"},true),4);
console.log(n+" detection assertions PASS");

eq(ctx.capacityBannerPair("You've reached the maximum length for this conversation, but you can keep talking by starting a new chat. Start new chat","Start new chat"),true);
eq(ctx.capacityBannerPair("You've reached your usage limit. Try again tomorrow.","Start new chat"),false);
eq(ctx.capacityBannerPair("You've reached the maximum length for this conversation.","Delete"),false);

eq(ctx.canonicalPagePath('/c/provisional/'),'/c/provisional');
eq(ctx.canonicalPagePath('/c/final'),'/c/final');
eq(ctx.canonicalPagePath('/'),'/');
eq(ctx.canonicalPagePath('/share/abc'),'');
eq(ctx.canonicalPagePath('/c/a%2Fb'),'');
const rr={ok:true,route:'/c/final',busy:true,draft:false,error:false,alertUnconfirmed:false,documentReady:true,documentStamp:'doc1',user:'dom:user1',latestUserMatches:true,commandMatches:1};
eq(ctx.dynamicHandoffReceipt(rr,'/c/provisional'),false);
eq(ctx.dynamicHandoffReceipt(rr,'/c/final'),true);
eq(ctx.dynamicHandoffReceipt({...rr,commandMatches:2},'/c/final'),false);
eq(ctx.dynamicHandoffReceipt({...rr,latestUserMatches:false},'/c/final'),false);

const hp9={ok:true,route:'/c/new',documentReady:true,documentStamp:'fresh',error:false,alertUnconfirmed:false,draft:false,user:'',commandMatches:0,latestUserMatches:false,turnCount:1,structure:{modernResponses:1,lastRole:'assistant'},turn:'message:a1',revision:'r1',complete:true,busy:false,marker:'TB_CONTINUE',nextPrompt:'Verify next task.'};
eq(ctx.handoffResponseProof(hp9,'/c/new','fresh','','',true).ready,true);
eq(ctx.handoffResponseProof({...hp9,busy:true,complete:false},'/c/new','fresh','','',true).anchor,true);
eq(ctx.handoffResponseProof({...hp9,busy:true,complete:false},'/c/new','fresh','','',true).ready,false);
eq(ctx.handoffResponseProof({...hp9,documentStamp:'reloaded'},'/c/new','fresh','/c/new','message:a1',true).ready,true);
for(const x of [{documentStamp:'reloaded'},{user:'message:foreign',turnCount:2},{commandMatches:1},{route:'/c/old'},{draft:true},{error:true},{alertUnconfirmed:true},{turn:'mounted:1'},{turnCount:2},{marker:'TB_CONTINUE',nextPrompt:''},{structure:{modernResponses:1,lastRole:'unknown-after-assistant'}},{complete:false}])eq(ctx.handoffResponseProof({...hp9,...x},'/c/new','fresh','','',true).ready,false);
eq(ctx.handoffResponseProof({...hp9,documentStamp:'reloaded',turn:'message:other'},'/c/new','fresh','/c/new','message:a1',true).ready,false);
eq(ctx.handoffResponseProof(hp9,'/c/new','fresh','','',false).ready,false);
console.log('handoff first-response regression PASS');

/* Exact production watcher lifecycle; synthetic observer/DOM resources only. */
{
 const source=fs.readFileSync('app/src/main/assets/probe.js','utf8');
 const start=source.indexOf('function installActivityWatch('),end=source.indexOf('function sampleActivity(',start);
 assert.ok(start>=0&&end>start);
 const factory=new Function('window','conversationScroller','MutationObserver','ResizeObserver','location',source.slice(start,end)+'\nreturn installActivityWatch;');
 let cases=0;
 const ck=v=>{assert.ok(v);cases++;};
 function fixture(fail=''){
  const live={scroll:0,mutation:0,resize:0},calls={scroll:0,mutation:0,resize:0};
  const anchor={isConnected:true},stop={},editor={};
  const root={isConnected:true,scrollTop:0,ownerDocument:{},contains:()=>true,
   addEventListener(){live.scroll++;if(fail==='scroll')throw Error('scroll');},
   removeEventListener(){if(live.scroll)live.scroll--;calls.scroll++;}};
  class Mutation{
   constructor(){if(fail==='mutation-constructor')throw Error('constructor');}
   observe(){live.mutation++;if(fail==='mutation-observe')throw Error('observe');}
   disconnect(){live.mutation=0;calls.mutation++;if(fail==='mutation-disconnect')throw Error('disconnect');}
  }
  class Resize{
   constructor(){if(fail==='resize-constructor')throw Error('constructor');}
   observe(node){live.resize++;if(fail==='resize-root'&&node===root||fail==='resize-anchor'&&node===anchor)throw Error('observe');}
   disconnect(){live.resize=0;calls.resize++;if(fail==='resize-disconnect')throw Error('disconnect');}
  }
  const w={},snapshot={p:{ok:true,busy:true,route:'/c/mock',documentStamp:'mock'},followTarget:anchor,stop,editor};
  const install=factory(w,()=>root,Mutation,Resize,{origin:'https://example.invalid'});
  return {w,snapshot,install,live,calls};
 }
 for(const failure of ['scroll','mutation-constructor','mutation-observe','resize-constructor','resize-root','resize-anchor']){
  const f=fixture(failure);
  ck(f.install(f.snapshot)===null);ck(Object.values(f.live).every(x=>x===0));ck(f.w.__loopchatActivity===null);
 }
 for(const failure of ['', 'mutation-disconnect','resize-disconnect']){
  const f=fixture(failure),watch=f.install(f.snapshot);
  ck(!!watch);ck(f.install(f.snapshot)===watch);ck(f.live.scroll===1&&f.live.mutation===1&&f.live.resize===2);
  watch.dispose();ck(Object.values(f.live).every(x=>x===0));ck(watch.sample(false).valid===false);
  const once=JSON.stringify(f.calls);watch.dispose();ck(JSON.stringify(f.calls)===once);
 }
 const f=fixture();ck(!!f.install(f.snapshot));ck(f.install({...f.snapshot,p:{...f.snapshot.p,busy:false}})===null);ck(Object.values(f.live).every(x=>x===0));
 // A stale sample must release resources immediately, not leave a dead watcher
 // cached until a later full inspection. A disposed watcher must never be reused.
 const stale=fixture(),old=stale.install(stale.snapshot);
 ck(!!old);ck(!old.disposed);ck(old.sample(false).valid===false);ck(old.disposed);
 ck(stale.w.__loopchatActivity===null);ck(Object.values(stale.live).every(x=>x===0));
 const next=stale.install(stale.snapshot);ck(!!next&&next!==old&&!next.disposed);
 next.dispose();const again=stale.install(stale.snapshot);ck(!!again&&again!==next&&!again.disposed);
 ck(stale.live.scroll===1&&stale.live.mutation===1&&stale.live.resize===2);
 again.dispose();ck(Object.values(stale.live).every(x=>x===0));
 console.log(cases+' watcher lifecycle assertions PASS');
}
