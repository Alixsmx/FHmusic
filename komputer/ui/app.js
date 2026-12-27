// FH Music na komputer: widoki, kolejka i odtwarzacz. Dane i sieć obsługuje main.js.
const $ = s => document.querySelector(s), $$ = s => [...document.querySelectorAll(s)];
const el = (n, w = {}, ...d) => { const { css, ...reszta } = w, e = Object.assign(document.createElement(n), reszta); if (css) Object.assign(e.style, css); e.append(...d.flat().filter(x => x != null)); return e; };
const mmss = s => { s = Math.max(0, Math.floor(s || 0)); const g = Math.floor(s / 3600), m = Math.floor(s / 60) % 60; return (g ? g + ':' + String(m).padStart(2, '0') : m) + ':' + String(s % 60).padStart(2, '0'); };
const dzis = () => new Date().toLocaleDateString('sv'), tlo = u => u ? `url("${u.replace(/["\\\n]/g, encodeURIComponent)}")` : 'url(ikona.png)';
let dymekCzas; const powiedz = t => { const d = $('#dymek'); d.textContent = t; d.hidden = false; clearTimeout(dymekCzas); dymekCzas = setTimeout(() => d.hidden = true, 3200); };
const liczba = (n, a, b, c) => n + ' ' + (n === 1 ? a : n % 10 > 1 && n % 10 < 5 && (n % 100 < 12 || n % 100 > 14) ? b : c);

// ── Dane ──
const U = k => D.ust[k] ?? DOMYSLNE[k], bezSladu = () => U('prywatnie');
let KONTO = null, ZKONTA = [];
let D = { polubione: [], playlisty: [], zapisane: [], wlasne: {}, okladki: {}, historia: [], pliki: [], statystyki: {}, licznik: null, czyje: null, konta: {}, ust: {}, glos: 80 }, zapisCzas, wczytane = false;
const zapisz = () => { clearTimeout(zapisCzas); zapisCzas = setTimeout(zapiszTeraz, 400); };
function zapiszTeraz() { if (!wczytane) return Promise.resolve(); const { polubione, playlisty, zapisane, wlasne, okladki, historia, pliki, statystyki, ust, glos, licznik, czyje, konta, teraz } = D; return fh.wolaj('zapisz', { polubione, playlisty, zapisane, wlasne, okladki, historia, pliki, statystyki, ust, glos, licznik, czyje, konta, teraz, kolejka: Q.lista.slice(0, 300), ktory: Q.i }); }
const siec = async (co, ...a) => { const r = await fh.wolaj(co, ...a); if (r.blad) throw new Error(r.blad); return r.ok; };
const czysty = ({ typ, id, tytul, autor, autorId, img, czas, sciezka }) => ({ typ, id, tytul, autor, autorId, img, czas, sciezka });
const lubi = id => D.polubione.some(u => u.id === id);

// ── Silniki: YouTube w ramce, zapasowa strona YouTube Music i pliki z dysku ──
const audio = new Audio(); window.__fhMedia = audio; let yt, ytGotowe, silnik = null, proba = 0, stanZapasu = null;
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
  efekty() { const c = { eqWl: U('eqWl'), eq: U('eq'), bas: U('bas'), wyrownaj: U('wyrownaj'), balans: U('balans'), mono: U('mono'), cisza: U('cisza'), tempo: U('tempo'), tonacja: U('tonacja') }; __fh.ustaw(c); return silnik === 'plik' || !silnik ? null : fh.wolaj('dzwiek', c); },
  async graj(u) {
    const nr = ++proba; audio.pause(); document.body.classList.add('laduje');
    if (silnik === 'zapas') fh.wolaj('zapas', 'pauza');
    if (u.typ === 'plik') { silnik = 'plik'; yt?.pauseVideo?.(); audio.src = D._pliki + u.id; audio.volume = D.glos * zanik / 100; return audio.play().catch(e => e.name !== 'AbortError' && nieGra(nr)); }
    silnik = 'yt';
    try { const p = await youtube(); if (nr !== proba) return; p.setVolume(D.glos * zanik); p.unMute(); p.loadVideoById(u.id); setTimeout(() => { if (nr === proba && silnik === 'yt' && p.getCurrentTime?.() < .1 && p.getPlayerState?.() !== 2) naZapas(); }, 7000); }
    catch { if (nr === proba) naZapas(); }
  },
  wznow() { silnik === 'yt' ? yt?.playVideo?.() : silnik === 'zapas' ? fh.wolaj('zapas', 'wznow') : audio.play(); },
  pauza() { silnik === 'yt' ? yt?.pauseVideo?.() : silnik === 'zapas' ? fh.wolaj('zapas', 'pauza') : audio.pause(); },
  przewin(s) { silnik === 'yt' ? yt?.seekTo?.(s, true) : silnik === 'zapas' ? fh.wolaj('zapas', 'przewin', s) : audio.currentTime = s; },
  glos(g = D.glos * zanik) { yt?.setVolume?.(g); audio.volume = g / 100; if (silnik === 'zapas') fh.wolaj('zapas', 'glos', g); },
  poz() { return silnik === 'yt' ? { t: yt?.getCurrentTime?.() || 0, d: yt?.getDuration?.() || Q.teraz?.czas || 0 } : silnik === 'zapas' ? stanZapasu ?? { t: 0, d: Q.teraz?.czas || 0 } : { t: audio.currentTime || 0, d: audio.duration || 0 }; },
};
audio.onplay = () => silnik === 'plik' && ustawGra(true); audio.onpause = () => silnik === 'plik' && ustawGra(false); audio.onended = koniec;

// ── Kolejka ──
const Q = { lista: [], i: -1, get teraz() { return this.lista[this.i]; } };
let gra = false, losowo = false, powtarzaj = false, radioDla = null, swieze = false;
function zagraj(lista, i = 0) { Q.lista = lista.filter(u => u.typ === 'yt' || u.typ === 'plik').map(czysty); Q.i = Math.max(0, Math.min(i, Q.lista.length - 1)); radioDla = null; if (Q.teraz) wlacz(); }
function wlacz() {
  const u = Q.teraz; swieze = false; odTad = 0; ustawGra(false); zanik = U('przejscie') ? .02 : 1; dolicz = 0; wstawki = []; if (U('wstawki') && u.typ === 'yt') fh.wolaj('wstawki', u.id).then(w => { if (Q.teraz === u) wstawki = w; }); pokazTeraz(); S.graj(u); if (U('powiadom')) fh.wolaj('powiadom', { tytul: u.tytul, autor: u.autor });
  if (!bezSladu()) D.historia = [czysty(u), ...D.historia.filter(x => x.id !== u.id)].slice(0, 200); zapisz();
  if (Q.i >= Q.lista.length - 2) dobierz();
}
async function dobierz() { // gdy kolejka się kończy, gra dalej podobne
  const u = Q.lista.at(-1); if (!U('radio') || u?.typ !== 'yt' || radioDla === u.id) return; radioDla = u.id;
  try { const n = await siec('radio', u.id); if (Q.lista.at(-1)?.id !== u.id) return; const mam = new Set([...Q.lista, ...(U('bezPowtorek') ? D.historia : [])].map(x => x.id)), zle = U('zablokowani').map(z => z.toLowerCase()); Q.lista.push(...n.filter(x => !mam.has(x.id) && !zle.some(z => (x.autor ?? '').toLowerCase().includes(z))).map(czysty)); if (panel === 'kolejka') rysujPanel(); zapisz(); } catch { radioDla = null; }
}
function skok(o) {
  if (!Q.teraz) return; if (o < 0 && (S.poz().t > 4 || Q.i === 0)) return S.przewin(0);
  if (Q.i + o >= Q.lista.length) return ustawGra(false);
  if (losowo && o > 0 && Q.i < Q.lista.length - 2) { const j = Q.i + 1 + Math.floor(Math.random() * (Q.lista.length - Q.i - 1)); [Q.lista[Q.i + 1], Q.lista[j]] = [Q.lista[j], Q.lista[Q.i + 1]]; }
  Q.i += o; wlacz();
}
function koniec() { if (sen?.utwor) { ustawSen(0); swieze = true; return ustawGra(false); } if (powtarzaj) { S.przewin(0); S.wznow(); } else skok(1); }
function przelacz() { if (!Q.teraz) return D.polubione.length ? zagraj(D.polubione) : idz('szukaj'); if (swieze) return wlacz(); gra ? S.pauza() : S.wznow(); }
function dodajNastepny(u) { if (!Q.teraz) return zagraj([u]); Q.lista.splice(Q.i + 1, 0, czysty(u)); rysujPanel(); zapisz(); powiedz('Zagra jako następny'); }
function doKolejki(u) { if (!Q.teraz) return zagraj([u]); Q.lista.push(czysty(u)); rysujPanel(); zapisz(); powiedz('Dodano do kolejki'); }

