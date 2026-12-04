const fs=require('node:fs'), cp=require('node:child_process'), path=require('node:path'), os=require('node:os');
// Pass the previous probe JS file and set CHROME_BIN if Chromium is not on PATH.
if(!process.argv[2])throw new Error('Usage: node tests/probe-perf-browser.test.js <previous-probe.js>');
const old=fs.readFileSync(process.argv[2],'utf8'), fresh=fs.readFileSync('app/src/main/assets/probe.js','utf8');
const packageProbe=s=>'(function(){'+s+'\nreturn inspect;})()';
const html=`<!doctype html><meta charset="utf-8"><form><textarea id="prompt-textarea"></textarea><button data-testid="stop-button">Stop</button></form><main></main><pre id="out"></pre><script>
const old=${packageProbe(old)}, fresh=${packageProbe(fresh)};
const out=document.getElementById('out'), main=document.querySelector('main');
function compare(cmd,diagnostics=false){
  const one=old(cmd,diagnostics), two=fresh(cmd,diagnostics);
  for(const key of ['p','followTarget','editor','send','stop']){
    const ok=key==='p'?JSON.stringify(one.p)===JSON.stringify(two.p):one[key]===two[key];
    if(!ok)throw new Error('Divergence '+key+' '+JSON.stringify([one.p,two.p]));
  }
  return two.p;
}
function make(n){
 const f=document.createDocumentFragment();
 for(let i=0;i<n;i++){
   const u=document.createElement('article');
   u.dataset.messageAuthorRole='user';u.dataset.messageId='u'+i;
   u.innerHTML=i%5===0?'<h5>You said</h5><span>continue</span>':i%5===1?'<span class=user-message>continue</span><button>Copy</button>':i%5===2?'another prompt':'continue';
   const a=document.createElement('article');a.dataset.messageAuthorRole='assistant';a.dataset.messageId='a'+i;
   a.innerHTML='<div class=markdown><p>Response '+i+'</p><p>TB_CONTINUE</p></div><button data-testid=good-response-turn-action-button>Like</button>';f.append(u,a);
 }
 main.replaceChildren(f);
}
function med(a){return a.sort((a,b)=>a-b)[Math.floor(a.length/2)]}
function timed(fn,diagnostics=false){const t=performance.now();fn('continue',diagnostics);return performance.now()-t}
function decisionEvidence(p){
 const {structure,feedbackCount,...rest}=p;
 return {...rest,structure:{modernResponses:structure.modernResponses,lastRole:structure.lastRole}};
}
function guardParity(){
 for(const command of ['','continue']){
  if(JSON.stringify(decisionEvidence(fresh(command,true).p))!==JSON.stringify(decisionEvidence(fresh(command,false).p)))throw new Error('Reduced probe changed decision evidence');
 }
}
try{
 const results=[];
 for(const n of [100,500,1000]){
   make(n);
   const p=compare('continue');
   if(p.commandMatches!==n*0.8||p.turnCount!==n*2||!p.latestUserMatches||!p.busy)throw new Error('Unexpected counts');
   compare('  ');compare('continue',true);guardParity();
   for(let j=0;j<4;j++){timed(old);timed(fresh);}
   const a=[],b=[];
   for(let j=0;j<17;j++){if(j%2){b.push(timed(fresh));a.push(timed(old));}else{a.push(timed(old));b.push(timed(fresh));}}
   const diagnostic=[];for(let j=0;j<7;j++)diagnostic.push(timed(fresh,true));
   results.push({turns:n,oldMs:med(a),newMs:med(b),diagnosticMs:med(diagnostic)});
 }
 make(10);
 const selection=document.createElement('p');selection.dataset.chatgptSelectionMessageId='later';selection.textContent='later selection';main.append(selection);
 if(compare('continue').structure.lastRole!=='unknown-after-assistant')throw new Error('Later selection boundary lost');
 selection.remove();
 const host=document.createElement('div');main.append(host);
 host.attachShadow({mode:'open'}).innerHTML='<article data-message-author-role="user" data-message-id="u-shadow"><span class=user-message>continue</span></article>';
 if(compare('continue').structure.lastRole!=='user')throw new Error('Shadow order lost');
 const frame=document.createElement('iframe');main.append(frame);
 frame.contentDocument.body.innerHTML='<article data-message-author-role="assistant" data-message-id="a-frame">later response</article>';
 if(compare('continue').structure.lastRole!=='assistant')throw new Error('Frame order lost');
 compare('continue',true);guardParity();
 out.textContent='RESULT '+JSON.stringify(results);
}catch(e){out.textContent='FAILED '+e.message;}
</script>`;
const tmp=fs.mkdtempSync(path.join(os.tmpdir(),'loopchat-probe-'));
try{
 const fixture=path.join(tmp,'probe.html');
 fs.writeFileSync(fixture,html);
 const flags=['--headless','--disable-gpu','--disable-background-networking','--dump-dom'];
 if(process.env.CHROME_NO_SANDBOX==='1')flags.push('--no-sandbox');
 const r=cp.spawnSync(process.env.CHROME_BIN||'chromium',[...flags,'file://'+fixture],{encoding:'utf8',timeout:60000,maxBuffer:16000000});
 const result=r.stdout?.match(/<pre id="out">(.*?)<\/pre>/s)?.[1];
 if(r.error||r.status!==0||!result?.startsWith('RESULT '))throw new Error(result||r.stderr||r.error||'Chromium did not return a result');
 console.log(result);
}finally{fs.rmSync(tmp,{recursive:true,force:true});}
