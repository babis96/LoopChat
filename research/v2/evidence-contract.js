'use strict';
// Offline V0.9 research model: references and hashes never prove semantic correctness; actor labels are not authentication.
function createEvidenceModel(){
  const req=(x,m)=>{if(!x)throw Error(m)};
  const id=x=>typeof x==="string"&&/^[A-Za-z0-9_-]{1,48}$/.test(x);
  const str=(x,n)=>typeof x==="string"&&x.trim().length>0&&x.length<=n;
  const copy=x=>JSON.parse(JSON.stringify(x));
  const digest=x=>typeof x==="string"&&/^[0-9a-f]{64}$/.test(x);
  function init(mission,tasks){
    req(id(mission)&&Array.isArray(tasks)&&tasks.length>=1&&tasks.length<=40,"mission or task count");
    const a=tasks.map(t=>{req(t&&id(t.id)&&Array.isArray(t.deps)&&t.deps.every(id)&&new Set(t.deps).size===t.deps.length,"task");return {id:t.id,deps:[...t.deps],attempt:0,report:null,review:null,invalidated:false}});
    req(new Set(a.map(t=>t.id)).size===a.length,"duplicate task");
    const by=new Map(a.map(t=>[t.id,t])),vis=new Set(),done=new Set();
    function visit(k){req(by.has(k),"missing dep");req(!vis.has(k),"cycle");if(done.has(k))return;vis.add(k);for(const d of by.get(k).deps)visit(d);vis.delete(k);done.add(k)}
    a.forEach(t=>visit(t.id));return {mission,revision:0,tasks:a};
  }
  function task(s,k){const t=s.tasks.find(t=>t.id===k);req(t,"unknown task");return t}
  function accepted(t){return !!(t.review&&t.review.decision==="USER_ACCEPTED"&&t.report&&t.review.reportId===t.report.id&&!t.invalidated)}
  function invalidateDependents(s,k){let affected=new Set([k]);let change=true;while(change){change=false;for(const t of s.tasks)if(!affected.has(t.id)&&t.deps.some(d=>affected.has(d))){affected.add(t.id);change=true}}
    for(const t of s.tasks)if(affected.has(t.id)){t.review=null;t.invalidated=!!t.report;}return [...affected];
  }
  function apply(s,e,actor){
    req(e&&e.mission===s.mission&&e.revision===s.revision,"foreign or stale event");
    req(actor==="user","explicit user action required");
    const out=copy(s),t=task(out,e.task);
    if(e.type==="RECORD"){
      req(Number.isSafeInteger(e.attempt)&&e.attempt===t.attempt+1&&id(e.reportId)&&str(e.claim,1000)&&Array.isArray(e.evidence)&&e.evidence.length>=1&&e.evidence.length<=10,"report scope");
      req(t.deps.every(k=>accepted(task(out,k))),"dependency requires review");
      req(!out.tasks.some(x=>x.report&&x.report.id===e.reportId),"duplicate report id");
      const refs=e.evidence.map(x=>{
        req(x&&id(x.id)&&str(x.reference,1000)&&["MODEL_REPORT","USER_REFERENCE","LOCAL_HASH_IDENTITY"].includes(x.kind),"evidence record");
        if(x.kind==="LOCAL_HASH_IDENTITY")req(digest(x.sha256)&&Number.isSafeInteger(x.bytes)&&x.bytes>=0,"digest metadata");
        else req(x.sha256===undefined&&x.bytes===undefined,"unexpected digest");
        return {id:x.id,reference:x.reference,kind:x.kind,sha256:x.sha256??null,bytes:x.bytes??null,trust:x.kind==="LOCAL_HASH_IDENTITY"?"IDENTITY_METADATA_ONLY":"UNVERIFIED_REFERENCE"};
      });
      req(new Set(refs.map(x=>x.id)).size===refs.length,"duplicate evidence");
      invalidateDependents(out,t.id);t.attempt=e.attempt;t.report={id:e.reportId,claim:e.claim,evidence:refs};t.invalidated=false;
    }else if(e.type==="REVIEW"){
      req(t.report&&!t.invalidated&&e.reportId===t.report.id&&str(e.note,1000)&&["USER_ACCEPTED","USER_REJECTED"].includes(e.decision),"unbound review");
      req(t.deps.every(k=>accepted(task(out,k))),"dependency requires review");
      if(e.decision==="USER_REJECTED")invalidateDependents(out,t.id);
      t.review={reportId:e.reportId,decision:e.decision,note:e.note};
    }else if(e.type==="INVALIDATE"){
      req(t.report&&e.reportId===t.report.id&&str(e.note,1000),"unbound invalidation");
      invalidateDependents(out,t.id);
    }else throw Error("unknown event");
    out.revision++;return out;
  }
  function summary(s){return {total:s.tasks.length,userAccepted:s.tasks.filter(accepted).length,invalidated:s.tasks.filter(t=>t.invalidated).length,independentlyVerified:0}}
  return {init,apply,summary};
}
module.exports=createEvidenceModel();