function ustawGra(x) {
  if (x) { S.efekty(); podRzad = 0; document.body.classList.remove('laduje'); } if (gra === x) return; gra = x;
  $('#graj path').setAttribute('d', IKONY[x ? 'pause' : 'play'][0]); $('#graj').ariaLabel = x ? 'Pauza' : 'Odtwórz';
  document.body.classList.toggle('stoi', !x); zglos();
}
const zglos = () => fh.wolaj('stan', { gra, tytul: Q.teraz ? `${Q.teraz.tytul}${Q.teraz.autor ? ' · ' + Q.teraz.autor : ''}`.slice(0, 100) : '' });
/** Okładka w pełnej ostrości, na duże powierzchnie. */
const duze = img => (img ?? '').replace(/=w\d+-h\d+/, '=w1200-h1200');
function pokazTeraz() {
  const u = Q.teraz; if (!u) return;
  $('#tytul').textContent = u.tytul; $('#autor').textContent = u.autor; $('#autor').disabled = !u.autorId; $('#mala').src = u.img || 'ikona.png';
  for (const i of [$('#mala'), $('#pelny .duza')]) { i.classList.remove('nowa'); void i.offsetWidth; i.classList.add('nowa'); }
  $('#okladka').src = u.img || 'ikona.png'; $('#okladka').hidden = u.typ === 'yt'; document.title = u.tytul + ' · FH Music';
  $('#pelny .duza').src = duze(u.img) || 'ikona.png'; $('#pelnyTytul').textContent = u.tytul; $('#pelnyAutor').textContent = u.autor; $('#pelny').style.setProperty('--tlo', tlo(u.img)); document.body.style.setProperty('--okladka', tlo(u.img)); if (U('akcentOkladka')) ton(u.img, true); bylZglos = '-'; if (!$('#pelny').hidden) rysujSlowa();
  serca(); zglos(); rysujPanel(); $$('#tresc .utwor').forEach(znacz);
}
// ── Minuty przypisane do konta: każde konto ma swoje, a urządzenia z tym samym kontem sumują się ──
function minuty() {
  const d = dzis(), s = { all: 0, rok: 0, mies: 0 };
  for (const [k, u] of Object.entries(D.statystyki)) { const x = Object.values(u).reduce((a, w) => a + w.s, 0); s.all += x; if (k.startsWith(d.slice(0, 4))) s.rok += x; if (k.startsWith(d.slice(0, 7))) s.mies += x; }
  return { m: CHMURA.miesiac(), all: Math.floor(s.all / 60), rok: Math.floor(s.rok / 60), mies: Math.floor(s.mies / 60) };
}
function czyjeMinuty(kto) {
  const n = kto ?? 'gosc'; if (D.czyje === n || !D.czyje && !kto) return;
  if (D.czyje) { D.konta[D.czyje] = { statystyki: D.statystyki, licznik: D.licznik }; const x = D.konta[n] ?? {}; D.statystyki = x.statystyki ?? {}; D.licznik = x.licznik ?? null; delete D.konta[n]; }
  D.czyje = n; zapisz(); // to, co grało przed pierwszym logowaniem, należy do pierwszego konta
}
let liczy = false, policzono = 0, wyslano = -1;
async function policz(co = 600) {
  const kto = KONTO?.kto; if (!kto || !U('wspolny') || liczy || Date.now() - policzono < co * 1000) return; liczy = true; policzono = Date.now();
  try {
    const m = minuty(), utwor = Object.values(D.statystyki).reverse().flatMap(u => Object.values(u)).find(u => u.typ === 'yt')?.id, l = await siec('licznik', kto, D.licznik, m, utwor);
    if (KONTO?.kto === kto) { D.licznik = l; wyslano = m.all; zapisz(); if (W.co === 'replay') rysuj(); }
  } catch (e) { console.warn('licznik', e.message); } finally { liczy = false; }
}
// ── Graj dalej: ostatni utwór i minuta z telefonu, telewizora albo innego komputera ──
let ostatni = '', nadano = 0, gralo = false, oferta = null;
const zeszyt = () => (D.teraz ??= {}, D.teraz.ja ??= CHMURA.nowyId(), D.teraz[KONTO.kto] ??= { playlista: null, widziane: 0 });
async function nadaj(t, d) { // co minutę, przy nowym utworze i przy pauzie
  const u = Q.teraz, stop = gralo && !gra; if (!gra && !stop) return; if (!u || u.typ !== 'yt' || t < 8 && u.id !== ostatni) return; gralo = gra;
  if (!stop && u.id === ostatni && Date.now() - nadano < 60000 || !KONTO?.kto || !U('wspolny') || bezSladu()) return; ostatni = u.id; nadano = Date.now();
  const kto = KONTO.kto, z = zeszyt(), kiedy = Math.floor(nadano / 1000); z.widziane = kiedy; schowajOferte();
  try { z.playlista = (await siec('teraz', kto, z.playlista, { id: u.id, tytul: u.tytul, autor: u.autor, t: Math.floor(t), d: Math.floor(d || 0), kiedy, kto: D.teraz.ja, co: 'K' })).playlista; zapisz(); } catch (e) { console.warn('teraz', e.message); }
}
async function coGralo() {
  if (gra || !KONTO?.kto || !U('wspolny') || document.hidden) return; const kto = KONTO.kto, z = zeszyt();
  try { const { playlista, wpis } = await siec('teraz', kto, z.playlista); if (KONTO?.kto !== kto || gra) return; z.playlista = playlista; if (wpis && CHMURA.nowina(wpis, D.teraz.ja, z.widziane, Date.now() / 1000)) { const u = (await siec('radio', wpis.id).catch(() => [])).find(x => x.id === wpis.id); if (KONTO?.kto === kto && !gra) pokazOferte(wpis, u ?? { typ: 'yt', id: wpis.id, tytul: wpis.tytul, autor: wpis.autor, img: `https://i.ytimg.com/vi/${wpis.id}/mqdefault.jpg` }); } } catch (e) { console.warn('teraz', e.message); }
}
function schowajOferte() { oferta = null; $('#oferta').hidden = true; }
function pokazOferte(w, u) {
  oferta = w; const od = CHMURA.odKiedy(w), koniecOferty = () => { zeszyt().widziane = w.kiedy; zapisz(); schowajOferte(); };
  $('#oferta').replaceChildren(el('img', { src: u.img, alt: '', onerror() { this.onerror = null; this.src = 'ikona.png'; } }), el('div', {}, el('small', {}, 'Ostatnio ' + CHMURA.GDZIE[w.co]), el('b', {}, w.tytul), el('small', {}, w.autor)),
    el('button', { className: 'guzik glowny', onclick: () => { koniecOferty(); zagraj([u]); odTad = od; } }, od ? 'Graj od ' + mmss(od) : 'Graj'), el('button', { className: 'guzik', onclick: koniecOferty }, 'Nie teraz'));
  $('#oferta').hidden = false;
}
let odTad = 0; // miejsce, od którego ma ruszyć utwór z innego urządzenia
setInterval(coGralo, 60000); addEventListener('focus', () => coGralo());
setInterval(() => { if (gra || W.co === 'replay' || minuty().all !== wyslano) policz(); }, 60000);
function serca() { const s = $('#serce'), x = Q.teraz && lubi(Q.teraz.id); s.hidden = !Q.teraz; s.ariaPressed = String(!!x); }
function polub(u) { if (KONTO && u.typ === 'yt') siec('polub', u.id, !lubi(u.id)).catch(() => {}); if (lubi(u.id)) D.polubione = D.polubione.filter(x => x.id !== u.id); else { D.polubione.unshift(czysty(u)); powiedz('Dodano do polubionych'); } serca(); zapisz(); if (W.co === 'polubione') rysuj(); }

let ciagnie = false, licznik = 0, linia = -1;
setInterval(async () => {
  if (silnik === 'zapas') { const s = await fh.wolaj('zapas', 'stan'); if (silnik !== 'zapas') return; if (s?.id && s.id !== Q.teraz?.id) { fh.wolaj('zapas', 'pauza'); return koniec(); } if (s) { if (!stanZapasu) { S.glos(); S.efekty(); } stanZapasu = s; ustawGra(s.gra); if (s.koniec) { stanZapasu = null; return koniec(); } } }
  const { t, d } = S.poz(); $('#teraz').textContent = mmss(t); $('#calosc').textContent = mmss(d);
  if (!ciagnie) { const p = $('#pasek'); p.value = d ? t / d * 1000 : 0; kresl(p); }
  slowaTeraz(t);
  fh.wolaj('mini-stan', { ...teraz(), t, d, gra, akcent: getComputedStyle(document.documentElement).getPropertyValue('--akcent') });
  if (gra) { const w = wstawki.find(w => t >= w[0] && t < w[1] - 1); if (w) { S.przewin(w[1]); powiedz('Pominięto wstawkę bez muzyki'); } }
  if (odTad && gra && d > 0) { S.przewin(odTad); odTad = 0; return; }
  nadaj(t, d); if (!gra || !Q.teraz || ++licznik % 2) return; sluchanie(t, d); if (bezSladu()) return;
  const s = D.statystyki[dzis()] ??= {}, u = Q.teraz, w = s[u.id] ??= { ...czysty(u), s: 0 }; w.s++; if (licznik % 40 === 0) zapisz();
}, 500);
let zanik = 1, dolicz = 0, wstawki = [], bylZglos = '';
setInterval(() => { // łagodne przejścia
  const p = U('przejscie'), { t, d } = p && gra ? S.poz() : { t: 0, d: 0 }, cel = !p || !d || d < p * 3 ? 1 : Math.max(.02, Math.min(1, t / Math.min(3, p), (d - t) / p)); if (Math.abs(cel - zanik) > .01) { zanik = cel; S.glos(); }
}, 100);
const teraz = () => { const u = Q.teraz; return u ? { tytul: u.tytul, autor: u.autor, img: u.img, id: u.typ === 'yt' ? u.id : '' } : {}; };
function sluchanie(t, d) { // Discord i ListenBrainz
  const u = Q.teraz; dolicz++; if (bezSladu()) return;
  if (U('lb') && U('lbKlucz') && u.autor) { if (dolicz === 3) fh.wolaj('listenbrainz', U('lbKlucz'), 'playing_now', teraz()); if (dolicz === Math.min(240, Math.floor((d || 240) / 2))) fh.wolaj('listenbrainz', U('lbKlucz'), 'single', teraz()).then(s => s === 401 && powiedz('ListenBrainz odrzucił token. Sprawdź go w ustawieniach')); }
}
function statusDiscord() { if (!U('discord')) return; const { t, d } = S.poz(), z = gra && !bezSladu() && Q.teraz ? { ...teraz(), t: Math.round(t), d: Math.round(d) } : null, k = z ? z.tytul + Math.round((Date.now() / 1000 - t) / 4) + d : ''; if (k !== bylZglos) { bylZglos = k; fh.wolaj('slucham', z); } }
setInterval(statusDiscord, 2000);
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
  const i = slowa.linie.findLastIndex(l => l[0] <= t + .3 + U('slowaPrzesun')); if (i === linia) return; linia = i;
  for (const c of cele()) { const l = [...c.children]; l.forEach((x, k) => x.classList.toggle('teraz', k === i)); if (l[i]) c.scrollTo({ top: l[i].offsetTop - c.offsetTop - c.clientHeight / 2 + l[i].offsetHeight / 2, behavior: 'smooth' }); }
}

