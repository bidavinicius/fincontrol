// Dependency-free logic tests with a minimal DOM substitute, not browser automation.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const root = path.join(__dirname, '../src/main/resources/static');

function environment(missing = []) {
  const nodes = new Map();
  const node = selector => {
    if (missing.includes(selector)) return null;
    if (!nodes.has(selector)) nodes.set(selector, {
      hidden: false, textContent: 'private fixture', innerHTML: 'private fixture',
      addEventListener() {}, close() {}, replaceChildren() { this.innerHTML = ''; },
      classList: { add() {}, remove() {} }
    });
    return nodes.get(selector);
  };
  const state = { request: 0, ready: true, accounts: [{}], categories: [{}], 'category-rules': [{}], transactions: [{}], investments: [{}], pluggy: {}, account: 'private', search: 'private', type: 'EXPENSE' };
  const context = vm.createContext({
    console, AbortSignal, URLSearchParams, state, $: node, syncPollTimer: 1, toastTimer: 2,
    editing: {}, deleting: {}, clearTimeout() {}, sessionStorage: { getItem() { return null; }, setItem() {}, removeItem() {} },
    document: {querySelector:node, querySelectorAll:()=>[], body:{classList:{add(){},remove(){}}}},
    window:{addEventListener(){}}, setView(){}, refresh:async()=>{}
  });
  vm.runInContext(fs.readFileSync(path.join(root,'auth.js'),'utf8'),context);
  return {context, node, state, run:code=>vm.runInContext(code,context)};
}

test('logout removes financial arrays, forms and rendered content',()=>{
  const env=environment();
  env.run('lockApplication()');
  for (const key of ['accounts','categories','category-rules','transactions','investments']) assert.equal(env.state[key].length,0);
  assert.equal(env.state.search,'');
  assert.equal(env.node('#app-shell').hidden,true);
  assert.equal(env.node('#content').innerHTML,'');
  assert.equal(env.node('#form-fields').innerHTML,'');
});

test('expired session status locks an already open app',async()=>{
  const env=environment();
  env.run('authSession={authenticated:true}; authRequest=async path=>path==="status"?{configured:true,authenticated:false}:{headerName:"X-CSRF-TOKEN",token:"test"};');
  await env.run('initializeAuth()');
  assert.equal(env.node('#app-shell').hidden,true);
  assert.equal(env.run('authSession'),null);
});

test('authenticated session unlocks without the removed sidebar profile',async()=>{
  const env=environment(['.local-profile strong','.local-profile small']);
  env.run('authRequest=async path=>path==="status"?{configured:true,authenticated:true,username:"test"}:{headerName:"X-CSRF-TOKEN",token:"test"};');
  await env.run('initializeAuth()');
  assert.equal(env.node('#auth-screen').hidden,true);
  assert.equal(env.node('#app-shell').hidden,false);
  assert.equal(env.run('authSession.authenticated'),true);
});

test('late session check cannot reopen after lock',async()=>{
  const env=environment();
  let resolve;
  env.context.pending=new Promise(done=>{resolve=done;});
  env.run('authRequest=async path=>path==="status"?pending:{headerName:"X-CSRF-TOKEN",token:"test"};');
  const check=env.run('initializeAuth()');
  env.run('lockApplication()');
  resolve({configured:true,authenticated:true,username:'test'});
  await check;
  assert.equal(env.node('#app-shell').hidden,true);
});

test('offline logout remains pending and is completed before reconnect unlock',async()=>{
  const env=environment();
  env.run('setLogoutPending(true); authRequest=async()=>{throw new Error("offline")};');
  await env.run('initializeAuth()');
  assert.equal(env.run('logoutPending'),true);
  const calls=[];
  env.context.record=path=>calls.push(path);
  env.run('authRequest=async path=>{record(path); return path==="status"?{configured:true,authenticated:false}:{headerName:"X-CSRF-TOKEN",token:"test"};};');
  await env.run('initializeAuth()');
  assert.deepEqual(calls,['csrf','logout','status','csrf']);
  assert.equal(env.run('logoutPending'),false);
  assert.equal(env.node('#app-shell').hidden,true);
});

test('a financial response parsed after logout is discarded',async()=>{
  const env=environment();
  const source=fs.readFileSync(path.join(root,'app.js'),'utf8');
  env.run(source.slice(source.indexOf('async function api('),source.indexOf('async function refresh(')));
  let resolve;
  env.context.jsonResult=new Promise(done=>{resolve=done;});
  env.run('authSession={authenticated:true}; fetch=async()=>({status:200,ok:true,json:()=>jsonResult});');
  const call=env.run('api("accounts")');
  await Promise.resolve(); await Promise.resolve();
  env.run('lockApplication()');
  resolve([{balance:123}]);
  await assert.rejects(call,/sessão mudou/);
});

