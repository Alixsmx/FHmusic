// FH Music na komputer: widoki, kolejka i odtwarzacz. Dane i sieć obsługuje main.js.
const $ = s => document.querySelector(s), $$ = s => [...document.querySelectorAll(s)];
const el = (n, w = {}, ...d) => { const { css, ...reszta } = w, e = Object.assign(document.createElement(n), reszta); if (css) Object.assign(e.style, css); e.append(...d.flat().filter(x => x != null)); return e; };
const mmss = s => { s = Math.max(0, Math.floor(s || 0)); const g = Math.floor(s / 3600), m = Math.floor(s / 60) % 60; return (g ? g + ':' + String(m).padStart(2, '0') : m) + ':' + String(s % 60).padStart(2, '0'); };
const dzis = () => new Date().toLocaleDateString('sv'), tlo = u => u ? `url("${u.replace(/["\\\n]/g, encodeURIComponent)}")` : 'url(ikona.png)';
let dymekCzas; const powiedz = t => { const d = $('#dymek'); d.textContent = t; d.hidden = false; clearTimeout(dymekCzas); dymekCzas = setTimeout(() => d.hidden = true, 3200); };
const liczba = (n, a, b, c) => n + ' ' + (n === 1 ? a : n % 10 > 1 && n % 10 < 5 && (n % 100 < 12 || n % 100 > 14) ? b : c);

// ── Dane ──
let KONTO = null, ZKONTA = [];
let D = { polubione: [], playlisty: [], historia: [], pliki: [], statystyki: {}, ust: {}, glos: 80 }, zapisCzas, wczytane = false;
const zapisz = () => { clearTimeout(zapisCzas); zapisCzas = setTimeout(zapiszTeraz, 400); };
function zapiszTeraz() { if (!wczytane) return Promise.resolve(); const { polubione, playlisty, historia, pliki, statystyki, ust, glos } = D; return fh.wolaj('zapisz', { polubione, playlisty, historia, pliki, statystyki, ust, glos, kolejka: Q.lista.slice(0, 300), ktory: Q.i }); }
const siec = async (co, ...a) => { const r = await fh.wolaj(co, ...a); if (r.blad) throw new Error(r.blad); return r.ok; };
const czysty = ({ typ, id, tytul, autor, autorId, img, czas, sciezka }) => ({ typ, id, tytul, autor, autorId, img, czas, sciezka });
const lubi = id => D.polubione.some(u => u.id === id);

// ── Silniki: YouTube w ramce, zapasowa strona YouTube Music i pliki z dysku ──
const audio = new Audio(); let yt, ytGotowe, silnik = null, proba = 0, stanZapasu = null;
function youtube() {
  return ytGotowe ??= new Promise((ok, zle) => {
    const pad = () => { ytGotowe = null; zle(new Error('YouTube nie odpowiada')); }, czas = setTimeout(pad, 15000);
    window.onYouTubeIframeAPIReady = () => { yt = new YT.Player('yt', { width: '100%', height: '100%', playerVars: { playsinline: 1, rel: 0, autoplay: 1, controls: 0, disablekb: 1, iv_load_policy: 3, origin: location.origin }, events: { onReady: () => { clearTimeout(czas); ok(yt); }, onStateChange: stanYt, onError: () => silnik === 'yt' && naZapas() } }); };
    if (window.YT?.Player) return onYouTubeIframeAPIReady();
    document.head.append(el('script', { src: 'https://www.youtube.com/iframe_api', onerror: () => { clearTimeout(czas); pad(); } }));
  });
}
function stanYt(e) { if (silnik !== 'yt') return; if (e.data === 0) koniec(); else if (e.data === 1 || e.data === 2) ustawGra(e.data === 1); }
async function naZapas() { // utworu nie wolno osadzać albo ramka nie ruszyła
  const u = Q.teraz, nr = proba; silnik = 'zapas'; stanZapasu = null; yt?.stopVideo?.(); $('#okladka').hidden = false;
  const ok = await fh.wolaj('zapas', 'graj', u.id); if (nr !== proba) return;
  if (!ok) return nieGra(nr);
  setTimeout(() => { if (nr === proba && silnik === 'zapas' && !stanZapasu) nieGra(nr); }, 15000);
}
let podRzad = 0;
async function nieGra(nr) {
  if (nr !== proba) return; ustawGra(false); document.body.classList.remove('laduje');
  if (!navigator.onLine) return powiedz('Brak internetu');
  if (silnik === 'zapas' && await fh.wolaj('zapas', 'robot')) { swieze = true; return powiedz('YouTube chwilowo blokuje granie w tej sieci. Wyłącz VPN albo spróbuj za kilka minut'); }
  if (nr !== proba) return;
  if (++podRzad < 4 && Q.i < Q.lista.length - 1) { powiedz(`„${Q.teraz.tytul}” jest niedostępny, gram następny`); skok(1); } else { podRzad = 0; powiedz('Nie udało się odtworzyć'); }
}
const S = {
  async graj(u) {
    const nr = ++proba; audio.pause(); document.body.classList.add('laduje');
    if (silnik === 'zapas') fh.wolaj('zapas', 'pauza');
    if (u.typ === 'plik') { silnik = 'plik'; yt?.pauseVideo?.(); audio.src = D._pliki + u.id; audio.volume = D.glos / 100; return audio.play().catch(e => e.name !== 'AbortError' && nieGra(nr)); }
    silnik = 'yt';
    try { const p = await youtube(); if (nr !== proba) return; p.setVolume(D.glos); p.unMute(); p.loadVideoById(u.id); setTimeout(() => { if (nr === proba && silnik === 'yt' && p.getCurrentTime?.() < .1 && p.getPlayerState?.() !== 2) naZapas(); }, 7000); }
    catch { if (nr === proba) naZapas(); }
  },
  wznow() { silnik === 'yt' ? yt?.playVideo?.() : silnik === 'zapas' ? fh.wolaj('zapas', 'wznow') : audio.play(); },
  pauza() { silnik === 'yt' ? yt?.pauseVideo?.() : silnik === 'zapas' ? fh.wolaj('zapas', 'pauza') : audio.pause(); },
  przewin(s) { silnik === 'yt' ? yt?.seekTo?.(s, true) : silnik === 'zapas' ? fh.wolaj('zapas', 'przewin', s) : audio.currentTime = s; },
  glos(g) { yt?.setVolume?.(g); audio.volume = g / 100; if (silnik === 'zapas') fh.wolaj('zapas', 'glos', g); },
  poz() { return silnik === 'yt' ? { t: yt?.getCurrentTime?.() || 0, d: yt?.getDuration?.() || Q.teraz?.czas || 0 } : silnik === 'zapas' ? stanZapasu ?? { t: 0, d: Q.teraz?.czas || 0 } : { t: audio.currentTime || 0, d: audio.duration || 0 }; },
};
audio.onplay = () => silnik === 'plik' && ustawGra(true); audio.onpause = () => silnik === 'plik' && ustawGra(false); audio.onended = koniec;