// ── Elementy ──
const pusto = (a, b, ...d) => el('div', { className: 'pusto' }, el('h2', { textContent: a }), el('p', { textContent: b }), d);
const czeka = () => el('div', { className: 'czeka' }, [...Array(10)].map(() => el('i')));
const Z_IKONA = { Odtwórz: 'play', Losowo: 'shuffle', 'Zapisz jako playlistę': 'list-plus', 'Dodaj do biblioteki': 'plus', 'W bibliotece': 'check', 'Edytuj playlistę': 'pencil-simple', 'Dodaj utwory': 'plus', 'Kopiuj link': 'link', 'Dodaj pliki': 'plus', Wyczyść: 'trash', Usuń: 'trash', 'Usuń playlistę': 'trash', 'Zmień nazwę': 'pencil-simple', Zapisz: 'floppy-disk', Wczytaj: 'upload-simple', Wyzeruj: 'trash', Przywróć: 'arrow-counter-clockwise', Wyloguj: 'sign-out', 'Zaloguj się': 'user-circle', Discord: 'discord-logo', 'Zgłoś problem': 'bug', 'Kod źródłowy': 'github-logo', 'Sprawdź aktualizacje': 'arrows-clockwise', 'Uruchom ponownie': 'arrows-clockwise', 'Spróbuj ponownie': 'arrows-clockwise', 'Otwórz stronę': 'arrow-square-out' };
const guzik = (t, f, glowny) => el('button', { className: 'guzik' + (glowny ? ' glowny' : ''), innerHTML: Z_IKONA[t] ? ikona(Z_IKONA[t]) : '', onclick: f }, el('span', { textContent: t }));
function znacz(w) { const tu = w.dataset.id === Q.teraz?.id, a = w.querySelector('.art'); w.classList.toggle('gra', tu); a.classList.toggle('fala', tu); a.replaceChildren(...(tu ? [el('i'), el('i'), el('i')] : [])); }
function wiersz(u, graj, koncowka, zListy) {
  const w = el('div', { className: 'utwor', tabIndex: 0, ondblclick: graj, onkeydown: e => e.key === 'Enter' && e.target === w && graj(), oncontextmenu: e => { e.preventDefault(); menuUtworu(e.clientX, e.clientY, u, zListy); } },
    el('div', { className: 'art', css: { backgroundImage: tlo(u.img) }, onclick: graj }), el('div', { onclick: graj }, el('b', { textContent: u.tytul }), el('small', { textContent: u.autor })));
  w.dataset.id = u.id; znacz(w);
  if (koncowka !== undefined) { if (koncowka) w.append(koncowka); return w; }
  const s = el('button', { className: 'ikonka', innerHTML: ikona('heart'), ariaLabel: 'Polub', ariaPressed: String(lubi(u.id)), onclick: e => { e.stopPropagation(); polub(u); s.ariaPressed = String(lubi(u.id)); } });
  w.append(el('time', { textContent: u.czas ? mmss(u.czas) : '' }), s, el('button', { className: 'ikonka', innerHTML: ikona('dots-three'), ariaLabel: 'Więcej', onclick: e => { e.stopPropagation(); const r = e.currentTarget.getBoundingClientRect(); menuUtworu(r.right, r.bottom, u, zListy); } }));
  return w;
}
const lista = (l, zListy) => l.map((u, i) => { const w = wiersz(u, () => zagraj(l, i), undefined, zListy); w.prepend(el('span', { className: 'nr', textContent: i + 1 })); return w; });
function kafel(p, l) {
  const graj = p.typ === 'yt' ? () => zagraj([p]) : () => idz('strona', p.id);
  return el('button', { className: 'kafel ' + p.typ, onclick: graj, title: p.tytul, oncontextmenu: e => { if (p.typ === 'yt') { e.preventDefault(); menuUtworu(e.clientX, e.clientY, p); } } },
    el('div', { className: 'art', css: { backgroundImage: tlo(p.img) } }, p.typ !== 'wykonawca' ? el('i', { innerHTML: ikona('play'), onclick: e => { e.stopPropagation(); p.typ === 'yt' ? graj() : grajStrone(p.id); } }) : null), el('b', { textContent: p.tytul }), el('small', { textContent: p.autor }));
}
async function grajStrone(id) { try { const s = await wezStrone(id), u = utworyZ(s); u.length ? zagraj(u) : idz('strona', id); } catch { powiedz('Nie udało się wczytać'); } }
const wezStrone = async id => { const m = ZKONTA.find(p => p.id === id); if (!m) return siec('otworz', id); const s = await siec('moja', id, m.tytul); return { ...s, autor: moja(id) ? s.autor : m.autor }; };
const utworyZ = s => s.polki.find(p => p.pozycje[0]?.typ === 'yt')?.pozycje.filter(x => x.typ === 'yt') ?? [];
function karuzela(l) { const k = el('div', { className: 'karuzela' }, l.map(x => kafel(x))), s = o => el('button', { innerHTML: ikona('caret-right'), ariaLabel: o < 0 ? 'W lewo' : 'W prawo', onclick: () => k.scrollBy({ left: o * k.clientWidth * .85 }) }); return el('div', { className: 'polka' }, s(-1), k, s(1)); }
function polka(p) { const same = p.pozycje.every(x => x.typ === 'yt'); return [p.tytul ? el('h2', { textContent: p.tytul }) : null, same && !p.kafle ? el('div', {}, lista(p.pozycje)) : karuzela(p.pozycje)]; }

