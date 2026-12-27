// Wspólny licznik minut: jedna liczba na konto, na każdym urządzeniu. Zapis to nazwa prywatnej playlisty
// na koncie YouTube. To samo robi telefon i TV w ReplayCloud.kt – format musi być identyczny.
const CHMURA = (() => {
const Z = '0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_', WZOR = /^FH Music Replay \d+ min ~([0-9A-Za-z_-]*)$/, MAKS = 7;
const kod = (n, d) => { let s = ''; for (n = Math.max(0, Math.min(Math.floor(n), 64 ** d - 1)); s.length < d; n = Math.floor(n / 64)) s = Z[n % 64] + s; return s; }, liczba = s => [...s].reduce((a, c) => a * 64 + Z.indexOf(c), 0);
const nowyId = () => Array.from({ length: 3 }, () => Z[Math.floor(Math.random() * 64)]).join('');
const miesiac = (d = new Date()) => (d.getFullYear() - 2020) * 12 + d.getMonth();
// Ostatnio grany utwór, tak samo w nazwie prywatnej playlisty (ListeningNow.kt).
const WZOR_TERAZ = /^FH Music teraz: (.*) ~([0-9A-Za-z_-]{27})$/, GDZIE = { T: 'na telefonie', V: 'na telewizorze', K: 'na komputerze' }, jestem = t => WZOR.test(t ?? '') || WZOR_TERAZ.test(t ?? '');
const czysc = (t, d) => { t = (t ?? '').replace(/[<>•\x00-\x1f\x7f-\x9f]/g, ' ').trim(); return t.length > d ? t.slice(0, d - 1).trimEnd() + '…' : t; };
const nazwaTeraz = w => `FH Music teraz: ${czysc(w.tytul, 60)} • ${czysc(w.autor, 40)} ~${w.id}${kod(w.t, 3)}${kod(w.d, 3)}${kod(w.kiedy, 6)}${w.kto}${w.co}`;
function czytajTeraz(t) {
  const [, n, s] = WZOR_TERAZ.exec(t ?? '') ?? []; if (!s || !GDZIE[s[26]]) return null; const i = n.indexOf(' • ');
  return { id: s.slice(0, 11), tytul: i < 0 ? n : n.slice(0, i), autor: i < 0 ? '' : n.slice(i + 3), t: liczba(s.slice(11, 14)), d: liczba(s.slice(14, 17)), kiedy: liczba(s.slice(17, 23)), kto: s.slice(23, 26), co: s[26] };
}
const nowina = (w, ja, widziane, teraz) => w.kto !== ja && w.kiedy > widziane && teraz - w.kiedy < 7 * 24 * 3600, odKiedy = w => w.d && w.t >= w.d - 10 ? 0 : w.t;
const nazwa = l => `FH Music Replay ${l.reduce((a, w) => a + w.all, 0)} min ~` + l.map(w => w.id + kod(w.m, 2) + kod(w.all, 4) + kod(w.rok, 3) + kod(w.mies, 3)).join('');
const czytaj = t => ((WZOR.exec(t ?? '')?.[1] ?? '').match(/.{15}/g) ?? []).map(s => ({ id: s.slice(0, 3), m: liczba(s.slice(3, 5)), all: liczba(s.slice(5, 9)), rok: liczba(s.slice(9, 12)), mies: liczba(s.slice(12)) }));
const wRoku = (w, m) => Math.floor(w.m / 12) === Math.floor(m / 12) ? w.rok : 0, wMies = (w, m) => w.m === m ? w.mies : 0;
/** Co ma do powiedzenia to urządzenie: to, co zagrało, i to, co konto już miało pod tym numerem, a tu przepadło. */
const wlasny = (stan, tu) => { const z = stan.zgubione; return { id: stan.id, m: tu.m, all: tu.all + (z?.all ?? 0), rok: tu.rok + (z ? wRoku(z, tu.m) : 0), mies: tu.mies + (z ? wMies(z, tu.m) : 0) }; };
const suma = (stan, tu) => { const l = [stan ? wlasny(stan, tu) : tu, ...(stan?.inne ?? [])], s = f => l.reduce((a, w) => a + f(w), 0); return { all: s(w => w.all), rok: s(w => wRoku(w, tu.m)), mies: s(w => wMies(w, tu.m)), urzadzen: l.filter(w => w.all).length }; };

/** `konto`: { lista() → [{id, tytul}], zmien(id, tytul), utworz(tytul) → id }. Oddaje nowy stan. */
async function synchronizuj(konto, stan, tu) {
  stan = { inne: [], ...stan, id: stan?.id ?? nowyId() };
  const mam = new Map((await konto.lista()).filter(p => WZOR.test(p.tytul)).map(p => [p.id, czytaj(p.tytul)])), znane = new Map(stan.inne.map(w => [w.id, w]));
  const nowszy = w => (znane.get(w.id)?.all ?? 0) > w.all ? znane.get(w.id) : w, wszystkie = [...mam.values()].flat(); // lista potrafi być sprzed ostatniej zmiany
  const byl = wszystkie.filter(w => w.id === stan.id).sort((a, b) => b.all - a.all)[0], teraz = wlasny(stan, tu), z = stan.zgubione, wiecej = (a, b, c) => Math.max(0, a - b) + (c ?? 0);
  if (byl && byl.all > teraz.all) stan.zgubione = { id: stan.id, m: tu.m, all: wiecej(byl.all, teraz.all, z?.all), rok: wiecej(wRoku(byl, tu.m), teraz.rok, z && wRoku(z, tu.m)), mies: wiecej(wMies(byl, tu.m), teraz.mies, z && wMies(z, tu.m)) };
  const ja = wlasny(stan, tu), wolna = id => mam.has(id) && mam.get(id).length < MAKS;
  const cel = [...mam].find(([, l]) => l.some(w => w.id === ja.id))?.[0] ?? (wolna(stan.playlista) ? stan.playlista : null) ?? [...mam.keys()].filter(wolna).sort()[0] ?? (mam.size ? null : stan.playlista ?? null);
  let playlista = cel;
  if (ja.all > 0 && JSON.stringify(byl) !== JSON.stringify(ja)) {
    const obok = (mam.get(cel) ?? (cel ? stan.inne : [])).filter(w => w.id !== ja.id).map(nowszy), t = nazwa([...obok.slice(0, MAKS - 1), ja]);
    if (!cel) playlista = await konto.utworz(t); else try { await konto.zmien(cel, t); } catch (e) { if (mam.has(cel)) throw e; playlista = null; } // usunięta: następnym razem powstanie nowa
  }
  const inne = new Map(); for (const w of wszystkie.map(nowszy)) if (w.id !== ja.id && w.all >= (inne.get(w.id)?.all ?? 0)) inne.set(w.id, w);
  return { ...stan, playlista, inne: !mam.size && playlista ? stan.inne : [...inne.values()], kiedy: Date.now() };
}
return { synchronizuj, suma, miesiac, jestem, nazwa, czytaj, nowyId, GDZIE, nazwaTeraz, czytajTeraz, nowina, odKiedy };
})();
if (typeof module === 'object') module.exports = CHMURA;
