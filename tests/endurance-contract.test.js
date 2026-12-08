'use strict';
const fs=require('fs');
const {fixtureLedger}=require('../app/src/androidTest/assets/endurance-ledger.js');
const {verify}=require('./endurance-evidence.js');
const java=fs.readFileSync(require('path').join(__dirname,'../app/src/androidTest/java/gr/loopchat/app/EnduranceCollector.java'),'utf8');
const match=java.match(/LEDGER_QUERY="([^"]+)";/);
if(!match)throw Error('missing collector query');
const query=match[1], ledger=fixtureLedger();
const id=n=>"12345678-1234-1234-1234-"+String(n).padStart(12,"0");
const route="/c/qa-endurance-"+id(6);
let checks=0;function ck(b){if(!b)throw Error("contract case "+(checks+1));checks++;}
function read(){return JSON.parse(new Function("window","location","return "+query)({qaEnduranceLedger:ledger.ledger,qaSends:ledger.sendCount,qaEnduranceErrors:ledger.errors},{pathname:route}));}
let rows=[];
for(let i=0;i<=961;i++){
 if(i>=1&&i<=100)ck(ledger.click(ledger.prompt(i)));
 let data=read(),done=i===961;ck(data.route===route&&data.clicks.length===data.sendCount&&data.errors===0);
 let count=data.sendCount,conf=i===1?0:count;
 rows.push({schema:1,scope:"offline-fixture",mode:"foreground",seq:i,event:i===0?"start":done?"finish":"sample",run:id(1),session:id(2),process:id(3),view:id(4),lease:id(5),route,elapsed:1000+30000*i,reads:Math.min(i,960),attempts:count,confirmed:conf,clicks:count,_observedClicks:data.clicks,manualRecoveries:0,wrongRoutes:0,duplicateClicks:0,failures:0,journalSession:id(2),journalRoute:route,journalAttempts:count,journalConfirmed:conf,interactive:true,foreground:true,leaseHeld:!done,active:!done,journalActive:!done,terminal:done?"COMPLETED":""});
}
const result=verify(rows,"foreground");ck(result.confirmed===100&&result.samples===962&&result.elapsedMs===28800000);
for(const mutate of [x=>x[3]._observedClicks[0]=id(9),x=>x[100]._observedClicks.pop(),x=>x[100].clicks=99,x=>x[961].journalActive=true,x=>x[960].elapsed-=1]){let copy=JSON.parse(JSON.stringify(rows));mutate(copy);let rejected=false;try{verify(copy,"foreground")}catch(e){rejected=true;}ck(rejected);}
console.log("PASS: "+checks+" synthetic collector/ledger/verifier compatibility assertions");
