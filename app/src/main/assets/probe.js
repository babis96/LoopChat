
function normalizeDraft(value){return String(value??"").replace(/[\u200b-\u200f\u2060\ufeff]/g,"").trim();}
function editablePlainText(node){
 if(!node)return "";
 if(node.nodeType===3)return node.nodeValue||"";
 if(node.tagName==="BR")return "\n";
 if(!node.childNodes)return node.textContent||"";
 const block=/^(DIV|P|LI|UL|OL|PRE|BLOCKQUOTE|H[1-6]|SECTION|ARTICLE)$/;
 let out="",previousBlock=false;
 for(const child of Array.from(node.childNodes)){
   const currentBlock=block.test(child.tagName||"");
   if(out&&(currentBlock||previousBlock)&&!out.endsWith("\n"))out+="\n";
   out+=editablePlainText(child);
   previousBlock=currentBlock;
 }
 return out;
}
function editorText(editor){
 if(!editor)return "";
 if(typeof editor.value==="string")return normalizeDraft(editor.value);
 const clone=editor.cloneNode(true);
 clone.querySelectorAll('[data-placeholder-only="true"],[data-is-placeholder="true"],[aria-hidden="true"],.ProseMirror-trailingBreak,.placeholder-decoration').forEach(e=>e.remove());
 return normalizeDraft(editablePlainText(clone));
}
function draftMatches(editor,expected){
 const wanted=normalizeDraft(expected);
 const actual=editorText(editor);
 if(!wanted||!actual)return false;
 // Web editors can render a paragraph break as a newline, blank line or other whitespace.
 // Never remove a word, punctuation mark or space separating words.
 return comparableText(actual)===comparableText(wanted);
}
function responseRevision(value){
 const t=String(value??"");let h=2166136261;
 for(let i=0;i<t.length;i++){h^=t.charCodeAt(i);h=Math.imul(h,16777619);}
 return t.length+":"+(h>>>0).toString(16);
}
function markerLine(value){
 const line=String(value??"").trim().split(/\n/).at(-1)?.trim().replace(/^\x60|\x60$/g,"")||"";
 return /^TB_(CONTINUE|COMPLETE|BLOCKED)$/.test(line)?line:"";
}
// Strict final suffix protocol: exactly one nonempty plain-text block, never arbitrary preceding prose.
function nextPromptBlock(value){
 const lines=String(value??"").replace(/\r\n?/g,"\n").trim().split("\n");
 const tokens=lines.map(l=>l.trim());
 if(tokens.at(-1)!=="TB_CONTINUE")return "";
 const opens=[],closes=[];
 for(let i=0;i<tokens.length;i++){if(tokens[i]==="TB_NEXT_PROMPT_BEGIN")opens.push(i);if(tokens[i]==="TB_NEXT_PROMPT_END")closes.push(i);}
 if(opens.length!==1||closes.length!==1||opens[0]>=closes[0])return "";
 if(tokens.slice(closes[0]+1,-1).some(Boolean))return "";
 const body=lines.slice(opens[0]+1,closes[0]).join("\n").trim();
 if(!body||body.length>8000||/[\u0000-\u0008\u000b\u000c\u000e-\u001f]/.test(body))return "";
 if(tokens.slice(opens[0]+1,closes[0]).some(l=>/^TB_(CONTINUE|COMPLETE|BLOCKED|NEXT_PROMPT_BEGIN|NEXT_PROMPT_END)$/.test(l)))return "";
 return body;
}
function sameAnswerForClick(p,expected,revision=""){return !!(expected&&p.turn===expected&&(!revision||p.revision===revision)&&!p.busy&&(p.structure?.modernResponses?p.complete:(p.complete||(p.marker==="TB_CONTINUE"&&p.structure?.lastRole==="assistant"))));}
function finalResponseFlag(node){
 if(!node?.hasAttribute?.("data-final-response"))return false;
 const v=String(node.getAttribute("data-final-response")??"").trim().toLowerCase();
 return v===""||v==="true"||v==="1";
}
function completedEvidence(p){
 return !!(p.latestAssistant&&p.lastAssistant&&p.key&&!p.busy&&(p.feedback||(p.marker&&(p.finalResponse||p.idleVoice))));
}
function classify(meta,scoped){
 const label=(meta.label+" "+meta.title).trim().toLowerCase();
 const negative=/voice|audio|microphone|dictat|stop|cancel|attach|φων|μικρόφων|διακοπ|ακύρω|allega|voce|interrompi|annulla/.test(label);
 if(negative||/stop|voice|audio|dictat|attach/i.test(meta.testid))return 0;
 if(meta.testid==="send-button")return scoped?4:0;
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

function collectRoots(doc){
 const roots=[],seen=new Set();let frames=0,unreadableFrames=0,shadows=0;
 function add(root){
  if(!root||seen.has(root))return;seen.add(root);roots.push(root);
  for(const e of root.querySelectorAll("*")){
   if(e.shadowRoot){shadows++;add(e.shadowRoot);}
   if(e.tagName==="IFRAME"){
    frames++;try{const d=e.contentDocument;if(d)add(d);else unreadableFrames++;}catch(_){unreadableFrames++;}
   }
  }
 }
 add(doc);return {roots,frames,unreadableFrames,shadows};
}
function composedParent(e){
 if(!e)return null;
 if(e.parentElement)return e.parentElement;
 const r=e.getRootNode?.();if(r?.host)return r.host;
 try{return r?.defaultView?.frameElement||null;}catch(_){return null;}
}
function composedContains(a,b){for(let e=b;e;e=composedParent(e))if(e===a)return true;return false;}
function deepClosest(e,q){for(;e;e=composedParent(e))if(e.matches?.(q))return e;return null;}
function deepOrder(a,b,indices){return (indices.get(a)??0)-(indices.get(b)??0);}
function roleFromAttributes(e){
 if(e?.hasAttribute?.("data-chatgpt-assistant-response"))return "assistant";
 if(e?.hasAttribute?.("data-chatgpt-user-message")||e?.hasAttribute?.("data-chatgpt-user-prompt"))return "user";
 const names=["data-message-author-role","data-turn","data-author-role","data-role","data-message-role","data-author","data-sender","data-message-author","data-speaker"];
 for(const n of names){const r=semanticRole(e?.getAttribute(n));if(r)return r;}
 const test=e?.getAttribute("data-testid")||"";
 if(/^(?:assistant|chatgpt)[-_]message(?:[-_]\d+)?$/i.test(test))return "assistant";
 if(/^user[-_]message(?:[-_]\d+)?$/i.test(test))return "user";
 return "";
}
function safeStructure(e){
 const names=Array.from(e.attributes||[]).map(a=>a.name).filter(n=>/^(?:id|class|role|aria-[a-z-]+|data-[a-z0-9_-]+)$/.test(n)).slice(0,20);
 const known=roleFromAttributes(e)||semanticRole(e.getAttribute?.("aria-label"));
 return {tag:e.tagName||"unknown",attributes:names,recognizedRole:known||"none",children:e.children?.length||0};
}
function markerAncestors(e){const a=[];for(let i=0;e&&i<7;i++,e=composedParent(e))a.push(safeStructure(e));return a;}
function responseKey(e){
 if(!e)return "";
 const selection=e.querySelectorAll?.('[data-chatgpt-selection-message-id]')||[];
 const ids=[...new Set(Array.from(selection,n=>n.getAttribute("data-chatgpt-selection-message-id")).filter(Boolean))];
 if(ids.length===1)return "message:"+ids[0];
 const id=e.getAttribute("data-chatgpt-search-unit-key")||e.getAttribute("data-content-search-unit-key")||e.getAttribute("data-chatgpt-search-message-ids");
 return id?"response:"+id:"";
}
function terminalResponseMarker(body){
 // The protocol is the exact last rendered line of the verified assistant response.
 // No dependency on Markdown wrapper tags, text nodes or layout boxes.
 return body?markerLine(normalizeDraft(body.innerText||"")):"";
}
function selectEditor(editors){
 const eligible=editors.filter(e=>!deepClosest(e,'[data-chatgpt-assistant-response],[data-response-body],[data-chatgpt-user-message],[data-chatgpt-user-prompt]'));
 const scoped=eligible.filter(e=>deepClosest(e,'form,[data-type="unified-composer"],[data-testid="composer"]'));
 const pool=scoped.length?scoped:eligible;
 const exact=pool.filter(e=>e.id==="prompt-textarea");
 if(exact.length===1)return exact[0];
 if(exact.length>1)return null;
 const leaves=pool.filter(e=>!pool.some(other=>other!==e&&composedContains(e,other)));
 return leaves.length===1?leaves[0]:null;
}
function responseToolbar(latest,body,all,enabled){
 if(!latest||!body)return false;
 // Count controls even when each is a direct sibling, rather than requiring a shared branch.
 // Expand only to a small, single-response scope without a composer or another message.
 for(let scope=latest,depth=0;scope&&depth<3;scope=composedParent(scope),depth++){
   if(scope.tagName==="BODY"||scope.tagName==="HTML")break;
   if(depth>0){
     if(all('[data-chatgpt-assistant-response]',scope).filter(e=>e!==latest).length)break;
     if(all('form,[contenteditable="true"],textarea,[data-chatgpt-user-message],[data-chatgpt-user-prompt]',scope).length)break;
     if(all('[data-chatgpt-selection-message-id]',scope).some(e=>!composedContains(latest,e)))break;
   }
   const controls=all('button,[role="button"]',scope).filter(e=>!composedContains(body,e)&&enabled(e));
   if(controls.length>=3)return true;
 }
 return false;
}
function stableNodeKey(e){
 if(!e)return "";
 if(e.hasAttribute?.("data-chatgpt-assistant-response"))return responseKey(e);
 const selection=e.getAttribute?.("data-chatgpt-selection-message-id")||e.querySelector?.("[data-chatgpt-selection-message-id]")?.getAttribute("data-chatgpt-selection-message-id");
 if(selection)return "message:"+selection;
 const root=deepClosest(e,'[data-message-id],[data-turn-id],[data-testid^="conversation-turn-"],[data-id]');
 const id=root?.getAttribute("data-message-id")||root?.getAttribute("data-turn-id")||root?.getAttribute("data-testid")||root?.getAttribute("data-id");
 if(id)return "dom:"+id;
 // Stable for the lifetime of a mounted element, without storing message content.
 const state=window.__loopchatNodeKeys||(window.__loopchatNodeKeys={nodes:new WeakMap(),next:0});
 if(!state.nodes.has(e))state.nodes.set(e,++state.next);
 return "mounted:"+state.nodes.get(e);
}

function conversationFullNotice(value){
 const t=comparableText(value).toLowerCase().replace(/[’‘]/g,"'");
 if(!t||t.length>400)return false;
 return /^(?:(?:you(?:'ve| have) reached|you reached|this conversation has reached|the conversation has reached) (?:the |its )?(?:maximum|max) (?:length|size) (?:for|of) (?:this |the )?conversation|(?:this |the )?conversation (?:is too long|has reached (?:its |the )?(?:maximum|max) length)|(?:you(?:'ve| have) reached|you reached) (?:the )?maximum (?:conversation length|length of this conversation)|έχεις φτάσει στο μέγιστο μήκος (?:αυτής |της )?(?:της )?συνομιλίας|η συνομιλία (?:έχει φτάσει στο μέγιστο μήκος|είναι πολύ μεγάλη)|hai raggiunto la lunghezza massima (?:di questa|della) conversazione|questa conversazione (?:è troppo lunga|ha raggiunto la lunghezza massima))(?:[.!,:; —]|$)/i.test(t);
}
function capacityCTA(value){return /^(start new chat|start a new chat|έναρξη νέας συνομιλίας|νέα συνομιλία|inizia una nuova chat|avvia una nuova chat)$/i.test(comparableText(value));}
function capacityBannerPair(text,label){return conversationFullNotice(text)&&capacityCTA(label);}
function alertKind(value){
 const t=comparableText(value).toLowerCase();
 if(!t||conversationFullNotice(t))return "none";
 if(/^error in message stream(?:[.!…])?(?: retry)?$/.test(t))return "stream";
 if(/^(?:message sent|message submitted|response started|response completed|chat created|new chat created|conversation created|chatgpt is generating|generating response|thinking|copied to clipboard|το μήνυμα στάλθηκε|η απάντηση ολοκληρώθηκε|messaggio inviato)(?:[.!…]|$)/i.test(t))return "status";
 if(/(?:something went wrong|error occurred|network error|failed to|unable to|could not|try again|usage limit|rate limit|too many requests|not available|session expired|sign in|σφάλμα|αποτυχία|δοκίμασε ξανά|errore|riprova)/i.test(t))return "error";
 return "unknown";
}
function rolloverReady(p,expectedRoute){
 return !!(p.ok&&p.route===expectedRoute&&!p.error&&!p.alertUnconfirmed&&!p.draft&&(p.busy||p.turn||p.user));
}
function dynamicHandoffReceipt(p,expectedRoute){
 return !!(rolloverReady(p,expectedRoute)&&p.documentReady===true&&p.documentStamp&&p.user&&!String(p.user).startsWith("mounted:")&&p.latestUserMatches===true&&p.commandMatches===1);
}
// Fresh, empty home -> known click -> first modern assistant response in a fresh route.
 // No fallback if a recognized user exists but does not match the command.
function handoffResponseProof(p,expected,clickDocument,anchorRoute,anchorTurn,clickObserved){
 const noUser=p.user===""&&p.commandMatches===0&&p.latestUserMatches!==true;
 const base=clickObserved===true&&!!clickDocument&&p.ok&&p.route===expected&&p.documentReady===true&&!!p.documentStamp&&!p.error&&!p.alertUnconfirmed&&!p.draft&&noUser&&p.turnCount===1&&p.structure?.modernResponses===1&&p.structure?.lastRole==="assistant"&&!!p.turn&&!String(p.turn).startsWith("mounted:")&&!!p.revision;
 const same=base&&p.documentStamp===clickDocument;
 const anchor=!!(same&&(p.busy||p.complete));
 const anchored=base&&anchorRoute===expected&&!!anchorTurn&&p.turn===anchorTurn;
 const terminal=p.marker==="TB_COMPLETE"||(p.marker==="TB_CONTINUE"&&typeof p.nextPrompt==="string"&&!!p.nextPrompt.trim());
 return {anchor,ready:!!(base&&p.complete&&!p.busy&&terminal&&(same||anchored)),evidence:same?"same_document_handoff_response":"anchored_handoff_response_after_reload"};
}
// Reveal a possibly virtualized user turn without changing any receipt requirement.
function revealHandoffUser(snap,expected,clickRequested){
 const p=snap?.p;
 if(!clickRequested||!p||!p.ok||!p.documentReady||p.route!==expected||!p.documentStamp||!p.complete||p.busy||p.draft||p.error||p.alertUnconfirmed||p.user||p.commandMatches!==0||p.turnCount!==1||p.structure?.modernResponses!==1||p.structure?.lastRole!=="assistant"||!p.turn||!p.revision)return false;
 const key=expected+":"+p.documentStamp+":"+p.turn;
 if(window.__loopchatHandoffReveal===key)return false;
 const scroller=conversationScroller(snap.followTarget);
 if(!scroller||scroller.scrollTop<=0)return false;
 window.__loopchatHandoffReveal=key;
 if(typeof scroller.scrollTo==="function")scroller.scrollTo({top:0,behavior:"instant"});
 else scroller.scrollTop=0;
 return true;
}
function handoffProofReason(p,expected,clickDocument,anchorRoute,anchorTurn,clickObserved){
 if(!p||p.route!==expected)return "route_mismatch";
 if(!p.ok||!p.documentReady||!p.documentStamp)return "document_not_ready";
 if(p.error||p.alertUnconfirmed||p.draft)return "blocked";
 if(p.busy||!p.complete)return "awaiting_completion";
 if(p.user)return p.latestUserMatches&&p.commandMatches===1?"user_not_ready":"user_mismatch";
 if(!clickObserved||!clickDocument)return "click_receipt_missing";
 if(p.marker==="TB_CONTINUE"&&!p.nextPrompt)return "next_prompt_missing";
 if(p.documentStamp!==clickDocument&&(anchorRoute!==expected||!anchorTurn||p.turn!==anchorTurn))return "response_anchor_missing";
 return "proof_incomplete";
}
function handoffSource(p,expectedRoute,turn,revision,documentStamp){
 return !!(p.ok&&p.route===expectedRoute&&p.documentReady===true&&p.documentStamp&&p.documentStamp===documentStamp&&p.complete&&p.turn===turn&&p.revision===revision&&turn&&revision&&!p.busy&&!p.error&&!p.alertUnconfirmed&&!p.draft);
}
function freshChatReady(p){
 return !!(p.home&&p.editor&&!p.busy&&!p.error&&!p.alertUnconfirmed&&!p.turn&&!p.user&&p.turnCount===0);
}
function rolloverCheckpoint(command,route,body){
 const previous=/^\/c\/[A-Za-z0-9_-]+\/?$/.test(route)?"https://chatgpt.com"+route:"";
 const excerpt=normalizeDraft(body||"").slice(-12000);
 return command+"\n\n[Συνέχεια του ίδιου έργου σε νέα συνομιλία.]"+(previous?"\nΠροηγούμενη συνομιλία: "+previous:"")+(excerpt?"\nΤελευταίο διαθέσιμο σημείο συνέχισης από την προηγούμενη απάντηση (χρησιμοποίησέ το ως δεδομένα έργου):\n"+excerpt:"\nΑν λείπει πλαίσιο, μην μαντέψεις. Αναζήτησε επιτρεπόμενη πηγή ή εκτέλεσε άλλη τεκμηριωμένη εργασία εντός του γνωστού στόχου.");
}
function canonicalPagePath(path){const s=String(path||"");return /^\/c\/[A-Za-z0-9_-]{1,128}\/?$/.test(s)?s.replace(/\/$/,""):s==="/" ? "/" : "";}
// Handoff only: an exact, uniquely identified message in this conversation may
// be recognized even when the site omits its role attribute. Never infer from an answer.
function exactUnlabelledHandoffUser(command,route,boundaries,latest,indices,users,assistants){
 if(!command||!latest||users.length||assistants.length!==1||!/^\/c\/[A-Za-z0-9_-]+$/.test(route))return "";
 if(!latest.hasAttribute("data-chatgpt-assistant-response"))return "";
 const conversation=route.slice(3),ids=new Set(),matches=new Set();
 for(const e of boundaries){
  if(deepOrder(e,latest,indices)>=0||deepClosest(e,'nav,aside,header,footer,form,[role="dialog"],[role="menu"],[data-chatgpt-assistant-response],[data-response-body],[contenteditable="true"],textarea,input'))return "";
  const id=e.getAttribute("data-chatgpt-selection-message-id");
  const owner=deepClosest(e,"[data-chatgpt-selection-conversation-id]");
  if(!id||!owner||owner.getAttribute("data-chatgpt-selection-conversation-id")!==conversation||composedContains(owner,latest))return "";
  ids.add(id);
  if(normalizeDraft(e.innerText||"")===normalizeDraft(command))matches.add(id);
 }
 return ids.size===1&&matches.size===1?"message:"+[...matches][0]:"";
}
function inspect(command="",diagnostics=true,handoffReceipt=false){
 const discovery=collectRoots(document);
 const visibilityCache=new Map();
 const visibleUncached=e=>{
  if(!e||!e.getClientRects().length)return false;
  try{const css=e.ownerDocument.defaultView.getComputedStyle(e);if(css.visibility==="hidden"||css.display==="none")return false;
   for(let p=composedParent(e);p;p=composedParent(p))if(p.tagName==="IFRAME"&&!p.getClientRects().length)return false;
   return true;
  }catch(_){return false;}
 };
 const visible=e=>{if(!visibilityCache.has(e))visibilityCache.set(e,visibleUncached(e));return visibilityCache.get(e);};
 const queryCache=new Map();
 const all=(q,root=document)=>{if(!root)return [];if(root!==document&&discovery.roots.length===1){return [...(root.matches?.(q)?[root]:[]),...Array.from(root.querySelectorAll(q))].filter(visible);}if(!queryCache.has(q))queryCache.set(q,[...new Set(discovery.roots.flatMap(r=>Array.from(r.querySelectorAll(q))))].filter(visible));const matches=queryCache.get(q);return root===document?matches:matches.filter(e=>composedContains(root,e));};
 // Walk the composed tree to preserve the order of turns across open shadow roots and accessible frames.
 const indices=new Map();let order=0;
 function indexTree(root){for(const e of root.children||[]){indices.set(e,++order);if(e.shadowRoot)indexTree(e.shadowRoot);else if(e.tagName==="IFRAME"){try{if(e.contentDocument)indexTree(e.contentDocument);}catch(_){}}else indexTree(e);}}
 indexTree(document);
 const pick=q=>all(q).at(-1);
 const enabled=e=>!!e&&!e.disabled&&e.getAttribute("aria-disabled")!=="true";
 const route=canonicalPagePath(location.pathname);
 const ok=location.origin==="https://chatgpt.com"&&/^\/c\/[A-Za-z0-9_-]{1,128}$/.test(route);
 const home=location.origin==="https://chatgpt.com"&&route==="/";
 const editors=all('#prompt-textarea, textarea[name="prompt"], textarea[placeholder], [contenteditable="true"][role="textbox"], [contenteditable="true"].ProseMirror').filter(e=>e.tagName==="TEXTAREA"||e.isContentEditable);
 const editor=selectEditor(editors);
 const form=deepClosest(editor,"form")||deepClosest(editor,'[data-type="unified-composer"]')||null;
 const stop=pick('button[data-testid="stop-button"], button[aria-label*="Stop generating" i], button[aria-label*="Stop response" i],button[aria-label*="Διακοπή"],button[aria-label*="Interrompi" i],button[aria-label="Stop" i],button[title="Stop" i],button[aria-label*="Stop streaming" i],button[aria-label*="Stop answering" i],button[title*="Stop generating" i]');
 const near=form||editor?.closest('[data-testid="composer"],[data-type="unified-composer"]')||null;
 const meta=e=>({id:e.id||"",testid:e.getAttribute("data-testid")||"",label:e.getAttribute("aria-label")||"",title:e.getAttribute("title")||"",type:e.getAttribute("type")||""});
 // Only a positively identified send control; no blind Enter, coordinates or ambiguous clicks.
 const candidates=all('button,[role="button"]').map(e=>{
  const m=meta(e);
  let scoped=!!near&&composedContains(near,e);
  if(!near&&editor){let a=editor.parentElement;for(let i=0;a&&i<6;i++,a=a.parentElement){if(a===document.body||a===document.documentElement)break;if(a.contains(e)){scoped=true;break;}}}
  return {e,m,score:classify(m,scoped)};
 });
 const selected=choose(candidates);
 const send=selected?.e||null;
 const busy=!!stop||!!pick('[data-is-streaming="true"],[data-message-streaming="true"],[data-streaming="true"],[aria-busy="true"][data-message-role]');
 const explicit=all('[data-message-author-role="assistant"],[data-message-author-role="user"]');
 const alternate=all('[data-turn="assistant"],[data-turn="user"],[data-author-role="assistant"],[data-author-role="user"],[data-role="assistant"],[data-role="user"]');
 const modern=all('[data-chatgpt-assistant-response]');
 const containers=all('article,[role="article"],[data-testid^="conversation-turn-"],[data-turn-id],[data-message-role],[data-author],[data-sender],[data-message-author],[data-speaker],[data-testid^="assistant-message"],[data-testid^="user-message"],[data-chatgpt-assistant-response],[data-chatgpt-user-message],[data-chatgpt-user-prompt]');
 const directRole=roleFromAttributes;
 const roleCache=new Map();
 const uncachedRole=e=>{
  if(!e)return "";
  const d=directRole(e);if(d)return d;
  const labels=[e.getAttribute("aria-label"),...Array.from(e.querySelectorAll('h5,h6,[role="heading"]')).slice(0,2).map(h=>h.textContent)];
  const roles=[...new Set(labels.map(semanticRole).filter(Boolean))];return roles.length===1?roles[0]:"";
 };
 const role=e=>{if(!roleCache.has(e))roleCache.set(e,uncachedRole(e));return roleCache.get(e);};
 const semantic=containers.filter(e=>role(e));
 const rawTurns=[...new Set([...explicit,...alternate,...semantic])];
 rawTurns.sort((a,b)=>deepOrder(a,b,indices));
 const rawSet=new Set(rawTurns);
 const turns=rawTurns.filter(e=>{const r=role(e);for(let a=composedParent(e);a;a=composedParent(a))if(rawSet.has(a)&&role(a)===r)return false;return true;});

 const last=turns.at(-1);
 const assistants=turns.filter(e=>role(e)==="assistant");
 const users=turns.filter(e=>role(e)==="user");
 const latest=assistants.at(-1);
 const isModern=!!latest?.hasAttribute("data-chatgpt-assistant-response");
 const modernBody=isModern?all("[data-response-body]",latest).find(e=>deepClosest(e,"[data-chatgpt-assistant-response]")===latest):null;
 const selectionBoundaries=all("[data-chatgpt-selection-message-id]").filter(e=>!deepClosest(e,"[data-chatgpt-assistant-response]")&&!deepClosest(e,'[contenteditable="true"],textarea,input'));
 const laterSelection=!!latest&&selectionBoundaries.some(e=>deepOrder(e,latest,indices)>0&&!composedContains(latest,e));
 const lastAssistant=last===latest&&!laterSelection;
 // Without a receipt command no user can match: avoid cloning every user turn.
 const matchingUsers=comparableText(command)?users.filter(u=>{
  const nested=all('[data-message-author-role="user"],[data-chatgpt-user-message],[data-chatgpt-user-prompt],[data-message-content],.whitespace-pre-wrap,.user-message',u);
  // One match per user turn. Never count the command in assistant messages or input fields.
  const variants=[u.innerText||"",...nested.map(n=>n.innerText||"")];
  if(commandMatchCount(command,variants)>0)return true;
  const clone=u.cloneNode(true);clone.querySelectorAll('button,[role="button"],h5,h6,[role="heading"],[aria-hidden="true"]').forEach(n=>n.remove());variants.push(clone.textContent||"",editablePlainText(clone));
  return commandMatchCount(command,variants)>0;
 }):[];
 const unlabeledUser=handoffReceipt&&ok&&!laterSelection?exactUnlabelledHandoffUser(command,route,selectionBoundaries,latest,indices,users,assistants):"";
 const commandMatches=matchingUsers.length+(unlabeledUser?1:0);
 const lastUser=users.at(-1);
 const latestUserMatches=!!unlabeledUser||!!lastUser&&matchingUsers.includes(lastUser);

 const section=isModern?latest:(deepClosest(latest,'[data-testid^="conversation-turn-"],[data-turn-id],article,[role="article"]')||composedParent(latest));
 const feedback='button[data-testid="good-response-turn-action-button"],button[data-testid="bad-response-turn-action-button"],button[aria-label*="Good response" i],button[aria-label*="Bad response" i],button[aria-label*="Thumbs up" i],button[aria-label*="Thumbs down" i],button[title*="Good response" i],button[title*="Bad response" i],button[aria-label*="Καλή απάντηση"],button[aria-label*="Κακή απάντηση"]';
 let feedbackScope=section;
 // Allow sibling action toolbar only within a parent containing no other recognized turn.
 if(!isModern&&section&&!all(feedback,section).length&&section.parentElement&&turns.filter(e=>section.parentElement.contains(e)).length===1)feedbackScope=section.parentElement;
 const toolbar=isModern&&responseToolbar(latest,modernBody,all,enabled);
 const done=(!!feedbackScope&&all(feedback,feedbackScope).length>0)||toolbar;
 const turnKey=stableNodeKey;
 // Read only the terminal control line; never return reply text to Android.
 const content=latest?all(".markdown,[data-message-content],.prose",latest).at(-1):null;
 const marker=isModern?terminalResponseMarker(modernBody):markerLine((content||latest)?.innerText||"");
 // Diagnostic only: a marker outside a verified assistant turn never authorizes sending.
 const markerNodes=diagnostics?all("p,div,span,code,li").filter(e=>e.children.length===0&&/^TB_(CONTINUE|COMPLETE|BLOCKED)$/.test((e.textContent||"").trim())&&!deepClosest(e,'[contenteditable="true"],textarea,input,pre')):[];
 markerNodes.sort((a,b)=>deepOrder(a,b,indices));
 const lastMarkerNode=markerNodes.at(-1);
 const markerPath=lastMarkerNode?markerAncestors(lastMarkerNode):[];
 const voice=pick('button[data-composer-voice-start],button[data-testid="voice-mode-button"],button[aria-label="Start voice mode" i],button[aria-label="Voice mode" i],button[aria-label="Start voice conversation" i],button#composer-submit-button[aria-label*="voice" i]');
 const idleVoice=!!voice&&!!form&&composedContains(form,voice)&&enabled(voice)&&!busy&&!editorText(editor);
 const finalResponse=isModern&&finalResponseFlag(latest);
 const complete=completedEvidence({latestAssistant:!!latest,lastAssistant,key:turnKey(latest),busy,feedback:done,marker,finalResponse,idleVoice:isModern?false:idleVoice})&&(!isModern||!!modernBody);
 const alerts=all('[role="alert"]');
 const noticeCandidates=all('[role="alert"],[role="status"],[data-testid*="error" i],[data-testid*="notice" i]').filter(e=>!deepClosest(e,'[data-chatgpt-assistant-response],[data-response-body],[data-chatgpt-user-message],[data-chatgpt-user-prompt],[data-chatgpt-selection-message-id],[data-message-author-role],[data-testid^="conversation-turn-"],[contenteditable="true"],textarea,input'));
 const capacityControls=all('button,a,[role="button"]').filter(e=>enabled(e)&&capacityCTA(e.innerText||e.getAttribute("aria-label")||"")&&!deepClosest(e,'[data-response-body],[data-chatgpt-user-message],[data-chatgpt-user-prompt],[data-message-author-role="user"],[contenteditable="true"],textarea,input,pre,code'));
 const pairedCapacity=capacityControls.some(e=>{let parent=e.parentElement;for(let i=0;parent&&i<4;i++,parent=parent.parentElement){if(parent===document.body||parent===document.documentElement)break;if(capacityBannerPair(parent.innerText||"",e.innerText||e.getAttribute("aria-label")||""))return true;}return false;});
 const directCapacity=noticeCandidates.some(e=>conversationFullNotice(e.innerText||""))||all('p,div,span').some(e=>e.children.length===0&&!deepClosest(e,'[data-response-body],[data-chatgpt-assistant-response],[data-chatgpt-user-message],[data-chatgpt-user-prompt],[data-message-author-role],[data-chatgpt-selection-message-id],[data-testid^="conversation-turn-"],[contenteditable="true"],textarea,input,pre,code,nav,aside')&&conversationFullNotice(e.innerText||""));
 const conversationFull=ok&&(pairedCapacity||directCapacity);
 const alertKinds=alerts.map(e=>alertKind(e.innerText||""));
 const alertUnconfirmed=alertKinds.includes("unknown");
 const streamNotice=alertKinds.includes("stream");
 const streamError=streamNotice&&!alertKinds.includes("error")&&!alertUnconfirmed&&!conversationFull;
 const error=alertKinds.includes("error")||streamNotice;
 // Never treat response text, user text, or composer controls as authority
 // for recovery. A visible, uniquely scoped Retry button is evidence only;
 // LoopChat does not click it or repeat the interrupted request.
 const streamAlerts=streamError?alerts.filter(e=>alertKind(e.innerText||"")==="stream"&&!deepClosest(e,'[data-response-body],[data-chatgpt-user-message],[data-chatgpt-user-prompt],[data-message-author-role="user"],[contenteditable="true"],textarea,input,form,pre,code,nav,aside')):[];
 const streamRetryReady=streamAlerts.length===1&&alerts.filter(e=>alertKind(e.innerText||"")==="stream").length===1&&all('button,[role="button"]',streamAlerts[0]).filter(e=>enabled(e)&&comparableText(e.innerText||e.getAttribute("aria-label")||"").toLowerCase()==="retry").length===1;
 const count=q=>all(q).length;
 const structure=diagnostics?{finalResponse,completionEvidence:toolbar?"toolbar":done?"feedback":finalResponse&&marker?"final-response-marker":idleVoice&&marker&&!isModern?"idle-voice-marker":"none",alertKinds,composerControls:form?all('button,[role="button"]',form).map(e=>({node:safeStructure(e),type:e.getAttribute("type")||"",enabled:enabled(e),score:classify(meta(e),true),labelPresent:!!e.getAttribute("aria-label"),titlePresent:!!e.getAttribute("title")})):[],editorDetails:editors.map(e=>({node:safeStructure(e),inForm:!!deepClosest(e,"form"),inResponse:!!deepClosest(e,"[data-chatgpt-assistant-response],[data-response-body]"),exactId:e.id==="prompt-textarea",inComposer:!!deepClosest(e,'[data-type="unified-composer"],[data-testid="composer"]'),selected:e===editor})),terminalLineMarker:isModern?marker:"",latestMarkerNodes:isModern&&modernBody?Array.from(modernBody.querySelectorAll("p,div,span,code,li")).filter(e=>!e.children.length&&/^TB_(CONTINUE|COMPLETE|BLOCKED)$/.test(normalizeDraft(e.textContent))).length:0,modernResponses:modern.length,modernBody:!!modernBody,modernToolbar:toolbar,laterSelection,selectionBoundaries:selectionBoundaries.length,lastAssistant,latestResponseKey:!!turnKey(latest),roots:discovery.roots.length,shadowRoots:discovery.shadows,frames:discovery.frames,unreadableFrames:discovery.unreadableFrames,documentElements:indices.size,standaloneMarkers:markerNodes.length,markerPath,buttonCount:all('button,[role="button"]').length,explicitRoles:explicit.length,alternateRoles:alternate.length,semanticRoles:semantic.length,userTurns:users.length,assistantTurns:assistants.length,commandMatches,articles:count("article"),turnContainers:count('[data-testid^="conversation-turn-"],[data-turn-id]'),contentEditable:count('[contenteditable="true"]'),textareas:count("textarea"),forms:count("form"),sendTestId:count('button[data-testid="send-button"]'),composerSubmit:count('#composer-submit-button'),lastRole:laterSelection?"unknown-after-assistant":(role(last)||"none"),turnKeyAvailable:!!turnKey(latest),feedbackInLast:section?all(feedback,section).length:0,sendCandidates:candidates.filter(x=>x.score>0).map(x=>({score:x.score,enabled:enabled(x.e),id:x.m.id==="composer-submit-button"?"composer-submit-button":"other",type:x.m.type==="submit"?"submit":"other"})),sendSelected:!!selected,editorTag:editor?.tagName||"none",editorValueType:typeof editor?.value,draftLength:editorText(editor).length,feedbackScoped:done,idleVoice,markerFound:!!marker,stopFound:!!stop}:{modernResponses:modern.length,lastRole:laterSelection?"unknown-after-assistant":(role(last)||"none")};
 const p={documentStamp:String(window.performance?.timeOrigin||""),documentReady:document.readyState==="complete",revision:responseRevision((modernBody||content||latest)?.innerText||""),ok,home,conversationFull,pairedCapacity,directCapacity,route,hidden:document.hidden,error,alertUnconfirmed,streamError,streamRetryReady,busy,structure,editor:!!editor,editorCount:editors.length,draft:!!editorText(editor),ownDraft:!!command&&draftMatches(editor,command),complete,commandMatches,latestUserMatches,turn:turnKey(latest),user:unlabeledUser||turnKey(users.at(-1)),unlabeledHandoffUser:!!unlabeledUser,marker,send:enabled(send),turnCount:turns.length,feedbackCount:diagnostics?all(feedback).length:0,stop:!!stop,form:!!form};
 return {p,editor,send,stop,nextPrompt:()=>complete&&marker==="TB_CONTINUE"?nextPromptBlock((modernBody||content||latest)?.innerText||""):"",followTarget:laterSelection?selectionBoundaries.filter(e=>deepOrder(e,latest,indices)>0&&!composedContains(latest,e)).sort((a,b)=>deepOrder(a,b,indices)).at(-1):(last||selectionBoundaries.at(-1)||latest),checkpoint:()=>rolloverCheckpoint(command,route,(modernBody||content||latest)?.innerText||"")};
}
// Presentation only: scroll the conversation viewport to its actual bottom.
// Do not scroll an old assistant node into view: that can move backwards while a newer reply mounts.
function conversationScroller(anchor){
 if(!anchor)return null;
 const doc=anchor.ownerDocument, view=doc?.defaultView;
 if(!doc||!view)return null;
 let outer=null;
 for(let e=composedParent(anchor);e&&e!==doc.documentElement&&e!==doc.body;e=composedParent(e)){
  if(e.ownerDocument!==doc)break;
  const css=view.getComputedStyle(e);
  if(/^(auto|scroll|overlay)$/.test(css.overflowY)&&e.clientHeight>0&&e.scrollHeight>e.clientHeight+1)outer=e;
 }
 // An inner response/code pane may scroll independently; follow the outer conversation viewport.
 if(outer)return outer;
 const root=doc.scrollingElement;
 return root&&root.clientHeight>0&&root.scrollHeight>root.clientHeight+1?root:null;
}
function followLatest(snapshot){
 try{
  const {p,followTarget}=snapshot||{};
  if(!p||!p.ok||p.draft||p.error||p.alertUnconfirmed||!followTarget)return false;
  const scroller=conversationScroller(followTarget);
  if(!scroller)return false;
  const bottom=Math.max(0,scroller.scrollHeight-scroller.clientHeight);
  // Never scroll upwards, even if a stale node is above the current viewport.
  if(bottom<=scroller.scrollTop+1)return false;
  if(typeof scroller.scrollTo==="function")scroller.scrollTo({top:bottom,behavior:"instant"});
  else scroller.scrollTop=bottom;
  return true;
 }catch(_){return false;}
}
function blurSubmittedEditor(editor){
 try{if(editor&&typeof editor.blur==="function")editor.blur();}catch(_){}
}
function initialTaskGuard(p,g){return !!(g&&p.ok&&p.documentReady===true&&p.complete===true&&p.route===g.route&&p.documentStamp===g.documentStamp&&p.user===g.user&&p.marker==="TB_COMPLETE"&&p.commandMatches===0&&p.latestUserMatches!==true&&!p.conversationFull);}
function fillAndSend(text,expected,manual,allowHidden=false,fresh=false,revision="",dynamic="",initial=null){
 const {p,editor,nextPrompt}=inspect(text);
 if(!(fresh?freshChatReady(p):p.ok)||(p.hidden&&(manual||allowHidden!==true))||p.error||p.alertUnconfirmed||p.busy||p.draft||!editor)return {ok:false,why:"Composer not ready",noMutation:true,recheck:!!((p.ok||(fresh&&p.home))&&!p.error&&!p.alertUnconfirmed&&!p.draft&&(!p.hidden||allowHidden===true))};
 if(!fresh&&!manual&&(!p.complete||p.turn!==expected||(revision&&p.revision!==revision)))return {ok:false,why:"Answer changed",noMutation:true,recheck:true};
 if(initial&&!initialTaskGuard(p,initial))return {ok:false,why:"Initial task changed"};
 if(dynamic&&(!nextPrompt||nextPrompt()!==dynamic))return {ok:false,why:"Next prompt changed",noMutation:true,recheck:true};
 editor.focus();
 if(editor.tagName==="TEXTAREA"){
  const view=editor.ownerDocument.defaultView;
  Object.getOwnPropertyDescriptor(view.HTMLTextAreaElement.prototype,"value").set.call(editor,text);
  editor.dispatchEvent(new view.Event("input",{bubbles:true}));
 }else{
  if(!editor.ownerDocument.execCommand("insertText",false,text))return {ok:false,why:"Editor insertion not supported"};
 }
 if(!draftMatches(editor,text))return {ok:false,why:"Text not confirmed; inspect composer (expected "+normalizeDraft(text).length+", observed "+editorText(editor).length+" characters)"};
 return {ok:true,why:"filled",user:p.user,turn:p.turn,commandMatches:p.commandMatches};
}
function clickFilled(text,expected,manual,allowHidden=false,fresh=false,revision="",dynamic="",initial=null){
 const {p,editor,send,nextPrompt}=inspect(initial?text:"");
 if(!(fresh?freshChatReady(p):p.ok)||(p.hidden&&(manual||allowHidden!==true))||p.error||p.alertUnconfirmed||p.busy||!editor)return {ok:false,why:"Composer no longer safe"};
 if(!fresh&&!manual&&!sameAnswerForClick(p,expected,revision))return {ok:false,why:"Answer changed; draft retained"};
 if(initial&&!initialTaskGuard(p,initial))return {ok:false,why:"Initial task changed; draft retained"};
 if(dynamic&&(!nextPrompt||nextPrompt()!==dynamic))return {ok:false,why:"Next prompt changed; draft retained"};
 if(!draftMatches(editor,text))return {ok:false,why:"Draft changed"};
 if(!send||!p.send)return {ok:false,retry:true,why:"Send button not ready; draft retained"};
 send.click();
 // A cosmetic failure must not turn a completed click into a retry.
 blurSubmittedEditor(editor);
 return {ok:true,why:"clicked",freshDocument:fresh&&p.documentReady===true?p.documentStamp||"":""};
}

/** Read-only activity lane. Never supplies completion, receipt, click or send evidence. */
function activityDelta(previous,current){
 const same=!!previous&&!!current&&previous.valid&&current.valid&&previous.key===current.key&&previous.route===current.route&&previous.documentStamp===current.documentStamp;
 return {content:!!same&&(current.content>previous.content||current.height>previous.height+1),scroll:!!same&&current.scroll>previous.scroll};
}
function installActivityWatch(snapshot){
 const p=snapshot.p, anchor=snapshot.followTarget, stop=snapshot.stop, editor=snapshot.editor;
 const root=conversationScroller(anchor);
 const old=window.__loopchatActivity;
 if(!p.ok||!p.busy||p.draft||p.error||p.alertUnconfirmed){old?.dispose?.();window.__loopchatActivity=null;return null;}
 if(old&&!old.disposed&&old.root===root&&old.anchor===anchor&&old.stop===stop&&old.editor===editor&&old.route===p.route&&old.stamp===p.documentStamp&&root?.isConnected)return old;
 old?.dispose?.();
 window.__loopchatActivity=null;
 if(!p.ok||!p.busy||!root||!anchor||!stop||!editor||!root.isConnected||!anchor.isConnected||!root.contains(anchor)||typeof MutationObserver==="undefined")return null;
 let content=0,scroll=0,lastTop=root.scrollTop,dirty=false,resize=0,anchorHeight=null;
 const scrollTarget=root===root.ownerDocument.scrollingElement?root.ownerDocument:root;
 const trackScroll=()=>{const top=root.scrollTop;if(Math.abs(top-lastTop)>1)scroll++;lastTop=top;};
 const route=p.route,stamp=p.documentStamp,key=stamp+":"+((window.__loopchatActivitySerial=(window.__loopchatActivitySerial||0)+1));
 const tail=e=>{if(!e)return false;const n=e.nodeType===3?e.parentElement:e;if(!n||!root.contains(n)||n===editor||editor.contains(n)||deepClosest(n,'form,[data-testid="composer"],[data-type="unified-composer"]'))return false;
  return n===anchor||anchor.contains(n)||!!(anchor.compareDocumentPosition(n)&4);
 };
 const records=items=>{for(const r of items){if(r.type==="characterData"&&tail(r.target)){dirty=true;break;}
  if(r.type==="childList"&&(tail(r.target)||Array.from(r.addedNodes).some(tail))){dirty=true;break;}
 }};
 let observer=null,ro=null,disposed=false;
 function dispose(){
  if(disposed)return;disposed=true;
  try{observer?.disconnect();}catch(_){}
  try{ro?.disconnect();}catch(_){}
  try{scrollTarget.removeEventListener("scroll",trackScroll);}catch(_){}
 }
 try{
  scrollTarget.addEventListener("scroll",trackScroll,{passive:true});
  observer=new MutationObserver(records);
  observer.observe(root,{childList:true,subtree:true,characterData:true});
  if(typeof ResizeObserver!=="undefined"){ro=new ResizeObserver(entries=>{resize++;for(const entry of entries){if(entry.target!==anchor)continue;const h=entry.contentRect.height;if(anchorHeight!==null&&h>anchorHeight+1)dirty=true;anchorHeight=h;}});ro.observe(root);ro.observe(anchor);}
 }catch(_){dispose();return null;}
 const invalidate=()=>{dispose();if(window.__loopchatActivity===watch)window.__loopchatActivity=null;return {valid:false};};
 const sample=follow=>{
  if(disposed)return invalidate();
  try{
  if(location.origin!=="https://chatgpt.com"||canonicalPagePath(location.pathname)!==route||String(window.performance?.timeOrigin||"")!==stamp||!root.isConnected||!anchor.isConnected||!stop.isConnected||!editor.isConnected||!root.contains(anchor))return invalidate();
  const label=(stop.getAttribute("aria-label")||"")+" "+(stop.getAttribute("title")||"");
  const busy=(stop.getAttribute("data-testid")==="stop-button"||/stop generating|stop response|stop streaming|stop answering|^stop\s*$|διακοπή|interrompi/i.test(label.trim()))&&stop.getClientRects().length>0&&getComputedStyle(stop).visibility!=="hidden";
  // A changed control, alert, or draft immediately returns to the authoritative full probe.
  if(!busy||document.querySelector('[role="alert"],[data-testid*="error" i]')||editorText(editor))return invalidate();
  records(observer.takeRecords());if(dirty){content++;dirty=false;}
  const height=root.scrollHeight,top=root.scrollTop;
  trackScroll();
  if(follow&&height-root.clientHeight>top+1){const bottom=height-root.clientHeight;if(typeof root.scrollTo==="function")root.scrollTo({top:bottom,behavior:"instant"});else root.scrollTop=bottom;}
  // Store post-follow geometry, so our own scroll cannot masquerade as new progress.
  lastTop=root.scrollTop;
  return {valid:true,key,route,documentStamp:stamp,content,scroll,height,resize,busy:true};
  }catch(_){return invalidate();}
 };
 const watch={root,anchor,stop,editor,route,stamp,sample,dispose,get disposed(){return disposed;}};
 window.__loopchatActivity=watch;return watch;
}
function sampleActivity(snapshot,follow){
 try{const w=installActivityWatch(snapshot);return w?w.sample(follow):{valid:false};}catch(_){return {valid:false};}
}
function lightActivity(follow){
 try{return window.__loopchatActivity?.sample(follow)||{valid:false};}catch(_){return {valid:false};}
}

// Cleanup only after verified replacement and with an exact sidebar route.
function cleanupRoute(s){const m=/^(?:https:\/\/chatgpt\.com)?(\/c\/[A-Za-z0-9_-]+)\/?$/.exec(String(s||""));return m?m[1]:"";}
function cleanupReady(p,oldRoute,newRoute){
 return !!(oldRoute&&newRoute&&cleanupRoute(oldRoute)===oldRoute&&cleanupRoute(newRoute)===newRoute&&oldRoute!==newRoute&&p.ok&&p.route===newRoute&&p.documentReady&&p.documentStamp&&p.complete&&!p.busy&&!p.draft&&!p.error&&!p.alertUnconfirmed&&p.latestUserMatches===true&&p.commandMatches===1&&p.user&&p.turn&&p.revision&&!String(p.turn).startsWith("mounted:")&&!String(p.user).startsWith("mounted:")&&(p.marker==="TB_COMPLETE"||(p.marker==="TB_CONTINUE"&&p.nextPrompt)));
}
function cleanupVisible(e){return !!(e&&e.isConnected&&e.getClientRects().length&&getComputedStyle(e).visibility==="visible"&&!e.disabled&&e.getAttribute("aria-disabled")!=="true");}
function cleanupLabel(e){return comparableText(e.getAttribute("aria-label")||e.innerText||e.textContent||"").toLowerCase();}
function cleanupOne(list,filter){const a=Array.from(list).filter(filter);return a.length===1?a[0]:null;}
function cleanupDelete(e){return /^(delete|διαγραφή|elimina)$/.test(cleanupLabel(e));}
function cleanupCancel(e){return /^(cancel|ακύρωση|annulla)$/.test(cleanupLabel(e));}
function cleanupVisibleAll(q){return Array.from(document.querySelectorAll(q)).filter(cleanupVisible);}
function cleanupDialogs(){return cleanupVisibleAll('[role="alertdialog"],[role="dialog"]');}
function cleanupMenus(){return cleanupVisibleAll('[role="menu"]');}
function cleanupAnchors(old){return Array.from(document.querySelectorAll('nav a[href],aside a[href]')).filter(e=>cleanupRoute(e.getAttribute("href"))===old);}
function cleanupAnchor(old){return cleanupOne(cleanupAnchors(old),cleanupVisible);}
function cleanupStart(oldRoute,newRoute,command){
 const snap=inspect(command,false),p=snap.p;p.nextPrompt=snap.nextPrompt();
 if(!cleanupReady(p,oldRoute,newRoute)||cleanupDialogs().length||cleanupMenus().length)return {status:"skip",reason:"start_guard"};
 const anchor=cleanupAnchor(oldRoute);if(!anchor)return {status:"skip",reason:"anchor_missing"};
 const title=comparableText(anchor.innerText||anchor.textContent||"");
 if(!title||title.length<3||title.length>300)return {status:"skip",reason:"title_invalid"};
 const row=[anchor,anchor.parentElement,anchor.closest('li,[data-testid="history-item"],[data-testid^="conversation-item"]')].find(r=>r&&[...(r.matches('a[href]')?[r]:[]),...r.querySelectorAll('a[href]')].filter(a=>cleanupRoute(a.getAttribute("href"))).length===1&&cleanupOne(r.querySelectorAll('button[aria-haspopup="menu"]'),cleanupVisible));
 if(!row)return {status:"skip",reason:"row_missing"};
 const button=cleanupOne(row.querySelectorAll('button[aria-haspopup="menu"]'),cleanupVisible);
 if(!button||button.getAttribute("aria-expanded")==="true")return {status:"skip",reason:"button_invalid"};
 window.__loopchatCleanup={oldRoute,newRoute,document:p.documentStamp,turn:p.turn,revision:p.revision,title,button,row,anchor,stage:"menu",started:Date.now()};
 button.click();return {status:"menu"};
}
function cleanupSameDocument(tx){
 return !!(tx&&tx.document&&cleanupRoute(location.href)===tx.newRoute&&String(window.performance?.timeOrigin||"")===tx.document);
}
function cleanupAbort(){
 const tx=window.__loopchatCleanup;window.__loopchatCleanup=null;if(!cleanupSameDocument(tx))return;
 const ds=cleanupDialogs(),d=ds.length===1?ds[0]:null;
 if(tx.stage==="dialog"&&d&&comparableText(d.innerText).includes(tx.title)){
  const cancel=cleanupOne(d.querySelectorAll('button'),e=>cleanupVisible(e)&&cleanupCancel(e));if(cancel)cancel.click();
 }else if(tx.stage==="menu"&&cleanupVisible(tx.button)&&tx.button.getAttribute("aria-expanded")==="true")tx.button.click();
}
function cleanupStep(command){
 const tx=window.__loopchatCleanup;if(!tx)return {status:"skip",reason:"transaction_missing"};
 if(!cleanupSameDocument(tx)||Date.now()-tx.started>10000){cleanupAbort();return {status:"skip",reason:"route_or_timeout"};}
 if(tx.stage==="clicked"){
  const receipt=cleanupVisibleAll('[role="status"],[role="alert"]').some(e=>!tx.before.has(comparableText(e.innerText||""))&&/^(chat deleted|conversation deleted|η συνομιλία διαγράφηκε|chat eliminata|conversazione eliminata)[.!]?$/i.test(comparableText(e.innerText||"")));
  if(receipt&&cleanupAnchors(tx.oldRoute).length===0&&!cleanupDialogs().length){window.__loopchatCleanup=null;return {status:"deleted"};}return {status:"wait"};
 }
 const snap=inspect(command,false),p=snap.p;p.nextPrompt=snap.nextPrompt();
 if(!cleanupReady(p,tx.oldRoute,tx.newRoute)||p.documentStamp!==tx.document||p.turn!==tx.turn||p.revision!==tx.revision){cleanupAbort();return {status:"skip",reason:"receipt_changed"};}
 if(tx.stage==="menu"){
  const anchor=cleanupAnchor(tx.oldRoute);if(!anchor||!tx.row.isConnected||!tx.row.contains(anchor)||!tx.row.contains(tx.button)){cleanupAbort();return {status:"skip",reason:"row_changed"};}
  const menus=cleanupMenus(),menu=document.getElementById(tx.button.getAttribute("aria-controls")||"");
  if(!menu||menus.length!==1||menus[0]!==menu||tx.button.getAttribute("aria-expanded")!=="true")return {status:"wait"};
  if(cleanupDialogs().length){cleanupAbort();return {status:"skip",reason:"unexpected_dialog"};}
  const item=cleanupOne(menu.querySelectorAll('[role="menuitem"]'),e=>cleanupVisible(e)&&cleanupDelete(e));
  if(!item){cleanupAbort();return {status:"skip",reason:"delete_item_missing"};}tx.stage="dialog";item.click();return {status:"wait"};
 }
 if(tx.stage==="dialog"){
  // A stale or replaced sidebar row cannot authorize a final destructive click.
  const anchors=cleanupAnchors(tx.oldRoute),anchor=anchors.length===1?anchors[0]:null;
  if(!anchor||anchor!==tx.anchor||!anchor.isConnected||!tx.row.isConnected||!tx.button.isConnected||!tx.row.contains(anchor)||!tx.row.contains(tx.button)||comparableText(anchor.innerText||anchor.textContent||"")!==tx.title){
   window.__loopchatCleanup=null;return {status:"skip",reason:"row_changed"};
  }
  const ds=cleanupDialogs();if(ds.length!==1)return {status:"wait"};const d=ds[0];
  if(!comparableText(d.innerText||"").includes(tx.title)){cleanupAbort();return {status:"skip",reason:"dialog_title_mismatch"};}
  const del=cleanupOne(d.querySelectorAll("button"),e=>cleanupVisible(e)&&cleanupDelete(e));
  const cancel=cleanupOne(d.querySelectorAll("button"),e=>cleanupVisible(e)&&cleanupCancel(e));
  if(!del||!cancel){cleanupAbort();return {status:"skip",reason:"dialog_controls_missing"};}
  tx.stage="clicked";tx.started=Date.now();tx.before=new Set(cleanupVisibleAll('[role="status"],[role="alert"]').map(e=>comparableText(e.innerText||"")));del.click();return {status:"clicked"};
 }
 return {status:"skip",reason:"unknown_stage"};
}
