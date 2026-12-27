// Konto YouTube przez kod, tak jak na telewizorze: logujesz się w swojej przeglądarce, a aplikacja
// dostaje klucz, który możesz w każdej chwili cofnąć na myaccount.google.com. Hasła nigdy nie widzi.
const { znajdz, wszystkie, tekst, czas } = require('./ytm')._, chmura = require('./ui/chmura');
const Y = process.env.FH_YT || 'https://www.youtube.com', UA = 'Mozilla/5.0 (ChromiumStylePlatform) Cobalt/25.lts.30.1034943-gold (unlike Gecko), Unknown_TV_Unknown_0/Unknown (Unknown, Unknown)';
let schowek, stan = null, klient = null, proba = 0; // stan: { odnow, dostep, do, nazwa, zdjecie }
const spij = ms => new Promise(r => setTimeout(r, ms));

async function wyslij(adres, dane, naglowki = {}) {
  const r = await fetch(Y + adres, { method: 'POST', signal: AbortSignal.timeout(20000), headers: { 'Content-Type': 'application/json', 'User-Agent': UA, Referer: 'https://www.youtube.com/tv', ...naglowki }, body: JSON.stringify(dane) });
  const o = await r.json().catch(() => ({})); if (!r.ok && !o.error) throw new Error('YouTube odpowiada: ' + r.status); return o;
}
/** Identyfikator aplikacji telewizyjnej YouTube, odczytany z jej strony, bo co jakiś czas się zmienia. */
async function ident() {
  if (klient) return klient;
  const pobierz = async u => { const r = await fetch(u, { headers: { 'User-Agent': UA }, signal: AbortSignal.timeout(20000) }); if (!r.ok) throw new Error('YouTube odpowiada: ' + r.status); return r.text(); };
  const s = await pobierz(Y + '/tv'), u = (/id="base-js" src="(.*?)"/.exec(s) ?? /\.src = '(.*?m=base)'/.exec(s) ?? /\.src = '(.*?)'; .\.id = 'base-js'/.exec(s))?.[1];
  if (!u) throw new Error('Nie rozumiem strony YouTube');
  const k = /clientId:"([-\w]+\.apps\.googleusercontent\.com)",\n?[$\w]+:"(\w+)"/.exec(await pobierz(new URL(u.replaceAll('\\/', '/'), Y).href)); if (!k) throw new Error('Nie rozumiem strony YouTube');
  return klient = { client_id: k[1], client_secret: k[2] };
}
function zapisz() { schowek.zapisz(stan ? JSON.stringify(stan) : null); }
function start(s) { schowek = s; try { stan = JSON.parse(s.czytaj()); } catch { stan = null; } }

