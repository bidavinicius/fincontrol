'use strict';

const investmentTypes = {FIXED_INCOME:'Renda fixa',EQUITY:'Ações / FIIs',ETF:'ETF',MUTUAL_FUND:'Fundo de investimento',SECURITY:'Previdência / título',COE:'COE',OTHER:'Outro'};
let syncPollTimer;
let installPrompt;

function renderCategoryRules() {
  const rules=state['category-rules'];
  return `<section class="panel rules-panel"><div class="panel-header"><div><h2>Regras por estabelecimento</h2><p>Ex.: PADARIA CENTRAL → Alimentação. Você decide como classificar.</p></div><button class="secondary" data-action="new" data-resource="category-rules">Nova regra</button></div>
    <p class="form-hint">As regras preenchem somente lançamentos sem categoria e respeitam receita/despesa. A frase mais específica tem prioridade. Você pode editar uma categoria manualmente sem que a sincronização substitua sua escolha.</p>
    ${rules.length?`<div class="rule-list">${rules.map(rule=>`<div class="rule-row"><div><strong>${escapeHtml(rule.pattern)}</strong><p>→ ${escapeHtml(state.categories.find(c=>c.id===rule.categoryId)?.name || 'Categoria')} · ${rule.type==='EXPENSE'?'Despesa':'Receita'}</p></div>${actions('category-rules',rule.id)}</div>`).join('')}</div>`:'<p class="muted">Nenhuma regra criada. Use “Nova regra” ou o ícone de regra ao lado de um lançamento.</p>'}
    <button id="apply-rules" class="primary" ${!rules.length?'disabled':''}>Aplicar aos sem categoria</button><p class="form-hint">Este botão aplica suas regras a todo o histórico sem categoria, em todas as contas e meses. Não altera valores nem substitui categorias existentes.</p></section>`;
}

document.addEventListener('click',async event=>{
  const button=event.target.closest('#apply-rules');
  if (!button || button.disabled) return;
  button.disabled=true;
  try {
    const result=await api('category-rules/apply',{method:'POST'});
    await refresh();notify(`${result.categorized} lançamentos categorizados. Categorias existentes preservadas.`);
  } catch(error) {notify(error.message);button.disabled=false;}
});

function renderInvestments() {
  const investments = state.investments;
  const known = investments.filter(i=>i.investedAmount!==null);
  const total = sum(investments,'currentValue');
  const cost = sum(known,'investedAmount');
  const gain = sum(known,'gain');
  const percentage = cost ? gain / cost * 100 : null;
  const cards = [
    ['Valor da carteira',money(total),'Posições cadastradas em reais','featured'],
    ['Total aplicado conhecido',money(cost),`${known.length} de ${investments.length} posições com custo informado`,''],
    ['Ganho / perda',known.length?money(gain):'—','Somente posições com custo conhecido',''],
    ['Rentabilidade simples',percentage===null?'—':`${percentage.toFixed(2).replace('.',',')}%`,'Não anualizada; não inclui proventos','']
  ];
  const groups = Object.entries(investmentTypes).map(([type,label])=>({label,total:sum(investments.filter(i=>i.type===type),'currentValue')})).filter(g=>g.total>0);
  return `<section class="stats">${cards.map(([title,value,note,style])=>`<article class="stat ${style}"><div class="stat-top">${title}<span class="stat-icon">${icon('chart')}</span></div><div class="stat-value">${value}</div><p class="stat-note">${note}</p></article>`).join('')}</section>
    <p class="investment-note">Posições de investimento são acompanhadas separadamente do saldo das contas. Não cadastre a mesma posição manualmente e via Meu Pluggy.</p>
    ${groups.length?`<section class="panel allocation"><div class="panel-header"><h2>Distribuição da carteira</h2><span class="pill">${investments.length} posições</span></div><div class="allocation-grid">${groups.map((g,index)=>`<div class="category-row"><div class="category-meta"><span>${g.label}</span><strong>${money(g.total)}</strong></div><div class="track"><div style="width:${g.total/total*100}%;background:${['#56866d','#82a180','#b3bc8c','#baa48b'][index%4]}"></div></div></div>`).join('')}</div></section>`:''}
    ${investments.length?`<div class="cards">${investments.map(i=>`<article class="account-card investment-card"><div class="card-top"><span class="stat-icon">${icon('chart')}</span><span class="pill">${investmentTypes[i.type] || 'Outro'}</span></div><h3>${escapeHtml(i.name)}</h3><small>${escapeHtml(i.code || 'Sem código')} · ${escapeHtml(i.institution)}</small><div class="stat-value">${money(i.currentValue)}</div><div class="investment-details"><span>Aplicado<strong>${i.investedAmount===null?'Não informado':money(i.investedAmount)}</strong></span><span>Ganho / perda<strong class="${Number(i.gain)>=0?'positive':'negative'}">${i.gain===null?'—':money(i.gain)}</strong></span><span>Quantidade<strong>${i.quantity===null?'—':new Intl.NumberFormat('pt-BR',{maximumFractionDigits:8}).format(i.quantity)}</strong></span><span>Referência<strong>${dateLabel(i.referenceDate)}</strong></span></div><div class="actions">${actions('investments',i.id)}</div></article>`).join('')}</div>`:`<section class="panel">${empty('Construa sua visão de futuro.','Cadastre uma posição de investimento ou importe seus dados pelo Meu Pluggy.','<button class="primary" data-action="new" data-resource="investments">Novo investimento</button>')}</section>`}`;
}

