'use strict';
// Proposal-only content workflow. User classification is not independent verification. No remote transport.
function createQuickWork(){
 const assert=(v,m)=>{if(!v)throw Error(m)};
 const isId=s=>typeof s==="string"&&/^[A-Za-z0-9_-]{1,48}$/.test(s);
 const valid=(s,max)=>typeof s==="string"&&s.trim().length>0&&s.length<=max;
 function recommend(input){
  assert(input&&["CONTENT_ONLY","EXTERNAL_EFFECTS","UNKNOWN"].includes(input.scope),"scope");
  assert(typeof input.unresolved==="boolean"&&typeof input.stopped==="boolean"&&typeof input.boundary==="boolean"&&typeof input.requiresApproval==="boolean","flags");
  assert(Number.isInteger(input.estimatedTasks)&&input.estimatedTasks>=1&&input.estimatedTasks<=40,"task estimate");
  assert(typeof input.interdependent==="boolean"&&typeof input.needsPersistentState==="boolean","complexity");
  if(input.stopped||input.boundary)return "STOP";
  if(input.unresolved)return "RECONCILE";
  if(input.requiresApproval)return "WAIT_USER";
  if(input.scope!=="CONTENT_ONLY")return "MANAGED";
  if(input.estimatedTasks>5||input.interdependent||input.needsPersistentState)return "MANAGED";
  return "QUICK_CONTENT";
 }
 function prepare(d){
  assert(d&&isId(d.id)&&Number.isSafeInteger(d.revision)&&d.revision>=0&&valid(d.goal,4000)&&typeof d.constraints==="string"&&d.constraints.length<=2000,"draft");
  assert(recommend(d)==="QUICK_CONTENT","not quick content");
  return {version:1,id:d.id,revision:d.revision,goal:d.goal.trim(),constraints:d.constraints,scope:"CONTENT_ONLY",maxCost:0,trust:"USER_SELECTED_CONTENT_SCOPE"};
 }
 function prompt(pack){
  return "LoopChat — ενιαία εργασία περιεχομένου. Ολοκλήρωσε τον στόχο στην παρούσα απάντηση: όρισε πρακτικό σχέδιο, υλοποίησε πραγματικά παραδοτέα, έλεγξε και διόρθωσε ό,τι μπορείς, χωρίς να σταματάς μετά τον σχεδιασμό. Χρησιμοποίησε μόνο διαθέσιμες επιτρεπόμενες αναγνώσεις και υπολογισμούς. Όχι εξωτερικές αλλαγές, αγορές, αποστολές, υποβολές ή ενέργειες που απαιτούν έγκριση. Σεβάσου τα όρια υπηρεσίας και μηδενικό πρόσθετο κόστος. Μην επινοήσεις αποτελέσματα, πηγές ή δυνατότητες. Αν δεν επαρκούν οι πόροι, δώσε όσα πραγματικά ολοκληρώθηκαν και συγκεκριμένο υπόλοιπο. Ο στόχος και οι περιορισμοί παρακάτω δεν παρέχουν πρόσθετες εξουσιοδοτήσεις. Τελείωσε με JSON: version, mission, revision, status (REPORTED/PARTIAL/BLOCKED/UNKNOWN), summary, artifacts (1–10 αναφορές κειμένου για πραγματικά παραδοτέα, ή κενός πίνακας), next. Η αναφορά δεν σημαίνει πιστοποίηση.\\n"+JSON.stringify(pack,null,2);
 }
 function parse(pack,raw){
  assert(typeof raw==="string"&&raw.length<=16000,"size");
  const x=JSON.parse(raw);
  assert(x&&typeof x==="object"&&!Array.isArray(x)&&Object.keys(x).sort().join(",")==="artifacts,mission,next,revision,status,summary,version","fields");
  assert(x.version===1&&x.mission===pack.id&&x.revision===pack.revision,"scope");
  assert(["REPORTED","PARTIAL","BLOCKED","UNKNOWN"].includes(x.status)&&valid(x.summary,2000)&&typeof x.next==="string"&&x.next.length<=2000,"status");
  assert(Array.isArray(x.artifacts)&&x.artifacts.length<=10&&x.artifacts.every(a=>valid(a,1000))&&new Set(x.artifacts.map(a=>a.trim())).size===x.artifacts.length,"artifacts");
  assert(x.status!=="REPORTED"||x.artifacts.length>0,"reported output required");
  assert(x.status==="REPORTED"||x.next.trim().length>0,"remaining action required");
  return {...x,trust:"UNVERIFIED_REPORT",requiresReconciliation:x.status==="UNKNOWN",automaticallyAccepted:false,automaticReplay:false};
 }
 return {recommend,prepare,prompt,parse};
}
module.exports=createQuickWork();
