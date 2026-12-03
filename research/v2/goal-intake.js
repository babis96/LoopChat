'use strict';
// Offline V1.1 prototype; user-mediated proposal, not automatic chat extraction.
function createIntake(planContract){
 const check=(v,m)=>{if(!v)throw Error(m)};
 const validText=(x,n)=>typeof x==="string"&&x.trim().length>0&&x.length<=n;
 const id=x=>typeof x==="string"&&/^[A-Za-z0-9_-]{1,48}$/.test(x);
 const exact=(x,fields)=>x&&typeof x==="object"&&!Array.isArray(x)&&Object.keys(x).sort().join(",")===fields.slice().sort().join(",");
 function draft(input){
  check(input&&id(input.id)&&validText(input.goal,4000)&&typeof input.constraints==="string"&&input.constraints.length<=2000,"invalid goal");
  return {version:1,id:input.id,revision:0,goal:input.goal.trim(),constraints:input.constraints,maxCost:0};
 }
 function prompt(d){
  return "LoopChat: σχεδιασμός έργου. Με βάση τον στόχο, πρότεινε μετρήσιμα κριτήρια αποδοχής και γράφημα εργασιών με εξαρτήσεις. Μηδενικό πρόσθετο κόστος. Μην εκτελέσεις εξωτερικές πράξεις πριν την έγκριση του σχεδίου. Μην επινοήσεις πρόσβαση σε εργαλεία. Δώσε ένα JSON με version, mission, revision, title, criteria (id,text), tasks (id,title,criterion,deps,strategy,maxAttempts,approvalRequired). IDs κριτηρίων C1,C2,... . Όλα τα κριτήρια να καλύπτονται από εργασίες. Μέχρι 20 κριτήρια, 40 εργασίες. Το σχέδιο δεν αποτελεί εξωτερική άδεια. Δεδομένα χρήστη:\n"+JSON.stringify(d,null,2);
 }
 function preview(d,raw){
  check(typeof raw==="string"&&raw.length<=48000,"proposal size");
  const x=JSON.parse(raw);
  check(exact(x,["version","mission","revision","title","criteria","tasks"])&&x.version===1&&x.mission===d.id&&x.revision===d.revision&&validText(x.title,100),"foreign or malformed proposal");
  check(Array.isArray(x.criteria)&&x.criteria.length>=1&&x.criteria.length<=20,"criteria count");
  const seen=new Set(),criteria=x.criteria.map((c,i)=>{
   check(exact(c,["id","text"])&&c.id==="C"+(i+1)&&validText(c.text,1000)&&!seen.has(c.text.trim()),"invalid criterion");
   seen.add(c.text.trim());return {id:c.id,text:c.text.trim()};
  });
  const m={id:d.id,revision:d.revision,goal:d.goal,criteria};
  const planRaw=JSON.stringify({version:1,mission:d.id,revision:d.revision,tasks:x.tasks});
  const plan=planContract.validate(m,planRaw);
  return {title:x.title.trim(),goal:d.goal,constraints:d.constraints,maxCost:0,criteria,plan,trust:"UNAPPROVED_PROPOSAL"};
 }
 function approve(d,raw,decision){
  check(decision&&decision.accepted===true&&decision.raw===raw&&decision.mission===d.id&&decision.revision===d.revision&&decision.goal===d.goal&&decision.constraints===d.constraints,"exact user approval required");
  const p=preview(d,raw),x=JSON.parse(raw),m={id:d.id,revision:d.revision,goal:d.goal,criteria:p.criteria};
  const planRaw=JSON.stringify({version:1,mission:d.id,revision:d.revision,tasks:x.tasks});
  const plan=planContract.materialize(m,planRaw,{accepted:true,mission:d.id,revision:d.revision,raw:planRaw,maxAttempts:decision.maxAttempts,forceApproval:decision.forceApproval||[]});
  return {title:p.title,constraints:d.constraints,criteria:p.criteria,plan};
 }
 return {draft,prompt,preview,approve};
}
module.exports=createIntake(require('./plan-contract.js'));