function investmentForm(item) {
  return input('Nome do investimento','name',item.name,'required maxlength="180" placeholder="Ex.: Tesouro IPCA+, PETR4 ou CDB"',true)
    +input('Código / ticker (opcional)','code',item.code,'maxlength="80"')
    +select('Tipo de investimento','type',investmentTypes,item.type || 'FIXED_INCOME')
    +input('Instituição / corretora','institution',item.institution,'required maxlength="100"',true)
    +input('Total aplicado (R$, opcional)','investedAmount',item.investedAmount ?? '', 'type="number" step="0.01" min="0" max="999999999999.99" inputmode="decimal"')
    +input('Valor atual total (R$)','currentValue',item.currentValue ?? '', 'required type="number" step="0.01" min="0" max="999999999999.99" inputmode="decimal"')
    +input('Quantidade / cotas (opcional)','quantity',item.quantity ?? '', 'type="number" step="0.00000001" min="0" max="999999999999" inputmode="decimal"')
    +input('Data de referência','referenceDate',item.referenceDate || localDate(),'type="date" required min="1900-01-01" max="9999-12-31"')
    +'<p class="form-hint full">Informe valores totais, não preços por cota. Se não souber o custo, deixe “Total aplicado” vazio: a rentabilidade ficará indisponível. Este cadastro não cria uma transferência bancária nem calcula impostos.</p>';
}