// ── Kolejka ──
const Q = { lista: [], i: -1, get teraz() { return this.lista[this.i]; } };
let gra = false, losowo = false, powtarzaj = false, radioDla = null, swieze = false;
function zagraj(lista, i = 0) { Q.lista = lista.filter(u => u.typ === 'yt' || u.typ === 'plik').map(czysty); Q.i = Math.max(0, Math.min(i, Q.lista.length - 1)); radioDla = null; if (Q.teraz) wlacz(); }
function wlacz() {
  const u = Q.teraz; swieze = false; ustawGra(false); pokazTeraz(); S.graj(u);
  D.historia = [czysty(u), ...D.historia.filter(x => x.id !== u.id)].slice(0, 200); zapisz();
  if (Q.i >= Q.lista.length - 2) dobierz();
}
async function dobierz() { // gdy kolejka się kończy, gra dalej podobne
  const u = Q.lista.at(-1); if (D.ust.radio === false || u?.typ !== 'yt' || radioDla === u.id) return; radioDla = u.id;
  try { const n = await siec('radio', u.id); if (Q.lista.at(-1)?.id !== u.id) return; const mam = new Set(Q.lista.map(x => x.id)); Q.lista.push(...n.filter(x => !mam.has(x.id)).map(czysty)); if (panel === 'kolejka') rysujPanel(); zapisz(); } catch { radioDla = null; }
}
function skok(o) {
  if (!Q.teraz) return; if (o < 0 && (S.poz().t > 4 || Q.i === 0)) return S.przewin(0);
  if (Q.i + o >= Q.lista.length) return ustawGra(false);
  if (losowo && o > 0 && Q.i < Q.lista.length - 2) { const j = Q.i + 1 + Math.floor(Math.random() * (Q.lista.length - Q.i - 1)); [Q.lista[Q.i + 1], Q.lista[j]] = [Q.lista[j], Q.lista[Q.i + 1]]; }
  Q.i += o; wlacz();
}
function koniec() { if (powtarzaj) { S.przewin(0); S.wznow(); } else skok(1); }
function przelacz() { if (!Q.teraz) return D.polubione.length ? zagraj(D.polubione) : idz('szukaj'); if (swieze) return wlacz(); gra ? S.pauza() : S.wznow(); }
function dodajNastepny(u) { if (!Q.teraz) return zagraj([u]); Q.lista.splice(Q.i + 1, 0, czysty(u)); rysujPanel(); zapisz(); powiedz('Zagra jako następny'); }
function doKolejki(u) { if (!Q.teraz) return zagraj([u]); Q.lista.push(czysty(u)); rysujPanel(); zapisz(); powiedz('Dodano do kolejki'); }

function ustawGra(x) {
  if (x) { podRzad = 0; document.body.classList.remove('laduje'); } if (gra === x) return; gra = x;
  $('#ikonaGraj').setAttribute('d', x ? 'M6.500 4.500h4v15h-4zM13.500 4.500h4v15h-4z' : 'M7 4.500v15L20 12z'); $('#graj').ariaLabel = x ? 'Pauza' : 'Odtwórz';
  document.body.classList.toggle('stoi', !x); zglos();
}
const zglos = () => fh.wolaj('stan', { gra, tytul: Q.teraz ? `${Q.teraz.tytul}${Q.teraz.autor ? ' · ' + Q.teraz.autor : ''}`.slice(0, 100) : '' });
function pokazTeraz() {
  const u = Q.teraz; if (!u) return;
  $('#tytul').textContent = u.tytul; $('#autor').textContent = u.autor; $('#autor').disabled = !u.autorId; $('#mala').src = u.img || 'ikona.png';
  $('#okladka').src = u.img || 'ikona.png'; $('#okladka').hidden = u.typ === 'yt'; document.title = u.tytul + ' · FH Music';
  $('#pelny .duza').src = u.img || 'ikona.png'; $('#pelny').style.setProperty('--tlo', tlo(u.img)); if (!$('#pelny').hidden) rysujSlowa();
  serca(); zglos(); rysujPanel(); $$('#tresc .utwor').forEach(znacz);
}
function serca() { const s = $('#serce'), x = Q.teraz && lubi(Q.teraz.id); s.hidden = !Q.teraz; s.textContent = x ? '♥' : '♡'; s.ariaPressed = String(!!x); }
function polub(u) { if (KONTO && u.typ === 'yt') siec('polub', u.id, !lubi(u.id)).catch(() => {}); if (lubi(u.id)) D.polubione = D.polubione.filter(x => x.id !== u.id); else { D.polubione.unshift(czysty(u)); powiedz('Dodano do polubionych'); } serca(); zapisz(); if (W.co === 'polubione') rysuj(); }