test('an old unauthorized response cannot end a newer login',async()=>{
  const env=environment();
  const source=fs.readFileSync(path.join(root,'app.js'),'utf8');
  env.run(source.slice(source.indexOf('async function api('),source.indexOf('async function refresh(')));
  let resolve;
  env.context.pending=new Promise(done=>{resolve=done;});
  env.run('authSession={authenticated:true,username:"old"}; fetch=()=>pending;');
  const call=env.run('api("accounts")');
  env.run('authSession={authenticated:true,username:"new"};');
  resolve({status:401,ok:false});
  await assert.rejects(call,/sessão mudou/);
  assert.equal(env.run('authSession.username'),'new');
});

test('a mutation waiting for CSRF is not sent after logout',async()=>{
  const env=environment();
  const source=fs.readFileSync(path.join(root,'app.js'),'utf8');
  env.run(source.slice(source.indexOf('async function api('),source.indexOf('async function refresh(')));
  let resolve;
  let requests=0;
  env.context.pending=new Promise(done=>{resolve=done;});
  env.context.fetch=async()=>{requests++;return {status:204,ok:true};};
  env.run('authSession={authenticated:true}; authRequest=()=>pending;');
  const call=env.run('api("accounts",{method:"POST",body:"{}"})');
  env.run('lockApplication()');
  resolve({headerName:'X-CSRF-TOKEN',token:'obsolete'});
  await assert.rejects(call,/sessão mudou/);
  assert.equal(requests,0);
  assert.equal(env.run('csrfToken'),null);
});

test('late financial notifications stay hidden after logout',()=>{
  const env=environment();
  const source=fs.readFileSync(path.join(root,'app.js'),'utf8');
  env.run(source.slice(source.indexOf('function notify('),source.indexOf("$('#content').addEventListener")));
  env.run('lockApplication(); notify("private financial fixture");');
  assert.equal(env.node('#toast').hidden,true);
  assert.equal(env.node('#toast').textContent,'');
});

test('overview is compact: category cards, no recent entries, no general expenses',()=>{
  const source=fs.readFileSync(path.join(root,'app.js'),'utf8');
  const html=fs.readFileSync(path.join(root,'index.html'),'utf8');
  assert.doesNotMatch(source,/Fluxo do mês|recent-transactions|Para onde foi seu dinheiro|general-expense/);
  assert.match(source,/category-mini-card/);
  assert.doesNotMatch(html,/Feito para cuidar|page-subtitle|breadcrumb/);
  assert.match(source,/primaryViews=\['overview','transactions','more'\]/);
  assert.match(source,/data-overview-filter/);
  assert.match(source,/overview-breakdown/);
});

test('imported accounts expose name customization without a delete action',()=>{
  const source=fs.readFileSync(path.join(root,'app.js'),'utf8');
  assert.match(source,/Personalizar nome da conta/);
  assert.match(source,/original\?\.source==='PLUGGY'/);
  assert.match(source,/data\.currentBalance=original\.currentBalance/);
});

test('imported credit purchases can still be assimilated to a scheduled expense',()=>{
  const source=fs.readFileSync(path.join(root,'app.js'),'utf8');
  assert.match(source,/name="matchedScheduledTransactionId"/);
  assert.match(source,/Assimilado a/);
});

test('theme can be chosen and the more menu no longer offers app installation',()=>{
  const features=fs.readFileSync(path.join(root,'features.js'),'utf8');
  const theme=fs.readFileSync(path.join(root,'theme.js'),'utf8');
  const css=fs.readFileSync(path.join(root,'styles.css'),'utf8');
  assert.match(features,/data-theme-choice/);
  assert.doesNotMatch(features,/'#android'/);
  assert.match(theme,/fincontrol-theme/);
  assert.match(css,/:root\[data-theme="dark"\]/);
  assert.match(css,/:root:not\(\[data-theme="light"\]\)/);
});

test('recurring entries require and display an end date',()=>{
  const source=fs.readFileSync(path.join(root,'app.js'),'utf8');
  assert.match(source,/name="recurrenceEndOn"/);
  assert.match(source,/recurrenceEndOn.*required = recurring/);
  assert.match(source,/até \$\{dateLabel\(t\.recurrenceEndOn\)\}/);
});