function renderPluggy() {
  const status = state.pluggy || {};
  const running = status.state === 'RUNNING';
  const last = status.lastSync ? new Date(status.lastSync).toLocaleString('pt-BR') : 'Ainda não sincronizado';
  return `<section class="panel integration-hero"><span class="integration-symbol">${icon('arrows')}</span><div><span class="pill">USO PESSOAL · CONECTOR 200</span><h2>Meu Pluggy</h2><p>Suas contas, lançamentos bancários e investimentos autorizados, em um só lugar.</p></div><span class="status-badge ${status.configured?'positive':''}">${status.configured?'Configurado':'Aguardando configuração'}</span></section>
    <div class="dashboard-grid"><section class="panel"><div class="panel-header"><h2>Conectar suas finanças</h2></div><ol class="setup-steps"><li><strong>Conecte seus bancos no Meu Pluggy</strong><p>Crie sua conta gratuita e autorize cada instituição pelo fluxo oficial do banco.</p><a href="https://meu.pluggy.ai" target="_blank" rel="noopener noreferrer" class="text-button">Abrir Meu Pluggy ↗</a></li><li><strong>Crie uma aplicação de desenvolvimento</strong><p>No Dashboard, inclua o conector MeuPluggy e use o Demo para autorizá-lo uma vez por banco. Copie os Item IDs dessas conexões.</p><a href="https://dashboard.pluggy.ai" target="_blank" rel="noopener noreferrer" class="text-button">Abrir Dashboard ↗</a></li><li><strong>Configure no seu computador</strong><p>Na pasta do FinControl, execute os comandos abaixo. O assistente solicita as credenciais de forma oculta e as salva somente no servidor.</p><code>python3 scripts/setup_pluggy.py</code><code>bash start.sh</code></li></ol></section>
    <section class="panel"><div class="panel-header"><h2>Sincronização</h2><span class="pill">Somente leitura na Pluggy</span></div><p class="muted">Última importação: ${escapeHtml(last)}</p><p class="sync-message ${status.state==='ERROR'?'negative':''}" role="status">${escapeHtml(status.message || 'Após configurar, importe as informações já disponíveis na sua conta Meu Pluggy.')}</p><button id="sync-pluggy" class="primary" ${!status.configured || running?'disabled':''}>${icon('arrows')}${running?'Sincronizando…':'Sincronizar agora'}</button>${status.result?`<div class="sync-summary"><strong>${status.result.accounts}</strong> contas · <strong>${status.result.transactions}</strong> lançamentos · <strong>${status.result.creditCards ?? 0}</strong> cartões · <strong>${status.result.cardBills ?? 0}</strong> faturas<p>${status.result.removed} registros antigos reconciliados no espelho local.</p></div>${status.result.warnings.map(w=>`<p class="form-hint warning-note">${escapeHtml(w)}</p>`).join('')}`:''}<p class="form-hint sync-footnote">O Meu Pluggy atualiza os bancos diariamente. Este botão importa o que já está disponível; não força uma nova consulta ao banco. A primeira leitura pode demorar alguns minutos.</p></section></div>
    <section class="panel"><h2>Como seus dados são tratados</h2><p class="muted sync-footnote">Importamos contas correntes em BRL, lançamentos bancários disponíveis dos últimos 12 meses, cartões de crédito com suas faturas, vencimentos, limites e compras, e posições de investimento autorizadas. Cada fatura conta como despesa no mês em que fecha. Você pode categorizar um lançamento bancário importado sem alterar seu valor. Credenciais nunca são retornadas pela API do FinControl.</p></section>`;
}

function scheduleSyncPoll() {
  clearTimeout(syncPollTimer);
  syncPollTimer = setTimeout(async()=>{
    if (!authSession?.authenticated) return;
    try {
      state.pluggy = await api('integrations/pluggy/status');
      if (state.view==='pluggy') render();
      if (state.pluggy.state==='RUNNING') scheduleSyncPoll();
      else {notify(state.pluggy.message || 'Sincronização encerrada.');await refresh();}
    } catch (error) {notify(error.message);}
  },2500);
}