let ciagnie = false, licznik = 0, linia = -1;
setInterval(async () => {
  if (silnik === 'zapas') { const s = await fh.wolaj('zapas', 'stan'); if (silnik !== 'zapas') return; if (s?.id && s.id !== Q.teraz?.id) { fh.wolaj('zapas', 'pauza'); return koniec(); } if (s) { if (!stanZapasu) S.glos(D.glos); stanZapasu = s; ustawGra(s.gra); if (s.koniec) { stanZapasu = null; return koniec(); } } }
  const { t, d } = S.poz(); $('#teraz').textContent = mmss(t); $('#calosc').textContent = mmss(d);
  if (!ciagnie) { const p = $('#pasek'); p.value = d ? t / d * 1000 : 0; kresl(p); }
  slowaTeraz(t);
  if (!gra || !Q.teraz || ++licznik % 2) return;
  const s = D.statystyki[dzis()] ??= {}, u = Q.teraz, w = s[u.id] ??= { ...czysty(u), s: 0 }; w.s++; if (licznik % 40 === 0) zapisz();
}, 500);
const kresl = p => p.style.setProperty('--p', (p.value - p.min) / (p.max - p.min) * 100 + '%');

// ── Prawy panel ──
let panel = 'kolejka', slowa = { id: null };
function rysujPanel() {
  $$('.karty button').forEach(b => b.ariaPressed = String(b.dataset.p === panel));
  if (panel === 'slowa') { rysujSlowa(); return; }
  const l = Q.lista.slice(Math.max(0, Q.i), Q.i + 60);
  $('#panel').replaceChildren(...(l.length ? l.map((u, k) => {
    const w = wiersz(u, () => { Q.i += k; wlacz(); }, k ? el('button', { className: 'ikonka', textContent: '✕', ariaLabel: 'Usuń z kolejki', onclick: e => { e.stopPropagation(); Q.lista.splice(Q.i + k, 1); rysujPanel(); zapisz(); } }) : null); return w;
  }) : [pusto('Kolejka jest pusta', 'Włącz cokolwiek, a tu zobaczysz, co zagra dalej.')]));
}
const cele = () => [panel === 'slowa' && $('#panel'), !$('#pelny').hidden && $('#pelnyTekst')].filter(Boolean);
async function rysujSlowa() {
  const u = Q.teraz, wstaw = f => cele().forEach(c => c.replaceChildren(...f())); if (!u) return wstaw(() => [pusto('Brak tekstu', 'Najpierw włącz utwór.')]); if (slowa.czeka && slowa.id === u.id) return wstaw(() => [pusto('Szukam tekstu…', '')]);
  if (slowa.id !== u.id) {
    slowa = { id: u.id, czeka: true }; wstaw(() => [pusto('Szukam tekstu…', '')]);
    let w = null; for (let i = 0; i < 10 && !S.poz().d && Q.teraz === u; i++) await new Promise(r => setTimeout(r, 400));
    try { w = await siec('slowa', u.tytul, u.autor, S.poz().d || u.czas); } catch {}
    if (slowa.id !== u.id) return; slowa = { id: u.id, ...w };
  }
  linia = -1;
  wstaw(() => (slowa.linie ? slowa.linie.map(([t, l]) => el('button', { className: 'linia', textContent: l || '♪', onclick: () => S.przewin(t) })) : [slowa.tekst ? el('div', { className: 'calytekst', textContent: slowa.tekst }) : pusto('Nie ma tekstu', 'Do tego utworu nikt go jeszcze nie dodał.')]));
}
function slowaTeraz(t) {
  if (!cele().length || !slowa.linie || slowa.id !== Q.teraz?.id) return;
  const i = slowa.linie.findLastIndex(l => l[0] <= t + .3); if (i === linia) return; linia = i;
  for (const c of cele()) { const l = [...c.children]; l.forEach((x, k) => x.classList.toggle('teraz', k === i)); if (l[i]) c.scrollTo({ top: l[i].offsetTop - c.offsetTop - c.clientHeight / 2 + l[i].offsetHeight / 2, behavior: 'smooth' }); }
}

