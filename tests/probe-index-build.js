'use strict';
// Exact-source transformation for read-only offline QA, never installed as production.
const ORIGINAL_BLOB='e77e7406fe5965a59a14dc37440dc60375580b39';
const discoveryAnchor=" const discovery=collectRoots(document);";
const indexAnchor=" const indices=new Map();let order=0;\n function indexTree(root){for(const e of root.children||[]){indices.set(e,++order);if(e.shadowRoot)indexTree(e.shadowRoot);else if(e.tagName===\"IFRAME\"){try{if(e.contentDocument)indexTree(e.contentDocument);}catch(_){}}else indexTree(e);}}\n indexTree(document);";
const helper="function collectIndexed(doc){\n const roots=[],seen=new Set();let frames=0,unreadableFrames=0,shadows=0,flat=null;\n function add(root){\n  if(!root||seen.has(root))return;seen.add(root);roots.push(root);\n  const elements=root.querySelectorAll('*');if(root===doc)flat=elements;\n  for(const e of elements){\n   if(e.shadowRoot){shadows++;add(e.shadowRoot);}\n   if(e.tagName===\"IFRAME\"){frames++;try{const d=e.contentDocument;if(d)add(d);else unreadableFrames++;}catch(_){unreadableFrames++;}}\n  }\n }\n add(doc);\n const discovery={roots,frames,unreadableFrames,shadows},indices=new Map();let order=0;\n if(frames===0&&shadows===0&&roots.length===1){for(const e of flat)indices.set(e,++order);}\n else{\n  function indexTree(root){for(const e of root.children||[]){indices.set(e,++order);if(e.shadowRoot)indexTree(e.shadowRoot);else if(e.tagName===\"IFRAME\"){try{if(e.contentDocument)indexTree(e.contentDocument);}catch(_){}}else indexTree(e);}}\n  indexTree(doc);\n }\n return {discovery,indices};\n}";
function buildCandidate(source,blob){
 if(blob!==ORIGINAL_BLOB)throw Error('unexpected source blob');
 for(const a of [discoveryAnchor,indexAnchor])if(source.split(a).length!==2)throw Error('source anchor mismatch');
 if(source.includes('function collectIndexed('))throw Error('already transformed');
 const patched=source.replace(discoveryAnchor,' const {discovery,indices}=collectIndexed(document);').replace(indexAnchor,'');
 return helper+'\n'+patched;
}
function selfTest(source,blob){
 let n=0;function ck(b){if(!b)throw Error('case '+n);n++;}
 const candidate=buildCandidate(source,blob);
 ck(candidate.includes(helper));ck(candidate.includes('const {discovery,indices}=collectIndexed(document);'));ck(!candidate.includes(indexAnchor));
 ck(candidate.endsWith(source.replace(discoveryAnchor,' const {discovery,indices}=collectIndexed(document);').replace(indexAnchor,'')));
 new Function(candidate);ck(true);
 for(const fn of [()=>buildCandidate(source,'wrong'),()=>buildCandidate(source.replace(discoveryAnchor,''),blob),()=>buildCandidate(source+indexAnchor,blob),()=>buildCandidate(candidate,blob)]){let rejected=false;try{fn();}catch(e){rejected=true;}ck(rejected);}
 return {total:n};
}
module.exports={buildCandidate,selfTest,ORIGINAL_BLOB};
if(require.main===module){
 const fs=require('fs'),crypto=require('crypto'),source=fs.readFileSync('app/src/main/assets/probe.js','utf8'),bytes=Buffer.from(source,'utf8');
 const blob=crypto.createHash('sha1').update('blob '+bytes.length+'\0').update(bytes).digest('hex');
 if(process.argv[2]==='--self-test')console.log('PASS: '+JSON.stringify(selfTest(source,blob)));
 else if(process.argv.length===3)fs.writeFileSync(process.argv[2],buildCandidate(source,blob),{flag:'wx'});
 else throw Error('usage: probe-index-build.js --self-test | NEW_QA_ASSET');
}