/** Kod do wpisania; `gotowe(nazwa)` po zatwierdzeniu, `gotowe(null)`, gdy kod wygasł. */
async function zaloguj(gotowe) {
  const nr = ++proba, k = await ident();
  const o = await wyslij('/o/oauth2/device/code', { client_id: k.client_id, device_id: crypto.randomUUID(), model_name: 'ytlr::', scope: 'http://gdata.youtube.com https://www.googleapis.com/auth/youtube-paid-content' });
  if (!o.user_code) throw new Error('YouTube nie dał kodu');
  (async () => {
    let co = Math.max(3, o.interval ?? 5);
    for (const koniec = Date.now() + (o.expires_in ?? 1800) * 1000; nr === proba && Date.now() < koniec;) {
      await spij(co * 1000); if (nr !== proba) return;
      const t = await wyslij('/o/oauth2/token', { code: o.device_code, ...k, grant_type: 'http://oauth.net/grant_type/device/1.0' }).catch(() => ({}));
      if (t.error === 'slow_down') co += 3; if (t.error === 'expired_token' || t.error === 'access_denied') break;
      if (!t.refresh_token || nr !== proba) continue;
      stan = { odnow: t.refresh_token, dostep: t.access_token, do: Date.now() + (t.expires_in - 120) * 1000 };
      Object.assign(stan, await kto().catch(() => ({ nazwa: 'YouTube', zdjecie: '' }))); zapisz(); return gotowe(stan.nazwa);
    }
    if (nr === proba) gotowe(null);
  })();
  return { kod: o.user_code, strona: /^https:\/\/[\w.]*(google|youtube)\.com\//.test(o.verification_url ?? '') ? o.verification_url : 'https://www.google.com/device' };
}
const przerwij = () => { proba++; };
async function klucz() {
  if (!stan) throw new Error('Nie zalogowano');
  if (Date.now() > stan.do) {
    const t = await wyslij('/o/oauth2/token', { refresh_token: stan.odnow, ...await ident(), grant_type: 'refresh_token' });
    if (t.error === 'invalid_grant') { stan = null; zapisz(); throw new Error('Logowanie wygasło'); }
    if (!t.access_token) throw new Error('YouTube nie odnowił logowania'); stan.dostep = t.access_token; stan.do = Date.now() + (t.expires_in - 120) * 1000; zapisz();
  }
  return stan.dostep;
}
const pytaj = async (gdzie, dane) => { const o = await wyslij(`/youtubei/v1/${gdzie}?prettyPrint=false`, { context: { client: { clientName: 'TVHTML5', clientVersion: '7.20260707.07.00', hl: 'pl', gl: 'PL', tvAppInfo: { appQuality: 'TV_APP_QUALITY_FULL_ANIMATION', zylonLeftNav: true }, webpSupport: false } }, ...dane }, { Authorization: 'Bearer ' + await klucz() }); if (o.error) throw new Error('YouTube odpowiada: ' + (o.error.code ?? o.error)); return o; };
async function kto() {
  const l = wszystkie(await pytaj('account/accounts_list', { accountReadMask: { returnOwner: true, returnBrandAccounts: true, returnPersonaAccounts: false } }), ['accountItem', 'accountItemRenderer']).map(x => x[1]), a = l.find(x => x.isSelected) ?? l[0];
  return { kto: znajdz(a, 'pageId') || znajdz(a, 'obfuscatedGaiaId') || tekst(a?.accountByline) || tekst(a?.accountName) || 'YouTube', nazwa: tekst(a?.accountName) || 'YouTube', zdjecie: znajdz(a?.accountPhoto, 'thumbnails')?.at(-1)?.url ?? '' };
}
function kafel([, r]) {
  const m = r.metadata?.tileMetadataRenderer, tytul = tekst(m?.title), film = znajdz(r.onSelectCommand, 'watchEndpoint'), strona = znajdz(r.onSelectCommand, 'browseEndpoint')?.browseId, id = r.contentId ?? film?.videoId;
  const obrazy = znajdz(r.header, 'thumbnails') ?? [], img = (obrazy.find(o => o.width >= 300) ?? obrazy.at(-1))?.url?.replace(/^\/\//, 'https://') ?? '', autor = tekst(znajdz(m?.lines, 'lineItemRenderer')?.text); if (!tytul) return null;
  if (/PLAYLIST/.test(r.contentType ?? '') || /^(PL|LL|RD|OL|WL|FL)/.test(id ?? '') && id.length !== 11 || /^VL/.test(strona ?? '')) { const p = /^VL/.test(strona ?? '') ? strona : 'VL' + (film?.playlistId ?? id); return { typ: 'playlista', id: p, tytul, autor, img }; }
  if (!film?.videoId && !/^[\w-]{11}$/.test(id ?? '')) return null;
  return { typ: 'yt', id: film?.videoId ?? id, tytul, autor: autor.replace(/ - Topic$/, ''), autorId: null, img, czas: czas(tekst(znajdz(r.header, 'thumbnailOverlayTimeStatusRenderer')?.text).trim()) };
}
async function kafle(dane, ile) {
  const byly = new Set(), l = []; let o = await pytaj('browse', dane);
  for (let i = 0; i < ile; i++) {
    const n = wszystkie(o, ['tileRenderer']).map(kafel).filter(x => x && !byly.has(x.id) && byly.add(x.id)); l.push(...n);
    const d = znajdz(o, 'nextContinuationData')?.continuation; if (!d || !n.length) break; try { o = await pytaj('browse', { continuation: d }); } catch { break; }
  }
  return l;
}
/** Playlisty z konta, z polubionymi filmami na początku. */
async function zapisane() { const l = (await kafle({ browseId: 'FEplaylist_aggregation' }, 4)).filter(x => x.typ === 'playlista' && !/^VL(WL|LL|LM)$/.test(x.id) && !chmura.jestem(x.tytul)); return [{ typ: 'playlista', id: 'VLLL', tytul: 'Polubione na YouTube', autor: 'Z Twojego konta', img: '' }, ...l]; }
/** Zawartość własnej playlisty, także prywatnej. */
async function otworz(id, tytul) { const pozycje = (await kafle({ browseId: id }, 40)).filter(x => x.typ === 'yt'); return { id, tytul, autor: 'Z Twojego konta', img: pozycje[0]?.img ?? '', polki: [{ tytul: '', pozycje }] }; }
const polub = (videoId, tak) => pytaj(tak ? 'like/like' : 'like/removelike', { target: { videoId } }).then(() => true);
// Playlisty na koncie: tworzenie, edycja i zapisywanie cudzych. `id` to numer strony (VL…) albo samej playlisty.
const goly = id => id.replace(/^VL/, ''), udane = o => { if (o.status && o.status !== 'STATUS_SUCCEEDED') throw new Error('YouTube nie pozwala zmienić tej playlisty'); return true; };
async function nowaLista({ tytul, opis = '', widok = 'PRIVATE', utwory = [] }) {
  const id = znajdz(await pytaj('playlist/create', { title: tytul, description: opis, privacyStatus: widok, videoIds: utwory.slice(0, 50) }), 'playlistId'); if (!id) throw new Error('YouTube nie utworzył playlisty');
  for (let i = 50; i < utwory.length; i += 50) await zmienListe(id, { dodaj: utwory.slice(i, i + 50) }); return 'VL' + goly(id);
}
async function zmienListe(id, { tytul, opis, widok, dodaj = [], usun = [] }) {
  const actions = [tytul != null && { action: 'ACTION_SET_PLAYLIST_NAME', playlistName: tytul }, opis != null && { action: 'ACTION_SET_PLAYLIST_DESCRIPTION', playlistDescription: opis }, widok && { action: 'ACTION_SET_PLAYLIST_PRIVACY', playlistPrivacy: widok },
    ...dodaj.map(v => ({ action: 'ACTION_ADD_VIDEO', addedVideoId: v })), ...usun.map(v => ({ action: 'ACTION_REMOVE_VIDEO_BY_VIDEO_ID', removedVideoId: v }))].filter(Boolean);
  return !actions.length || udane(await pytaj('browse/edit_playlist', { playlistId: goly(id), actions }));
}
const skasujListe = async id => udane(await pytaj('playlist/delete', { playlistId: goly(id) }));
const zapiszListe = (id, tak) => pytaj(tak ? 'like/like' : 'like/removelike', { target: { playlistId: goly(id) } }).then(() => true);
/** Wspólny licznik minut na koncie; `utwor` trafia do nowej playlisty, żeby nie była pusta. */
const licznik = (ten, stanLicznika, tu, utwor) => chmura.synchronizuj({
  lista: async () => { const l = (await kafle({ browseId: 'FEplaylist_aggregation' }, 6)).filter(x => x.typ === 'playlista').map(x => ({ id: x.id.replace(/^VL/, ''), tytul: x.tytul })); pilnuj(ten); return l; },
  zmien: async (id, tytul) => { const o = await pytaj('browse/edit_playlist', { playlistId: id, actions: [{ action: 'ACTION_SET_PLAYLIST_NAME', playlistName: tytul }] }); if (o.status && o.status !== 'STATUS_SUCCEEDED') throw new Error('YouTube nie zapisał licznika'); },
  utworz: async tytul => { const id = znajdz(await pytaj('playlist/create', { title: tytul, privacyStatus: 'PRIVATE', videoIds: utwor ? [utwor] : [] }), 'playlistId'); if (!id) throw new Error('YouTube nie utworzył licznika'); return id.replace(/^VL/, ''); },
}, stanLicznika, tu);
const zeszyty = async ten => { const l = (await kafle({ browseId: 'FEplaylist_aggregation' }, 6)).filter(x => x.typ === 'playlista').map(x => [goly(x.id), chmura.czytajTeraz(x.tytul)]).filter(x => x[1]); pilnuj(ten); return l; };
/** Co gra konto: bez `wpis` oddaje najnowszy zapis, z nim zapisuje to, co gra tutaj. Zwraca { playlista, wpis }. */
async function teraz(ten, playlista, wpis) {
  pilnuj(ten); if (wpis && playlista) try { await zmienListe(playlista, { tytul: chmura.nazwaTeraz(wpis) }); return { playlista }; } catch { return { playlista: null }; } // usunięta albo brak sieci: następnym razem szuka od nowa
  const l = await zeszyty(ten), id = l.map(x => x[0]).sort()[0] ?? null; if (!wpis) return { playlista: id, wpis: l.map(x => x[1]).sort((a, b) => b.kiedy - a.kiedy)[0] ?? null };
  if (id) await zmienListe(id, { tytul: chmura.nazwaTeraz(wpis) }); return { playlista: id ?? goly(await nowaLista({ tytul: chmura.nazwaTeraz(wpis), utwory: [wpis.id] })) };
}
const pilnuj = ten => { if (stan?.kto !== ten) throw new Error('Konto się zmieniło'); };
/** Konto razem z jego stałym numerem; starsze logowania go nie mają, więc jest dopytywany. */
async function konto() { if (stan && !stan.kto) try { Object.assign(stan, await kto()); zapisz(); } catch {} return stan && { kto: stan.kto, nazwa: stan.nazwa, zdjecie: stan.zdjecie }; }
const wyloguj = () => { const t = stan?.odnow; stan = null; proba++; zapisz(); if (t && !process.env.FH_YT) fetch('https://oauth2.googleapis.com/revoke?token=' + encodeURIComponent(t), { method: 'POST' }).catch(() => {}); };

module.exports = { start, zaloguj, przerwij, wyloguj, konto, licznik, teraz, zapisane, otworz, polub, nowaLista, zmienListe, skasujListe, zapiszListe, _: { ident, kafel } };
