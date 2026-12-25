// Só para o aplicativo abrir sem internet, com a lista de nomes. As letras nunca passam por aqui.
const NOME = 'cifras-1';
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(clients.claim()));
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url);
  // O modelo de voz já é guardado pelo próprio reconhecedor.
  if (e.request.method !== 'GET' || u.origin !== location.origin || u.pathname.endsWith('.tar.gz')) return;
  e.respondWith((async () => {
    const guardados = await caches.open(NOME);
    try {
      const r = await fetch(e.request, { cache: 'no-cache' });
      if (r.ok) e.waitUntil(guardados.put(e.request, r.clone()));
      return r;
    } catch (erro) {
      const g = await guardados.match(e.request, { ignoreSearch: true });
      if (g) return g;
      throw erro;
    }
  })());
});
