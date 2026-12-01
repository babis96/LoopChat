
function normalizeDraft(value){return String(value??"").replace(/[\u200b-\u200f\u2060\ufeff]/g,"").trim();}
function editorText(editor){
 if(!editor)return "";
 if(typeof editor.value==="string")return normalizeDraft(editor.value);
 const clone=editor.cloneNode(true);
 clone.querySelectorAll('[data-placeholder-only="true"],[data-is-placeholder="true"],[aria-hidden="true"],.ProseMirror-trailingBreak,.placeholder-decoration').forEach(e=>e.remove());
 return normalizeDraft(clone.textContent);
}
function markerLine(value){
 const line=String(value??"").trim().split(/\n/).at(-1)?.trim().replace(/^\x60|\x60$/g,"")||"";
 return /^TB_(CONTINUE|COMPLETE|BLOCKED)$/.test(line)?line:"";
}
function sameAnswerForClick(p,expected){return !!(expected&&p.turn===expected&&!p.busy&&(p.complete||(p.marker==="TB_CONTINUE"&&p.structure?.lastRole==="assistant")));}
function completedEvidence(p){
 return !!(p.latestAssistant&&p.lastAssistant&&p.key&&!p.busy&&(p.feedback||(p.marker&&p.idleVoice)));
}
function classify(meta,scoped){
 const label=(meta.label+" "+meta.title).trim().toLowerCase();
 const negative=/voice|audio|microphone|dictat|stop|cancel|attach|φων|μικρόφων|διακοπ|ακύρω|allega|voce|interrompi|annulla/.test(label);
 if(negative||/stop|voice|audio|dictat|attach/i.test(meta.testid))return 0;
 if(meta.testid==="send-button")return 4;
 if(/^(send|send prompt|send message|submit prompt|αποστολή|αποστολή μηνύματος|invia|invia messaggio|invia prompt)$/.test(meta.label.trim().toLowerCase())||/^(send|send prompt|send message|αποστολή|invia)$/.test(meta.title.trim().toLowerCase()))return scoped||meta.id==="composer-submit-button"?3:0;
 if(scoped&&meta.type==="submit"&&meta.id==="composer-submit-button")return 2;
 if(scoped&&meta.type==="submit"&&!label)return 1;
 return 0;
}
function choose(candidates){const sorted=candidates.filter(x=>x.score>0).sort((a,b)=>b.score-a.score);return sorted.length&&(!sorted[1]||sorted[0].score>sorted[1].score)?sorted[0]:null;}