function renderAndroid() {
  const standalone = window.matchMedia('(display-mode: standalone)').matches;
  return `<section class="panel integration-hero"><span class="integration-symbol">${icon('download')}</span><div><span class="pill">PROGRESSIVE WEB APP</span><h2>Seu FinControl no Android</h2><p>A mesma aplicação, com ícone próprio e navegação adaptada ao toque.</p></div></section>
    <div class="dashboard-grid"><section class="panel"><h2>${standalone?'Aplicativo instalado':'Instalar pelo Chrome'}</h2><p class="muted sync-footnote">No Android, abra o endereço seguro do seu FinControl no Chrome e toque em ⋮ → Adicionar à tela inicial → Instalar. Quando o navegador permitir, o botão abaixo abre a instalação.</p><button class="primary" id="install-pwa" ${!installPrompt || standalone?'disabled':''}>${standalone?'Já está em modo aplicativo':'Instalar FinControl'}</button><p class="form-hint sync-footnote">${window.isSecureContext?'Esta página está em um contexto seguro.':'Para instalar, acesse por HTTPS ou pelo encaminhamento USB em localhost.'} A instalação depende do Chrome e precisa ser concluída por você.</p></section>
    <section class="panel"><h2>Conectar ao seu computador</h2><p class="muted sync-footnote">O servidor e o PostgreSQL continuam no computador. O celular precisa conseguir acessá-los; “localhost” no celular se refere ao próprio celular.</p><ol class="setup-steps"><li><strong>Por cabo USB, sem abrir a rede</strong><p>Instale Android Platform Tools, ative a depuração USB, conecte o celular e autorize seu computador no telefone. Execute:</p><code>adb reverse tcp:8080 tcp:8080</code><p>Abra <strong>http://localhost:8080</strong> no Chrome do Android. Mantenha o cabo conectado.</p></li><li><strong>Sem cabo, por uma rede privada</strong><p>Use Tailscale no computador e no Android com sua conta pessoal e acesso restrito aos seus dispositivos. No computador:</p><code>tailscale serve --bg http://127.0.0.1:8080</code><p>Abra a URL HTTPS informada pelo Tailscale no Chrome do celular. Não use publicação pública (Funnel).</p></li></ol></section></div><section class="panel"><h2>Quando estiver sem conexão</h2><p class="muted sync-footnote">A interface pode abrir, mas consultas e gravações exigem conexão com o servidor. Seus dados financeiros não são armazenados no cache offline. O computador precisa permanecer ligado para você usar o aplicativo pelo celular.</p></section>`;
}

function renderMore() {
  const items = [
    ['#pending','bell',`Pendências${state.pending.length ? ` (${state.pending.length})` : ''}`,'Compras manuais parecidas com compras importadas.'],
    ['#accounts','wallet','Contas correntes','Saldos usados na visão geral.'],
    ['#credit-cards','card','Cartões','Faturas, vencimentos e compras sincronizados.'],
    ['#categories','tag','Categorias','Organize receitas, despesas e regras.'],
    ['#pluggy','link','Meu Pluggy','Conecte e sincronize seus bancos.'],
  ];
  let theme = '';
  try { theme = localStorage.getItem('fincontrol-theme') || ''; } catch (_) { /* optional */ }
  const themes = [['','Sistema'],['light','Claro'],['dark','Escuro']];
  return `<nav class="menu-cards" aria-label="Mais opções">${items.map(([href,symbol,title,text])=>`<a class="menu-card" href="${href}"><span class="menu-icon">${icon(symbol)}</span><span><strong>${title}</strong><small>${text}</small></span><span class="menu-arrow">${icon('chevron')}</span></a>`).join('')}</nav>
    <section class="settings-row"><span><strong>Tema</strong><small>Aparência do FinControl neste aparelho.</small></span><div class="segmented" role="radiogroup" aria-label="Tema">${themes.map(([value,label])=>`<button type="button" role="radio" aria-checked="${theme===value}" class="${theme===value?'active':''}" data-theme-choice="${value}">${label}</button>`).join('')}</div></section>
    <button type="button" class="secondary logout-menu" data-logout>Sair</button>`;
}

document.addEventListener('click',async event=>{
  const themeButton=event.target.closest('[data-theme-choice]');
  if (themeButton) {
    const value=themeButton.dataset.themeChoice;
    try { if (value) localStorage.setItem('fincontrol-theme',value); else localStorage.removeItem('fincontrol-theme'); } catch (_) { /* optional */ }
    if (value) document.documentElement.dataset.theme=value; else delete document.documentElement.dataset.theme;
    render();
    return;
  }
  if (event.target.closest('[data-logout]')) { $('#logout-button').click(); return; }
  if (event.target.closest('#sync-pluggy')) {
    const button=event.target.closest('button');button.disabled=true;
    try {state.pluggy=await api('integrations/pluggy/sync',{method:'POST'});render();scheduleSyncPoll();}
    catch(error){notify(error.message);button.disabled=false;}
  }
  if (event.target.closest('#install-pwa') && installPrompt) {
    await installPrompt.prompt();
    await installPrompt.userChoice;
    installPrompt=null;
    if(state.view==='android')render();
  }
});
