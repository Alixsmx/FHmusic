// Trzyma samą aplikację, żeby otwierała się bez internetu. Muzyki nie dotyka.
const C = 'fh-1.1.3', PLIKI = ['./', 'app.js', 'styl.css', 'anybody.ttf', 'manifest.webmanifest', 'img/ikona-192.png'];
addEventListener('install', e => e.waitUntil(caches.open(C).then(c => c.addAll(PLIKI)).then(() => skipWaiting())));
addEventListener('activate', e => e.waitUntil(caches.keys().then(k => Promise.all(k.filter(x => x !== C).map(x => caches.delete(x)))).then(() => clients.claim())));
addEventListener('fetch', e => {
  const u = new URL(e.request.url);
  if (e.request.method !== 'GET' || u.origin !== location.origin) return;
  e.respondWith(fetch(e.request).then(r => { if (r.ok && !u.pathname.includes('/img/')) { const k = r.clone(); caches.open(C).then(c => c.put(e.request, k)); } return r; }).catch(() => caches.match(e.request, { ignoreSearch: true })));
});