function menuUtworu(x, y, u, zListy) {
  otworzMenu(x, y, [['Zagraj następny', () => dodajNastepny(u)], ['Dodaj do kolejki', () => doKolejki(u)], u.typ === 'yt' && ['Radio z tego utworu', () => zagraj([u])], null,
    [lubi(u.id) ? 'Usuń z polubionych' : 'Dodaj do polubionych', () => { polub(u); }], ...dokad(u).map(p => ['Dodaj do: ' + p.tytul, () => dolacz(p, u)]), ['Nowa playlista z tym utworem', () => nowaPlaylista([u])],
    zListy && ['Usuń z tej listy', () => zListy(u)], null, u.autor && ['Nie proponuj tego wykonawcy', () => { const z = u.autor.split(',')[0].trim(); if (!U('zablokowani').includes(z)) ust('zablokowani', [...U('zablokowani'), z]); powiedz('Zablokowano: ' + z); }], u.autorId && ['Przejdź do wykonawcy', () => idz('strona', u.autorId)], u.typ === 'yt' && ['Kopiuj link', () => fh.wolaj('kopiuj', 'https://music.youtube.com/watch?v=' + u.id).then(() => powiedz('Skopiowano link'))]]);
}
function otworzMenu(x, y, p) {
  const m = $('#menu'); m.replaceChildren(...p.filter((z, i, t) => z !== false && z !== undefined && !(z === null && !t[i + 1] && i === t.length - 1)).filter(z => z !== '').map(z => z ? el('button', { role: 'menuitem', textContent: z[0], onclick: () => { m.hidden = true; z[1](); } }) : el('hr')));
  m.hidden = false; m.style.left = Math.max(8, Math.min(x, innerWidth - m.offsetWidth - 8)) + 'px'; m.style.top = Math.max(8, Math.min(y, innerHeight - m.offsetHeight - 8)) + 'px'; m.querySelector('button')?.focus();
}
addEventListener('pointerdown', e => { if (!e.target.closest('#menu')) $('#menu').hidden = true; if (!e.target.closest('#podpowiedzi,#szukajka')) $('#podpowiedzi').hidden = true; });
function zapytaj(tytul, wartosc = '') { const d = $('#okienko'), i = d.querySelector('input'); d.querySelector('h2').textContent = tytul; i.value = wartosc; d.returnValue = ''; d.showModal(); i.select(); return new Promise(ok => d.onclose = () => ok(d.returnValue === 'tak' && i.value.trim() || null)); }
$('#okienko [value=nie]').onclick = () => $('#okienko').close();
// ── Playlisty: na tym komputerze albo na koncie YouTube ──
// Czy playlista jest Twoja: tak, nie albo undefined, gdy YouTube tego nie podał i okaże się to przy pierwszej zmianie.
const moja = id => { if (D.wlasne[id] != null) return !!D.wlasne[id]; const p = ZKONTA.find(p => p.id === id); return !p || id === 'VLLL' ? false : !p.autor || p.autor === KONTO?.nazwa || /prywatna|private/i.test(p.autor) || undefined; };
async function zmienKonto(id, co) { try { return await siec('zmienListe', id, co); } catch (e) { if (/nie pozwala/.test(e.message)) { D.wlasne[id] = false; zapisz(); rysuj(); throw new Error('To cudza playlista. Możesz zapisać jej kopię i zmienić ją u siebie.'); } throw e; } }
const wBibliotece = id => ZKONTA.some(p => p.id === id) || D.zapisane.some(p => p.id === id);
const dokad = u => [...D.playlisty, ...(u.typ === 'yt' ? ZKONTA.filter(p => moja(p.id) !== false) : [])];
/** Okładka z pliku, przycięta do kwadratu i zmniejszona. */
async function kwadrat(plik) { const b = await createImageBitmap(plik), n = Math.min(b.width, b.height), c = el('canvas', { width: 600, height: 600 }); c.getContext('2d').drawImage(b, (b.width - n) / 2, (b.height - n) / 2, n, n, 0, 0, 600, 600); return c.toDataURL('image/jpeg', .86); }
function formularz({ tytul = '', opis = '', okladka = '', widok = 'PRIVATE', gdzie = KONTO ? 'konto' : 'tu' } = {}, edycja) {
  const d = $('#lista'), o = d.querySelector('.okl'), plik = d.querySelector('[type=file]'), f = d.querySelector('form'), w = { okladka, widok, gdzie };
  const pokaz = () => {
    o.style.backgroundImage = w.okladka ? tlo(w.okladka) : ''; o.classList.toggle('jest', !!w.okladka); d.querySelector('.gdzie').hidden = !KONTO || !!edycja; d.querySelector('.widok').hidden = w.gdzie !== 'konto';
    d.querySelectorAll('.gdzie button').forEach(b => { b.ariaPressed = String(b.value === w.gdzie); }); d.querySelectorAll('.widok button').forEach(b => { b.ariaPressed = String(b.value === w.widok); });
    d.querySelector('.uwaga').textContent = w.gdzie !== 'konto' ? 'Playlista będzie tylko na tym komputerze.' + (KONTO ? '' : ' Zaloguj się, żeby mieć ją też na telefonie i telewizorze.') : { PRIVATE: 'Widzisz ją tylko Ty.', UNLISTED: 'Zobaczy ją każdy, komu wyślesz link.', PUBLIC: 'Każdy może ją znaleźć i dodać do siebie.' }[w.widok] ?? 'Widoczność zostaje bez zmian.';
  };
  d.querySelector('h2').textContent = edycja ? 'Edytuj playlistę' : 'Nowa playlista'; d.querySelector('[value=tak]').textContent = edycja ? 'Zapisz' : 'Utwórz'; f.tytul.value = tytul; f.opis.value = opis; plik.value = '';
  o.onclick = () => plik.click(); plik.onchange = async () => { if (!plik.files[0]) return; try { w.okladka = await kwadrat(plik.files[0]); } catch { powiedz('Tego obrazka nie da się otworzyć'); } pokaz(); };
  d.querySelectorAll('.gdzie button').forEach(b => { b.onclick = () => { w.gdzie = b.value; pokaz(); }; }); d.querySelectorAll('.widok button').forEach(b => { b.onclick = () => { w.widok = b.value; pokaz(); }; });
  d.querySelector('[value=nie]').onclick = () => d.close(); f.onsubmit = e => { if (!f.tytul.value.trim()) { e.preventDefault(); f.tytul.focus(); } };
  d.returnValue = ''; pokaz(); d.showModal(); f.tytul.focus();
  return new Promise(ok => { d.onclose = () => ok(d.returnValue === 'tak' ? { ...w, tytul: f.tytul.value.trim(), opis: f.opis.value.trim() } : null); });
}
const okladka = (id, img) => { if (img) D.okladki[id] = img; else delete D.okladki[id]; };
async function nowaPlaylista(utwory = [], nazwa) {
  const n = await formularz({ tytul: nazwa, gdzie: KONTO && utwory.every(u => u.typ === 'yt') ? 'konto' : 'tu' }); if (!n) return;
  let id = crypto.randomUUID();
  if (n.gdzie === 'konto') {
    try { id = await siec('nowaLista', { ...n, okladka: undefined, utwory: utwory.filter(u => u.typ === 'yt').map(u => u.id) }); } catch (e) { return powiedz(e.message); }
    D.wlasne[id] = { opis: n.opis, widok: n.widok }; ZKONTA.splice(1, 0, { typ: 'playlista', id, tytul: n.tytul, autor: '', img: utwory[0]?.img ?? '' });
  } else D.playlisty.push({ id, tytul: n.tytul, opis: n.opis, utwory: utwory.map(czysty) });
  okladka(id, n.okladka); zapisz(); rysujBok(); idz(n.gdzie === 'konto' ? 'strona' : 'playlista', id, n.gdzie === 'konto' ? { dane: { id, tytul: n.tytul, autor: '', img: utwory[0]?.img ?? '', polki: [{ tytul: '', pozycje: utwory }] } } : {});
}
async function edytuj(p, naKoncie) {
  const byl = naKoncie ? D.wlasne[p.id] ?? {} : p, n = await formularz({ tytul: p.tytul, opis: byl.opis, okladka: D.okladki[p.id], widok: naKoncie ? byl.widok ?? '' : '', gdzie: naKoncie ? 'konto' : 'tu' }, true); if (!n) return;
  if (naKoncie) {
    try { await zmienKonto(p.id, { tytul: n.tytul !== p.tytul ? n.tytul : null, opis: n.opis !== (byl.opis ?? '') ? n.opis : null, widok: n.widok !== byl.widok ? n.widok : '' }); } catch (e) { return powiedz(e.message); }
    D.wlasne[p.id] = { opis: n.opis, widok: n.widok }; const z = ZKONTA.find(x => x.id === p.id); if (z) z.tytul = n.tytul; if (W.dane) W.dane.tytul = n.tytul;
  } else Object.assign(p, { tytul: n.tytul, opis: n.opis });
  okladka(p.id, n.okladka); zapisz(); rysuj(); powiedz('Zapisano');
}
/** Utwór do playlisty: lokalnej od razu, a na koncie po potwierdzeniu z YouTube. */
async function dolacz(p, u) {
  const naKoncie = !p.utwory, l = naKoncie ? W.x === p.id && W.dane ? W.dane.polki[0].pozycje : [] : p.utwory; if (l.some(z => z.id === u.id)) { powiedz('Już tam jest'); return false; }
  if (naKoncie) try { await zmienKonto(p.id, { dodaj: [u.id] }); } catch (e) { powiedz(e.message); return false; }
  l.push(czysty(u)); if (naKoncie && !p.img) p.img = u.img; zapisz(); rysujBok(); powiedz('Dodano do „' + p.tytul + '”'); return true;
}
async function doBiblioteki(s) {
  const tak = !wBibliotece(s.id); if (KONTO) try { await siec('zapiszListe', s.id, tak); } catch (e) { return powiedz(e.message); }
  if (tak) (KONTO ? ZKONTA : D.zapisane).push({ typ: 'playlista', id: s.id, tytul: s.tytul, autor: s.autor || 'YouTube Music', img: s.img }); else { ZKONTA = ZKONTA.filter(p => p.id !== s.id); D.zapisane = D.zapisane.filter(p => p.id !== s.id); }
  if (KONTO) D.wlasne[s.id] = false; zapisz(); rysujBok(); rysuj(); powiedz(tak ? 'Dodano do Twoich playlist' : 'Usunięto z Twoich playlist');
}
/** Szukanie utworów prosto na stronie playlisty. */
function dodawanie(p) {
  const wyniki = el('div', { className: 'wyniki' }), pole = el('input', { type: 'search', placeholder: 'Znajdź utwór do dodania', ariaLabel: 'Znajdź utwór do dodania', autocomplete: 'off' }); let nr = 0, czas;
  const propozycje = () => wiersze(D.historia.filter(u => u.typ === 'yt' || p.utwory).slice(0, 6), 'Ostatnio grane');
  const wiersze = (l, t) => wyniki.replaceChildren(...(l.length ? [el('small', { textContent: t }), ...l.map(u => el('div', { className: 'wynik' }, el('div', { className: 'art', css: { backgroundImage: tlo(u.img) } }), el('div', {}, el('b', { textContent: u.tytul }), el('small', { textContent: u.autor })), guzik('Dodaj', async e => { const b = e.currentTarget; b.disabled = true; if (await dolacz(p, u)) { const t = $('#tresc').scrollTop; odswiezListe(p); $('#tresc').scrollTop = t; b.querySelector('span').textContent = 'Dodano'; } else b.disabled = false; })))] : [el('small', { textContent: t })]));
  pole.oninput = () => { clearTimeout(czas); const q = pole.value.trim(), n = ++nr; if (!q) return propozycje(); czas = setTimeout(async () => { try { const r = (await siec('szukaj', q, 'utwory')).flatMap(x => x.pozycje).filter(u => u.typ === 'yt').slice(0, 12); if (n === nr) wiersze(r, r.length ? 'Wyniki' : 'Nic nie znaleziono'); } catch { if (n === nr) wiersze([], 'Brak połączenia'); } }, 350); };
  propozycje(); return el('section', { className: 'dodawanie' }, el('h2', { textContent: 'Dodaj utwory' }), pole, wyniki);
}
const naLiscie = p => p.utwory ?? W.dane.polki[0].pozycje;
function usunZListy(p) { return async u => { if (p.utwory) p.utwory = p.utwory.filter(z => z.id !== u.id); else { try { await zmienKonto(p.id, { usun: [u.id] }); } catch (e) { return powiedz(e.message); } W.dane.polki[0].pozycje = naLiscie(p).filter(z => z.id !== u.id); } zapisz(); rysuj(); }; }
const utworyListy = p => el('div', { id: 'utworyListy' }, naLiscie(p).length ? lista(naLiscie(p), usunZListy(p)) : [pusto('Pusta playlista', 'Znajdź niżej pierwszy utwór albo dodaj go z menu ⋯ przy utworze.')]);
async function odswiezListe(p) { $('#utworyListy')?.replaceWith(utworyListy(p)); $('#tresc .naglowek')?.replaceWith((await WIDOKI[W.co]())[0]); }