// ── Elementy ──
const pusto = (a, b, ...d) => el('div', { className: 'pusto' }, el('h2', { textContent: a }), el('p', { textContent: b }), d);
const czeka = () => el('div', { className: 'czeka' }, [...Array(10)].map(() => el('i')));
const guzik = (t, f, glowny) => el('button', { className: 'guzik' + (glowny ? ' glowny' : ''), textContent: t, onclick: f });
function znacz(w) { const tu = w.dataset.id === Q.teraz?.id, a = w.querySelector('.art'); w.classList.toggle('gra', tu); a.classList.toggle('fala', tu); a.replaceChildren(...(tu ? [el('i'), el('i'), el('i')] : [])); }
function wiersz(u, graj, koncowka, zListy) {
  const w = el('div', { className: 'utwor', tabIndex: 0, ondblclick: graj, onkeydown: e => e.key === 'Enter' && e.target === w && graj(), oncontextmenu: e => { e.preventDefault(); menuUtworu(e.clientX, e.clientY, u, zListy); } },
    el('div', { className: 'art', css: { backgroundImage: tlo(u.img) }, onclick: graj }), el('div', { onclick: graj }, el('b', { textContent: u.tytul }), el('small', { textContent: u.autor })));
  w.dataset.id = u.id; znacz(w);
  if (koncowka !== undefined) { if (koncowka) w.append(koncowka); return w; }
  const s = el('button', { className: 'ikonka', textContent: lubi(u.id) ? '♥' : '♡', ariaLabel: 'Polub', ariaPressed: String(lubi(u.id)), onclick: e => { e.stopPropagation(); polub(u); s.textContent = lubi(u.id) ? '♥' : '♡'; s.ariaPressed = String(lubi(u.id)); } });
  w.append(el('time', { textContent: u.czas ? mmss(u.czas) : '' }), s, el('button', { className: 'ikonka', textContent: '⋯', ariaLabel: 'Więcej', onclick: e => { e.stopPropagation(); const r = e.currentTarget.getBoundingClientRect(); menuUtworu(r.right, r.bottom, u, zListy); } }));
  return w;
}
const lista = (l, zListy) => l.map((u, i) => { const w = wiersz(u, () => zagraj(l, i), undefined, zListy); w.prepend(el('span', { className: 'nr', textContent: i + 1 })); return w; });
function kafel(p, l) {
  const graj = p.typ === 'yt' ? () => zagraj([p]) : () => idz('strona', p.id);
  return el('button', { className: 'kafel ' + p.typ, onclick: graj, title: p.tytul, oncontextmenu: e => { if (p.typ === 'yt') { e.preventDefault(); menuUtworu(e.clientX, e.clientY, p); } } },
    el('div', { className: 'art', css: { backgroundImage: tlo(p.img) } }, p.typ !== 'wykonawca' ? el('i', { innerHTML: '<svg viewBox="0 0 24 24"><path d="M7 4.500v15L20 12z"/></svg>', onclick: e => { e.stopPropagation(); p.typ === 'yt' ? graj() : grajStrone(p.id); } }) : null), el('b', { textContent: p.tytul }), el('small', { textContent: p.autor }));
}
async function grajStrone(id) { try { const s = await wezStrone(id), u = utworyZ(s); u.length ? zagraj(u) : idz('strona', id); } catch { powiedz('Nie udało się wczytać'); } }
const wezStrone = id => { const m = ZKONTA.find(p => p.id === id); return m ? siec('moja', id, m.tytul) : siec('otworz', id); };
const utworyZ = s => s.polki.find(p => p.pozycje[0]?.typ === 'yt')?.pozycje.filter(x => x.typ === 'yt') ?? [];
const STRZALKA = '<svg viewBox="0 0 24 24"><path d="M8.500 4 16.500 12l-8 8-1.900-1.900 6.100-6.100-6.100-6.100z"/></svg>';
function karuzela(l) { const k = el('div', { className: 'karuzela' }, l.map(x => kafel(x))), s = o => el('button', { innerHTML: STRZALKA, ariaLabel: o < 0 ? 'W lewo' : 'W prawo', onclick: () => k.scrollBy({ left: o * k.clientWidth * .85 }) }); return el('div', { className: 'polka' }, s(-1), k, s(1)); }
function polka(p) { const same = p.pozycje.every(x => x.typ === 'yt'); return [p.tytul ? el('h2', { textContent: p.tytul }) : null, same && !p.kafle ? el('div', {}, lista(p.pozycje)) : karuzela(p.pozycje)]; }

function menuUtworu(x, y, u, zListy) {
  otworzMenu(x, y, [['Zagraj następny', () => dodajNastepny(u)], ['Dodaj do kolejki', () => doKolejki(u)], u.typ === 'yt' && ['Radio z tego utworu', () => zagraj([u])], null,
    [lubi(u.id) ? 'Usuń z polubionych' : 'Dodaj do polubionych', () => { polub(u); }], ...D.playlisty.map(p => ['Dodaj do: ' + p.tytul, () => { if (p.utwory.some(z => z.id === u.id)) return powiedz('Już tam jest'); p.utwory.push(czysty(u)); zapisz(); powiedz('Dodano do „' + p.tytul + '”'); }]), ['Nowa playlista z tym utworem', () => nowaPlaylista([u])],
    zListy && ['Usuń z tej listy', () => zListy(u)], null, u.autorId && ['Przejdź do wykonawcy', () => idz('strona', u.autorId)], u.typ === 'yt' && ['Kopiuj link', () => navigator.clipboard.writeText('https://music.youtube.com/watch?v=' + u.id).then(() => powiedz('Skopiowano link'))]]);
}
function otworzMenu(x, y, p) {
  const m = $('#menu'); m.replaceChildren(...p.filter((z, i, t) => z !== false && z !== undefined && !(z === null && !t[i + 1] && i === t.length - 1)).filter(z => z !== '').map(z => z ? el('button', { role: 'menuitem', textContent: z[0], onclick: () => { m.hidden = true; z[1](); } }) : el('hr')));
  m.hidden = false; m.style.left = Math.max(8, Math.min(x, innerWidth - m.offsetWidth - 8)) + 'px'; m.style.top = Math.max(8, Math.min(y, innerHeight - m.offsetHeight - 8)) + 'px'; m.querySelector('button')?.focus();
}
addEventListener('pointerdown', e => { if (!e.target.closest('#menu')) $('#menu').hidden = true; if (!e.target.closest('#podpowiedzi,#szukajka')) $('#podpowiedzi').hidden = true; });
function zapytaj(tytul, wartosc = '') { const d = $('#okienko'), i = d.querySelector('input'); d.querySelector('h2').textContent = tytul; i.value = wartosc; d.returnValue = ''; d.showModal(); i.select(); return new Promise(ok => d.onclose = () => ok(d.returnValue === 'tak' && i.value.trim() || null)); }
$('#okienko [value=nie]').onclick = () => $('#okienko').close();
async function nowaPlaylista(utwory = [], nazwa) { const tytul = nazwa ?? await zapytaj('Nazwa playlisty'); if (!tytul) return; const p = { id: crypto.randomUUID(), tytul, utwory: utwory.map(czysty) }; D.playlisty.push(p); zapisz(); rysujBok(); idz('playlista', p.id); }

