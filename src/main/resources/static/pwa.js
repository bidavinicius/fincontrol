'use strict';
if ('serviceWorker' in navigator && window.isSecureContext) {
  navigator.serviceWorker.register('/sw.js').catch(() => {
    // The online app remains usable when installation/offline support is unavailable.
  });
}
window.addEventListener('beforeinstallprompt', event => {
  event.preventDefault();
  installPrompt = event;
  if (state.view === 'android') render();
});
window.addEventListener('appinstalled', () => {
  installPrompt = null;
  notify('FinControl instalado.');
  if (state.view === 'android') render();
});
window.addEventListener('online', () => initializeAuth());
window.addEventListener('offline', () => {
  $('#connection').textContent = 'Sem conexão';
  $('#content').hidden = true;
  $('#primary-action').disabled = true;
  $('#error-banner span').textContent = 'Sem conexão. Reconecte ao servidor para consultar ou alterar suas finanças.';
  $('#error-banner').hidden = false;
});
