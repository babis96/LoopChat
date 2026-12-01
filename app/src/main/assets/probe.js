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

function inspect(){
 const visible=e=>!!e&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=="hidden"&&getComputedStyle(e).display!=="none";
 const all=(q,root=document)=>Array.from(root.querySelectorAll(q)).filter(visible);
 const pick=q=>all(q).at(-1);
 const enabled=e=>!!e&&!e.disabled&&e.getAttribute("aria-disabled")!=="true";
 const route=location.pathname;
 const ok=location.origin==="https://chatgpt.com"&&/^\/c\/[^/]+\/?$/.test(route);
 const editors=all('#prompt-textarea, textarea[name="prompt"], textarea[placeholder], [contenteditable="true"][role="textbox"], [contenteditable="true"].ProseMirror').filter(e=>e.tagName==="TEXTAREA"||e.isContentEditable);
 const editor=editors.find(e=>e.id==="prompt-textarea")|| (editors.length===1?editors[0]:null);
 const form=editor?.closest("form")||editor?.closest('[data-type="unified-composer"]')||null;
 const stop=pick('button[data-testid="stop-button"], button[aria-label*="Stop generating" i], button[aria-label*="Stop response" i],button[aria-label*="Διακοπή"]');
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
 const alternate=all('[data-turn="assistant"],[data-turn="user"],[data-author-role="assistant"],[data-author-role="user"]');
 const role=e=>e?.getAttribute("data-message-author-role")||e?.getAttribute("data-turn")||e?.getAttribute("data-author-role");
 const turns=explicit.length?explicit:alternate;
 const last=turns.at(-1);
 const assistants=turns.filter(e=>role(e)==="assistant");
 const users=turns.filter(e=>role(e)==="user");
 const latest=assistants.at(-1);
 const section=latest?.closest('[data-testid^="conversation-turn-"],[data-turn-id],article')||latest?.parentElement;
 const feedback='button[data-testid="good-response-turn-action-button"],button[data-testid="bad-response-turn-action-button"],button[aria-label*="Good response" i],button[aria-label*="Bad response" i],button[aria-label*="Thumbs up" i],button[aria-label*="Thumbs down" i]';
 const done=!!section&&all(feedback,section).length>0;
 const turnKey=e=>e?.getAttribute("data-message-id")||e?.closest('[data-turn-id]')?.getAttribute("data-turn-id")||e?.closest('[data-testid^="conversation-turn-"]')?.getAttribute("data-testid")||"";
 // Only inspect the terminal control line; do not export or store reply text.
 const content=latest?Array.from(latest.querySelectorAll(".markdown,[data-message-content],.prose")).filter(visible).at(-1):null;
 const tail=content||latest;
 const lines=(tail?.innerText||"").trim().split(/\n/);
 const line=(lines.at(-1)||"").trim().replace(/^\x60|\x60$/g,"");
 const marker=/^TB_(CONTINUE|COMPLETE|BLOCKED)$/.test(line)?line:"";
 const error=all('[role="alert"]').some(e=>!!(e.innerText||"").trim());
 const count=q=>all(q).length;
 const structure={explicitRoles:explicit.length,alternateRoles:alternate.length,articles:count("article"),turnContainers:count('[data-testid^="conversation-turn-"],[data-turn-id]'),contentEditable:count('[contenteditable="true"]'),textareas:count("textarea"),forms:count("form"),sendTestId:count('button[data-testid="send-button"]'),composerSubmit:count('#composer-submit-button'),lastRole:role(last)||"none",turnKeyAvailable:!!turnKey(latest),feedbackInLast:section?all(feedback,section).length:0,sendCandidates:candidates.filter(x=>x.score>0).map(x=>({score:x.score,enabled:enabled(x.e),id:x.m.id==="composer-submit-button"?"composer-submit-button":"other",type:x.m.type==="submit"?"submit":"other"})),sendSelected:!!selected};
 const p={ok,route,hidden:document.hidden,error,busy,structure,editor:!!editor,editorCount:editors.length,draft:!!(editor&&(editor.value||editor.innerText||"").replace(/\u200b/g,"").trim()),complete:!!latest&&last===latest&&done&&!busy,turn:turnKey(latest),user:turnKey(users.at(-1)),marker,send:enabled(send),turnCount:turns.length,feedbackCount:all(feedback).length,stop:!!stop,form:!!form};
 return {p,editor,send};
}
function fillAndSend(text,expected,manual){
 const {p,editor}=inspect();
 if(!p.ok||p.hidden||p.error||p.busy||p.draft||!editor)return {ok:false,why:"Composer not ready"};
 if(!manual&&(!p.complete||p.turn!==expected))return {ok:false,why:"Answer changed"};
 editor.focus();
 if(editor.tagName==="TEXTAREA"){
  Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,"value").set.call(editor,text);
  editor.dispatchEvent(new Event("input",{bubbles:true}));
 }else{
  if(!document.execCommand("insertText",false,text))return {ok:false,why:"Editor insertion not supported"};
 }
 const actual=(editor.value||editor.innerText||"").trim();
 if(actual!==text.trim())return {ok:false,why:"Text not confirmed; inspect composer"};
 return {ok:true,why:"filled",user:p.user,turn:p.turn};
}
function clickFilled(text,expected,manual){
 const {p,editor,send}=inspect();
 if(!p.ok||p.hidden||p.error||p.busy||!editor)return {ok:false,why:"Composer no longer safe"};
 if(!manual&&(!p.complete||p.turn!==expected))return {ok:false,why:"Answer changed; draft retained"};
 if((editor.value||editor.innerText||"").trim()!==text.trim())return {ok:false,why:"Draft changed"};
 if(!send||!p.send)return {ok:false,retry:true,why:"Send button not ready; draft retained"};
 send.click();
 return {ok:true,why:"clicked"};
}
