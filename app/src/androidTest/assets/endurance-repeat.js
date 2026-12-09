function repeatedFixture(limit=4,ledger=fixtureLedger()){
 if(!Number.isSafeInteger(limit)||limit<2||limit>291)throw Error('fixture limit');
 let stage='held',errors=0;
 function invalid(){errors++;return false;}
 function release(){if(stage!=='held'||errors||ledger.errors)return invalid();stage='ready';return true;}
 function click(payload){
  const valid=ledger.click(payload);
  if(!valid||stage!=='ready'||errors||ledger.sendCount>limit)return invalid();
  stage='working';return true;
 }
 function settle(){
  if(stage!=='working'||errors||ledger.errors)return invalid();
  stage=ledger.sendCount===limit?'complete':'held';return true;
 }
 function prompt(){if(stage!=='held'&&stage!=='ready')throw Error('prompt unavailable');return ledger.prompt(ledger.sendCount+1);}
 return {release,click,settle,prompt,get stage(){return stage;},get errors(){return errors+ledger.errors;},get sends(){return ledger.sendCount;},get observed(){return ledger.ledger.slice();}};
}
