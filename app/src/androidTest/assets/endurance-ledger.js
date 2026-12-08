'use strict';
// Only for the offline Android endurance fixture. No remote request.
function fixtureLedger() {
  const ledger=[], seen=new Set();let errors=0,sendCount=0;
  function taskId(n){if(!Number.isSafeInteger(n)||n<1||n>999999999999)throw Error("task limit");return "e0d00000-0000-4000-8000-"+String(n).padStart(12,"0");}
  function prompt(n){return "Verify offline endurance task "+taskId(n)+".";}
  function click(text){
    sendCount++;
    const match=typeof text==="string"&&/^Verify offline endurance task (e0d00000-0000-4000-8000-[0-9]{12})\.$/.exec(text);
    const id=match?match[1]:"invalid";
    ledger.push(id);
    const valid=!!match&&text===prompt(sendCount)&&!seen.has(id);
    if(!valid)errors++;
    seen.add(id);
    return valid;
  }
  return {click,prompt,ledger,get errors(){return errors;},get sendCount(){return sendCount;}};
}
function selfTest(){
 const f=fixtureLedger();let n=0;const ck=x=>{if(!x)throw Error("fixture case "+(n+1));n++;};
 for(let i=1;i<=100;i++){ck(f.click(f.prompt(i)));ck(f.ledger[i-1].endsWith(String(i).padStart(12,"0")));ck(f.sendCount===i&&f.errors===0);}
 ck(!f.click(f.prompt(100)));ck(f.errors===1&&f.ledger[100]===f.ledger[99]);
 ck(!f.click(f.prompt(104)));ck(f.errors===2);
 ck(!f.click("foreign"));ck(f.errors===3&&f.ledger[102]==="invalid");
 ck(!f.click(null));ck(f.errors===4);
 ck(f.click(f.prompt(105)));ck(f.errors===4&&f.ledger.length===105);
 return n;
}
if(typeof module!=='undefined'){module.exports={fixtureLedger,selfTest};if(require.main===module)console.log('PASS: '+selfTest()+' offline click ledger assertions');}