// ── Widoki ──
let W = { co: 'glowna' }; const slad = []; let nrWidoku = 0;
function idz(co, x, dodatki = {}) { if (W.co !== co || W.x !== x) { W.przewin = $('#tresc').scrollTop; slad.push(W); } W = { co, x, ...dodatki }; rysuj(); }
function rysujBok() {
  $$('#bok [data-w]').forEach(b => b.toggleAttribute('aria-current', b.dataset.w === W.co)); $('#cofnij').disabled = !slad.length;
  const poz = (tytul, opis, img, co, x) => { const b = el('button', { className: 'lista', title: tytul, onclick: () => idz(co, x) }, el('div', { className: 'art', css: { backgroundImage: tlo(img) } }), el('div', {}, el('b', { textContent: tytul }), el('small', { textContent: opis }))); b.toggleAttribute('aria-current', W.co === co && W.x === x); return b; };
  const l = [...D.playlisty.map(p => poz(p.tytul, liczba(p.utwory.length, 'utwór', 'utwory', 'utworów'), p.utwory[0]?.img, 'playlista', p.id)), ...ZKONTA.map(p => poz(p.tytul, p.autor || 'YouTube Music', p.img, 'strona', p.id))];
  $('#playlisty').replaceChildren(...(l.length ? l : [el('small', { textContent: KONTO ? 'Kliknij +, żeby zrobić pierwszą playlistę.' : 'Kliknij + albo zaloguj się, żeby zobaczyć playlisty z YouTube.', css: { display: 'block', padding: '6px 12px' } })]));
}
function naglowek(n, podpis, akcje) { ton(n.img); return el('div', { className: 'naglowek' + (/^UC/.test(n.id ?? '') ? ' okragly' : '') }, el('div', { className: 'art', css: { backgroundImage: tlo(n.img) } }), el('div', {}, el('h1', { textContent: n.tytul }), el('p', { textContent: podpis }), el('div', { className: 'rzad' }, akcje))); }
const doGrania = l => l.length ? [guzik('Odtwórz', () => zagraj(l), true), guzik('Losowo', () => { losowo = true; $('#losowo').ariaPressed = 'true'; zagraj([...l].sort(() => Math.random() - .5)); })] : [];
const WIDOKI = {
  async glowna() {
    const o = D.historia.slice(0, 12), g = ['Dobrej nocy', 'Dzień dobry', 'Dzień dobry', 'Dobry wieczór'][Math.floor(new Date().getHours() / 6)];
    ton(o[0]?.img); const start = [el('h1', { textContent: g + (KONTO?.nazwa ? ', ' + KONTO.nazwa.split(' ')[0] : '') }), o.length ? el('div', { className: 'szybkie' }, o.slice(0, 8).map((u, i) => el('button', { className: 'szybki', title: u.tytul, onclick: () => zagraj(o, i) }, el('div', { className: 'art', css: { backgroundImage: tlo(u.img) } }), el('span', { textContent: u.tytul })))) : null];
    try { W.dane ??= await siec('glowna'); } catch (e) { return [...start, brak()]; }
    // Bez zgadywania: podobne do tego, czego naprawdę słuchasz.
    const s = o.filter(u => u.typ === 'yt').slice(0, 2); W.podobne ??= await Promise.all(s.map(u => siec('radio', u.id).then(p => ({ tytul: 'Podobne do: ' + u.tytul, kafle: true, pozycje: p.filter(x => x.id !== u.id).slice(0, 16) })).catch(() => null)));
    return [...start, ...W.podobne.filter(p => p?.pozycje.length).flatMap(polka), ...W.dane.flatMap(polka)];
  },
  async szukaj() {
    ton(); const { x: q, rodzaj = '' } = W; if (!q) { $('#pole').focus(); return [pusto('Czego posłuchamy?', 'Wpisz tytuł, wykonawcę albo wklej link z YouTube.')]; }
    const filtry = el('div', { className: 'rzad' }, [['', 'Wszystko'], ['utwory', 'Utwory'], ['albumy', 'Albumy'], ['wykonawcy', 'Wykonawcy'], ['playlisty', 'Playlisty']].map(([k, n]) => { const b = guzik(n, () => { W = { co: 'szukaj', x: q, rodzaj: k }; rysuj(); }); b.ariaPressed = String(k === rodzaj); return b; }));
    try { W.dane ??= await siec('szukaj', q, rodzaj); } catch { return [brak()]; }
    if (!W.dane.length) return [filtry, pusto('Nic nie znaleziono', 'Spróbuj inaczej zapisać „' + q + '”.')];
    const siatka = rodzaj && rodzaj !== 'utwory';
    return [filtry, ...W.dane.flatMap(p => siatka ? [el('div', { className: 'siatka', css: { marginTop: '18px' } }, p.pozycje.map(x => kafel(x)))] : p.pozycje.some(x => x.typ !== 'yt') && p.pozycje.some(x => x.typ === 'yt') ? [el('h2', { textContent: p.tytul }), karuzela(p.pozycje.filter(x => x.typ !== 'yt')), ...lista(p.pozycje.filter(x => x.typ === 'yt'))] : polka(p))];
  },
  async strona() {
    try { W.dane ??= await wezStrone(W.x); } catch { return [brak()]; }
    const s = W.dane, u = utworyZ(s), ile = u.length;
    return [naglowek(s, [s.autor, ile ? liczba(ile, 'utwór', 'utwory', 'utworów') : ''].filter(Boolean).join(' · '), [...doGrania(u), ile ? guzik('Zapisz jako playlistę', () => { nowaPlaylista(u, s.tytul); powiedz('Zapisano w playlistach'); }) : null]), ...s.polki.flatMap((p, i) => polka(i ? p : { ...p, tytul: p.pozycje[0]?.typ === 'yt' ? '' : p.tytul }))];
  },
  polubione() { const l = D.polubione; return [naglowek({ tytul: 'Polubione', img: l[0]?.img }, liczba(l.length, 'utwór', 'utwory', 'utworów'), doGrania(l)), ...(l.length ? lista(l) : [pusto('Jeszcze nic tu nie ma', 'Kliknij serce przy utworze, a trafi tutaj.')])]; },
  historia() { const l = D.historia; return [naglowek({ tytul: 'Ostatnio grane', img: l[0]?.img }, liczba(l.length, 'utwór', 'utwory', 'utworów'), [...doGrania(l), l.length ? guzik('Wyczyść', () => { D.historia = []; zapisz(); rysuj(); }) : null]), ...lista(l)]; },
  playlista() {
    const p = D.playlisty.find(z => z.id === W.x); if (!p) { W = { co: 'glowna' }; return WIDOKI.glowna(); }
    const usun = u => { p.utwory = p.utwory.filter(z => z.id !== u.id); zapisz(); rysuj(); };
    return [naglowek({ tytul: p.tytul, img: p.utwory[0]?.img }, liczba(p.utwory.length, 'utwór', 'utwory', 'utworów'), [...doGrania(p.utwory), guzik('Zmień nazwę', async () => { const n = await zapytaj('Nowa nazwa', p.tytul); if (n) { p.tytul = n; zapisz(); rysuj(); } }), guzik('Usuń', () => { if (!confirm(`Usunąć playlistę „${p.tytul}”?`)) return; D.playlisty = D.playlisty.filter(z => z !== p); zapisz(); idz('glowna'); })]),
      ...(p.utwory.length ? lista(p.utwory, usun) : [pusto('Pusta playlista', 'Kliknij ⋯ przy utworze i wybierz tę playlistę.')])];
  },
  pliki() {
    const dodaj = async () => { const n = await fh.wolaj('pliki'), mam = new Set(D.pliki.map(p => p.id)), d = n.filter(p => !mam.has(p.id)); if (!d.length) return; D.pliki.unshift(...d); await zapiszTeraz(); rysuj(); powiedz('Dodano ' + liczba(d.length, 'plik', 'pliki', 'plików')); };
    const usun = u => { D.pliki = D.pliki.filter(z => z.id !== u.id); zapisz(); rysuj(); };
    return [naglowek({ tytul: 'Pliki z komputera' }, liczba(D.pliki.length, 'plik', 'pliki', 'plików'), [...doGrania(D.pliki), guzik('Dodaj pliki', dodaj, !D.pliki.length)]), ...(D.pliki.length ? lista(D.pliki, usun) : [pusto('Masz własną muzykę?', 'MP3, FLAC, M4A i inne zagrają tu bez internetu.')])];
  },
  replay() {
    ton();
    const suma = new Map(), rok = String(new Date().getFullYear()); let s = 0;
    for (const [d, u] of Object.entries(D.statystyki)) if (d.startsWith(rok)) for (const w of Object.values(u)) { s += w.s; const m = suma.get(w.id); m ? m.s += w.s : suma.set(w.id, { ...w }); }
    if (s < 60) return [pusto('Replay czeka na muzykę', 'Posłuchaj przez chwilę, a zobaczysz tu swój rok. Dane zostają na tym komputerze.')];
    const top = [...suma.values()].sort((a, b) => b.s - a.s), art = {}; for (const u of top) if (u.autor) art[u.autor] = (art[u.autor] || 0) + u.s;
    const dni = [...Array(14)].map((_, i) => { const d = new Date(); d.setDate(d.getDate() - 13 + i); return Object.values(D.statystyki[d.toLocaleDateString('sv')] ?? {}).reduce((a, b) => a + b.s, 0); }), m = Math.max(...dni, 1), naj = Object.entries(art).sort((a, b) => b[1] - a[1])[0];
    return [el('h1', { textContent: 'Replay ' + rok }), el('div', { className: 'plakat' }, 'Minuty z muzyką', el('div', { className: 'wielki', textContent: Math.floor(s / 60).toLocaleString('pl') })), naj ? el('div', { className: 'plakat' }, 'Wykonawca numer jeden', el('h1', { textContent: naj[0] })) : null,
      el('div', { className: 'plakat' }, 'Ostatnie dwa tygodnie', el('div', { className: 'slupki' }, dni.map(x => el('i', { css: { height: x / m * 100 + '%' } })))), el('h2', { textContent: 'Najczęściej grane' }), ...lista(top.slice(0, 10))];
  },
  ustawienia() {
    ton();
    const u = (t, o, wl, f) => el('label', { className: 'ust' }, el('div', {}, t, el('small', { textContent: o })), el('input', { type: 'checkbox', checked: wl, onchange: e => f(e.target.checked) })), ust = (k, v) => { D.ust[k] = v; zapisz(); };
    return [el('h1', { textContent: 'Ustawienia', css: { marginBottom: '18px' } }), KONTO ? el('div', { className: 'ust' }, el('div', { className: 'rzad' }, KONTO.zdjecie ? el('img', { src: KONTO.zdjecie, alt: '' }) : null, el('div', {}, KONTO.nazwa, el('small', { textContent: 'Zalogowano przez Google' }))), guzik('Wyloguj', wyloguj)) : el('div', { className: 'ust' }, el('div', {}, 'Konto YouTube', el('small', { textContent: 'Twoje playlisty i polubione z YouTube.' })), guzik('Zaloguj się', zaloguj, true)), u('Graj w tle po zamknięciu okna', 'Krzyżyk chowa aplikację do ikony przy zegarze.', D.ust.zasobnik !== false, v => ust('zasobnik', v)), u('Uruchamiaj razem z komputerem', 'Startuje schowana przy zegarze.', D._autostart, v => { D._autostart = v; fh.wolaj('autostart', v); }), u('Graj podobne utwory', 'Gdy kolejka się skończy, muzyka leci dalej.', D.ust.radio !== false, v => ust('radio', v)),
      el('h2', { textContent: 'O aplikacji' }), el('p', { textContent: 'FH Music ' + D._wersja + '. Biblioteka i statystyki są tylko na tym komputerze.', css: { marginBottom: '14px', color: 'var(--cichy)' } }), el('div', { className: 'rzad' }, guzik('Discord', () => open('https://discord.gg/vkRAj2PfSE')), guzik('Zgłoś problem', () => open('https://github.com/Alixsmx/FHmusic/issues/new')), guzik('Kod źródłowy', () => open('https://github.com/Alixsmx/FHmusic')))];
  },
};
const brak = () => pusto(navigator.onLine ? 'Nie udało się wczytać' : 'Brak internetu', navigator.onLine ? 'YouTube Music nie odpowiada.' : 'Twoje pliki z komputera dalej działają.', guzik('Spróbuj ponownie', rysuj, true));
async function rysuj() {
  const nr = ++nrWidoku, t = $('#tresc'), w = W; rysujBok(); if (!w.dane && ['glowna', 'strona', 'szukaj'].includes(w.co) && (w.co !== 'szukaj' || w.x)) t.replaceChildren(czeka());
  const tresc = await WIDOKI[w.co](); if (nr !== nrWidoku) return; t.replaceChildren(...tresc.flat().filter(Boolean)); t.scrollTop = w.przewin ?? 0; w.przewin = 0;
}