function semanticRole(label){
 const v=String(label||"").trim().toLowerCase().replace(/[:：]$/,"").trim();
 if(["you said","you","user","εσύ είπες","εσείς είπατε","hai detto"].includes(v))return "user";
 if(["chatgpt said","chatgpt","assistant","το chatgpt είπε","chatgpt ha detto"].includes(v))return "assistant";
 return "";
}
function comparableText(value){return normalizeDraft(value).replace(/\s+/g," ");}
function commandMatchCount(text,values){
 const target=comparableText(text);
 return target?values.filter(v=>comparableText(v)===target).length:0;
}
function inspect(command=""){
 const visible=e=>!!e&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=="hidden"&&getComputedStyle(e).display!=="none";
 const all=(q,root=document)=>Array.from(root.querySelectorAll(q)).filter(visible);
 const pick=q=>all(q).at(-1);
 const enabled=e=>!!e&&!e.disabled&&e.getAttribute("aria-disabled")!=="true";
 const route=location.pathname;
 const ok=location.origin==="https://chatgpt.com"&&/^\/c\/[^/]+\/?$/.test(route);
 const editors=all('#prompt-textarea, textarea[name="prompt"], textarea[placeholder], [contenteditable="true"][role="textbox"], [contenteditable="true"].ProseMirror').filter(e=>e.tagName==="TEXTAREA"||e.isContentEditable);
 const exact=editors.filter(e=>e.id==="prompt-textarea");
 const editor=exact.length===1?exact[0]:(exact.length===0&&editors.length===1?editors[0]:null);
 const form=editor?.closest("form")||editor?.closest('[data-type="unified-composer"]')||null;
 const stop=pick('button[data-testid="stop-button"], button[aria-label*="Stop generating" i], button[aria-label*="Stop response" i],button[aria-label*="Διακοπή"],button[aria-label*="Interrompi" i],button#composer-submit-button[aria-label="Stop" i],button[title*="Stop generating" i]');
 const near=form||editor?.closest('[data-testid="composer"],[data-type="unified-composer"]')||null;
 const meta=e=>({id:e.id||"",testid:e.getAttribute("data-testid")||"",label:e.getAttribute("aria-label")||"",title:e.getAttribute("title")||"",type:e.getAttribute("type")||""});
 // Only a positively identified send control; no blind Enter, coordinates or ambiguous clicks.
 const candidates=all('button,[role="button"]').map(e=>{
  const m=meta(e);
  let scoped=!!near&&near.contains(e);
  if(!near&&editor){let a=editor.parentElement;for(let i=0;a&&i<6;i++,a=a.parentElement){if(a===document.body||a===document.documentElement)break;if(a.contains(e)){scoped=true;break;}}}
  return {e,m,score:classify(m,scoped)};
 });
 const selected=choose(candidates);
 const send=selected?.e||null;
 const busy=!!stop||!!pick('[data-is-streaming="true"],[data-message-streaming="true"]');
 const explicit=all('[data-message-author-role="assistant"],[data-message-author-role="user"]');
 const alternate=all('[data-turn="assistant"],[data-turn="user"],[data-author-role="assistant"],[data-author-role="user"],[data-role="assistant"],[data-role="user"]');
 const containers=all('article,[data-testid^="conversation-turn-"],[data-turn-id]');
 const directRole=e=>{const r=e?.getAttribute("data-message-author-role")||e?.getAttribute("data-turn")||e?.getAttribute("data-author-role")||e?.getAttribute("data-role");return r==="user"||r==="assistant"?r:"";};
 const role=e=>{
  if(!e)return "";
  const d=directRole(e);if(d)return d;
  const labels=[e.getAttribute("aria-label"),...Array.from(e.querySelectorAll('h5,h6,[role="heading"]')).slice(0,2).map(h=>h.textContent)];
  const roles=[...new Set(labels.map(semanticRole).filter(Boolean))];return roles.length===1?roles[0]:"";
 };
 const semantic=containers.filter(e=>role(e));
 const rawTurns=[...new Set([...explicit,...alternate,...semantic])];
 rawTurns.sort((a,b)=>a===b?0:a.compareDocumentPosition(b)&2?1:-1);
 const turns=rawTurns.filter(e=>!rawTurns.some(other=>other!==e&&other.contains(e)&&role(other)===role(e)));

 const last=turns.at(-1);
 const assistants=turns.filter(e=>role(e)==="assistant");
 const users=turns.filter(e=>role(e)==="user");
 const latest=assistants.at(-1);
 const userBodies=users.flatMap(u=>{
  const nested=Array.from(u.querySelectorAll('[data-message-author-role="user"],[data-message-content],.whitespace-pre-wrap,.user-message')).filter(visible);
  // One match per user turn. Never count the command in assistant messages or input fields.
  const variants=[u.innerText||"",...nested.map(n=>n.innerText||"")];
  const clone=u.cloneNode(true);clone.querySelectorAll('button,[role="button"],h5,h6,[role="heading"],[aria-hidden="true"]').forEach(n=>n.remove());variants.push(clone.textContent||"");
  return commandMatchCount(command,variants)>0?[command]:[];
 });
 const commandMatches=userBodies.length;
 const section=latest?.closest('[data-testid^="conversation-turn-"],[data-turn-id],article')||latest?.parentElement;
 const feedback='button[data-testid="good-response-turn-action-button"],button[data-testid="bad-response-turn-action-button"],button[aria-label*="Good response" i],button[aria-label*="Bad response" i],button[aria-label*="Thumbs up" i],button[aria-label*="Thumbs down" i],button[title*="Good response" i],button[title*="Bad response" i],button[aria-label*="Καλή απάντηση"],button[aria-label*="Κακή απάντηση"]';
 let feedbackScope=section;
 // Allow sibling action toolbar only within a parent containing no other recognized turn.
 if(section&&!all(feedback,section).length&&section.parentElement&&turns.filter(e=>section.parentElement.contains(e)).length===1)feedbackScope=section.parentElement;
 const done=!!feedbackScope&&all(feedback,feedbackScope).length>0;
 const turnKey=e=>e?.getAttribute("data-message-id")||e?.closest('[data-turn-id]')?.getAttribute("data-turn-id")||e?.closest('[data-testid^="conversation-turn-"]')?.getAttribute("data-testid")||"";
 // Read only the terminal control line; never return reply text to Android.
 const content=latest?Array.from(latest.querySelectorAll(".markdown,[data-message-content],.prose")).filter(visible).at(-1):null;
 const marker=markerLine((content||latest)?.innerText||"");
 const voice=pick('button[data-testid="voice-mode-button"],button[aria-label="Start voice mode" i],button[aria-label="Voice mode" i],button[aria-label="Start voice conversation" i],button#composer-submit-button[aria-label*="voice" i]');
 const idleVoice=!!voice&&enabled(voice)&&!busy&&!editorText(editor);
 const complete=completedEvidence({latestAssistant:!!latest,lastAssistant:last===latest,key:turnKey(latest),busy,feedback:done,marker,idleVoice});
 const error=all('[role="alert"]').some(e=>!!(e.innerText||"").trim());
 const count=q=>all(q).length;
 const structure={explicitRoles:explicit.length,alternateRoles:alternate.length,semanticRoles:semantic.length,userTurns:users.length,assistantTurns:assistants.length,commandMatches,articles:count("article"),turnContainers:count('[data-testid^="conversation-turn-"],[data-turn-id]'),contentEditable:count('[contenteditable="true"]'),textareas:count("textarea"),forms:count("form"),sendTestId:count('button[data-testid="send-button"]'),composerSubmit:count('#composer-submit-button'),lastRole:role(last)||"none",turnKeyAvailable:!!turnKey(latest),feedbackInLast:section?all(feedback,section).length:0,sendCandidates:candidates.filter(x=>x.score>0).map(x=>({score:x.score,enabled:enabled(x.e),id:x.m.id==="composer-submit-button"?"composer-submit-button":"other",type:x.m.type==="submit"?"submit":"other"})),sendSelected:!!selected,editorTag:editor?.tagName||"none",editorValueType:typeof editor?.value,draftLength:editorText(editor).length,feedbackScoped:done,idleVoice,markerFound:!!marker,stopFound:!!stop};
 const p={ok,route,hidden:document.hidden,error,busy,structure,editor:!!editor,editorCount:editors.length,draft:!!editorText(editor),complete,commandMatches,turn:turnKey(latest),user:turnKey(users.at(-1)),marker,send:enabled(send),turnCount:turns.length,feedbackCount:all(feedback).length,stop:!!stop,form:!!form};
 return {p,editor,send};
}
function fillAndSend(text,expected,manual){
 const {p,editor}=inspect(text);
 if(!p.ok||p.hidden||p.error||p.busy||p.draft||!editor)return {ok:false,why:"Composer not ready"};
 if(!manual&&(!p.complete||p.turn!==expected))return {ok:false,why:"Answer changed"};
 editor.focus();
 if(editor.tagName==="TEXTAREA"){
  Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,"value").set.call(editor,text);
  editor.dispatchEvent(new Event("input",{bubbles:true}));
 }else{
  if(!document.execCommand("insertText",false,text))return {ok:false,why:"Editor insertion not supported"};
 }
 const actual=editorText(editor);
 if(actual!==normalizeDraft(text))return {ok:false,why:"Text not confirmed; inspect composer"};
 return {ok:true,why:"filled",user:p.user,turn:p.turn,commandMatches:p.commandMatches};
}
function clickFilled(text,expected,manual){
 const {p,editor,send}=inspect();
 if(!p.ok||p.hidden||p.error||p.busy||!editor)return {ok:false,why:"Composer no longer safe"};
 if(!manual&&!sameAnswerForClick(p,expected))return {ok:false,why:"Answer changed; draft retained"};
 if(editorText(editor)!==normalizeDraft(text))return {ok:false,why:"Draft changed"};
 if(!send||!p.send)return {ok:false,retry:true,why:"Send button not ready; draft retained"};
 send.click();
 return {ok:true,why:"clicked"};
}