test('cards show bills synchronized from Meu Pluggy and do not offer manual cards',()=>{
  const app=fs.readFileSync(path.join(root,'app.js'),'utf8');
  const features=fs.readFileSync(path.join(root,'features.js'),'utf8');
  assert.match(app,/function renderCreditCards\(/);
  assert.match(app,/billStatus\[card\.billStatus\]/);
  assert.match(app,/card\.charges\.map/);
  assert.doesNotMatch(app,/linkedImportedCardId|closingDay|name="creditCardId"/);
  assert.match(features,/href:?['"]?#credit-cards|'#credit-cards'/);
});

test('card bills show installments and flag projected ones',()=>{
  const app=fs.readFileSync(path.join(root,'app.js'),'utf8');
  assert.match(app,/Parcela \$\{charge\.installmentNumber\}\/\$\{charge\.totalInstallments\}/);
  assert.match(app,/tag-projected/);
  assert.match(app,/card\.billAmountEstimated/);
});

test('cards warn when the institution data is stale',()=>{
  const app=fs.readFileSync(path.join(root,'app.js'),'utf8');
  assert.match(app,/function freshness\(card\)/);
  assert.match(app,/card\.sourceUpdatedAt/);
  assert.match(app,/card\.latestPurchaseOn/);
  assert.match(app,/Atualize a conexão no Meu Pluggy/);
});

test('cards allow manual purchases and show refunds as credits',()=>{
  const app=fs.readFileSync(path.join(root,'app.js'),'utf8');
  assert.match(app,/name="firstBillMonth"|'firstBillMonth'/);
  assert.match(app,/data-delete-charge/);
  assert.match(app,/crédito\/estorno/);
  assert.match(app,/Adicionar compra que o banco não informou/);
});

test('bill purchases can be excluded and manual duplicates go to pending',()=>{
  const app=fs.readFileSync(path.join(root,'app.js'),'utf8');
  assert.match(app,/data-exclude-charge/);
  assert.match(app,/function renderPending\(/);
  assert.match(app,/card-charge-matches\/\$\{matchButton\.dataset\.match\}/);
});

test('overview counts card bills and CSV export is gone',()=>{
  const app=fs.readFileSync(path.join(root,'app.js'),'utf8');
  const html=fs.readFileSync(path.join(root,'index.html'),'utf8');
  assert.match(app,/'card-bills'/);
  assert.match(app,/planning\.cardBills/);
  assert.doesNotMatch(app+html,/Exportar CSV|transactions\/export|#export/);
});

test('planning indicator exposes the next yellow and red spending limits',()=>{
  const env=environment();
  const source=fs.readFileSync(path.join(root,'app.js'),'utf8');
  env.context.money=value=>`R$ ${Number(value).toFixed(2).replace('.',',')}`;
  env.run(source.slice(source.indexOf('function planningAlert('),source.indexOf('function overview(')));
  const green=env.run('planningAlert({spendingAlert:"GREEN",spendingPercentage:50,amountUntilYellow:200,amountUntilRed:250})');
  assert.match(green,/R\$ 200,00/);
  assert.match(green,/70%/);
  const yellow=env.run('planningAlert({spendingAlert:"YELLOW",spendingPercentage:72.5,amountUntilRed:25})');
  assert.match(yellow,/amarelo/);
  assert.match(yellow,/R\$ 25,00/);
  const red=env.run('planningAlert({spendingAlert:"RED",spendingPercentage:80,amountAboveRed:50})');
  assert.match(red,/vermelho/);
  assert.match(red,/R\$ 50,00/);
});

test('core theme text combinations meet normal text contrast',()=>{
  const luminance=hex=>{
    const channels=hex.match(/../g).map(value=>parseInt(value,16)/255).map(value=>value<=.04045?value/12.92:((value+.055)/1.055)**2.4);
    return channels[0]*.2126+channels[1]*.7152+channels[2]*.0722;
  };
  const css=fs.readFileSync(path.join(root,'styles.css'),'utf8');
  for (const token of ['--accent: #c6f36b','--muted: #5b6474','--positive: #0d7a4c','--negative: #bf3340','--muted: #98a2b3']) assert.ok(css.includes(token),token);
  // Light: accent button, muted text, money colors. Hero: notes on the dark gradient. Dark: muted on surface.
  for (const [text,bg] of [['1b2a05','c6f36b'],['5b6474','f4f5f8'],['5b6474','ffffff'],['0d7a4c','ffffff'],['bf3340','ffffff'],['8e9ab0','0d131f'],['a9b4c6','0d131f'],['98a2b3','121722'],['4fd18b','121722'],['ff7b85','121722']]) {
    const a=luminance(text),b=luminance(bg);
    assert.ok((Math.max(a,b)+.05)/(Math.min(a,b)+.05)>=4.5,`${text} on ${bg}`);
  }
});