// ── Widoki ──
let W = { co: 'glowna' }; const slad = []; let nrWidoku = 0;
function idz(co, x, dodatki = {}) { if (W.co !== co || W.x !== x) { W.przewin = $('#tresc').scrollTop; slad.push(W); } W = { co, x, ...dodatki }; rysuj(); }
/** Wszystkie playlisty: z tego komputera, z konta i zapisane. */
const zbior = () => [...D.playlisty.map(p => ({ tytul: p.tytul, opis: liczba(p.utwory.length, 'utwór', 'utwory', 'utworów'), img: D.okladki[p.id] ?? p.utwory[0]?.img, co: 'playlista', x: p.id })), ...[...ZKONTA, ...D.zapisane.filter(p => !ZKONTA.some(z => z.id === p.id))].map(p => ({ tytul: p.tytul, opis: moja(p.id) ? 'Twoja playlista' : p.autor || 'YouTube Music', img: D.okladki[p.id] ?? p.img, co: 'strona', x: p.id }))];
const pozycja = p => { const b = el('button', { className: 'lista', title: p.tytul, onclick: () => idz(p.co, p.x) }, el('div', { className: 'art', css: { backgroundImage: tlo(p.img) } }), el('div', {}, el('b', { textContent: p.tytul }), el('small', { textContent: p.opis }))); b.toggleAttribute('aria-current', W.co === p.co && W.x === p.x); return b; };
function rysujBok() {
  $$('#bok [data-w]').forEach(b => b.toggleAttribute('aria-current', b.dataset.w === W.co)); $('#cofnij').disabled = !slad.length && $('#pelny').hidden;
  const l = zbior().map(pozycja);
  $('#playlisty').replaceChildren(...(l.length ? l : [el('small', { textContent: KONTO ? 'Kliknij +, żeby zrobić pierwszą playlistę.' : 'Kliknij + albo zaloguj się, żeby zobaczyć playlisty z YouTube.', css: { display: 'block', padding: '6px 12px' } })]));
}
function naglowek(n, podpis, akcje) { ton(n.img); return el('div', { className: 'naglowek' + (/^UC/.test(n.id ?? '') ? ' okragly' : '') }, el('div', { className: 'art', css: { backgroundImage: tlo(n.img) } }), el('div', {}, el('h1', { textContent: n.tytul }), el('p', { textContent: podpis }), el('div', { className: 'rzad' }, akcje))); }
const doGrania = l => l.length ? [guzik('Odtwórz', () => zagraj(l), true), guzik('Losowo', () => { losowo = true; $('#losowo').ariaPressed = 'true'; zagraj([...l].sort(() => Math.random() - .5)); })] : [];
const WIDOKI = {
  async glowna() {
    const o = D.historia.slice(0, 12), g = ['Dobrej nocy', 'Dzień dobry', 'Dzień dobry', 'Dobry wieczór'][Math.floor(new Date().getHours() / 6)];
    ton(o[0]?.img); const start = [U('powitanie') ? el('h1', { textContent: g + (KONTO?.nazwa ? ', ' + KONTO.nazwa.split(' ')[0] : '') }) : null, o.length ? el('div', { className: 'szybkie' }, o.slice(0, 8).map((u, i) => el('button', { className: 'szybki', title: u.tytul, onclick: () => zagraj(o, i) }, el('div', { className: 'art', css: { backgroundImage: tlo(u.img) } }), el('span', { textContent: u.tytul })))) : null];
    try { W.dane ??= await siec('glowna'); } catch (e) { return [...start, brak()]; }
    // Bez zgadywania: podobne do tego, czego naprawdę słuchasz.
    const s = U('podobne') ? o.filter(u => u.typ === 'yt').slice(0, 2) : []; W.podobne ??= await Promise.all(s.map(u => siec('radio', u.id).then(p => ({ tytul: 'Podobne do: ' + u.tytul, kafle: true, pozycje: p.filter(x => x.id !== u.id).slice(0, 16) })).catch(() => null)));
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
    if (/^VL/.test(W.x)) {
      const p = ZKONTA.find(z => z.id === W.x) ?? { id: W.x, tytul: s.tytul, img: s.img }, link = guzik('Kopiuj link', () => fh.wolaj('kopiuj', 'https://music.youtube.com/playlist?list=' + W.x.slice(2)).then(() => powiedz('Skopiowano link'))), n = { ...s, id: '', img: D.okladki[W.x] ?? s.img };
      if (moja(W.x) !== false) {
        const widok = { PRIVATE: 'prywatna', UNLISTED: 'z linkiem', PUBLIC: 'publiczna' }[D.wlasne[W.x]?.widok]; s.polki[0] ??= { tytul: '', pozycje: [] };
        return [naglowek(n, [moja(W.x) ? 'Twoja playlista' : s.autor, widok, liczba(ile, 'utwór', 'utwory', 'utworów'), D.wlasne[W.x]?.opis].filter(Boolean).join(' · '), [...doGrania(u), guzik('Edytuj playlistę', () => edytuj({ ...p, tytul: s.tytul }, true)), link, !moja(W.x) ? guzik('W bibliotece', () => doBiblioteki({ ...s, id: W.x })) : guzik('Usuń playlistę', async () => { if (!confirm(`Usunąć playlistę „${s.tytul}” z konta?`)) return; try { await siec('skasujListe', p.id); } catch (e) { return powiedz(e.message); } ZKONTA = ZKONTA.filter(z => z.id !== p.id); okladka(p.id); delete D.wlasne[p.id]; zapisz(); idz('glowna'); })]), utworyListy(p), dodawanie(p)];
      }
      if (W.x !== 'VLLL') return [naglowek(n, [s.autor, ile ? liczba(ile, 'utwór', 'utwory', 'utworów') : ''].filter(Boolean).join(' · '), [...doGrania(u), guzik(wBibliotece(W.x) ? 'W bibliotece' : 'Dodaj do biblioteki', () => doBiblioteki({ ...s, id: W.x })), ile ? guzik('Zapisz jako playlistę', () => nowaPlaylista(u, s.tytul)) : null, link]), ...s.polki.flatMap((p, i) => polka(i ? p : { ...p, tytul: p.pozycje[0]?.typ === 'yt' ? '' : p.tytul }))];
    }
    return [naglowek(s, [s.autor, ile ? liczba(ile, 'utwór', 'utwory', 'utworów') : ''].filter(Boolean).join(' · '), [...doGrania(u), ile ? guzik('Zapisz jako playlistę', () => nowaPlaylista(u, s.tytul)) : null]), ...s.polki.flatMap((p, i) => polka(i ? p : { ...p, tytul: p.pozycje[0]?.typ === 'yt' ? '' : p.tytul }))];
  },
  biblioteka() {
    ton(); const bez = t => t.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/ł/g, 'l'), dol = el('div', {}), ile = el('small', {}), pole = el('input', { type: 'search', placeholder: 'Szukaj w playlistach', ariaLabel: 'Szukaj w playlistach', value: W.fraza ?? '' });
    const SORT = [['ostatnie', 'Ostatnie'], ['az', 'A–Z'], ['za', 'Z–A']], sort = guzik('', () => { D.ust.sortBib = SORT[(SORT.findIndex(s => s[0] === (D.ust.sortBib ?? 'ostatnie')) + 1) % 3][0]; zapisz(); pokaz(); }), widok = guzik('', () => { D.ust.kafleBib = !D.ust.kafleBib; zapisz(); pokaz(); });
    const pokaz = () => {
      const s = D.ust.sortBib ?? 'ostatnie', l = zbior().filter(p => bez(p.tytul).includes(bez(pole.value.trim()))); if (s !== 'ostatnie') l.sort((a, b) => a.tytul.localeCompare(b.tytul, 'pl') * (s === 'az' ? 1 : -1));
      W.fraza = pole.value; sort.lastChild.textContent = SORT.find(x => x[0] === s)[1]; widok.lastChild.textContent = D.ust.kafleBib ? 'Widok listy' : 'Widok siatki'; ile.textContent = liczba(l.length, 'playlista', 'playlisty', 'playlist');
      dol.replaceChildren(l.length ? el('div', { className: D.ust.kafleBib ? 'siatka' : 'wykaz' }, l.map(p => D.ust.kafleBib ? el('button', { className: 'kafel', title: p.tytul, onclick: () => idz(p.co, p.x) }, el('div', { className: 'art', css: { backgroundImage: tlo(p.img) } }), el('b', { textContent: p.tytul }), el('small', { textContent: p.opis })) : pozycja(p))) : pusto(pole.value ? 'Brak wyników dla „' + pole.value + '”' : 'Nie masz jeszcze playlist', pole.value ? 'Spróbuj innej pisowni.' : 'Kliknij + obok „Twoje playlisty”.'));
    };
    pole.oninput = pokaz; pokaz(); return [el('h1', { textContent: 'Biblioteka' }), el('div', { className: 'rzad pasekBib' }, pole, sort, widok, ile), dol];
  },
  polubione() { const l = D.polubione; return [naglowek({ tytul: 'Polubione', img: l[0]?.img }, liczba(l.length, 'utwór', 'utwory', 'utworów'), doGrania(l)), ...(l.length ? lista(l) : [pusto('Jeszcze nic tu nie ma', 'Kliknij serce przy utworze, a trafi tutaj.')])]; },
  historia() { const l = D.historia; return [naglowek({ tytul: 'Ostatnio grane', img: l[0]?.img }, liczba(l.length, 'utwór', 'utwory', 'utworów'), [...doGrania(l), l.length ? guzik('Wyczyść', () => { D.historia = []; zapisz(); rysuj(); }) : null]), ...lista(l)]; },
  playlista() {
    const p = D.playlisty.find(z => z.id === W.x); if (!p) { W = { co: 'glowna' }; return WIDOKI.glowna(); }
    return [naglowek({ tytul: p.tytul, img: D.okladki[p.id] ?? p.utwory[0]?.img }, [liczba(p.utwory.length, 'utwór', 'utwory', 'utworów'), 'na tym komputerze', p.opis].filter(Boolean).join(' · '), [...doGrania(p.utwory), guzik('Edytuj playlistę', () => edytuj(p)), guzik('Usuń playlistę', () => { if (!confirm(`Usunąć playlistę „${p.tytul}”?`)) return; D.playlisty = D.playlisty.filter(z => z !== p); okladka(p.id); zapisz(); idz('glowna'); })]), utworyListy(p), dodawanie(p)];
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
    policz(30); const min = CHMURA.suma(KONTO && U('wspolny') ? D.licznik : null, minuty()), ile = n => n.toLocaleString('pl');
    if (!min.all) return [pusto('Replay czeka na muzykę', 'Posłuchaj przez chwilę, a zobaczysz tu swój rok.' + (KONTO ? '' : ' Po zalogowaniu zobaczysz też minuty z telefonu i telewizora.'))];
    const top = [...suma.values()].sort((a, b) => b.s - a.s), art = {}; for (const u of top) if (u.autor) art[u.autor] = (art[u.autor] || 0) + u.s;
    const dni = [...Array(14)].map((_, i) => { const d = new Date(); d.setDate(d.getDate() - 13 + i); return Object.values(D.statystyki[d.toLocaleDateString('sv')] ?? {}).reduce((a, b) => a + b.s, 0); }), m = Math.max(...dni, 1), naj = Object.entries(art).sort((a, b) => b[1] - a[1])[0];
    return [el('h1', { textContent: 'Replay ' + rok }), el('div', { className: 'plakat' }, 'Minuty z muzyką od początku', el('div', { className: 'wielki', id: 'minuty', textContent: ile(min.all) }), `W tym roku ${ile(min.rok)}, w tym miesiącu ${ile(min.mies)}` + (min.urzadzen > 1 ? `. Razem z ${liczba(min.urzadzen, 'urządzenia', 'urządzeń', 'urządzeń')} na koncie ${KONTO.nazwa}` : '')), naj ? el('div', { className: 'plakat' }, 'Wykonawca numer jeden', el('h1', { textContent: naj[0] })) : null,
      el('div', { className: 'plakat' }, 'Ostatnie dwa tygodnie', el('div', { className: 'slupki' }, dni.map(x => el('i', { css: { height: x / m * 100 + '%' } })))), ...(top.length ? [el('h2', { textContent: 'Najczęściej grane na tym komputerze' }), ...lista(top.slice(0, 10))] : [])];
  },
  ustawienia() {
    ton(); const k = W.dzial ?? 0, szukane = el('input', { className: 'szukajUst', type: 'search', placeholder: 'Szukaj w ustawieniach', ariaLabel: 'Szukaj w ustawieniach', value: W.szukane ?? '', oninput: e => { W.szukane = e.target.value; tresc.replaceChildren(...wnetrze()); } });
    const dzialy = [...OPCJE.map(o => o.nazwa), 'Konto i dane'], tresc = el('div', { className: 'dzialUst' });
    const wnetrze = () => { const q = (W.szukane ?? '').trim().toLowerCase(); if (q) { const l = OPCJE.flatMap(s => s.lista).filter(o => (o[2] + ' ' + o[3]).toLowerCase().includes(q)); return l.length ? l.map(opcja) : [pusto('Nie ma takiej opcji', 'Spróbuj innego słowa.')]; } return W.dzial === OPCJE.length ? konto() : [!W.dzial && U('szklo') ? podgladSzkla() : null, ...OPCJE[W.dzial ?? 0].lista.map(opcja)].filter(Boolean); };
    const karty = el('div', { className: 'rzad kartyUst' }, dzialy.map((n, i) => { const b = guzik(n, () => { W.dzial = i; W.szukane = szukane.value = ''; karty.childNodes.forEach((x, z) => x.ariaPressed = String(z === i)); tresc.replaceChildren(...wnetrze()); }); b.ariaPressed = String(i === k); return b; }));
    tresc.append(...wnetrze()); return [el('div', { className: 'glowaUst' }, el('h1', { textContent: 'Ustawienia' }), szukane), karty, tresc];
  },
};
/** Kawałek prawdziwego szkła nad ruchomymi kolorami: zostaje na górze, gdy ruszasz suwakami, i da się go przesuwać. */
function podgladSzkla() {
  const u = Q.teraz, p = el('div', { className: 'probka' }, el('img', { src: u?.img || 'ikona.png', alt: '', draggable: false }), el('div', {}, el('b', { textContent: u?.tytul ?? 'Podgląd na żywo' }), el('small', { textContent: u?.autor || 'Przesuń mnie myszką' })), el('span', { innerHTML: ikona('play') }));
  let x = 0, y = 0; p.onpointerdown = e => { p.setPointerCapture(e.pointerId); const x0 = e.clientX - x, y0 = e.clientY - y; p.onpointermove = r => { x = Math.max(-260, Math.min(260, r.clientX - x0)); y = Math.max(-64, Math.min(64, r.clientY - y0)); p.style.translate = `${x}px ${y}px`; }; p.onpointerup = () => p.onpointermove = null; };
  setTimeout(soczewki, 60); return el('div', { id: 'podglad' }, el('i'), el('i'), el('i'), el('i'), el('b', { textContent: 'Liquid Glass' }), p);
}
const wiersz2 = (t, o, ...k) => el('div', { className: 'ust' }, el('div', {}, t, o ? el('small', { textContent: o }) : null), ...k);
function konto() {
  const stanAkt = el('div', { className: 'ust', id: 'stanAkt' }); setTimeout(() => fh.wolaj('akt').then(pokazAkt));
  return [KONTO ? el('div', { className: 'ust' }, el('div', { className: 'rzad' }, KONTO.zdjecie ? el('img', { src: KONTO.zdjecie, alt: '' }) : null, el('div', {}, KONTO.nazwa, el('small', { textContent: 'Zalogowano kodem' }))), guzik('Wyloguj', wyloguj)) : wiersz2('Konto YouTube', 'Twoje playlisty i polubione z YouTube.', guzik('Zaloguj się', zaloguj, true)), stanAkt,
    wiersz2('Kopia zapasowa', 'Playlisty, polubione, historia, statystyki i ustawienia w jednym pliku.', guzik('Zapisz', async () => { await zapiszTeraz(); if (await fh.wolaj('eksport')) powiedz('Zapisano kopię'); }), guzik('Wczytaj', wczytajKopie)),
    wiersz2('Statystyki Replay', 'Licznik minut i najczęściej granych.', guzik('Wyzeruj', () => { if (confirm('Usunąć statystyki z tego komputera? Minuty zapisane na koncie zostaną. Tego nie da się cofnąć.')) { D.statystyki = {}; zapisz(); powiedz('Wyzerowano'); } })), wiersz2('Ustawienia', 'Wróć do tego, co było na początku.', guzik('Przywróć', () => { if (confirm('Przywrócić wszystkie ustawienia domyślne?')) { D.ust = { witaj: true }; zapisz(); zastosuj(); rysuj(); } })),
    wiersz2('Skróty', 'Spacja: pauza. Ctrl + ← →: utwory. Ctrl + K: szukaj. Ctrl + M: mini odtwarzacz. F: tekst na pełnym ekranie.'), el('div', { className: 'rzad', css: { marginTop: '18px' } }, guzik('Discord', () => open('https://discord.gg/vkRAj2PfSE')), guzik('Zgłoś problem', () => open('https://github.com/Alixsmx/FHmusic/issues/new')), guzik('Kod źródłowy', () => open('https://github.com/Alixsmx/FHmusic')))];
}
async function wczytajKopie() { const k = await fh.wolaj('import'); if (!k) return; if (k.blad) return powiedz('To nie jest kopia FH Music'); if (!confirm(`Wczytać kopię? Zastąpi obecne playlisty (${D.playlisty.length}) i polubione (${D.polubione.length}).`)) return; for (const x of ['polubione', 'playlisty', 'zapisane', 'wlasne', 'okladki', 'historia', 'pliki', 'statystyki']) if (k[x]) D[x] = k[x]; if (k.licznik && k.czyje === D.czyje) D.licznik = k.licznik; D.ust = { ...D.ust, ...k.ust }; await zapiszTeraz(); zastosuj(); W = { co: 'glowna' }; rysuj(); powiedz('Wczytano kopię'); }
function pokazAkt(a) {
  const b = $('#aktualizacja'), s = $('#stanAkt'), og = { najnowsza: 'Masz najnowszą wersję.', sprawdzam: 'Sprawdzam…', blad: 'Nie udało się sprawdzić. Sprawdź internet.', jest: `Jest wersja ${a.wersja}.`, pobieram: `Pobieram wersję ${a.wersja}: ${a.ile ?? 0}%`, gotowe: `Wersja ${a.wersja} jest gotowa.` }[a.stan] ?? 'Sprawdza się sama co minutę.';
  const zainstaluj = () => zapiszTeraz().then(() => fh.wolaj('zainstaluj')); b.hidden = !['pobieram', 'gotowe'].includes(a.stan); b.textContent = a.stan === 'gotowe' ? `Wersja ${a.wersja} gotowa. Uruchom ponownie` : og; b.style.setProperty('--p', (a.stan === 'gotowe' ? 100 : a.ile ?? 0) + '%'); b.onclick = () => a.stan === 'gotowe' && zainstaluj();
  if (s) s.replaceChildren(el('div', {}, 'FH Music ' + D._wersja, el('small', { textContent: og })), a.stan === 'gotowe' ? guzik('Uruchom ponownie', zainstaluj, true) : guzik('Sprawdź aktualizacje', () => fh.wolaj('sprawdz')));
}