// ── Szukajka ──
function rozbierz(s) { let u; try { u = new URL(s); } catch { return null; } const h = u.hostname.replace(/^(www|m|music)\./, ''), c = u.pathname.split('/').filter(Boolean); if (h !== 'youtube.com' && h !== 'youtu.be') return null; const film = h === 'youtu.be' ? c[0] : u.searchParams.get('v') ?? (['shorts', 'embed', 'live'].includes(c[0]) ? c[1] : null), l = u.searchParams.get('list'); return /^[\w-]{11}$/.test(film ?? '') ? { film } : l ? { lista: 'VL' + l } : ['browse', 'channel'].includes(c[0]) ? { lista: c[1] } : null; }
async function szukaj(q) {
  q = q.trim(); $('#podpowiedzi').hidden = true; clearTimeout(podCzas); if (!q) return; const l = rozbierz(q);
  if (l?.lista) { $('#pole').value = ''; return idz('strona', l.lista); }
  if (l?.film) { $('#pole').value = ''; try { const r = await siec('radio', l.film), u = r.find(x => x.id === l.film); return zagraj([u ?? { typ: 'yt', id: l.film, tytul: 'Utwór z YouTube', autor: '', img: `https://i.ytimg.com/vi/${l.film}/hqdefault.jpg` }]); } catch { return powiedz('Nie udało się otworzyć linku'); } }
  pelny(false); idz('szukaj', q); $('#pole').blur();
}
let podCzas; $('#pole').oninput = e => { clearTimeout(podCzas); const q = e.target.value.trim(); if (q.length < 2 || rozbierz(q)) return $('#podpowiedzi').hidden = true; podCzas = setTimeout(async () => { try { const p = await siec('podpowiedzi', q); if ($('#pole').value.trim() !== q || document.activeElement !== $('#pole')) return; $('#podpowiedzi').replaceChildren(...p.map(t => el('button', { textContent: t, onclick: () => { $('#pole').value = t; szukaj(t); } }))); $('#podpowiedzi').hidden = !p.length; } catch {} }, 220); };
$('#szukajka').onsubmit = e => { e.preventDefault(); szukaj($('#pole .wybrana')?.textContent ?? $('#podpowiedzi .wybrana')?.textContent ?? $('#pole').value); };
$('#pole').onkeydown = e => { if (e.key === 'Escape') return $('#podpowiedzi').hidden = true; if (e.key !== 'ArrowDown' && e.key !== 'ArrowUp') return $$('#podpowiedzi .wybrana').forEach(b => e.key !== 'Enter' && b.classList.remove('wybrana')); e.preventDefault(); const b = $$('#podpowiedzi button'); if (!b.length) return; const i = b.findIndex(x => x.classList.contains('wybrana')); b[i]?.classList.remove('wybrana'); b[(i + (e.key === 'ArrowDown' ? 1 : b.length - 1 + (i < 0)) + b.length) % b.length].classList.add('wybrana'); };

