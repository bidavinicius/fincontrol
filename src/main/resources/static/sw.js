'use strict';
const CACHE = 'fincontrol-shell-v17';
const SHELL = ['/', '/index.html', '/styles.css', '/theme.js', '/auth.js', '/app.js', '/features.js', '/pwa.js', '/icon.svg', '/icon-192.png', '/icon-512.png', '/manifest.webmanifest'];
self.addEventListener('install', event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(SHELL)).then(() => self.skipWaiting()));
});
self.addEventListener('activate', event => {
  event.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(key => key.startsWith('fincontrol-shell-') && key !== CACHE).map(key => caches.delete(key)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', event => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== 'GET' || url.origin !== self.location.origin) return;
  // Financial data and downloads are never written to Cache Storage.
  if (url.pathname.startsWith('/api/')) {
    event.respondWith(fetch(request).catch(() => new Response(JSON.stringify({message:'Sem conexão com o servidor. Reconecte para consultar ou alterar suas finanças.'}), {
      status:503, headers:{'Content-Type':'application/json','Cache-Control':'no-store'}
    })));
    return;
  }
  if (!SHELL.includes(url.pathname)) return;
  event.respondWith(fetch(request).then(response => {
    if (response.ok) {
      const copy = response.clone();
      event.waitUntil(caches.open(CACHE).then(cache => cache.put(request, copy)));
    }
    return response;
  }).catch(() => caches.match(request).then(cached => cached || new Response('Interface indisponível offline.',{status:503}))));
});