// ── Opcje ──
function ust(k, v) { D.ust[k] = v; zapisz(); zastosuj(k); }
function opcja([k, rodzaj, nazwa, opis, , x = {}]) {
  const v = U(k), odswiez = () => { const t = $('#tresc').scrollTop; W.przewin = t; W.bezRuchu = true; rysuj(); }; let p;
  if (rodzaj === 'wl') p = el('input', { type: 'checkbox', checked: v, onchange: e => { ust(k, e.target.checked); if (OPCJE.some(s => s.lista.some(o => o[5]?.gdy === k))) setTimeout(odswiez, 220); } });
  else if (rodzaj === 'suwak') { const napis = z => z === 0 && x.zero || (Math.round(z * 100) / 100).toLocaleString('pl') + (x.jed ?? ''), o = el('output', { textContent: napis(v) }), s = el('input', { type: 'range', min: x.min, max: x.max, step: x.krok ?? 1, value: v, oninput: e => { o.textContent = napis(+e.target.value); kresl(e.target); if (!x.koniec) ust(k, +e.target.value); }, onchange: e => ust(k, +e.target.value), ondblclick: e => { e.target.value = DOMYSLNE[k]; e.target.oninput(e); ust(k, DOMYSLNE[k]); } }); kresl(s); p = el('div', { className: 'suwak' }, s, o); }
  else if (rodzaj === 'wybor') p = el('div', { className: 'wybor' }, x.z.map(([w, n]) => { const b = el('button', { textContent: n, onclick: e => { ust(k, w); for (const y of e.target.parentNode.children) y.ariaPressed = String(y === e.target); } }); b.ariaPressed = String(w === v); return b; }));
  else if (rodzaj === 'kolor') p = el('div', { className: 'kolory' }, Object.entries(AKCENTY).map(([n, w]) => { const b = el('button', { title: n, ariaLabel: n, css: { background: w }, onclick: e => { ust(k, w); for (const y of e.target.parentNode.children) y.ariaPressed = String(y === e.target); } }); b.ariaPressed = String(w === v); return b; }), el('input', { type: 'color', value: v, title: 'Własny kolor', ariaLabel: 'Własny kolor', oninput: e => ust(k, e.target.value) }));
  else if (rodzaj === 'przyciski') p = el('div', { className: 'rzad' }, x.z.map(([n, z]) => guzik(n, () => { Object.entries(z).forEach(([a, b]) => ust(a, b)); odswiez(); })));
  else if (rodzaj === 'tekst' || rodzaj === 'haslo') p = el('div', { className: 'rzad' }, el('input', { className: 'poleUst', type: rodzaj === 'haslo' ? 'password' : 'text', value: v, placeholder: x.wzor ?? '', spellcheck: false, ariaLabel: nazwa, onchange: e => ust(k, e.target.value.trim()) }), guzik('Otwórz stronę', () => open(x.link)));
  else if (rodzaj === 'lista') p = el('div', { className: 'rzad' }, v.length ? v.map(z => guzik(z + '  ✕', () => { ust(k, v.filter(y => y !== z)); odswiez(); })) : el('small', { textContent: 'Nikogo' }));
  else if (rodzaj === 'eq') { const s = v.map((w, i) => { const r = el('input', { type: 'range', min: -12, max: 12, step: 1, value: w, ariaLabel: ['32', '64', '125', '250', '500', '1k', '2k', '4k', '8k', '16k'][i] + ' Hz', oninput: e => { const n = [...U('eq')]; n[i] = +e.target.value; ust('eq', n); kresl(e.target); } }); kresl(r); return el('label', {}, r, el('small', { textContent: ['32', '64', '125', '250', '500', '1k', '2k', '4k', '8k', '16k'][i] })); }); p = el('div', { className: 'eq' }, el('div', { className: 'rzad' }, Object.entries(EQ).map(([n, z]) => { const b = guzik(n, () => { ust('eq', [...z]); odswiez(); }); b.ariaPressed = String(z.join() === v.join()); return b; })), el('div', { className: 'pasma' }, s)); }
  const w = el(rodzaj === 'wl' ? 'label' : 'div', { className: 'ust r-' + rodzaj + (x.gdy && !U(x.gdy) ? ' nieczynne' : '') }, el('div', {}, nazwa, opis ? el('small', { textContent: opis }) : null, k === 'discordId' ? el('small', { id: 'stanDiscord' }) : null), p); return w;
}
const jasny = h => { const n = parseInt(h.slice(1), 16); return (n >> 16) * .299 + (n >> 8 & 255) * .587 + (n & 255) * .114 > 150; };
function akcent(h) { const r = document.documentElement.style; r.setProperty('--akcent', h); r.setProperty('--naAkcencie', jasny(h) ? '#000' : '#fff'); }
let podgladStartu;
function zastosuj(k) {
  if (k === 'startCzas') { clearTimeout(podgladStartu); podgladStartu = setTimeout(() => animacjaStartu('#fff', U('startCzas')), 450); }
  const r = document.documentElement, b = document.body, m = MOTYWY[U('motyw')] ?? MOTYWY.grafit; ['--tlo0', '--karta', '--pole', '--jasne'].forEach((n, i) => r.style.setProperty(n, m[i + 1]));
  if (!U('akcentOkladka')) akcent(U('akcent')); else if (k === 'akcentOkladka' || !k) ton(Q.teraz?.img, true); r.style.setProperty('--promien', U('promien') + 'px'); r.style.setProperty('--moc', U('szkloMoc') / 100); for (const [n, w] of [['rozmycie', U('szkloRozmycie') + 'px'], ['blask', U('szkloRamka') / 100], ['ramka', U('szkloGrubosc') + 'px'], ['nasycenie', U('szkloNasycenie') / 100], ['cien', U('szkloCien') / 100], ['szkloKolor', U('szkloKolor')]]) r.style.setProperty('--' + n, w); r.style.setProperty('--slowa', U('slowaRozmiar') + 'px');
  for (const [c, o] of [['szklo', 'szklo'], ['plywa', 'plywa'], ['bezPrawej', !U('prawa')], ['bezNumerow', !U('numery')], ['slowaSrodek', 'slowaSrodek'], ['slowaRozmycie', 'slowaRozmycie']]) b.classList.toggle(c, typeof o === 'string' ? U(o) : o);
  $('#czapka').hidden = !sezon() || !U('czapka'); Object.assign(b.dataset, { jakosc: U('jakosc'), ruch: U('ruch'), gestosc: U('gestosc'), czcionka: U('czcionka'), tlo: U('tlo') }); if (!k || k === 'skala') fh.wolaj('skala', U('skala') / 100); if (k === 'autostart') fh.wolaj('autostart', U('autostart'));
  if (!k || /^discord/.test(k)) { bylZglos = '-'; fh.wolaj('discord', U('discord') ? U('discordId') : ''); } if (k === 'prywatnie') bylZglos = '-'; if (!k || /^(eq|eqWl|bas|wyrownaj|balans|mono|cisza|tempo|tonacja)$/.test(k)) S.efekty(); if (k === 'przejscie') S.glos(); if (!U('chowaj') || !U('plywa')) zwin(false); setTimeout(soczewki, 50);
}
fh.na('discord', s => { const e = $('#stanDiscord'); if (e) e.textContent = s; });

