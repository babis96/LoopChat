'use strict';
// Candidate only: reuse the document-order index during discovery when the
// root is flat. Fall back to the exact original indexing for frames/shadows.
// Never change which roots are discovered or what a probe may authorize.
// Alternative flat fast path: capture the exact element list used by discovery
// through an explicit callback, avoiding a second selector traversal.
// This is an isolated prototype, not a production replacement.
function collectIndexed(doc){
 const roots=[],seen=new Set();let frames=0,unreadableFrames=0,shadows=0,flat=null;
 function add(root){
  if(!root||seen.has(root))return;seen.add(root);roots.push(root);
  const elements=root.querySelectorAll('*');if(root===doc)flat=elements;
  for(const e of elements){
   if(e.shadowRoot){shadows++;add(e.shadowRoot);}
   if(e.tagName==="IFRAME"){frames++;try{const d=e.contentDocument;if(d)add(d);else unreadableFrames++;}catch(_){unreadableFrames++;}}
  }
 }
 add(doc);
 const discovery={roots,frames,unreadableFrames,shadows},indices=new Map();let order=0;
 if(frames===0&&shadows===0&&roots.length===1){for(const e of flat)indices.set(e,++order);}
 else{
  function indexTree(root){for(const e of root.children||[]){indices.set(e,++order);if(e.shadowRoot)indexTree(e.shadowRoot);else if(e.tagName==="IFRAME"){try{if(e.contentDocument)indexTree(e.contentDocument);}catch(_){}}else indexTree(e);}}
  indexTree(doc);
 }
 return {discovery,indices};
}
function selfTest(){
 const original=function collectRoots(doc){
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
};
 function old(doc){
  const discovery=original(doc),indices=new Map();let order=0;
  function indexTree(root){for(const e of root.children||[]){indices.set(e,++order);if(e.shadowRoot)indexTree(e.shadowRoot);else if(e.tagName==="IFRAME"){try{if(e.contentDocument)indexTree(e.contentDocument);}catch(_){}}else indexTree(e);}}
  indexTree(doc);return {discovery,indices};
 }
 let checks=0;function ck(v){if(!v)throw Error('case '+checks);checks++;}
 const el=(tagName='DIV',children=[])=>({tagName,children});
 const root=children=>({children,calls:0,querySelectorAll(q){if(q!=='*')throw Error('selector');this.calls++;const out=[];function visit(n){for(const c of n.children||[]){out.push(c);visit(c);}}visit(this);return out;}});
 function parity(doc){
  const a=old(doc),b=collectIndexed(doc);
  ck(a.discovery.roots.length===b.discovery.roots.length&&a.discovery.roots.every((x,i)=>x===b.discovery.roots[i]));
  for(const k of ['frames','shadows','unreadableFrames'])ck(a.discovery[k]===b.discovery[k]);
  ck(a.indices.size===b.indices.size&&[...a.indices].every(([e,i])=>b.indices.get(e)===i));
 }
 const flat=root([el('HTML',[el('HEAD'),el('BODY',[el('ARTICLE',[el('P')]),el('ARTICLE')])])]);parity(flat);ck(flat.calls===2);
 const shadow=el('DIV',[el('SPAN')]);shadow.shadowRoot=root([el('ARTICLE')]);parity(root([shadow,el('P')]));
 const frame=el('IFRAME');frame.contentDocument=root([el('HTML',[el('BODY',[el('ARTICLE')])])]);parity(root([frame,el()]));
 const denied=el('IFRAME');Object.defineProperty(denied,'contentDocument',{get(){throw Error('denied');}});parity(root([denied,el()]));
 const absent=el('IFRAME');absent.contentDocument=null;parity(root([absent]));
 const combined=el('DIV',[frame]);combined.shadowRoot=root([denied,el()]);parity(root([combined,absent]));
 for(const n of [0,1,100,500,1000]){const d=root(Array.from({length:n},()=>el('ARTICLE',[el('P')])));parity(d);ck(d.calls===2);}
 return {total:checks};
}
module.exports={collectIndexed,selfTest};
if(require.main===module)console.log('PASS: '+JSON.stringify(selfTest()));