// ── Podpięcia ──
$$('#bok [data-w]').forEach(b => b.onclick = () => { $('#pole').value = ''; pelny(false); idz(b.dataset.w); });
$('#nowa').onclick = () => nowaPlaylista(); $('#cofnij').onclick = () => { if (slad.length) { W = slad.pop(); rysuj(); } };
$$('.karty button').forEach(b => b.onclick = () => { panel = b.dataset.p; rysujPanel(); });
$('#graj').onclick = przelacz; $('#dalej').onclick = () => skok(1); $('#wstecz').onclick = () => skok(-1); $('#serce').onclick = () => polub(Q.teraz); $('#autor').onclick = () => Q.teraz?.autorId && idz('strona', Q.teraz.autorId);
$('#losowo').onclick = e => e.currentTarget.ariaPressed = String(losowo = !losowo); $('#powtarzaj').onclick = e => e.currentTarget.ariaPressed = String(powtarzaj = !powtarzaj);
$('#pasek').oninput = e => { ciagnie = true; kresl(e.target); }; $('#pasek').onchange = e => { ciagnie = false; S.przewin(e.target.value / 1000 * S.poz().d); };
const glos = g => { D.glos = Math.max(0, Math.min(100, g)); $('#glos').value = D.glos; kresl($('#glos')); S.glos(D.glos); zapisz(); }; let przedCisza = 80;
$('#glos').oninput = e => glos(+e.target.value); $('#cisza').onclick = () => { if (D.glos) { przedCisza = D.glos; glos(0); } else glos(przedCisza); };
addEventListener('keydown', e => {
  if (e.key === 'Escape') { $('#menu').hidden = true; return pelny(false); } if (e.ctrlKey && e.key.toLowerCase() === 'k') { e.preventDefault(); return $('#pole').select(); } if (e.altKey && e.key === 'ArrowLeft') return $('#cofnij').click();
  if (/INPUT/.test(e.target.tagName) || $('dialog[open]')) return;
  if (e.code === 'Space' && e.target.tagName !== 'BUTTON') { e.preventDefault(); przelacz(); } if (e.ctrlKey && e.key === 'ArrowRight') skok(1); if (e.ctrlKey && e.key === 'ArrowLeft') skok(-1);
});
fh.na('steruj', co => ({ graj: przelacz, dalej: () => skok(1), wstecz: () => skok(-1), stop: () => gra && S.pauza() })[co]?.());
fh.na('aktualizacja', w => { const b = $('#aktualizacja'); b.textContent = `Jest wersja ${w}. Uruchom ponownie`; b.hidden = false; b.onclick = () => zapiszTeraz().then(() => fh.wolaj('zainstaluj')); });

