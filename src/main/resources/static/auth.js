'use strict';
let authSession = null;
let csrfToken = null;
let loginBusy = false;
let authEpoch = 0;
let logoutPending = false;
try { logoutPending = sessionStorage.getItem('fincontrol-logout-pending') === 'true'; } catch (_) { /* Session storage is optional. */ }

function setLogoutPending(value) {
  logoutPending = value;
  try { if (value) sessionStorage.setItem('fincontrol-logout-pending','true'); else sessionStorage.removeItem('fincontrol-logout-pending'); } catch (_) { /* No credentials are stored here. */ }
}

async function authRequest(path, options = {}) {
  const response = await fetch(`/api/auth/${path}`, {...options, credentials:'same-origin', cache:'no-store', signal:AbortSignal.timeout(15000)});
  const data = await response.json().catch(()=>({}));
  if (!response.ok) throw new Error(data.message || 'Não foi possível verificar o acesso. Tente novamente.');
  return data;
}

function lockApplication(message = '') {
  authEpoch++;
  authSession = null;
  csrfToken = null;
  state.request++;
  state.ready = false;
  for (const key of ['accounts','categories','category-rules','transactions','investments','credit-cards','pending']) state[key] = [];
  state.planning = null; state.pluggy = null;
  state.account = ''; state.search = ''; state.type = '';
  clearTimeout(syncPollTimer);
  clearTimeout(toastTimer);
  document.querySelectorAll('dialog[open]').forEach(dialog=>dialog.close());
  editing = null; deleting = null;
  $('#form-fields').replaceChildren();
  $('#delete-description').textContent = '';
  $('#content').replaceChildren();
  $('#account-filter').innerHTML = '<option value="">Todas as contas</option>';
  $('#toast').hidden = true;
  $('#toast').textContent = '';
  $('#app-shell').hidden = true;
  $('#auth-screen').hidden = false;
  $('#login-form').hidden = false;
  document.body.classList.add('auth-locked');
  if (message) $('#auth-description').textContent = message;
}

async function initializeAuth() {
  const epoch = ++authEpoch;
  $('#auth-retry').hidden = true;
  try {
    if (logoutPending) {
      $('#login-form').hidden = true;
      const logoutToken = await authRequest('csrf');
      await authRequest('logout',{method:'POST',headers:{[logoutToken.headerName]:logoutToken.token}});
      setLogoutPending(false);
    }
    const status = await authRequest('status');
    const token = await authRequest('csrf');
    if (epoch !== authEpoch) return;
    csrfToken = token;
    if (status.authenticated) {
      authSession = status;
      $('#auth-screen').hidden = true;
      $('#app-shell').hidden = false;
      document.body.classList.remove('auth-locked');
      setView();
      await refresh();
    } else {
      lockApplication();
      $('#setup-access').hidden = status.configured;
      $('#login-form').hidden = !status.configured;
      $('#auth-description').textContent = status.configured ? 'Entre com seu usuário e senha para acompanhar suas finanças.' : 'Falta só configurar seu acesso. Seus dados estão protegidos até lá.';
      $('#auth-retry').hidden = status.configured;
    }
  } catch (error) {
    if (epoch !== authEpoch) return;
    lockApplication(logoutPending ? 'Saída pendente: reconecte para encerrar a sessão no servidor. Seus dados foram ocultados neste dispositivo.' : 'Não foi possível conectar ao servidor. Verifique se o FinControl está em execução.');
    $('#login-form').hidden = true;
    $('#auth-retry').hidden = false;
  }
}

document.querySelector('#login-form').addEventListener('submit', async event=>{
  event.preventDefault();
  if (loginBusy || logoutPending) return;
  loginBusy = true;
  $('#login-button').disabled = true;
  $('#login-error').hidden = true;
  const form = new FormData(event.target);
  const body = new URLSearchParams({username:form.get('username'),password:form.get('password')});
  try {
    csrfToken = await authRequest('csrf');
    await authRequest('login',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded',[csrfToken.headerName]:csrfToken.token},body});
    event.target.reset();
    await initializeAuth();
  } catch (error) {
    $('#login-error').textContent = error.message;
    $('#login-error').hidden = false;
    event.target.elements.password.value = '';
  } finally { loginBusy=false; $('#login-button').disabled=false; }
});
document.querySelector('#auth-retry').addEventListener('click',initializeAuth);
document.querySelector('#logout-button').addEventListener('click',async()=>{
  $('#logout-button').disabled = true;
  setLogoutPending(true);
  lockApplication('Encerrando sua sessão…');
  try { await initializeAuth(); } finally { $('#logout-button').disabled=false; }
});
window.addEventListener('pageshow',event=>{if(event.persisted){lockApplication();initializeAuth();}});
