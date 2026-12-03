'use strict';
function tests(c){
 const m=()=>c.init("M",[{id:"A",deps:[]},{id:"B",deps:["A"]},{id:"C",deps:["B"]},{id:"D",deps:[]}]);
 const event=(s,type,task,extra={},actor="user")=>c.apply(s,{mission:s.mission,revision:s.revision,type,task,...extra},actor);
 const record=(s,task,attempt=1,extra={})=>event(s,"RECORD",task,{attempt,reportId:task+"r"+attempt,claim:"Reported task result",evidence:[{id:"E",kind:"USER_REFERENCE",reference:"CI run 42"}],...extra});
 const review=(s,task,decision="USER_ACCEPTED")=>event(s,"REVIEW",task,{reportId:s.tasks.find(t=>t.id===task).report.id,decision,note:"Reviewed the actual artifact"});
 const eq=(x,y)=>{if(x!==y)throw Error(JSON.stringify({x,y}))}; const reject=f=>{let b=false;try{f()}catch{b=true}if(!b)throw Error("expected rejection")};
 let n=0;const t=f=>{f();n++};
 t(()=>eq(c.summary(m()).userAccepted,0));
 t(()=>eq(c.summary(record(m(),"A")).userAccepted,0));
 t(()=>eq(c.summary(review(record(m(),"A"),"A")).userAccepted,1));
 t(()=>reject(()=>record(m(),"B")));
 t(()=>reject(()=>event(m(),"REVIEW","A",{reportId:"x",decision:"USER_ACCEPTED",note:"x"})));
 t(()=>reject(()=>event(record(m(),"A"),"REVIEW","A",{reportId:"Ar1",decision:"USER_ACCEPTED",note:"x"},"model")));
 t(()=>reject(()=>review(record(m(),"A"),"A","VERIFIED")));
 t(()=>reject(()=>event(record(m(),"A"),"REVIEW","A",{reportId:"old",decision:"USER_ACCEPTED",note:"x"})));
 t(()=>reject(()=>record(m(),"A",2)));
 t(()=>reject(()=>record(m(),"A",1,{evidence:[{id:"X",kind:"LOCAL_HASH_IDENTITY",reference:"file",sha256:"bad",bytes:1}]})));
 t(()=>eq(c.summary(record(m(),"A",1,{evidence:[{id:"X",kind:"LOCAL_HASH_IDENTITY",reference:"file",sha256:"a".repeat(64),bytes:1}]})).independentlyVerified,0));
 t(()=>reject(()=>record(m(),"A",1,{evidence:[{id:"X",kind:"VERIFIED",reference:"file"}]})));
 t(()=>{const s=record(m(),"A");reject(()=>c.apply(s,{mission:"M",revision:0,type:"REVIEW",task:"A",reportId:"Ar1",decision:"USER_ACCEPTED",note:"x"},"user"))});
 t(()=>{const s=record(m(),"A");reject(()=>event(s,"REVIEW","A",{mission:"OTHER",reportId:"Ar1",decision:"USER_ACCEPTED",note:"x"}))});
 const all=()=>{let s=m();for(const k of ["A","B","C","D"])s=review(record(s,k),k);return s};
 t(()=>eq(c.summary(all()).userAccepted,4));
 t(()=>{const s=record(all(),"A",2);eq(c.summary(s).userAccepted,1);eq(c.summary(s).invalidated,2);reject(()=>review(s,"B"))});
 t(()=>{const s=all();const out=event(s,"INVALIDATE","A",{reportId:"Ar1",note:"Changed source artifact"});eq(c.summary(out).userAccepted,1);eq(c.summary(out).invalidated,3);eq(c.summary(s).userAccepted,4)});
 t(()=>{const s=review(all(),"A","USER_REJECTED");eq(c.summary(s).userAccepted,1);reject(()=>record(s,"C",2))});
 t(()=>{let s=record(all(),"A",2);s=review(s,"A");s=review(record(s,"B",2),"B");s=review(record(s,"C",2),"C");eq(c.summary(s).userAccepted,4)});
 t(()=>reject(()=>c.init("M",[{id:"A",deps:["B"]},{id:"B",deps:["A"]}])));
 let graphs=0;for(let mask=0;mask<64;mask++){const tasks=Array.from({length:7},(_,i)=>({id:"T"+i,deps:Array.from({length:i},(_,j)=>j).filter(j=>(mask&(1<<j))!==0).map(j=>"T"+j)}));let s=c.init("M",tasks);for(const x of tasks)s=review(record(s,x.id),x.id);const closure=new Set(["T0"]);for(const x of tasks)if(x.deps.some(d=>closure.has(d)))closure.add(x.id);s=event(s,"INVALIDATE","T0",{reportId:"T0r1",note:"Upstream source changed"});eq(c.summary(s).invalidated,closure.size);eq(c.summary(s).userAccepted,7-closure.size);graphs++}
 return {unitCases:n,generatedGraphs:graphs,failed:0};
}
console.log(tests(require('./evidence-contract.js')));