// ── Szkło: mapa przesunięć policzona dla dokładnego rozmiaru elementu załamuje obraz przy krawędziach ──
function mapaSzkla(w, h, r, gr) {
  const c = el('canvas', { width: w, height: h }).getContext('2d'), o = c.createImageData(w, h), p = o.data;
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const qx = Math.abs(x + .5 - w / 2) - (w / 2 - r), qy = Math.abs(y + .5 - h / 2) - (h / 2 - r), l = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)), odl = r - l - Math.min(Math.max(qx, qy), 0), i = (y * w + x) * 4;
    let nx = 0, ny = 0; if (qx > 0 && qy > 0) { nx = qx / (l || 1); ny = qy / (l || 1); } else if (qx > qy) nx = 1; else ny = 1; nx *= Math.sign(x + .5 - w / 2); ny *= Math.sign(y + .5 - h / 2);
    const k = odl < gr && odl >= 0 ? (1 - odl / gr) ** 2.2 : 0; p[i] = 128 - nx * k * 127; p[i + 1] = 128 - ny * k * 127; p[i + 2] = 128; p[i + 3] = 255;
  }
  c.putImageData(o, 0, 0); return c.canvas.toDataURL();
}
function soczewki() {
  const wl = U('szklo') && U('szkloSoczewka'); for (const [s, id] of [['footer', 'plynDol'], ['#szukajka', 'plynGora'], ['.probka', 'plynProba']]) {
    const e = $(s); if (!e) continue; const sila = Math.round(U('szkloZalamanie') * .92), w = Math.round(e.offsetWidth), h = Math.round(e.offsetHeight); let f = document.getElementById(id); if (!wl || !w) { e.style.removeProperty('--soczewka'); continue; } if (f?.dataset.r === w + 'x' + h + 'x' + sila) { e.style.setProperty('--soczewka', `url(#${id})`); continue; }
    f?.remove(); f = document.createElementNS('http://www.w3.org/2000/svg', 'filter'); f.id = id; f.dataset.r = w + 'x' + h + 'x' + sila; for (const [a, z] of [['x', 0], ['y', 0], ['width', w], ['height', h], ['filterUnits', 'userSpaceOnUse'], ['color-interpolation-filters', 'sRGB']]) f.setAttribute(a, z);
    f.innerHTML = `<feImage href="${mapaSzkla(w, h, Math.min(h / 2, 34), 22)}" x="0" y="0" width="${w}" height="${h}" result="m"/><feDisplacementMap in="SourceGraphic" in2="m" scale="${sila}" xChannelSelector="R" yChannelSelector="G"/>`; $('#filtry').append(f); e.style.setProperty('--soczewka', `url(#${id})`);
  }
}
let socz; new ResizeObserver(() => { clearTimeout(socz); socz = setTimeout(soczewki, 160); }).observe($('footer'));

// ── Odtwarzacz zwijany w kroplę ──
function zwin(tak) { if (tak && (!U('plywa') || !U('chowaj') || !Q.teraz || !$('#pelny').hidden)) tak = false; document.body.classList.toggle('kropla', tak); }
{ const t = $('#tresc'); let byl = 0; t.addEventListener('scroll', () => { const y = t.scrollTop, r = y - byl; if (Math.abs(r) < 6) return; byl = y; if (y > t.scrollHeight - t.clientHeight - 40 || y < 30) zwin(false); else zwin(r > 0); }, { passive: true }); $('footer').addEventListener('pointerenter', () => zwin(false)); $('footer').addEventListener('focusin', e => e.target.matches(':focus-visible') && zwin(false)); }
$('footer').addEventListener('wheel', e => { if (U('kolkoGlos')) glos(D.glos + (e.deltaY < 0 ? 4 : -4)); }, { passive: true });
$('#mini').onclick = () => { const b = $('#mini'), tak = b.ariaPressed !== 'true'; b.ariaPressed = String(tak); fh.wolaj('mini', tak); }; fh.na('mini-zamkniety', () => $('#mini').ariaPressed = 'false');

// ── Wyłącznik czasowy ──
let sen = null; function ustawSen(min) { clearTimeout(sen?.c); sen = null; $('#sen').ariaPressed = String(!!min); if (!min) return powiedz('Wyłącznik wyłączony'); if (min === 'utwor') { sen = { utwor: true }; return powiedz('Muzyka stanie po tym utworze'); } sen = { c: setTimeout(async () => { for (let i = 20; i >= 0; i--) { S.glos(D.glos * i / 20); await new Promise(r => setTimeout(r, 200)); } if (gra) S.pauza(); setTimeout(() => S.glos(), 600); ustawSen(0); }, min * 60000) }; powiedz(`Muzyka stanie za ${min} min`); }
$('#sen').onclick = e => { const r = e.currentTarget.getBoundingClientRect(); otworzMenu(r.left, r.top - 260, [...[15, 30, 45, 60, 90].map(m => [`Za ${m} minut`, () => ustawSen(m)]), ['Po tym utworze', () => ustawSen('utwor')], ...(sen ? [null, ['Wyłącz', () => ustawSen(0)]] : [])]); };

