// YouTube Music bez logowania: szukanie, strona główna, albumy, playlisty, wykonawcy i radio.
// Odpowiedzi mają zmienną budowę, więc szukamy elementów po nazwie, a nie po stałej ścieżce.
const ADRES = process.env.FH_YTM || 'https://music.youtube.com';
const FILTRY = { utwory: 'EgWKAQIIAWoKEAkQChAFEAMQBA==', albumy: 'EgWKAQIYAWoKEAkQChAFEAMQBA==', wykonawcy: 'EgWKAQIgAWoKEAkQChAFEAMQBA==', playlisty: 'EgWKAQIoAWoKEAkQChAFEAMQBA==' };

let naglowki = async () => ({});
async function pytaj(gdzie, dane, dalej = '') {
  const d = new Date(), wersja = `1.${d.toISOString().slice(0, 10).replaceAll('-', '')}.01.00`;
  const r = await fetch(`${ADRES}/youtubei/v1/${gdzie}?prettyPrint=false${dalej}`, {
    method: 'POST', signal: AbortSignal.timeout(20000),
    headers: { ...await naglowki(), 'Content-Type': 'application/json', Origin: 'https://music.youtube.com', Referer: 'https://music.youtube.com/', 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36' },
    body: JSON.stringify({ context: { client: { clientName: 'WEB_REMIX', clientVersion: wersja, hl: 'pl', gl: 'PL' } }, ...dane }),
  });
  if (!r.ok) throw new Error('YouTube Music odpowiada: ' + r.status);
  return r.json();
}

/** Pierwsza wartość pod kluczem, gdziekolwiek jest. */
function znajdz(o, klucz) {
  if (!o || typeof o !== 'object') return undefined;
  if (!Array.isArray(o) && klucz in o) return o[klucz];
  for (const x of Object.values(o)) { const z = znajdz(x, klucz); if (z !== undefined) return z; }
}
/** Wszystkie obiekty pod podanymi kluczami, w kolejności, bez wchodzenia w znalezione. */
function wszystkie(o, klucze, wynik = []) {
  if (!o || typeof o !== 'object') return wynik;
  for (const [k, x] of Object.entries(o)) klucze.includes(k) ? wynik.push([k, x]) : wszystkie(x, klucze, wynik);
  return wynik;
}
const biegi = t => t?.runs ?? [];
const tekst = t => t?.simpleText ?? biegi(t).map(r => r.text).join('');
const czas = s => /^\d+(:\d\d){1,2}$/.test(s ?? '') ? s.split(':').reduce((a, b) => a * 60 + +b, 0) : 0;
function obraz(o) {
  const t = znajdz(o, 'thumbnails'), url = Array.isArray(t) ? t.at(-1)?.url : null;
  return url ? url.replace(/^\/\//, 'https://').replace(/=w\d+-h\d+/, '=w480-h480') : '';
}
const strona = r => r?.navigationEndpoint?.browseEndpoint;
const rodzajStrony = e => e?.browseEndpointContextSupportedConfigs?.browseEndpointContextMusicConfig?.pageType ?? '';
const RODZAJE = { MUSIC_PAGE_TYPE_ALBUM: 'album', MUSIC_PAGE_TYPE_AUDIOBOOK: 'album', MUSIC_PAGE_TYPE_ARTIST: 'wykonawca', MUSIC_PAGE_TYPE_USER_CHANNEL: 'wykonawca', MUSIC_PAGE_TYPE_PLAYLIST: 'playlista' };

/** Sami wykonawcy z podpisu; gdy nie są linkami, podpis bez rodzaju, czasu i liczby odtworzeń. */
function wykonawcy(b) {
  const linki = b.filter(r => rodzajStrony(strona(r)).match(/ARTIST|USER_CHANNEL/));
  if (linki.length) return { autor: linki.map(r => r.text).join(', '), autorId: strona(linki[0]).browseId };
  const czesci = b.map(r => r.text).join('').split(' • ').map(s => s.trim());
  const reszta = czesci.filter(s => s && !czas(s) && !/^(utw[oó]r|film|teledysk|song|video|odcinek|playlista|playlist|album|singiel|single|ep)$/i.test(s) && !/odtworze|wyświetle|views|plays/i.test(s));
  return { autor: reszta[0] ?? '', autorId: null };
}

function pozycja([rodzaj, r]) {
  if (rodzaj === 'playlistPanelVideoRenderer') {
    if (!r.videoId) return null;
    return { typ: 'yt', id: r.videoId, tytul: tekst(r.title), ...wykonawcy(biegi(r.longBylineText)), img: obraz(r.thumbnail), czas: czas(tekst(r.lengthText)) };
  }
  if (rodzaj === 'musicTwoRowItemRenderer') {
    const e = r.navigationEndpoint, tytul = tekst(r.title), podpis = biegi(r.subtitle), img = obraz(r.thumbnailRenderer);
    if (e?.watchEndpoint?.videoId) return { typ: 'yt', id: e.watchEndpoint.videoId, tytul, ...wykonawcy(podpis), img, czas: 0 };
    const typ = RODZAJE[rodzajStrony(e?.browseEndpoint)];
    return typ ? { typ, id: e.browseEndpoint.browseId, tytul, autor: tekst(r.subtitle), img } : null;
  }
  const kolumny = (r.flexColumns ?? []).map(k => k.musicResponsiveListItemFlexColumnRenderer?.text), pierwszy = biegi(kolumny[0])[0];
  const tytul = tekst(kolumny[0]), podpis = kolumny.slice(1).flatMap((k, i) => i ? [{ text: ' • ' }, ...biegi(k)] : biegi(k)), img = obraz(r.thumbnail);
  const id = r.playlistItemData?.videoId ?? pierwszy?.navigationEndpoint?.watchEndpoint?.videoId ?? znajdz(r.overlay, 'watchEndpoint')?.videoId;
  const e = r.navigationEndpoint?.browseEndpoint, typ = RODZAJE[rodzajStrony(e)];
  if (typ && !r.playlistItemData) return { typ, id: e.browseId, tytul, autor: podpis.map(x => x.text).join(''), img };
  if (!id || /GREY_OUT/.test(r.musicItemRendererDisplayPolicy ?? '')) return null;
  const staly = (r.fixedColumns ?? []).map(k => tekst(k.musicResponsiveListItemFixedColumnRenderer?.text)).find(czas);
  return { typ: 'yt', id, tytul, ...wykonawcy(podpis), img, czas: czas(staly) || czas(podpis.map(x => x.text).findLast(t => czas(t.trim()))?.trim()) };
}
const ELEMENTY = ['musicResponsiveListItemRenderer', 'musicTwoRowItemRenderer', 'playlistPanelVideoRenderer'];
const pozycje = o => { const byly = new Set(); return wszystkie(o, ELEMENTY).map(pozycja).filter(p => p?.tytul && !byly.has(p.id) && byly.add(p.id)); };

const POLKI = ['musicCardShelfRenderer', 'musicShelfRenderer', 'musicCarouselShelfRenderer', 'musicPlaylistShelfRenderer', 'gridRenderer'];
function polki(o) {
  return wszystkie(o, POLKI).map(([rodzaj, p]) => {
    const lista = pozycje(p.contents ?? p.items);
    if (rodzaj === 'musicCardShelfRenderer') { // najlepszy wynik szukania
      const b = biegi(p.title)[0], w = b?.navigationEndpoint?.watchEndpoint?.videoId, typ = RODZAJE[rodzajStrony(strona(b))], podpis = biegi(p.subtitle);
      const img = obraz(p.thumbnail);
      if (w) lista.unshift({ typ: 'yt', id: w, tytul: b.text, ...wykonawcy(podpis), img, czas: czas(podpis.at(-1)?.text) });
      else if (typ) lista.unshift({ typ, id: strona(b).browseId, tytul: b.text, autor: tekst(p.subtitle), img });
      return { tytul: 'Najlepszy wynik', pozycje: lista };
    }
    return { tytul: tekst(p.title) || tekst(znajdz(p.header, 'title')), pozycje: lista };
  }).filter(p => p.pozycje.length);
}
/** Czym prosić o ciąg dalszy, w obu postaciach, w jakich YouTube go podaje. */
function dalej(o) {
  const stary = znajdz(o, 'nextContinuationData')?.continuation;
  if (stary) return ['', `&ctoken=${encodeURIComponent(stary)}&continuation=${encodeURIComponent(stary)}&type=next`];
  const nowy = znajdz(znajdz(o, 'continuationItemRenderer'), 'token');
  return nowy ? [nowy, ''] : null;
}

const szukaj = async (query, rodzaj) => polki(await pytaj('search', { query, ...(FILTRY[rodzaj] && { params: FILTRY[rodzaj] }) }));
const podpowiedzi = async input => wszystkie(await pytaj('music/get_search_suggestions', { input }), ['searchSuggestionRenderer']).map(([, s]) => tekst(s.suggestion)).slice(0, 7);
async function glowna() {
  let o = await pytaj('browse', { browseId: 'FEmusic_home' }); const wynik = polki(o);
  for (let i = 0; i < 3; i++) {
    const d = dalej(o.contents ?? o.continuationContents); if (!d) break;
    try { o = await pytaj('browse', d[0] ? { continuation: d[0] } : {}, d[1]); wynik.push(...polki(o)); } catch { break; }
  }
  return wynik;
}
async function otworz(browseId) {
  let o = await pytaj('browse', { browseId });
  const n = wszystkie(o, ['musicResponsiveHeaderRenderer', 'musicDetailHeaderRenderer', 'musicImmersiveHeaderRenderer', 'musicVisualHeaderRenderer'])[0]?.[1] ?? {};
  const naglowek = { id: browseId, tytul: tekst(n.title), img: obraz(n.thumbnail ?? n.foregroundThumbnail), ...wykonawcy(biegi(n.straplineTextOne ?? n.subtitle)) };
  const p = polki(o), lista = wszystkie(o, ['musicPlaylistShelfRenderer'])[0]?.[1];
  if (lista && p.length) { // długie playlisty przychodzą po sto utworów
    const cel = p.find(x => x.pozycje[0]?.typ === 'yt') ?? p[0], mam = new Set(cel.pozycje.map(x => x.id));
    let d = dalej(lista);
    for (let i = 0; d && i < 20; i++) {
      try { o = await pytaj('browse', d[0] ? { continuation: d[0] } : {}, d[1]); } catch { break; }
      const nowe = pozycje(o).filter(x => !mam.has(x.id) && mam.add(x.id)); if (!nowe.length) break;
      cel.pozycje.push(...nowe); d = dalej(o);
    }
  }
  // Utwory albumu nie powtarzają okładki ani wykonawcy.
  for (const x of p) for (const u of x.pozycje) if (u.typ === 'yt') { u.img ||= naglowek.img; u.autor ||= naglowek.autor; }
  return { ...naglowek, polki: p };
}
const radio = async videoId => pozycje(await pytaj('next', { videoId, playlistId: 'RDAMVM' + videoId, isAudioOnly: true, enablePersistentPlaylistPanel: true }));

async function konto() {
  const o = await pytaj('account/account_menu', {}), k = znajdz(o, 'activeAccountHeaderRenderer');
  return k ? { nazwa: tekst(k.accountName), zdjecie: obraz(k.accountPhoto) } : null;
}
/** Playlisty i albumy zapisane na koncie. */
async function zapisane() {
  const [p, a] = await Promise.all(['FEmusic_liked_playlists', 'FEmusic_liked_albums'].map(browseId => pytaj('browse', { browseId }).then(o => pozycje(o).filter(x => x.typ === 'playlista' || x.typ === 'album')).catch(() => [])));
  return [...p.filter(x => !/^VL(LM|SE)$/.test(x.id)), ...a];
}
const polub = (videoId, tak) => pytaj(tak ? 'like/like' : 'like/removelike', { target: { videoId } }).then(() => true);

/** Tekst piosenki z lrclib.net: [[sekunda, linia], …] albo sam tekst. */
async function slowa(tytul, autor, dlugosc) {
  const czysty = tytul.replace(/\s*[([](official|oficjalny|audio|video|lyrics?|teledysk|hd|4k|visuali[sz]er)[^)\]]*[)\]]/gi, '').trim();
  const q = new URLSearchParams({ track_name: czysty, artist_name: autor.split(',')[0].replace(/ - Topic$/, '') });
  const r = await fetch('https://lrclib.net/api/search?' + q, { signal: AbortSignal.timeout(12000), headers: { 'User-Agent': 'FHMusic (https://github.com/Alixsmx/FHmusic)' } });
  if (!r.ok) return null;
  const pasuje = (await r.json()).filter(x => !dlugosc || Math.abs(x.duration - dlugosc) < 8).sort((a, b) => !!b.syncedLyrics - !!a.syncedLyrics || Math.abs(a.duration - dlugosc) - Math.abs(b.duration - dlugosc))[0];
  if (!pasuje) return null;
  if (pasuje.syncedLyrics) return { linie: pasuje.syncedLyrics.split('\n').map(l => l.match(/^\[(\d+):(\d+(?:\.\d+)?)\]\s*(.*)/)).filter(Boolean).map(m => [m[1] * 60 + +m[2], m[3]]) };
  return pasuje.plainLyrics ? { tekst: pasuje.plainLyrics } : null;
}

module.exports = { ustawNaglowki: f => { naglowki = f; }, konto, zapisane, polub, szukaj, podpowiedzi, glowna, otworz, radio, slowa, _: { polki, pozycje, wykonawcy, czas, dalej } };
