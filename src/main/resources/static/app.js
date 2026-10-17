'use strict';

const $ = (selector) => document.querySelector(selector);
const icons = {
  dashboard: '<rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/>',
  arrows: '<path d="M4 7h16m-4-4 4 4-4 4M20 17H4m4-4-4 4 4 4"/>',
  wallet: '<path d="M20 8V5H5a2 2 0 0 0 0 4h16v11H5a2 2 0 0 1-2-2V7"/><path d="M21 12h-6v5h6M17 14.5h1"/>',
  grid: '<path d="M3 4h7v7H3zM14 4h7v7h-7zM3 15h7v6H3zM14 15h7v6h-7z"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  download: '<path d="M12 3v12m-4-4 4 4 4-4M4 16v5h16v-5"/>',
  up: '<path d="M7 17 17 7H7m10 0v10"/>',
  down: '<path d="M7 7 17 17H7m10 0V7"/>',
  edit: '<path d="m14 5 5 5M4 20l5-1L21 7l-5-5L4 14z"/>',
  trash: '<path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7"/>',
  chart: '<path d="M4 4v16h16M8 15l4-5 4 2 4-7"/>',
  card: '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="M3 10h18M7 15h3"/>',
  calendar: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M3 10h18M8 3v4m8-4v4"/>',
  receipt: '<path d="M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6m-6 4h6"/>',
  phone: '<rect x="7" y="2" width="10" height="20" rx="2"/><path d="M11 18h2"/>',
  link: '<path d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1"/>',
  tag: '<path d="M3 12V4a1 1 0 0 1 1-1h8l9 9-9 9zM7.5 7.5h.01"/>',
  chevron: '<path d="m9 6 6 6-6 6"/>',
  minus: '<circle cx="12" cy="12" r="9"/><path d="M8 12h8"/>',
  undo: '<path d="M9 14 4 9l5-5"/><path d="M4 9h10a6 6 0 0 1 0 12h-3"/>',
  bell: '<path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9M10 21h4"/>'
};
const icon = (name) => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${icons[name] || icons.wallet}</svg>`;
document.querySelectorAll('[data-icon]').forEach(el => { el.innerHTML = icon(el.dataset.icon); });
const escapeHtml = (value) => String(value ?? '').replace(/[&<>"']/g, char => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[char]));
const currency = new Intl.NumberFormat('pt-BR', { style:'currency', currency:'BRL' });
const money = (value) => currency.format(value || 0);
const cents = (value) => Math.round(Number(value || 0) * 100);
const sum = (items, field = 'amount') => items.reduce((total, item) => total + cents(item[field]), 0) / 100;
const localDate = (date = new Date()) => `${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}-${String(date.getDate()).padStart(2,'0')}`;
const dateLabel = (value) => value.split('-').reverse().join('/');
const color = (value) => /^#[0-9a-f]{6}$/i.test(value || '') ? value : '#819989';
const types = {CHECKING:'Conta corrente',SAVINGS:'Poupança',INVESTMENT:'Investimentos',CASH:'Dinheiro',OTHER:'Outra'};
const titles = { overview:['Visão geral','Seu dinheiro, com clareza. Acompanhe o mês e decida o próximo passo.','Visão geral'], transactions:['Lançamentos','Cada entrada e saída, organizada em um só lugar.','Lançamentos'], accounts:['Suas contas','Saldos e instituições que fazem parte do seu dia a dia.','Contas'], categories:['Tudo no seu lugar','Organize seus gastos e deixe as regras cuidarem da rotina.','Categorias'] };
Object.assign(titles, {
  'credit-cards':['Cartões de crédito','Faturas do mês em que fecham, direto da sua instituição pelo Meu Pluggy.','Cartões'],
  pluggy:['Finanças conectadas','Suas instituições no Meu Pluggy, sempre com seu consentimento.','Meu Pluggy'],
  android:['No seu celular','Seu controle financeiro, mais perto de você.','Instalar aplicativo'],
  pending:['Pendências','Compras manuais que parecem iguais a compras importadas do banco.','Pendências'],
  more:['Seu espaço, completo.','Conexões, organização e acesso pelo celular.','Mais']
});
const state = { accounts:[], categories:[], 'category-rules':[], transactions:[], investments:[], 'credit-cards':[], pending:[], planning:null, pluggy:null, view:'overview', account:'', search:'', type:'', overviewDetail:null, ready:false, request:0 };
let editing = null;
let deleting = null;
let saving = false;
let toastTimer;
$('#month').value = localDate().slice(0,7);

function period() {
  const [year, month] = $('#month').value.split('-').map(Number);
  return { start:`${$('#month').value}-01`, end:localDate(new Date(year,month,0)) };
}

async function api(path, options = {}) {
  if (!authSession?.authenticated) throw new Error('Entre para acessar suas finanças.');
  const session = authSession;
  const headers = {'Content-Type':'application/json'};
  if (csrfToken) headers[csrfToken.headerName] = csrfToken.token;
  if (options.method && !['GET','HEAD'].includes(options.method)) {
    const token = csrfToken || await authRequest('csrf');
    if (session !== authSession) throw new Error('Sua sessão mudou. Atualize a página para continuar.');
    csrfToken = token;
    headers[token.headerName] = token.token;
  }
  let response;
  try {
    response = await fetch(`/api/${path}`, { ...options, headers, credentials:'same-origin', cache:'no-store', signal:AbortSignal.timeout(15000) });
  } catch (error) {
    throw new Error('Não foi possível conectar ao FinControl. Verifique se a aplicação está em execução e tente novamente.');
  }
  if (session !== authSession) throw new Error('Sua sessão mudou. Atualize a página para continuar.');
  if (response.status === 401) {
    lockApplication('Sua sessão expirou. Entre novamente para continuar.');
    throw new Error('Sua sessão expirou. Entre novamente.');
  }
  if (response.status === 403) csrfToken=null;
  if (response.status === 204) return null;
  const data = await response.json().catch(() => ({}));
  if (session !== authSession) throw new Error('Sua sessão mudou. Atualize a página para continuar.');
  if (!response.ok) {
    const names = {name:'Nome',institution:'Instituição',currentBalance:'Saldo inicial',amount:'Valor',description:'Descrição',occurredOn:'Data',chargedOn:'Data da compra',scheduledOn:'Data prevista',creditCardId:'Cartão',accountId:'Conta',type:'Tipo',color:'Cor',quantity:'Quantidade',investedAmount:'Valor aplicado',currentValue:'Valor atual',referenceDate:'Data de referência'};
    const fields = Object.keys(data.fields || {});
    throw new Error(fields.length ? `Confira os campos: ${fields.map(field => names[field] || field).join(', ')}. Valores monetários devem ter até duas casas decimais.` : data.message || 'Não foi possível concluir a operação.');
  }
  return data;
}

async function refresh() {
  if (!authSession?.authenticated) return;
  const request = ++state.request;
  $('#connection').textContent = 'Atualizando…';
  $('#error-banner').hidden = true;
  const {start,end} = period();
  try {
    const [accounts,categories,transactions,pluggy,rules,cards,planning,pending] = await Promise.all([
      api('accounts'),api('categories'),api(`transactions?start=${start}&end=${end}`),
      api('integrations/pluggy/status'),api('category-rules'),api(`credit-cards?month=${$('#month').value}`),
      api(`planning/summary?month=${$('#month').value}`),api('card-charge-matches')
    ]);
    if (request !== state.request || !authSession?.authenticated) return;
    transactions.sort((a,b)=>b.occurredOn.localeCompare(a.occurredOn) || b.createdAt.localeCompare(a.createdAt));
    Object.assign(state,{accounts,categories,transactions,investments:[],pluggy,'category-rules':rules,
      'credit-cards':cards,planning,pending,ready:true});
    updateAccountFilter();
    $('#connection').textContent = 'Dados atualizados';
    $('#primary-action').disabled = false;
    $('#content').hidden = false;
    $('#loading').hidden = true;
    render();
    if (pluggy.state === 'RUNNING') scheduleSyncPoll();
  } catch (error) {
    if (request !== state.request) return;
    state.ready = false;
    $('#connection').textContent = 'Sem conexão';
    $('#error-banner span').textContent = error.message;
    $('#error-banner').hidden = false;
    $('#content').hidden = true;
    $('#loading').hidden = true;
    $('#primary-action').disabled = true;
  }
}

function setView() {
  const view = location.hash.slice(1);
  state.view = titles[view] ? view : 'overview';
  const [title,subtitle,breadcrumb] = titles[state.view];
  $('#page-title').textContent = title;
  $('#page-subtitle').textContent = subtitle;
  $('#breadcrumb').textContent = breadcrumb;
  const moreViews = ['accounts','categories','credit-cards','pluggy','android','pending'];
  document.querySelectorAll('[data-view]').forEach(el => {
    const active = el.dataset.view === state.view || (el.dataset.view === 'more' && moreViews.includes(state.view));
    el.classList.toggle('active', active);
    if (active) el.setAttribute('aria-current','page'); else el.removeAttribute('aria-current');
  });
  $('#period-toolbar').hidden = !['overview','transactions','credit-cards'].includes(state.view);
  $('#transaction-account-filter').hidden = state.view !== 'transactions';
  updateAccountFilter();
  $('#primary-action').hidden = ['pluggy','android','more','credit-cards','pending'].includes(state.view);
  const label = state.view === 'accounts' ? 'Nova conta' : state.view === 'categories' ? 'Nova categoria' : state.view === 'investments' ? 'Novo investimento' : 'Novo lançamento';
  $('#primary-action').innerHTML = icon('plus') + label;
  if (state.ready) render();
}

function scopeAccounts() { return state.accounts; }
function updateAccountFilter() {
  const accounts = scopeAccounts();
  if (!accounts.some(a => a.id === state.account)) state.account = '';
  $('#account-filter').innerHTML = '<option value="">Todas as contas</option>' + accounts.map(a => `<option value="${a.id}">${escapeHtml(a.name)}</option>`).join('');
  $('#account-filter').value = state.account;
}
function monthlyTransactions() {
  const ids = new Set(scopeAccounts().filter(a => state.view === 'overview' || !state.account || a.id === state.account).map(a => a.id));
  return state.transactions.filter(t => ids.has(t.accountId));
}
function filteredTransactions() {
  return monthlyTransactions().filter(t => (!state.type || t.type === state.type) && t.description.toLocaleLowerCase('pt-BR').includes(state.search.toLocaleLowerCase('pt-BR')));
}
function empty(title, description, action = '') {
  return `<div class="empty-state"><span class="empty-symbol">${icon('wallet')}</span><h3>${title}</h3><p>${description}</p>${action}</div>`;
}
function actions(resource, id) {
  const item = state[resource]?.find(item=>item.id===id);
  const ruleButton = resource === 'transactions' ? `<button data-action="rule" data-id="${id}" aria-label="Criar regra para estabelecimento" title="Criar regra para estabelecimento">${icon('grid')}</button>` : '';
  if (item?.source === 'PLUGGY') {
    if (resource === 'transactions') return `<div class="actions"><button data-action="edit" data-resource="transactions" data-id="${id}" aria-label="Validar classificação" title="Validar crédito/débito e categoria">${icon('edit')}</button>${ruleButton}<span class="pill">Pluggy</span></div>`;
    if (resource === 'accounts') return `<div class="actions"><button data-action="edit" data-resource="accounts" data-id="${id}" aria-label="Personalizar nome" title="Personalizar nome da conta">${icon('edit')}</button><span class="pill">Meu Pluggy · sincronizado</span></div>`;
    return '<span class="pill">Meu Pluggy · sincronizado</span>';
  }
  return `<div class="actions"><button data-action="edit" data-resource="${resource}" data-id="${id}" aria-label="Editar" title="Editar">${icon('edit')}</button>${ruleButton}<button data-action="delete" data-resource="${resource}" data-id="${id}" aria-label="Excluir" title="Excluir">${icon('trash')}</button></div>`;
}
function transactionTable(items) {
  if (!items.length) return empty('Nenhum lançamento por aqui.','Comece registrando uma receita ou despesa, ou ajuste os filtros.');
  return `<div class="table-wrap"><table><thead><tr><th>Descrição</th><th class="hide-mobile">Categoria</th><th class="hide-mobile">Data</th><th class="amount">Valor</th><th><span class="sr-only">Ações</span></th></tr></thead><tbody>${items.map(t => {
    const account = state.accounts.find(a => a.id === t.accountId);
    const category = state.categories.find(c => c.id === t.categoryId);
    const income = t.type === 'INCOME';
    const details = [account?.name || 'Conta', t.chargedOn
      ? `Compra ${dateLabel(t.chargedOn)} · Fatura ${dateLabel(t.occurredOn)}`
      : dateLabel(t.occurredOn)];
    if (t.scheduled) details.push(t.recurrence === 'MONTHLY' ? `Programado · mensal${t.recurrenceEndOn?` · até ${dateLabel(t.recurrenceEndOn)}`:''}` : t.recurrence === 'YEARLY' ? `Programado · anual${t.recurrenceEndOn?` · até ${dateLabel(t.recurrenceEndOn)}`:''}` : 'Programado');
    if (t.matchedScheduledTransactionId) details.push(`Assimilado a ${t.matchedScheduledDescription || 'despesa programada'}`);
    if (t.source === 'PLUGGY') details.push(income ? 'Crédito (entrada)' : 'Débito (saída)');
    else if (!income) details.push(t.paymentMethod === 'CREDIT' ? `Crédito${t.creditCardName ? ` · ${t.creditCardName}` : ''}` : 'Débito');
    return `<tr><td><div class="row-description"><span class="transaction-icon ${income ? 'income' : ''}">${icon(income ? 'down' : 'up')}</span><div><strong>${escapeHtml(t.description)}</strong><small>${details.map(escapeHtml).join(' · ')}</small><small class="mobile-category">${escapeHtml(category?.name || 'Sem categoria')}</small></div></div></td><td class="hide-mobile"><span class="category-tag"><i class="dot" style="background:${color(category?.color)}"></i>${escapeHtml(category?.name || 'Sem categoria')}</span></td><td class="hide-mobile">${dateLabel(t.occurredOn)}</td><td class="amount ${income ? 'positive' : 'negative'}">${income ? '+' : '−'} ${money(t.amount)}</td><td>${actions('transactions',t.id)}</td></tr>`;
  }).join('')}</tbody></table></div>`;
}

function planningAlert(summary) {
  const percent = Math.max(0, Number(summary.spendingPercentage || 0));
  const fill = Math.min(percent, 100).toFixed(2);
  const meter = `<div class="meter" role="img" aria-label="${percent.toFixed(0)}% das entradas comprometidas"><span class="meter-fill" style="width:${fill}%"></span><i class="meter-mark yellow" style="left:70%"></i><i class="meter-mark red" style="left:75%"></i></div><div class="meter-scale"><span>0%</span><span class="mark-yellow">70%</span><span class="mark-red">75%</span><span>100%</span></div>`;
  const pct = percent.toFixed(2).replace('.',',');
  if (summary.spendingAlert === 'NO_INCOME') return `<section class="planning-alert no-income"><div class="alert-head"><span class="alert-dot"></span><strong>Adicione uma entrada programada para calcular seus limites.</strong></div><span>Há ${money(summary.spendingTotal)} de gastos previstos, mas nenhuma entrada programada neste mês.</span></section>`;
  if (summary.spendingAlert === 'RED') return `<section class="planning-alert red"><div class="alert-head"><span class="alert-dot"></span><strong>Alerta vermelho · ${pct}% das entradas comprometidas</strong></div>${meter}<span>O limite vermelho (75%) foi ultrapassado em ${money(summary.amountAboveRed)}.</span></section>`;
  if (summary.spendingAlert === 'YELLOW') return `<section class="planning-alert yellow"><div class="alert-head"><span class="alert-dot"></span><strong>Alerta amarelo · ${pct}% das entradas comprometidas</strong></div>${meter}<span>Faltam ${money(summary.amountUntilRed)} em gastos para o alerta vermelho (75%).</span></section>`;
  return `<section class="planning-alert green"><div class="alert-head"><span class="alert-dot"></span><strong>Comprometimento saudável · ${summary.spendingPercentage ? pct : '0,00'}% das entradas</strong></div>${meter}<span>Faltam ${money(summary.amountUntilYellow)} para o alerta amarelo (70%) e ${money(summary.amountUntilRed)} para o vermelho (75%).</span></section>`;
}

const billStatus = {CLOSED:'Fatura fechada',OPEN:'Fatura aberta',PENDING:'Compras pendentes'};
function billNote(bill) {
  const parts = [];
  if (bill.billClosingDate || bill.closingDate) parts.push(`Fecha em ${dateLabel(bill.billClosingDate || bill.closingDate)}${bill.billClosingEstimated || bill.closingEstimated ? ' (estimado)' : ''}`);
  if (bill.billDueDate || bill.dueDate) parts.push(`vence em ${dateLabel(bill.billDueDate || bill.dueDate)}`);
  return parts.join(' · ');
}
// Meu Pluggy refreshes the institution data on its own schedule; purchases after that are not imported yet.
function freshness(card) {
  if (!card.sourceUpdatedAt && !card.latestPurchaseOn) return '';
  const updated = card.sourceUpdatedAt ? new Date(card.sourceUpdatedAt) : null;
  const stale = updated && Date.now() - updated.getTime() > 36 * 3600 * 1000;
  const parts = [];
  if (updated) parts.push(`Dados do banco atualizados em ${updated.toLocaleDateString('pt-BR')} às ${updated.toLocaleTimeString('pt-BR',{hour:'2-digit',minute:'2-digit'})}`);
  if (card.latestPurchaseOn) parts.push(`última compra importada em ${dateLabel(card.latestPurchaseOn)}`);
  const hint = stale ? ' Compras feitas depois disso ainda não estão aqui. Atualize a conexão no Meu Pluggy e sincronize de novo.' : '';
  return `<p class="freshness ${stale ? 'stale' : ''}">${escapeHtml(parts.join(' · '))}.${hint}</p>`;
}
function billList(bills) {
  if (!bills.length) return empty('Nenhuma fatura fecha neste mês.','Sincronize o Meu Pluggy para buscar as faturas dos seus cartões.');
  return `<div class="bill-list">${bills.map(bill=>`<a class="bill-row" href="#credit-cards"><span class="transaction-icon">${icon('card')}</span><div><strong>${escapeHtml(bill.creditCardName)}</strong><small>${escapeHtml(bill.institution)} · ${escapeHtml(billNote(bill))}</small></div><span class="pill status-${bill.status.toLowerCase()}">${billStatus[bill.status] || 'Fatura'}${bill.awaitingPayment ? '' : ' · já debitada'}</span><strong class="amount negative">− ${money(bill.amount)}</strong></a>`).join('')}</div>`;
}

function overview() {
  const planning = state.planning;
  const items = monthlyTransactions();
  const syncedCards = new Set(state['credit-cards'].map(card => card.id));
  const expenses = sum(items.filter(t => t.type === 'EXPENSE'));
  const groups = new Map();
  items.filter(t => t.type === 'EXPENSE').forEach(t => groups.set(t.categoryId, (groups.get(t.categoryId) || 0) + cents(t.amount)));
  const grouped = [...groups].sort((a,b) => b[1]-a[1]);
  const generalCreditExpenses = items.filter(t => !t.scheduled && t.type === 'EXPENSE' && t.paymentMethod === 'CREDIT' && !t.matchedScheduledTransactionId && !syncedCards.has(t.creditCardId));
  const plural = (count, one, many) => `${count} ${count === 1 ? one : many}`;
  const details = {
    'scheduled-income':['Entradas programadas',items.filter(t => t.scheduled && t.type === 'INCOME')],
    'scheduled-expense':['Despesas programadas',items.filter(t => t.scheduled && t.type === 'EXPENSE')],
    'general-expense':['Despesas gerais',generalCreditExpenses],
    'card-bills':['Faturas de cartão',planning.cardBillItems]
  };
  const selectedDetail = details[state.overviewDetail];
  const stats = [
    ['Entradas programadas',planning.plannedIncome,plural(details['scheduled-income'][1].length,'entrada prevista','entradas previstas'),'down','income','scheduled-income'],
    ['Despesas programadas',planning.plannedExpenses,plural(details['scheduled-expense'][1].length,'despesa prevista','despesas previstas'),'calendar','expense','scheduled-expense'],
    ['Despesas gerais',planning.generalExpenses,plural(generalCreditExpenses.length,'compra no crédito','compras no crédito'),'up','expense','general-expense'],
    ['Faturas de cartão',planning.cardBills,plural(planning.cardBillItems.length,'fatura fecha no mês','faturas fecham no mês'),'card','expense','card-bills']
  ];
  const detailBody = state.overviewDetail === 'card-bills' ? billList(selectedDetail[1]) : selectedDetail ? transactionTable(selectedDetail[1]) : '';
  const detailNote = state.overviewDetail === 'card-bills' ? 'Cada fatura conta como despesa no mês em que fecha' : selectedDetail ? `${plural(selectedDetail[1].length,'lançamento compõe','lançamentos compõem')} este total no mês` : '';
  return `${!state.accounts.length ? '<div class="welcome"><div><h2>Seu primeiro passo começa aqui.</h2><p>Cadastre uma conta com seu saldo inicial ou sincronize o Meu Pluggy.<br>Depois, registre seus lançamentos e veja tudo ganhar forma.</p></div><button class="primary" data-action="new" data-resource="accounts">Criar minha primeira conta</button></div>' : ''}
    <section class="hero" aria-label="Saldos">
      <div class="hero-balance"><span class="hero-label">Saldo atual</span><strong class="hero-value">${money(planning.currentAccountBalance)}</strong><span class="hero-note">Soma das contas correntes de todos os bancos</span></div>
      <div class="hero-projection"><span class="hero-label">Saldo final projetado</span><strong class="hero-value projected ${Number(planning.projectedFinalBalance) < 0 ? 'negative' : ''}">${money(planning.projectedFinalBalance)}</strong><span class="hero-note">Saldo atual + entradas − despesas programadas − despesas gerais − faturas a pagar</span></div>
      ${planningAlert(planning)}
    </section>
    <section class="stats" aria-label="Composição do mês">${stats.map(([title,value,note,symbol,tone,filter]) => `<button type="button" class="stat stat-button ${tone} ${state.overviewDetail===filter?'selected':''}" data-overview-filter="${filter}" aria-pressed="${state.overviewDetail===filter}"><span class="stat-top"><span class="stat-icon">${icon(symbol)}</span><span>${title}</span></span><span class="stat-value">${money(value)}</span><span class="stat-note">${note}<span class="stat-more">Ver detalhes ${icon('chevron')}</span></span></button>`).join('')}</section>
    ${selectedDetail ? `<section class="panel overview-breakdown"><div class="panel-header"><div><h2>${selectedDetail[0]}</h2><p>${detailNote}</p></div><button type="button" class="icon-button" data-overview-close aria-label="Fechar detalhes">×</button></div>${detailBody}</section>` : ''}
    ${state.accounts.length && !scopeAccounts().length ? '<p class="form-hint">Nenhuma conta corrente encontrada. A visão geral considera somente contas correntes.</p>' : ''}
    <section class="panel category-overview"><div class="panel-header"><div><h2>Para onde foi seu dinheiro?</h2><p>Despesas por categoria</p></div><span class="pill">${plural(grouped.length,'categoria','categorias')}</span></div>${grouped.length ? `<div class="category-card-grid">${grouped.map(([id,amount]) => { const category=state.categories.find(c=>c.id===id); const percent=expenses ? amount / cents(expenses) * 100 : 0; return `<article class="category-mini-card" style="--category-color:${color(category?.color)};--category-share:${percent.toFixed(1)}%"><span class="category-name"><i class="dot"></i>${escapeHtml(category?.name || 'Sem categoria')}</span><strong>${money(amount/100)}</strong><span class="category-bar"><span></span></span><small><span class="category-percent">${percent.toFixed(0)}%</span> do total de despesas</small></article>`; }).join('')}</div>` : empty('Cada gasto tem sua história.','Suas despesas aparecerão aqui, separadas por categoria.')}</section>
    <details class="panel recent-transactions"><summary><span><strong>Últimos lançamentos</strong><small>Mostrar ou ocultar os movimentos recentes</small></span><span class="summary-arrow">${icon('chevron')}</span></summary><div class="recent-content"><a class="text-button recent-link" href="#transactions">Ver todos →</a>${transactionTable(items.slice(0,5))}</div></details>`;
}

function renderPending() {
  const items = state.pending;
  if (!items.length) return `<section class="panel">${empty('Nenhuma pendência.','Quando uma compra manual parecer igual a uma compra importada do banco, ela aparecerá aqui para você decidir.')}</section>`;
  const row = (label, charge) => `<div class="match-side"><span class="eyebrow">${label}</span><strong>${escapeHtml(charge.description)}</strong><small>${dateLabel(charge.chargedOn)}${charge.installmentNumber ? ` · Parcela ${charge.installmentNumber}/${charge.totalInstallments}` : ''} · fatura de ${dateLabel(charge.billedOn)}</small><span class="amount negative">− ${money(charge.amount)}</span></div>`;
  return `<div class="match-list">${items.map(match => `<article class="panel match-card"><div class="panel-header"><div><h2>${escapeHtml(match.creditCardName)}</h2><p>Mesmo valor e data parecida. É a mesma compra?</p></div></div><div class="match-grid">${row('Lançada por você', match.manual)}${row('Importada do banco', match.imported)}</div><div class="dialog-actions"><button type="button" class="secondary" data-match="${match.id}" data-decision="reject">Não, são compras diferentes</button><button type="button" class="primary" data-match="${match.id}" data-decision="approve">Sim, descartar a manual</button></div></article>`).join('')}</div>`;
}

function renderCreditCards() {
  const cards = state['credit-cards'];
  if (!cards.length) return `<section class="panel">${empty('Nenhum cartão sincronizado.','Conecte o cartão no Meu Pluggy e sincronize para ver faturas, vencimentos e compras.','<a class="primary" href="#pluggy">Abrir Meu Pluggy</a>')}</section>`;
  const total = sum(cards,'billAmount');
  return `<section class="cards-summary"><div><span class="hero-label">Faturas que fecham neste mês</span><strong>${money(total)}</strong></div><p>As faturas, vencimentos e compras vêm da sua instituição. Uma fatura entra como despesa no mês em que fecha. Compras ainda sem fatura aparecem como pendentes.</p></section>
    <div class="credit-card-list">${cards.map(card => {
      const limit = Number(card.creditLimit || 0);
      const available = card.availableLimit === null ? null : Number(card.availableLimit);
      const used = limit && available !== null ? Math.min(100, Math.max(0, (limit - available) / limit * 100)) : 0;
      return `<article class="credit-card-item">
        <div class="plastic"><div class="plastic-top"><span>${escapeHtml(card.institution)}</span>${icon('card')}</div><span class="plastic-chip"></span><strong>${escapeHtml(card.name)}</strong><small>Sincronizado${card.syncedAt ? ` em ${new Date(card.syncedAt).toLocaleDateString('pt-BR')}` : ''}</small></div>
        <div class="bill-summary">
          <div class="bill-head"><span class="pill status-${card.billStatus.toLowerCase()}">${billStatus[card.billStatus] || 'Fatura'}</span><span class="muted">${escapeHtml(billNote(card)) || 'Sem fatura neste mês'}</span></div>
          <div class="bill-amount">${money(card.billAmount)}</div>
          ${card.billStatus === 'PENDING' ? '<p class="form-hint">A instituição ainda não disponibilizou esta fatura. O valor é a soma das compras e das parcelas previstas, e pode mudar até o fechamento.</p>' : card.billAmountEstimated ? '<p class="form-hint">A instituição não informou o total desta fatura. O valor é a soma das compras e das parcelas previstas.</p>' : ''}
          ${card.charges.some(charge => charge.projected) ? `<p class="form-hint">Inclui ${card.charges.filter(charge => charge.projected).length} parcela(s) prevista(s) que o banco ainda não listou: ${money(sum(card.charges.filter(charge => charge.projected)))}.</p>` : ''}
          <div class="limit-line"><span>Limite disponível</span><strong>${available === null ? 'Não informado' : money(available)}</strong></div>
          <div class="limit-track"><span style="width:${used.toFixed(1)}%"></span></div>
          ${freshness(card)}
          <small class="muted">${limit ? `${used.toFixed(0)}% de ${money(limit)} em uso` : 'Limite total não informado'}</small>
        </div>
        <details class="charges"><summary><span>${card.chargeCount} lançamento${card.chargeCount===1?'':'s'} nesta fatura</span><span class="summary-arrow">${icon('chevron')}</span></summary><button type="button" class="secondary add-charge" data-action="new" data-resource="card-charges" data-card-id="${card.id}">${icon('plus')}Adicionar compra que o banco não informou</button>${card.charges.length ? `<ul>${card.charges.map(charge=>`<li class="${charge.excluded ? 'excluded' : ''}"><div><strong>${escapeHtml(charge.description)}</strong><small>${dateLabel(charge.chargedOn)}${charge.installmentNumber ? ` · Parcela ${charge.installmentNumber}/${charge.totalInstallments}` : ''}${charge.projected ? ' · <span class="tag-projected">prevista</span>' : ''}${charge.manual ? ' · <span class="tag-projected">manual</span>' : ''}${Number(charge.amount) < 0 ? ' · crédito/estorno' : ''}${charge.excluded ? ' · retirada da fatura' : ''}</small></div><span class="charge-end"><span class="amount ${Number(charge.amount) < 0 ? 'positive' : 'negative'}">${Number(charge.amount) < 0 ? '+' : '−'} ${money(Math.abs(charge.amount))}</span><button type="button" class="icon-button" data-exclude-charge="${charge.id}" data-value="${!charge.excluded}" aria-label="${charge.excluded ? 'Devolver à fatura' : 'Retirar da fatura'}" title="${charge.excluded ? 'Devolver à fatura' : 'Retirar da fatura'}">${icon(charge.excluded ? 'undo' : 'minus')}</button>${charge.manual ? `<button type="button" class="icon-button" data-delete-charge="${charge.id}" data-series="${charge.series}" aria-label="Excluir compra manual" title="Excluir compra manual">${icon('trash')}</button>` : ''}</span></li>`).join('')}</ul>` : '<p class="muted">Nenhuma compra vinculada a esta fatura.</p>'}</details>
      </article>`;
    }).join('')}</div>`;
}

function render() {
  if (!authSession?.authenticated || !state.ready) return;
  if (state.view === 'overview') $('#content').innerHTML = overview();
  if (state.view === 'transactions') {
    $('#content').innerHTML = `<section class="panel"><div class="panel-header"><div><h2>Seus lançamentos</h2><p id="transaction-count"></p></div></div><div class="table-filter"><input id="search" aria-label="Buscar lançamento" placeholder="Buscar pela descrição…" value="${escapeHtml(state.search)}"><select id="type-filter" aria-label="Filtrar por tipo"><option value="">Créditos e débitos</option><option value="INCOME">Créditos / entradas</option><option value="EXPENSE">Débitos / saídas</option></select></div><div id="transaction-list"></div></section>`;
    $('#type-filter').value = state.type;
    $('#search').addEventListener('input',e => {state.search=e.target.value;renderTransactionList();});
    $('#type-filter').addEventListener('change',e => {state.type=e.target.value;renderTransactionList();});
    renderTransactionList();
  }
  if (state.view === 'accounts') {
    $('#content').innerHTML = state.accounts.length ? `<div class="cards">${state.accounts.map(a=>`<article class="account-card"><div class="card-top"><span class="stat-icon">${icon('wallet')}</span><span class="pill">Conta corrente</span></div><h3>${escapeHtml(a.name)}</h3><small>${escapeHtml(a.institution)}</small><div class="stat-value">${money(a.currentBalance)}</div><small>${a.source==='PLUGGY'?'Saldo informado pelo banco':'Saldo inicial: '+money(a.openingBalance)}</small><div class="actions"><span class="muted">BRL</span>${actions('accounts',a.id)}</div></article>`).join('')}</div>` : `<section class="panel">${empty('Vamos começar pela sua conta?','Cadastre uma conta corrente para registrar seus lançamentos.','<button class="primary" data-action="new" data-resource="accounts">Nova conta</button>')}</section>`;
  }
  if (state.view === 'categories') {
    $('#content').innerHTML = state.categories.length ? `<div class="cards">${state.categories.map(c=>`<article class="account-card"><div class="color-mark" style="background:${color(c.color)}"></div><span class="pill">${c.type === 'INCOME' ? 'Receita' : 'Despesa'}</span><h3>${escapeHtml(c.name)}</h3>${actions('categories',c.id)}</article>`).join('')}</div>` : `<section class="panel">${empty('Dê nome aos seus objetivos.','Crie categorias como Alimentação, Moradia, Salário ou Lazer.','<button class="primary" data-action="new" data-resource="categories">Nova categoria</button>')}</section>`;
    $('#content').insertAdjacentHTML('afterbegin',renderCategoryRules());
  }
  if (state.view === 'credit-cards') $('#content').innerHTML = renderCreditCards();
  if (state.view === 'pluggy') $('#content').innerHTML = renderPluggy();
  if (state.view === 'android') $('#content').innerHTML = renderAndroid();
  if (state.view === 'more') $('#content').innerHTML = renderMore();
  if (state.view === 'pending') $('#content').innerHTML = renderPending();
}

function renderTransactionList() {
  const items=filteredTransactions();
  $('#transaction-list').innerHTML=transactionTable(items);
  $('#transaction-count').textContent=`${items.length} lançamentos encontrados · período de ${dateLabel(period().start)} a ${dateLabel(period().end)}`;
}

function input(label,name,value='',extra='',full=false) {
  return `<label class="${full?'full':''}">${label}<input name="${name}" value="${escapeHtml(value)}" ${extra}></label>`;
}
function select(label,name,options,value='',full=false) {
  return `<label class="${full?'full':''}">${label}<select name="${name}">${Object.entries(options).map(([key,text])=>`<option value="${escapeHtml(key)}" ${key===value?'selected':''}>${escapeHtml(text)}</option>`).join('')}</select></label>`;
}

function openEditor(resource,id,cardId,type) {
  if (resource==='card-charges' && !cardId) return;
  if (!state.ready) return;
  if (resource === 'transactions' && !id && !state.accounts.length) {
    notify('Primeiro, cadastre a conta deste lançamento.');
    resource='accounts'; id=null;
  }
  const item=(state[resource] || []).find(i=>i.id===id) || {};
  editing={resource,id,cardId};
  const labels={accounts:'conta',categories:'categoria',transactions:'lançamento',investments:'investimento','category-rules':'regra','card-charges':'compra no cartão'};
  $('#dialog-title').textContent=(id?'Editar ':'Novo ')+labels[resource];
  $('#form-error').hidden=true;
  let fields='';
  if (resource==='accounts') {
    fields=input(item.source==='PLUGGY'?'Nome personalizado':'Nome da conta','name',item.name,'required maxlength="100" autocomplete="off"',true)
      +(item.source==='PLUGGY'
        ? '<p class="form-hint full">Este nome é apenas seu apelido no FinControl. A instituição e o saldo continuam sendo atualizados pelo Meu Pluggy.</p>'
        : input('Instituição','institution',item.institution,'required maxlength="100" placeholder="Ex.: Meu banco"',true)
          +select('Tipo de conta','type',{CHECKING:'Conta corrente'},'CHECKING')
          +input('Saldo inicial (R$)','currentBalance',item.openingBalance ?? 0,'type="number" step="0.01" min="-999999999999.99" max="999999999999.99" required')
          +'<p class="form-hint full">Informe o saldo antes dos lançamentos que você vai cadastrar. Receitas e despesas são somadas automaticamente; não inclua esses movimentos no saldo inicial.</p>');
  } else if (resource==='categories') {
    fields=input('Nome da categoria','name',item.name,'required maxlength="80" placeholder="Ex.: Alimentação"',true)
      +select(item.source==='PLUGGY'?'Classificação bancária':'Tipo','type',item.source==='PLUGGY'?{EXPENSE:'Débito (saída)',INCOME:'Crédito (entrada)'}:{EXPENSE:'Despesa',INCOME:'Receita'},item.type || 'EXPENSE')
      +input('Cor','color',item.color || '#7c9b79','type="color"')
      +'<p class="form-hint full">O tipo de uma categoria com lançamentos não pode ser alterado. O nome e a cor podem ser editados.</p>';
  } else if (resource==='card-charges') {
    fields=input('Descrição','description','','required maxlength="180" placeholder="Ex.: Compra no mercado"',true)
      +input('Valor (R$, de cada parcela)','amount','','type="number" step="0.01" min="0.01" max="999999999999.99" required inputmode="decimal"')
      +input('Parcelas','installments','1','type="number" min="1" max="60" step="1" required inputmode="numeric"')
      +input('Data da compra','purchaseDate',localDate(),'type="date" required min="1900-01-01" max="9999-12-31"')
      +input('Fatura que fecha em (mês)','firstBillMonth',$('#month').value,'type="month" required')
      +'<p class="form-hint full">Use para compras que o banco ainda não informou ao Meu Pluggy. Em compras parceladas, as parcelas seguintes vão para as faturas dos meses seguintes. Se o banco passar a listar a compra depois, exclua o lançamento manual para não contar duas vezes.</p>';
  } else if (resource==='investments') {
    fields=investmentForm(item);
  } else if (resource==='category-rules') {
    fields=input('Estabelecimento / trecho da descrição','pattern',item.pattern,'required minlength="2" maxlength="180" placeholder="Ex.: PADARIA CENTRAL"',true)
      +select('Categoria da regra','categoryId',{'':'Selecione uma categoria',...Object.fromEntries(state.categories.map(c=>[c.id,`${c.name} · ${c.type==='EXPENSE'?'Despesa':'Receita'}`]))},item.categoryId || '',true)
      +'<p class="form-hint full">Use um nome específico, sem datas ou números de compra. A regra ignora acentos e pontuação e combina palavras inteiras. Vale apenas para o tipo da categoria. Novos lançamentos sem categoria serão classificados; suas escolhas anteriores são preservadas. Para o histórico, use “Aplicar aos sem categoria” na tela Categorias.</p>';
  } else {
    const scheduledExpenses = [...new Map(state.transactions
      .filter(transaction => transaction.source==='MANUAL' && transaction.scheduled
        && transaction.type==='EXPENSE' && transaction.paymentMethod==='CREDIT')
      .map(transaction => [transaction.id,transaction])).values()];
    fields=input('Descrição','description',item.description,'required maxlength="180" placeholder="Ex.: Compras da semana"',true)
      +select('Tipo','type',{EXPENSE:'Despesa',INCOME:'Receita'},item.type || 'EXPENSE')
      +input('Valor (R$)','amount',item.amount,'type="number" step="0.01" min="0.01" max="999999999999.99" required inputmode="decimal" placeholder="0,00"')
      +select('Conta','accountId',Object.fromEntries(state.accounts.map(a=>[a.id,a.name])),item.accountId || state.accounts.find(a=>a.type==='CHECKING')?.id || state.accounts[0]?.id)
      +`<label class="transaction-date"><span>Data do lançamento / pagamento</span><input name="occurredOn" value="${escapeHtml(item.chargedOn || item.seriesStartedOn || item.occurredOn || ($('#month').value===localDate().slice(0,7)?localDate():period().start))}" type="date" required min="1900-01-01" max="9999-12-31"></label>`
      +`<label class="full checkbox-field transaction-scheduled"><input type="checkbox" name="scheduled" ${item.scheduled ? 'checked' : ''}> Este lançamento é programado e não deve alterar o saldo atual.</label>`
      +`<label class="transaction-recurrence">Recorrência<select name="recurrence"><option value="NONE">Não repetir</option><option value="MONTHLY" ${item.recurrence==='MONTHLY'?'selected':''}>Todo mês</option><option value="YEARLY" ${item.recurrence==='YEARLY'?'selected':''}>Todo ano</option></select></label>`
      +`<label class="transaction-recurrence-end">Repetir até<input name="recurrenceEndOn" value="${escapeHtml(item.recurrenceEndOn || '')}" type="date" min="1900-01-01" max="9999-12-31"></label>`
      +`<label class="transaction-payment">Forma de pagamento<select name="paymentMethod"><option value="DEBIT" ${item.paymentMethod!=='CREDIT'?'selected':''}>Débito · já saiu do saldo</option><option value="CREDIT" ${item.paymentMethod==='CREDIT'?'selected':''}>Crédito · entra na fatura</option></select></label>`
      +select('Categoria (opcional)','categoryId',{'':'Sem categoria'},'',true)
      +`<label class="transaction-match full" hidden>Assimilar a uma despesa programada<select name="matchedScheduledTransactionId"><option value="">Não assimilar</option>${scheduledExpenses.map(transaction=>`<option value="${transaction.id}" ${transaction.id===item.matchedScheduledTransactionId?'selected':''}>${escapeHtml(transaction.description)} · ${money(transaction.amount)}</option>`).join('')}</select><span class="form-hint">Ao assimilar, esta compra não entra em Despesas gerais. Novas cobranças com a mesma descrição e valor serão assimiladas automaticamente.</span></label>`;
  }
  $('#form-fields').innerHTML=fields;
  if (resource==='category-rules') $('#editor-form [name=categoryId]').required=true;
  if (resource==='transactions') {
    updateCategoryOptions(item.categoryId);
    const updateTransactionFields = () => {
      const expense = $('#editor-form [name=type]').value === 'EXPENSE';
      const scheduled = $('#editor-form [name=scheduled]').checked;
      const recurring = scheduled && $('#editor-form [name=recurrence]').value !== 'NONE';
      const credit = expense && $('#editor-form [name=paymentMethod]').value === 'CREDIT';
      $('.transaction-payment').hidden = !expense;
      $('.transaction-match').hidden = item.source!=='PLUGGY' || !credit;
      if (item.source==='PLUGGY' && !credit) $('#editor-form [name=matchedScheduledTransactionId]').value='';
      $('.transaction-recurrence').hidden = !scheduled;
      $('.transaction-recurrence-end').hidden = !recurring;
      $('#editor-form [name=recurrenceEndOn]').required = recurring;
      $('#editor-form [name=recurrenceEndOn]').min = $('#editor-form [name=occurredOn]').value || '1900-01-01';
      if (!scheduled) $('#editor-form [name=recurrence]').value='NONE';
      if (!recurring) $('#editor-form [name=recurrenceEndOn]').value='';
      if (!expense) $('#editor-form [name=paymentMethod]').value='NONE';
      updateCategoryOptions(item.categoryId);
    };
    $('#editor-form [name=type]').addEventListener('change',updateTransactionFields);
    $('#editor-form [name=scheduled]').addEventListener('change',updateTransactionFields);
    $('#editor-form [name=recurrence]').addEventListener('change',updateTransactionFields);
    $('#editor-form [name=occurredOn]').addEventListener('change',updateTransactionFields);
    $('#editor-form [name=paymentMethod]').addEventListener('change',updateTransactionFields);
    updateTransactionFields();
    if (item.source === 'PLUGGY') {
      $('.transaction-scheduled').hidden=true;
      $('.transaction-recurrence').hidden=true;
      $('.transaction-recurrence-end').hidden=true;
      $('#form-fields').insertAdjacentHTML('beforeend','<p class="form-hint full">Valide se o lançamento é uma entrada ou despesa e, nas despesas, se foi no débito ou crédito. Uma compra no crédito pode ser assimilada a uma despesa programada. Suas correções serão preservadas nas próximas sincronizações.</p>');
      $('#form-fields').querySelectorAll('input').forEach(el=>el.readOnly=true);
      $('#form-fields').querySelectorAll('select:not([name=categoryId]):not([name=type]):not([name=paymentMethod]):not([name=matchedScheduledTransactionId])').forEach(el=>el.disabled=true);
      updateTransactionFields();
    }
  }
  $('#save').disabled=false;
  $('#save').textContent='Salvar';
  $('#editor').showModal();
  $('#form-fields input').focus();
}

function updateCategoryOptions(selected='') {
  const type=$('#editor-form [name=type]').value;
  $('#editor-form [name=categoryId]').innerHTML='<option value="">Sem categoria</option>'+state.categories.filter(c=>c.type===type).map(c=>`<option value="${c.id}" ${c.id===selected?'selected':''}>${escapeHtml(c.name)}</option>`).join('');
}

$('#editor-form').addEventListener('submit',async e=>{
  e.preventDefault();
  if (saving) return;
  const data=Object.fromEntries(new FormData(e.target));
  if (editing.resource==='investments') {
    data.quantity=data.quantity || null;
    data.investedAmount=data.investedAmount || null;
  }
  const original=state[editing.resource]?.find(item=>item.id===editing.id);
  if (editing.resource==='accounts' && original?.source==='PLUGGY') {
    data.institution=original.institution;
    data.type=original.type;
    data.currentBalance=original.currentBalance;
  }
  if (editing.resource==='transactions' && original?.source==='PLUGGY') {
    for (const field of ['accountId','description','amount','occurredOn']) data[field]=original[field];
  }
  if (editing.resource==='transactions') {
    data.categoryId=data.categoryId || null;
    data.matchedScheduledTransactionId=data.matchedScheduledTransactionId || null;
    if (data.type === 'INCOME') data.paymentMethod='NONE';
    if (original?.source !== 'PLUGGY') {
      data.scheduled=$('#editor-form [name=scheduled]').checked;
      if (!data.scheduled) data.recurrence='NONE';
      data.recurrenceEndOn=data.scheduled && data.recurrence!=='NONE' ? data.recurrenceEndOn : null;
      // Card bills come from Meu Pluggy; manual credit purchases are not attached to a synced card.
      data.creditCardId=null;
    }
  }
  if (editing.resource==='card-charges') { data.creditCardId=editing.cardId; data.installments=Number(data.installments); }
  if (data.name) data.name=data.name.trim();
  if (data.institution) data.institution=data.institution.trim();
  if (data.description) data.description=data.description.trim();
  saving=true; $('#save').disabled=true; $('#save').textContent='Salvando…'; $('#form-error').hidden=true;
  try {
    const path = editing.resource+(editing.id?`/${editing.id}`:'');
    await api(path,{method:editing.id?'PUT':'POST',body:JSON.stringify(data)});
    $('#editor').close();
    notify('Registro salvo com sucesso.');
    await refresh();
  } catch(error) {
    $('#form-error').textContent=error.message; $('#form-error').hidden=false;
  } finally {saving=false; $('#save').disabled=false; $('#save').textContent='Salvar';}
});

function requestDelete(resource,id) {
  const item=state[resource].find(i=>i.id===id);
  if (!item) return;
  deleting={resource,id};
  $('#delete-description').textContent=`Você vai excluir “${item.name || item.description || item.pattern}”. ${resource==='category-rules'?'As categorias já atribuídas serão preservadas; a regra deixará de valer para os próximos lançamentos.':resource==='transactions'?'O saldo atual e a projeção serão recalculados. Se for recorrente, a série inteira será removida.':resource==='investments'?'A posição será removida da carteira. Isso não movimenta sua conta bancária.':'Se houver lançamentos ou regras vinculadas, a exclusão será bloqueada.'}`;
  $('#delete-error').hidden=true;
  $('#delete-dialog').showModal();
  $('#cancel-delete').focus();
}
$('#confirm-delete').addEventListener('click',async()=>{
  if (saving) return;
  saving=true; $('#confirm-delete').disabled=true;
  try {
    await api(`${deleting.resource}/${deleting.id}`,{method:'DELETE'});
    $('#delete-dialog').close(); notify('Registro excluído.'); await refresh();
  } catch(error) {$('#delete-error').textContent=error.message;$('#delete-error').hidden=false;}
  finally {saving=false;$('#confirm-delete').disabled=false;}
});
function notify(message) {
  if (!authSession?.authenticated) return;
  clearTimeout(toastTimer); $('#toast').textContent=message; $('#toast').hidden=false;
  toastTimer=setTimeout(()=>{$('#toast').hidden=true;},4500);
}
$('#content').addEventListener('click',e=>{
  const overviewCard=e.target.closest('[data-overview-filter]');
  if (overviewCard) {
    state.overviewDetail=state.overviewDetail===overviewCard.dataset.overviewFilter?null:overviewCard.dataset.overviewFilter;
    render();
    return;
  }
  if (e.target.closest('[data-overview-close]')) {
    state.overviewDetail=null;
    render();
    return;
  }
  const excludeButton=e.target.closest('[data-exclude-charge]');
  if (excludeButton) {
    api(`card-charges/${excludeButton.dataset.excludeCharge}/excluded?value=${excludeButton.dataset.value}`,{method:'PATCH'})
      .then(()=>{notify(excludeButton.dataset.value==='true' ? 'Compra retirada da fatura.' : 'Compra devolvida à fatura.');return refresh();})
      .catch(error=>notify(error.message));
    return;
  }
  const matchButton=e.target.closest('[data-match]');
  if (matchButton) {
    api(`card-charge-matches/${matchButton.dataset.match}/${matchButton.dataset.decision}`,{method:'POST'})
      .then(()=>{notify(matchButton.dataset.decision==='approve' ? 'Compra manual descartada: vale a importada.' : 'As duas compras foram mantidas.');return refresh();})
      .catch(error=>notify(error.message));
    return;
  }
  const chargeButton=e.target.closest('[data-delete-charge]');
  if (chargeButton) {
    const series=chargeButton.dataset.series==='true';
    if (!confirm(series ? 'Excluir esta compra manual e todas as parcelas lançadas junto com ela?' : 'Excluir esta compra manual?')) return;
    api(`card-charges/${chargeButton.dataset.deleteCharge}?series=${series}`,{method:'DELETE'}).then(()=>{notify('Compra excluída.');return refresh();}).catch(error=>notify(error.message));
    return;
  }
  const button=e.target.closest('[data-action]');
  if (!button) return;
  const {action,resource,id}=button.dataset;
  if (action==='rule') {
    const transaction=state.transactions.find(t=>t.id===id);
    if (!transaction) return;
    openEditor('category-rules');
    $('#editor-form [name=pattern]').value=transaction.description;
    $('#editor-form [name=categoryId]').value=transaction.categoryId || '';
    return;
  }
  if (action==='delete') requestDelete(resource,id); else openEditor(resource,id,button.dataset.cardId,button.dataset.type);
});
$('#primary-action').addEventListener('click',()=>openEditor(['accounts','categories','investments'].includes(state.view) ? state.view : 'transactions'));
$('#cancel-editor').onclick=$('#close-editor').onclick=()=>{if(!saving) $('#editor').close();};
$('#cancel-delete').onclick=()=>{if(!saving) $('#delete-dialog').close();};
[$('#editor'),$('#delete-dialog')].forEach(dialog=>dialog.addEventListener('cancel',e=>{if(saving)e.preventDefault();}));
$('#retry').onclick=refresh;
$('#month').addEventListener('change',()=>{if(!/^\d{4}-\d{2}$/.test($('#month').value))$('#month').value=localDate().slice(0,7);refresh();});
function moveMonth(delta) {
  const [year,month]=$('#month').value.split('-').map(Number);
  const date=new Date(year,month-1+delta,1);
  if(date.getFullYear()<1900 || date.getFullYear()>9999)return;
  $('#month').value=localDate(date).slice(0,7);refresh();
}
$('#previous-month').onclick=()=>moveMonth(-1);
$('#next-month').onclick=()=>moveMonth(1);
$('#account-filter').onchange=e=>{state.account=e.target.value;render();};
let swipeStart=null;
document.querySelector('main').addEventListener('touchstart',event=>{
  if (!window.matchMedia('(max-width: 620px)').matches || event.touches.length!==1 || $('#editor').open || $('#delete-dialog').open) return;
  swipeStart={x:event.touches[0].clientX,y:event.touches[0].clientY};
},{passive:true});
document.querySelector('main').addEventListener('touchend',event=>{
  if (!swipeStart || !window.matchMedia('(max-width: 620px)').matches || !event.changedTouches.length) {swipeStart=null;return;}
  const dx=event.changedTouches[0].clientX-swipeStart.x;
  const dy=event.changedTouches[0].clientY-swipeStart.y;
  swipeStart=null;
  if (Math.abs(dx)<70 || Math.abs(dx)<Math.abs(dy)*1.35) return;
  const primaryViews=['overview','transactions','more'];
  const moreViews=['accounts','categories','credit-cards','pluggy','android','pending'];
  const current=moreViews.includes(state.view)?2:primaryViews.indexOf(state.view);
  const next=current+(dx<0?1:-1);
  if (next>=0 && next<primaryViews.length) location.hash=primaryViews[next];
},{passive:true});
window.addEventListener('hashchange',setView);
$('.skip-link').addEventListener('click',event=>{event.preventDefault();$('#content').focus();});
setView();initializeAuth();