// ── Konto ──
function witaj(tytul = 'Witaj w FH Music', opis = 'Zaloguj się, a zobaczysz tu swoje playlisty i polubione z YouTube.') { const d = $('#witaj'); d.querySelector('h2').textContent = tytul; d.querySelector('p').textContent = opis; if (!d.open) d.showModal(); }
$('#witaj .google').onclick = zaloguj; $('#witaj .bez').onclick = () => $('#witaj').close(); $('#witaj').onclose = () => { D.ust.witaj = true; zapisz(); };
async function zaloguj() {
  $('#witaj').close(); const d = $('#kod'); d.classList.remove('jest'); d.showModal();
  const r = await fh.wolaj('zaloguj'); if (!d.open) return; if (r.blad) { d.close(); return powiedz('Nie udało się połączyć z YouTube. Spróbuj ponownie'); }
  d.querySelector('output').textContent = r.ok.kod; d.classList.add('jest'); d.querySelector('.glowny').onclick = async () => { await navigator.clipboard.writeText(r.ok.kod).catch(() => {}); open(r.ok.strona); powiedz('Kod skopiowany. Wklej go na stronie Google'); };
}
$('#kod').onclose = () => fh.wolaj('przerwij'); $('#kod .bez').onclick = () => $('#kod').close();
fh.na('zalogowano', async nazwa => { const d = $('#kod'), byl = d.open; if (byl) d.close(); if (!nazwa) return byl && powiedz('Kod wygasł. Spróbuj jeszcze raz'); await wczytajKonto(); powiedz('Zalogowano: ' + nazwa); W = { co: 'glowna' }; slad.length = 0; rysuj(); });
async function wyloguj() { await fh.wolaj('wyloguj'); KONTO = null; ZKONTA = []; pokazKonto(); W = { co: 'glowna' }; slad.length = 0; rysuj(); powiedz('Wylogowano'); }
function pokazKonto() { const b = $('#konto'); b.className = KONTO ? 'jest' : ''; b.replaceChildren(...(KONTO ? [el('img', { src: KONTO.zdjecie || 'ikona.png', alt: '' }), KONTO.nazwa.split(' ')[0]] : ['Zaloguj się'])); }
async function wczytajKonto() { KONTO = await fh.wolaj('konto'); pokazKonto(); if (KONTO) siec('zapisane').then(z => { ZKONTA = z; rysujBok(); }).catch(() => {}); }
$('#konto').onclick = () => KONTO ? idz('ustawienia') : zaloguj();

// ── Pełny widok i kolor z okładki ──
function pelny(tak) { $('#pelny').hidden = !tak; $('#mikrofon').ariaPressed = String(tak); if (tak) rysujSlowa(); }
$('#mikrofon').onclick = $('#otworzPelny').onclick = () => Q.teraz ? pelny($('#pelny').hidden) : powiedz('Najpierw włącz utwór');
const kolory = new Map();
async function ton(img) {
  const ust = k => document.documentElement.style.setProperty('--ton', k); if (!img) return ust('58 58 68'); if (kolory.has(img)) return ust(kolory.get(img)); const nr = nrWidoku;
  try { const i = new Image(); i.crossOrigin = 'anonymous'; i.src = img; await i.decode(); const c = el('canvas', { width: 12, height: 12 }).getContext('2d'); c.drawImage(i, 0, 0, 12, 12); const p = c.getImageData(0, 0, 12, 12).data, s = [0, 0, 0]; let w = 0;
    for (let k = 0; k < p.length; k += 4) { const m = Math.max(p[k], p[k + 1], p[k + 2]), waga = 8 + m - Math.min(p[k], p[k + 1], p[k + 2]); w += waga; for (let z = 0; z < 3; z++) s[z] += p[k + z] * waga; }
    const m = Math.max(...s) / w || 1; kolory.set(img, s.map(x => Math.round(x / w * Math.min(1.6, 150 / m))).join(' ')); if (nr === nrWidoku) ust(kolory.get(img)); } catch { ust('58 58 68'); }
}
addEventListener('pagehide', zapiszTeraz); addEventListener('online', () => W.dane || rysuj());

(async () => {
  Object.assign(D, await fh.wolaj('dane')); wczytane = true; glos(D.glos);
  if (D.kolejka?.length) { Q.lista = D.kolejka; Q.i = Math.max(0, Math.min(D.ktory ?? 0, D.kolejka.length - 1)); swieze = true; pokazTeraz(); } else rysujPanel();
  document.body.classList.add('stoi'); youtube().catch(() => {}); await wczytajKonto(); rysuj(); if (!KONTO && !D.ust.witaj) witaj();
})();