const brak = () => pusto(navigator.onLine ? 'Nie udało się wczytać' : 'Brak internetu', navigator.onLine ? 'YouTube Music nie odpowiada.' : 'Twoje pliki z komputera dalej działają.', guzik('Spróbuj ponownie', rysuj, true));
async function rysuj() {
  const nr = ++nrWidoku, t = $('#tresc'), w = W; rysujBok(); zwin(false); if (!w.dane && ['glowna', 'strona', 'szukaj'].includes(w.co) && (w.co !== 'szukaj' || w.x)) t.replaceChildren(czeka());
  const tresc = await WIDOKI[w.co](); if (nr !== nrWidoku) return; const wstaw = () => { t.replaceChildren(...tresc.flat().filter(Boolean)); t.scrollTop = w.przewin ?? 0; w.przewin = 0; }; if (U('ruch') === 'brak' || document.hidden || w.bezRuchu) wstaw(); else { const v = document.startViewTransition(wstaw); for (const x of [v.ready, v.finished, v.updateCallbackDone]) x.catch(() => {}); } w.bezRuchu = false;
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
$('#biblioteka').onclick = () => idz('biblioteka'); $('#czapka').onclick = swieta;
$('#nowa').onclick = () => nowaPlaylista(); $('#znak').setAttribute('d', ZNAK); $('#domek').onclick = () => { $('#pole').value = ''; pelny(false); idz('glowna'); }; $('#cofnij').onclick = () => { if (!$('#pelny').hidden) return pelny(false); if (slad.length) { W = slad.pop(); rysuj(); } };
$$('.karty button').forEach(b => b.onclick = () => { panel = b.dataset.p; rysujPanel(); });
$('#graj').onclick = przelacz; $('#dalej').onclick = () => skok(1); $('#wstecz').onclick = () => skok(-1); $('#serce').onclick = () => polub(Q.teraz); $('#autor').onclick = () => Q.teraz?.autorId && idz('strona', Q.teraz.autorId);
$('#losowo').onclick = e => e.currentTarget.ariaPressed = String(losowo = !losowo); $('#powtarzaj').onclick = e => e.currentTarget.ariaPressed = String(powtarzaj = !powtarzaj);
$('#pasek').oninput = e => { ciagnie = true; kresl(e.target); }; $('#pasek').onchange = e => { ciagnie = false; S.przewin(e.target.value / 1000 * S.poz().d); };
const glos = g => { D.glos = Math.max(0, Math.min(100, g)); $('#glos').value = D.glos; kresl($('#glos')); S.glos(); zapisz(); }; let przedCisza = 80;
$('#glos').oninput = e => glos(+e.target.value); $('#cisza').onclick = () => { if (D.glos) { przedCisza = D.glos; glos(0); } else glos(przedCisza); };
addEventListener('keydown', e => {
  if (e.key === 'Escape') { $('#menu').hidden = true; return pelny(false); } if (e.ctrlKey && e.key.toLowerCase() === 'k') { e.preventDefault(); return $('#pole').select(); } if (e.altKey && e.key === 'ArrowLeft') return $('#cofnij').click();
  if (/INPUT/.test(e.target.tagName) || $('dialog[open]')) return;
  if (e.code === 'Space' && e.target.tagName !== 'BUTTON') { e.preventDefault(); przelacz(); } if (e.ctrlKey && e.key.toLowerCase() === 'm') $('#mini').click(); if (e.key === 'f' && !e.ctrlKey) $('#mikrofon').click(); if (e.ctrlKey && e.key === 'ArrowRight') skok(1); if (e.ctrlKey && e.key === 'ArrowLeft') skok(-1);
});
fh.na('steruj', co => ({ graj: przelacz, dalej: () => skok(1), wstecz: () => skok(-1), stop: () => gra && S.pauza() })[co]?.());
fh.na('aktualizacja', pokazAkt);

// ── Konto ──
function witaj(tytul = 'Witaj w FH Music', opis = 'Zaloguj się, a zobaczysz tu swoje playlisty i polubione z YouTube.') { const d = $('#witaj'); d.querySelector('h2').textContent = tytul; d.querySelector('p').textContent = opis; if (!d.open) d.showModal(); }
$('#witaj .google').onclick = zaloguj; $('#witaj .bez').onclick = () => $('#witaj').close(); $('#witaj').onclose = () => { D.ust.witaj = true; zapisz(); };
async function zaloguj() {
  $('#witaj').close(); const d = $('#kod'); d.classList.remove('jest'); d.showModal();
  const r = await fh.wolaj('zaloguj'); if (!d.open) return; if (r.blad) { d.close(); return powiedz('Nie udało się połączyć z YouTube. Spróbuj ponownie'); }
  d.querySelector('output').textContent = r.ok.kod; d.classList.add('jest'); d.querySelector('.glowny').onclick = async () => { await fh.wolaj('kopiuj', r.ok.kod); open(r.ok.strona); powiedz('Kod skopiowany. Wklej go na stronie Google'); };
}
$('#kod').onclose = () => fh.wolaj('przerwij'); $('#kod .bez').onclick = () => $('#kod').close();
fh.na('zalogowano', async nazwa => { const d = $('#kod'), byl = d.open; if (byl) d.close(); if (!nazwa) return byl && powiedz('Kod wygasł. Spróbuj jeszcze raz'); await wczytajKonto(); powiedz('Zalogowano: ' + nazwa); W = { co: 'glowna' }; slad.length = 0; rysuj(); });
async function wyloguj() { await fh.wolaj('wyloguj'); schowajOferte(); KONTO = null; czyjeMinuty(null); wyslano = -1; ZKONTA = []; pokazKonto(); W = { co: 'glowna' }; slad.length = 0; rysuj(); powiedz('Wylogowano'); }
function pokazKonto() { const b = $('#konto'); b.className = KONTO ? 'jest' : ''; b.replaceChildren(...(KONTO ? [el('img', { src: KONTO.zdjecie || 'ikona.png', alt: '' }), KONTO.nazwa.split(' ')[0]] : ['Zaloguj się'])); }
async function wczytajKonto() { KONTO = await fh.wolaj('konto'); pokazKonto(); if (KONTO?.kto) { czyjeMinuty(KONTO.kto); policzono = 0; policz(); coGralo(); } if (KONTO) siec('zapisane').then(z => { ZKONTA = z; rysujBok(); }).catch(() => {}); }
$('#konto').onclick = () => KONTO ? idz('ustawienia') : zaloguj();

// ── Pełny widok i kolor z okładki ──
function pelny(tak) { // w tekście sterowanie przechodzi z dolnego paska pod okładkę i wraca po zamknięciu
  if ($('#pelny').hidden === !tak) return; $('#pelny').hidden = !tak; $('#mikrofon').ariaPressed = String(tak); document.body.classList.toggle('wTekscie', tak); zwin(false);
  $(tak ? '#pelny .lewa' : 'footer').append($('.srodek'), $('.glosnosc')); $(tak ? '#pelny .opis' : 'footer .gra').append($('#serce')); $('#cofnij').disabled = !tak && !slad.length; if (tak) rysujSlowa();
}
$('#mikrofon').onclick = $('#otworzPelny').onclick = () => Q.teraz ? pelny($('#pelny').hidden) : powiedz('Najpierw włącz utwór');
const kolory = new Map();
async function ton(img, dlaAkcentu) {
  const ust = k => { const [r, g, b] = k.split(' ').map(Number); if (dlaAkcentu) { const m = Math.max(r, g, b, 1), j = x => Math.min(255, Math.round((x / m) * 235 + 20)).toString(16).padStart(2, '0'); return img ? akcent('#' + j(r) + j(g) + j(b)) : akcent(U('akcent')); } document.documentElement.style.setProperty('--ton', k); }; if (!img) return ust('58 58 68'); if (kolory.has(img)) return ust(kolory.get(img)); const nr = nrWidoku;
  try { const i = new Image(); i.crossOrigin = 'anonymous'; i.src = img; await i.decode(); const c = el('canvas', { width: 12, height: 12 }).getContext('2d'); c.drawImage(i, 0, 0, 12, 12); const p = c.getImageData(0, 0, 12, 12).data, s = [0, 0, 0]; let w = 0;
    for (let k = 0; k < p.length; k += 4) { const m = Math.max(p[k], p[k + 1], p[k + 2]), waga = 8 + m - Math.min(p[k], p[k + 1], p[k + 2]); w += waga; for (let z = 0; z < 3; z++) s[z] += p[k + z] * waga; }
    const m = Math.max(...s) / w || 1; kolory.set(img, s.map(x => Math.round(x / w * Math.min(1.6, 150 / m))).join(' ')); if (dlaAkcentu || nr === nrWidoku) ust(kolory.get(img)); } catch { ust('58 58 68'); }
}
addEventListener('pagehide', zapiszTeraz); addEventListener('online', () => W.dane || rysuj());

(async () => {
  Object.assign(D, await fh.wolaj('dane')); wczytane = true; D.ust.autostart = D._autostart; zastosuj(); glos(D.glos); if (U('start') && U('ruch') !== 'brak' && !matchMedia('(prefers-reduced-motion:reduce)').matches) animacjaStartu('#fff', U('startCzas')); $('#zaslona')?.remove();
  if (D.kolejka?.length) { Q.lista = D.kolejka; Q.i = Math.max(0, Math.min(D.ktory ?? 0, D.kolejka.length - 1)); swieze = true; pokazTeraz(); } else rysujPanel();
  document.body.classList.add('stoi'); youtube().catch(() => {}); await wczytajKonto(); rysuj(); if (!KONTO && !D.ust.witaj) witaj(); else if (U('naStart') && Q.teraz && swieze) wlacz(); fh.wolaj('akt').then(pokazAkt);
})();
