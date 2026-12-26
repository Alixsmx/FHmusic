const test = require('node:test'), eq = require('node:assert/strict').equal, { ODP, serwer } = require('./atrapa');
test('odczyt odpowiedzi YouTube Music', async t => {
  const s = await serwer(); t.after(() => s.close()); process.env.FH_YTM = `http://127.0.0.1:${s.address().port}`; const ytm = require('../ytm');
  const w = await ytm.szukaj('nocny'); eq(w[0].tytul, 'Najlepszy wynik'); eq(w[0].pozycje[0].autor, 'Kolory'); eq(w[0].pozycje[0].czas, 201); eq(w[1].pozycje.length, 4); eq(w[1].pozycje[0].autorId, 'UC1'); eq(w[1].pozycje[0].czas, 191);
  eq((await ytm.szukaj('x', 'utwory'))[0].pozycje.length, 12);
  const g = await ytm.glowna(); eq(g.map(p => p.tytul).join(), 'Nowe wydania,Wykonawcy dla Ciebie,Szybki wybór'); eq(g[0].pozycje[0].typ, 'album'); eq(g[1].pozycje[0].typ, 'wykonawca');
  const p = await ytm.otworz('VLPL1'); eq(p.tytul, 'Światła miasta'); eq(p.autor, 'Maja Nowa'); eq(p.polki[0].pozycje.length, 150); // druga strona dołączona
  eq((await ytm.radio('a')).length, 20); eq((await ytm.podpowiedzi('ab')).length, 3);
  eq(ytm._.czas('1:02:03'), 3723); eq(ytm._.czas('2 tys.'), 0); eq(ytm._.wykonawcy([{ text: 'Utwór • Ktoś • 3 mln odtworzeń' }]).autor, 'Ktoś'); eq(ytm._.polki({}).length, 0);
});
