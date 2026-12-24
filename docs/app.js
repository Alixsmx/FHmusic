// FH Music w przeglądarce. Utwory z YouTube gra oficjalny odtwarzacz YouTube,
// własne pliki gra przeglądarka. Biblioteka zostaje na tym urządzeniu.
const $ = s => document.querySelector(s);
const czytaj = (k, d) => { try { return JSON.parse(localStorage.getItem('fh.' + k)) ?? d; } catch { return d; } };
const zapisz = (k, v) => { try { localStorage.setItem('fh.' + k, JSON.stringify(v)); } catch { powiedz('Brak miejsca na zapis'); } };
let utwory = czytaj('utwory', []), statystyki = czytaj('statystyki', {}), karta = 'biblioteka';
let kolejka = [], obecny = null, gra = false, losowo = false, powtarzaj = false, yt = null, ytGotowe = null, ciagnie = false;
const audio = new Audio(), adresy = new Map();

function el(nazwa, wlasciwosci = {}, ...dzieci) { const e = Object.assign(document.createElement(nazwa), wlasciwosci); e.append(...dzieci); return e; }
let dymekCzas; function powiedz(t) { const d = $('#dymek'); d.textContent = t; d.hidden = false; clearTimeout(dymekCzas); dymekCzas = setTimeout(() => d.hidden = true, 3200); }
const mmss = s => { s = Math.max(0, Math.floor(s || 0)); return Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0'); };
const okladka = u => u.typ === 'yt' ? `https://i.ytimg.com/vi/${u.id}/mqdefault.jpg` : 'img/ikona-192.png';

// ── Pliki z urządzenia (IndexedDB) ──
const baza = new Promise((ok, zle) => { const r = indexedDB.open('fh', 1); r.onupgradeneeded = () => r.result.createObjectStore('pliki'); r.onsuccess = () => ok(r.result); r.onerror = () => zle(r.error); });
const naBazie = async (tryb, co) => { const t = (await baza).transaction('pliki', tryb), r = co(t.objectStore('pliki')); return new Promise((ok, zle) => { t.oncomplete = () => ok(r.result); t.onerror = t.onabort = () => zle(t.error); }); };

// ── Odtwarzacz YouTube ──
function youtube() {
  return ytGotowe ??= new Promise((ok, zle) => {
    window.onYouTubeIframeAPIReady = () => { yt = new YT.Player('yt', { width: '100%', height: '100%', playerVars: { playsinline: 1, rel: 0, origin: location.origin }, events: { onReady: () => ok(yt), onStateChange: stanYt, onError: () => { powiedz('Tego utworu nie można odtworzyć poza YouTube'); if (kolejka.length > 1) setTimeout(() => skok(1), 1500); } } }); };
    const s = el('script', { src: 'https://www.youtube.com/iframe_api' }); s.onerror = () => { ytGotowe = null; s.remove(); zle(new Error('brak sieci')); }; document.head.append(s);
  });
}
function stanYt(e) {
  if (obecny?.typ !== 'yt') return;
  if (e.data === 0) return koniec();
  if (e.data === 1 || e.data === 2) ustawGra(e.data === 1);
  if (e.data === 1) { const d = yt.getVideoData?.(); if (d?.title && obecny.id === d.video_id && obecny.bezNazwy) { Object.assign(obecny, { tytul: d.title, autor: d.author || '', bezNazwy: false }); zapisz('utwory', utwory); pokaz(); rysuj(); } }
}

// ── Granie ──
async function zagraj(u, lista) {
  if (lista) kolejka = [...lista];
  obecny = u; ustawGra(false); pokaz(); rysuj();
  if (matchMedia('(max-width:899px)').matches && lista) document.body.classList.add('pelny');
  try {
    if (u.typ === 'yt') { audio.pause(); const p = await youtube(); if (obecny === u) p.loadVideoById(u.id); }
    else {
      yt?.pauseVideo?.();
      if (!adresy.has(u.id)) { const plik = await naBazie('readonly', s => s.get(u.id)); if (!plik) return powiedz('Nie ma już tego pliku'); adresy.set(u.id, URL.createObjectURL(plik)); }
      if (obecny !== u) return; audio.src = adresy.get(u.id); await audio.play();
    }
  } catch (e) { if (e.name !== 'AbortError') powiedz(navigator.onLine ? 'Nie udało się odtworzyć' : 'Brak internetu'); }
}
function przelacz() { if (!obecny) { const l = widoczne(); return l.length ? zagraj(l[0], l) : powiedz('Najpierw dodaj utwór'); } if (obecny.typ === 'yt') gra ? yt?.pauseVideo() : yt?.playVideo(); else gra ? audio.pause() : audio.play(); }
function skok(o) {
  if (!obecny || !kolejka.length) return;
  if (o < 0 && pozycja().t > 4) return przewin(0);
  const i = kolejka.findIndex(x => x.id === obecny.id);
  let n = losowo && kolejka.length > 1 ? (i + 1 + Math.floor(Math.random() * (kolejka.length - 1))) % kolejka.length : (i + o + kolejka.length) % kolejka.length;
  zagraj(kolejka[n]);
}
function koniec() { if (powtarzaj) { przewin(0); obecny.typ === 'yt' ? yt.playVideo() : audio.play(); } else if (losowo || kolejka.findIndex(x => x.id === obecny.id) < kolejka.length - 1) skok(1); else ustawGra(false); }
const pozycja = () => obecny?.typ === 'yt' ? { t: yt?.getCurrentTime?.() || 0, d: yt?.getDuration?.() || 0 } : { t: audio.currentTime || 0, d: audio.duration || 0 };
function przewin(s) { obecny?.typ === 'yt' ? yt?.seekTo(s, true) : audio.currentTime = s; }
function ustawGra(x) { gra = x; $('#ikonaGraj').setAttribute('d', x ? 'M6.500 4.500h4v15h-4zM13.500 4.500h4v15h-4z' : 'M7 4.500v15L20 12z'); $('#graj').setAttribute('aria-label', x ? 'Pauza' : 'Odtwórz'); if ('mediaSession' in navigator) navigator.mediaSession.playbackState = x ? 'playing' : 'paused'; }
audio.onplay = () => obecny?.typ === 'plik' && ustawGra(true); audio.onpause = () => obecny?.typ === 'plik' && ustawGra(false); audio.onended = () => koniec();
function pokaz() {
  const u = obecny; if (!u) return;
  $('#tytul').textContent = u.tytul; $('#autor').textContent = u.autor; document.title = u.tytul + ' · FH Music';
  const plik = u.typ === 'plik'; $('#okladka').hidden = !plik; $('#okladka').src = plik ? 'img/ikona-512.png' : '';
  const m = $('#mini'); m.hidden = false; m.querySelector('img').src = okladka(u); m.querySelector('span').textContent = u.tytul;
  if ('mediaSession' in navigator) navigator.mediaSession.metadata = new MediaMetadata({ title: u.tytul, artist: u.autor, artwork: [{ src: new URL(okladka(u), location.href).href }] });
}
if ('mediaSession' in navigator) for (const [a, f] of [['play', przelacz], ['pause', przelacz], ['nexttrack', () => skok(1)], ['previoustrack', () => skok(-1)]]) try { navigator.mediaSession.setActionHandler(a, f); } catch {}
let licznik = 0;
setInterval(() => {
  const { t, d } = pozycja(); $('#teraz').textContent = mmss(t); $('#calosc').textContent = mmss(d); if (!ciagnie) $('#pasek').value = d ? t / d * 1000 : 0;
  if (!gra || !obecny) return;
  const dzis = new Date().toLocaleDateString('sv'), s = statystyki[dzis] ??= {}; s[obecny.id] = (s[obecny.id] || 0) + 1; if (++licznik % 10 === 0) zapisz('statystyki', statystyki);
}, 1000);
addEventListener('pagehide', () => zapisz('statystyki', statystyki));

// ── Dodawanie ──
function rozbierz(tekst) {
  let u; try { u = new URL(tekst.match(/https?:\/\/\S+/)?.[0] ?? tekst); } catch { return /^[\w-]{11}$/.test(tekst) ? { film: tekst } : {}; }
  const h = u.hostname.replace(/^(www|m|music)\./, ''), c = u.pathname.split('/').filter(Boolean);
  if (h !== 'youtube.com' && h !== 'youtu.be') return {};
  const film = h === 'youtu.be' ? c[0] : u.searchParams.get('v') || (['shorts', 'embed', 'live'].includes(c[0]) ? c[1] : null);
  return { film: /^[\w-]{11}$/.test(film || '') ? film : null, lista: u.searchParams.get('list') };
}
function wstaw(nowe) { const mam = new Set(utwory.map(u => u.id)), dodane = nowe.filter(u => !mam.has(u.id)); utwory = [...dodane, ...utwory]; zapisz('utwory', utwory); rysuj(); return dodane.length; }
const nowyYt = id => ({ id, typ: 'yt', tytul: 'Utwór z YouTube', autor: 'Nazwa pojawi się po włączeniu', bezNazwy: true });
async function nazwij(u) { try { const r = await fetch(`https://www.youtube.com/oembed?format=json&url=${encodeURIComponent('https://www.youtube.com/watch?v=' + u.id)}`); if (!r.ok) return; const d = await r.json(); Object.assign(u, { tytul: d.title, autor: d.author_name, bezNazwy: false }); } catch {} }
$('#formularz').onsubmit = async e => {
  e.preventDefault(); const pole = $('#link'), { film, lista } = rozbierz(pole.value.trim());
  if (film) { const u = nowyYt(film), n = wstaw([u]); pole.value = ''; if (!n) return powiedz('Ten utwór już tu jest'); powiedz('Dodano'); await nazwij(u); zapisz('utwory', utwory); rysuj(); if (obecny === u) pokaz(); return; }
  if (lista) {
    powiedz('Wczytuję playlistę…'); pole.value = '';
    try {
      const p = await youtube(); p.cuePlaylist({ listType: 'playlist', list: lista }); let ids = null;
      for (let i = 0; i < 40 && !ids?.length; i++) { await new Promise(r => setTimeout(r, 250)); ids = p.getPlaylist?.(); }
      if (!ids?.length) return powiedz('Ta playlista jest prywatna albo pusta');
      const nowe = ids.map(nowyYt), n = wstaw(nowe); powiedz('Dodano utwory: ' + n);
      for (let i = 0; i < nowe.length; i += 6) { await Promise.all(nowe.slice(i, i + 6).map(nazwij)); zapisz('utwory', utwory); rysuj(); }
    } catch { powiedz('Nie udało się wczytać playlisty'); }
    return;
  }
  powiedz('To nie jest link do utworu ani playlisty z YouTube');
};
$('#pliki').onchange = async e => {
  const nowe = [];
  for (const f of e.target.files) { const id = `plik-${f.name}-${f.size}`; try { await naBazie('readwrite', s => s.put(f, id)); const [a, ...r] = f.name.replace(/\.[^.]+$/, '').split(' - '); nowe.push({ id, typ: 'plik', tytul: r.length ? r.join(' - ') : a, autor: r.length ? a : 'Plik z urządzenia' }); } catch { powiedz('Brak miejsca na pliki'); break; } }
  e.target.value = ''; if (nowe.length) powiedz('Dodano pliki: ' + wstaw(nowe));
};

// ── Widok ──
const widoczne = () => { const f = $('#filtr').value.trim().toLowerCase(); return utwory.filter(u => (karta !== 'polubione' || u.lubie) && (u.tytul + ' ' + u.autor).toLowerCase().includes(f)); };
function rysuj() {
  const t = $('#tresc'); $('#dodaj').hidden = karta === 'replay'; $('#filtr').hidden = !utwory.length;
  if (karta === 'replay') return t.replaceChildren(...replay());
  const lista = widoczne();
  if (!lista.length) { const [a, b] = utwory.length ? (karta === 'polubione' ? ['Jeszcze nic nie polubione', 'Dotknij serca przy utworze, a trafi tutaj.'] : ['Nic nie pasuje', 'Spróbuj innego słowa.']) : ['Zacznij od jednego linku', 'Skopiuj link do utworu lub playlisty z YouTube Music i wklej go wyżej. Możesz też dodać własne pliki z muzyką.']; return t.replaceChildren(el('div', { className: 'pusto szklo' }, el('h2', { textContent: a }), el('p', { textContent: b }))); }
  t.replaceChildren(...lista.map(u => {
    const serce = el('button', { className: 'serce', textContent: u.lubie ? '♥' : '♡', ariaLabel: 'Lubię to', ariaPressed: String(!!u.lubie), onclick: e => { e.stopPropagation(); u.lubie = !u.lubie; zapisz('utwory', utwory); rysuj(); } });
    const usun = el('button', { textContent: '✕', ariaLabel: 'Usuń z biblioteki', onclick: e => { e.stopPropagation(); if (!confirm(`Usunąć „${u.tytul}”?`)) return; utwory = utwory.filter(x => x !== u); zapisz('utwory', utwory); if (u.typ === 'plik') naBazie('readwrite', s => s.delete(u.id)); rysuj(); } });
    const w = el('div', { className: 'utwor' + (obecny?.id === u.id ? ' gra' : ''), tabIndex: 0, onclick: () => zagraj(u, lista), onkeydown: e => e.key === 'Enter' && e.target === w && zagraj(u, lista) },
      u.typ === 'yt' ? el('img', { src: okladka(u), alt: '', loading: 'lazy' }) : el('div', { className: 'zast', textContent: u.tytul[0] }), el('div', {}, el('b', { textContent: u.tytul }), el('small', { textContent: u.autor })), serce, usun);
    return w;
  }));
}
function replay() {
  const suma = {}, dni = Object.keys(statystyki).sort(); let s = 0; for (const d of dni) for (const [id, x] of Object.entries(statystyki[d])) { suma[id] = (suma[id] || 0) + x; s += x; }
  if (s < 60) return [el('div', { className: 'pusto szklo' }, el('h2', { textContent: 'Replay czeka na muzykę' }), el('p', { textContent: 'Posłuchaj przynajmniej minutę, a zobaczysz tu swoje statystyki. Zostają tylko na tym urządzeniu.' }))];
  const top = Object.entries(suma).sort((a, b) => b[1] - a[1]).map(([id, x]) => [utwory.find(u => u.id === id), x]).filter(x => x[0]).slice(0, 5);
  const ost = [...Array(14)].map((_, i) => { const d = new Date(); d.setDate(d.getDate() - 13 + i); return Object.values(statystyki[d.toLocaleDateString('sv')] || {}).reduce((a, b) => a + b, 0); }), m = Math.max(...ost, 1);
  const sl = el('div', { className: 'slupki' }, ...ost.map(x => { const i = el('i'); i.style.height = x / m * 100 + '%'; return i; }));
  return [el('div', { className: 'plakat szklo' }, el('p', { textContent: 'Tyle minut grała tu muzyka' }), el('div', { className: 'wielki', textContent: Math.floor(s / 60).toLocaleString('pl') })),
    el('div', { className: 'plakat szklo' }, el('p', { textContent: 'Ostatnie dwa tygodnie' }), sl),
    ...(top.length ? [el('div', { className: 'plakat szklo' }, el('p', { textContent: 'Najczęściej grane' }), ...top.map(([u, x]) => { const w = el('div', { className: 'utwor', onclick: () => zagraj(u, top.map(t => t[0])) }, u.typ === 'yt' ? el('img', { src: okladka(u), alt: '' }) : el('div', { className: 'zast', textContent: u.tytul[0] }), el('div', {}, el('b', { textContent: u.tytul }), el('small', { textContent: Math.max(1, Math.round(x / 60)) + ' min' }))); return w; }))] : [])];
}
for (const b of document.querySelectorAll('nav button')) b.onclick = () => { karta = b.dataset.k; document.querySelectorAll('nav button').forEach(x => x.ariaSelected = String(x === b)); rysuj(); };
$('#filtr').oninput = rysuj; $('#graj').onclick = przelacz; $('#dalej').onclick = () => skok(1); $('#wstecz').onclick = () => skok(-1);
$('#losowo').onclick = e => e.currentTarget.ariaPressed = String(losowo = !losowo); $('#powtarzaj').onclick = e => e.currentTarget.ariaPressed = String(powtarzaj = !powtarzaj);
$('#pasek').oninput = () => ciagnie = true; $('#pasek').onchange = e => { ciagnie = false; przewin(e.target.value / 1000 * pozycja().d); };
$('#mini').onclick = () => document.body.classList.add('pelny'); $('#zwin').onclick = () => document.body.classList.remove('pelny');
addEventListener('keydown', e => { if (e.code === 'Space' && !/INPUT|BUTTON|A/.test(e.target.tagName)) { e.preventDefault(); przelacz(); } if (e.key === 'Escape') document.body.classList.remove('pelny'); });
navigator.storage?.persist?.(); if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});
rysuj();
