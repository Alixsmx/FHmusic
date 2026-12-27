const test = require('node:test'), assert = require('node:assert'), { synchronizuj, suma, nazwa, czytaj, jestem } = require('../ui/chmura');
const M = 83, konto = () => { const l = new Map([['PLx', 'Moja playlista']]); const k = { l, zmian: 0, ukryte: false, lista: async () => k.ukryte ? [] : [...l].map(([id, tytul]) => ({ id, tytul })), zmien: async (id, t) => { assert(l.has(id)); k.zmian++; l.set(id, t); }, utworz: async t => { k.zmian++; const id = 'PL' + l.size; l.set(id, t); return id; } }; return k; };
const sprzet = (id, min = 0) => { const s = { min, stan: { id }, tu: () => ({ m: M, all: s.min, rok: s.min, mies: s.min }), sync: async k => { s.stan = await synchronizuj(k, s.stan, s.tu()); return s; }, get widac() { return suma(s.stan, s.tu()).all; } }; return s; };

test('ten sam zapis co na telefonie', () => { // identyczna linia jest w ReplayCloudTest.kt
  const l = [{ id: 'aZ_', m: 83, all: 500, rok: 321, mies: 45 }, { id: '0-9', m: 82, all: 1234567, rok: 200000, mies: 44640 }];
  assert.equal(nazwa(l), 'FH Music Replay 1235067 min ~aZ_1J007q05100j0-91I4jQ7mr0AvW'); assert.deepEqual(czytaj(nazwa(l)), l); assert(!jestem('FH Music Replay')); assert.deepEqual(czytaj('cokolwiek'), []);
});
test('ostatni utwór zapisany tak samo co na telefonie', () => { // identyczna linia jest w ListeningNowTest.kt
  const { nazwaTeraz, czytajTeraz, nowina, odKiedy } = require('../ui/chmura'), w = { id: 'aB3-_567890', tytul: 'NIE MOGĘ SPAĆ', autor: 'SVM!R', t: 34, d: 120, kiedy: 1798365727, kto: 'aZ_', co: 'T' };
  assert.equal(nazwaTeraz(w), 'FH Music teraz: NIE MOGĘ SPAĆ • SVM!R ~aB3-_56789000Y01u1hCE8VaZ_T'); assert.deepEqual(czytajTeraz(nazwaTeraz(w)), w); assert(jestem(nazwaTeraz(w))); assert.deepEqual(czytaj(nazwaTeraz(w)), []); assert(nazwaTeraz({ ...w, tytul: 'a <b> • '.repeat(30), autor: 'x'.repeat(99) }).length <= 150);
  assert(nowina(w, 'inn', 0, w.kiedy + 9)); assert(!nowina(w, 'aZ_', 0, w.kiedy)); assert(!nowina(w, 'inn', w.kiedy, w.kiedy)); assert.equal(odKiedy(w), 34); assert.equal(odKiedy({ ...w, t: 115 }), 0);
});
test('telefon 200, komputer do 500, TV widzi 500', async () => {
  const k = konto(), tel = await sprzet('pho', 200).sync(k), pc = await sprzet('com').sync(k); assert.equal(pc.widac, 200);
  pc.min = 300; await pc.sync(k); const tv = await sprzet('tvv').sync(k); assert.equal(tv.widac, 500); await tel.sync(k); assert.equal(tel.widac, 500); assert.equal(k.l.size, 2); assert.equal(k.zmian, 2);
  for (let i = 0; i < 4; i++) await pc.sync(k); assert.equal(k.zmian, 2); assert.equal(k.l.get('PLx'), 'Moja playlista');
});
test('inne konto ma swoją liczbę', async () => { await sprzet('pho', 200).sync(konto()); assert.equal((await sprzet('com').sync(konto())).widac, 0); });
test('spóźniona lista niczego nie cofa ani nie dubluje', async () => {
  const k = konto(), tel = await sprzet('pho', 200).sync(k); k.ukryte = true; tel.min = 210; await tel.sync(k); k.ukryte = false; assert.equal(k.l.size, 2);
  const pc = await sprzet('com', 5).sync(k), stare = new Map(k.l); tel.min = 260; await tel.sync(k); await pc.sync(k); assert.equal(pc.widac, 265); stare.forEach((t, id) => k.l.set(id, t)); pc.min = 6; await pc.sync(k); assert.equal(pc.widac, 266);
});
test('starsza kopia pod tym samym numerem', async () => { const k = konto(); await sprzet('com', 200).sync(k); const s = await sprzet('com', 150).sync(k); assert.equal(s.widac, 200); s.min = 160; await s.sync(k); await s.sync(k); assert.equal(s.widac, 210); });
test('dziewięć urządzeń i usunięta playlista', async () => {
  const k = konto(), l = Array.from({ length: 9 }, (_, i) => sprzet('d0' + i, 100)); for (const s of [...l, ...l]) await s.sync(k); assert(l.every(s => s.widac === 900)); assert.equal(k.l.size, 3); assert([...k.l.values()].every(t => t.length <= 150));
  const k2 = konto(), t = await sprzet('pho', 200).sync(k2); k2.l.delete(t.stan.playlista); await t.sync(k2); await t.sync(k2); assert.equal(t.widac, 200); assert.equal(k2.l.size, 2);
});
