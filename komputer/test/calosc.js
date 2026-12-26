// Przechodzi przez całą aplikację. node test/calosc.js [program.exe] – z PRAWDA=1 na prawdziwym YouTube, inaczej na atrapie.
const { _electron } = require('playwright-core'), { serwer } = require('./atrapa'), fs = require('fs'), os = require('os'), path = require('path');
const PRAWDA = !!process.env.PRAWDA, OUT = process.env.ZRZUTY || path.join(os.tmpdir(), 'fh-zrzuty'), program = process.argv[2]; fs.mkdirSync(OUT, { recursive: true });
const wynik = [], ok = (n, x, d = '') => { wynik.push([n, !!x, d]); console.log(x ? 'OK  ' : 'ŹLE ', n, d); if (!x) process.exitCode = 1; };
const limit = p => Promise.race([p, new Promise(r => setTimeout(r, 12000, 'brak odpowiedzi'))]), spij = ms => new Promise(r => setTimeout(r, ms)), do_ = async (f, ms = 8000) => { for (const k = Date.now() + ms; Date.now() < k;) { const w = await f().catch(() => null); if (w) return w; await spij(200); } return null; };
(async () => {
  const s = PRAWDA ? null : await serwer(), dom = fs.mkdtempSync(path.join(os.tmpdir(), 'fh-')), env = { ...process.env, ...(s && { FH_YTM: `http://127.0.0.1:${s.address().port}`, FH_YT: `http://127.0.0.1:${s.address().port}` }) };
  const args = [...(program ? [] : [path.join(__dirname, '..')]), '--user-data-dir=' + dom, ...(process.platform === 'linux' ? ['--no-sandbox'] : [])];
  const wlacz = async () => { const app = await _electron.launch({ executablePath: program || undefined, args, env }); if (s) await app.evaluate(async ({ app, session }, p) => { await app.whenReady(); session.defaultSession.webRequest.onBeforeRequest({ urls: ['https://www.youtube.com/*', 'https://lh3.googleusercontent.com/*', 'https://music.youtube.com/*'] }, (q, ok) => { const k = /iframe_api|okladka\d/.exec(q.url); ok(k ? { redirectURL: `http://127.0.0.1:${p}/${k[0]}` } : { cancel: true }); }); }, s.address().port); const o = await app.firstWindow(); if (!PRAWDA) await o.reload(); return [app, o]; };
  let [app, o] = await wlacz(); const bledy = []; o.on('pageerror', e => bledy.push(e.message));
  const jest = (sel, ms) => do_(() => o.locator(sel).first().isVisible(), ms), tekst = sel => o.locator(sel).first().innerText(), zrzut = async n => { await spij(700); await o.screenshot({ path: path.join(OUT, n + '.png') }); };
  const poz = async () => { const [m, x] = (await tekst('#teraz')).split(':').map(Number); return m * 60 + x; };

  ok('ekran powitalny', await jest('#witaj', 10000)); await zrzut('0-witaj'); await o.click('#witaj .bez');
  ok('strona główna z YouTube Music', await jest('#tresc .kafel', 25000), String(await o.locator('#tresc .kafel').count())); await zrzut('1-glowna');
  await o.fill('#pole', 'daft punk'); ok('podpowiedzi', await jest('#podpowiedzi button', 10000)); await o.press('#pole', 'Enter');
  ok('szukanie', await jest('#tresc .utwor', 15000), String(await o.locator('#tresc .utwor').count())); await o.click('.guzik >> text=Utwory'); await spij(2500); await jest('#tresc .utwor', 15000); await zrzut('2-szukaj');
  await o.locator('#tresc .utwor .art').nth(PRAWDA ? 0 : 1).click();
  ok('gra', await do_(async () => await poz() >= 2, 40000), await tekst('#tytul') + ' ' + await tekst('#teraz') + '/' + await tekst('#calosc')); ok('czas trwania', await tekst('#calosc') !== '0:00');
  ok('kolejka się dobiera', await do_(async () => await o.locator('#panel .utwor').count() > 5, 15000));
  if (PRAWDA) await o.evaluate(() => { document.querySelector('#witaj').close(); });
  await o.click('#serce'); await o.click('.karty [data-p=slowa]'); await spij(PRAWDA ? 6000 : 500); if (PRAWDA) ok('tekst piosenki', await o.locator('.linia,.calytekst').count()); await zrzut('3-gra'); await o.click('.karty [data-p=kolejka]'); await o.click('#mikrofon'); ok('pełny widok', await jest('#pelny .duza')); await zrzut('7-pelny'); await o.click('#mikrofon');
  await o.click('#graj'); await spij(900); const p = await poz(); await spij(2200); ok('pauza', await poz() === p); await o.click('#graj'); ok('wznowienie', await do_(async () => await poz() > p, 8000));

  if (PRAWDA) { // co widzi odtwarzacz
    const r = await limit(Promise.all(o.frames().map(async f => f.url().slice(0, 60) + ' => ' + (await f.evaluate(() => { const v = document.querySelector('video'); return document.body.innerText.slice(0, 160) + ' [video ' + (v ? `${v.readyState}/${v.networkState}/${v.paused}/${v.error?.message ?? ''}` : 'brak') + ']'; }).catch(e => e.message.slice(0, 80))))));
    const z = await limit(app.evaluate(async ({ BrowserWindow }) => { const w = BrowserWindow.getAllWindows().find(w => !w.webContents.getURL().startsWith('http://localhost')); if (!w) return 'bez zapasu'; return { url: w.webContents.getURL(), t: await w.webContents.executeJavaScript(`(()=>{const v=document.querySelector('video');return document.body.innerText.slice(0,400)+' [video '+(v?v.readyState+'/'+v.networkState+'/'+v.paused+'/'+v.currentTime+'/'+(v.error?.message??''):'brak')+']'})()`) }; }).catch(e => String(e)));
    const im = await limit(o.evaluate(() => { const s = [...document.querySelectorAll('.art')].map(a => a.style.backgroundImage.slice(5, -2)).find(s => s.includes('googleusercontent')); return s && new Promise(ok => { const i = new Image(); i.onload = () => ok('okładka ok ' + i.width); i.onerror = () => ok('okładka zła ' + s); i.src = s; }); }));
    console.log('::notice title=Diagnoza::' + JSON.stringify({ silnik: await o.evaluate(() => silnik + '/' + yt?.getPlayerState?.()), im, r, z }).slice(0, 2400));
  }
  ok('formaty YouTube', await o.evaluate(() => ['audio/webm; codecs="opus"', 'audio/mp4; codecs="mp4a.40.2"', 'video/webm; codecs="vp9"', 'video/mp4; codecs="avc1.4d401f"'].every(t => MediaSource.isTypeSupported(t))));
  const okno = f => app.evaluate(({ BrowserWindow }, f) => { const w = BrowserWindow.getAllWindows().find(w => w.webContents.getURL().startsWith('http://localhost')); if (f === 'zamknij') w.close(); if (f === 'pokaz') w.show(); return w.isVisible(); }, f);
  await okno('zamknij'); await spij(500); const q = await poz(); await spij(3200); ok('gra w tle po zamknięciu okna', !await okno('') && await poz() >= q + 2); await okno('pokaz');
  const t1 = await tekst('#tytul'); await app.evaluate(({ BrowserWindow }) => BrowserWindow.getAllWindows().find(w => w.webContents.getURL().startsWith('http://localhost')).webContents.send('steruj', 'dalej')); ok('następny klawiszem', await do_(async () => await tekst('#tytul') !== t1, 6000)); ok('gra następny', await do_(async () => { const x = await poz(); return x >= 1 && x < 30; }, 40000), await tekst('#tytul'));

  await o.click('#nowa'); await o.fill('#okienko input', 'Na trening'); await o.click('#okienko [value=tak]'); ok('nowa playlista', await jest('#playlisty button'));
  await o.click('[data-w=polubione]'); ok('polubione', await o.locator('#tresc .utwor').count() === 1); await o.locator('#tresc .utwor .ikonka').last().click(); ok('menu utworu', await jest('#menu button')); await zrzut('4-polubione'); await o.click('#menu >> text=Dodaj do: Na trening'); await o.click('#playlisty button'); ok('utwór na playliście', await do_(async () => await o.locator('#tresc .utwor').count() === 1));
  await o.click('[data-w=glowna]'); await jest('.kafel.album', 20000); await o.locator('.kafel.album,.kafel.playlista').first().click(); ok('album', await do_(async () => await o.locator('#tresc .utwor').count() > 2, 20000), await tekst('#tresc h1')); await zrzut('5-album');
  await o.click('[data-w=ustawienia]'); ok('ustawienia', await o.locator('.ust').count() === 4); await zrzut('6-ustawienia'); await o.click('[data-w=replay]'); await spij(300);

  const wav = path.join(dom, 'Zespół - Mój plik.wav'), n = 8000 * 12, b = Buffer.alloc(44 + n, 128); b.write('RIFF', 0); b.writeUInt32LE(36 + n, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(1, 22); b.writeUInt32LE(8000, 24); b.writeUInt32LE(8000, 28); b.writeUInt16LE(1, 32); b.writeUInt16LE(8, 34); b.write('data', 36); b.writeUInt32LE(n, 40); fs.writeFileSync(wav, b);
  await app.evaluate(({ dialog }, f) => { dialog.showOpenDialog = async () => ({ filePaths: [f] }); }, wav);
  await o.click('[data-w=pliki]'); await o.click('text=Dodaj pliki'); ok('plik z komputera', await jest('#tresc .utwor')); await o.locator('#tresc .utwor .art').click(); ok('plik gra', await do_(async () => { const x = await poz(); return x >= 1 && x < 12 && await tekst('#calosc') === '0:12'; }), await tekst('#autor'));
  await o.click('#konto'); const kod = await do_(async () => await tekst('#kod output') || null, 20000); ok('kod do logowania', /^[A-Z0-9]{3,4}(-[A-Z0-9]{3,4}){1,2}$/.test(kod ?? ''), PRAWDA ? 'dostałem kod z Google' : kod); await zrzut('8-kod');
  if (PRAWDA) await o.click('#kod .bez');
  else {
    ok('okno samo się zamyka po zatwierdzeniu', await do_(async () => !await o.locator('#kod').isVisible() && (await tekst('#konto')).includes('Ola'), 15000)); ok('playlisty z konta', await do_(async () => await o.locator('#playlisty .lista').count() === 5)); await jest('.kafel'); await zrzut('9-konto');
    await o.click('#playlisty >> text=Do auta'); ok('własna playlista', await do_(async () => await o.locator('#tresc .utwor').count() === 8), await tekst('#tresc .utwor')); await zrzut('10-moja');
  }
  if (!PRAWDA) { await o.evaluate(() => { zagraj([{ typ: 'yt', id: 'test0000003', tytul: 'Zablokowany', autor: '' }]); }); ok('niedostępny utwór jest pomijany', await do_(async () => await tekst('#tytul') !== 'Zablokowany' && await poz() >= 1)); }
  await spij(600); await app.evaluate(({ app }) => app.quit()).catch(() => {}); await spij(1500);
  [app, o] = await wlacz(); ok('biblioteka przetrwała restart', await jest('#playlisty >> text=Na trening')); await o.click('[data-w=pliki]'); ok('pliki przetrwały restart', await do_(async () => await o.locator('#tresc .utwor').count() === 1));
  if (!PRAWDA) { ok('konto przetrwało restart', (await tekst('#konto')).includes('Ola') || process.platform !== 'win32'); if (await o.locator('#konto.jest').count()) { await o.click('[data-w=ustawienia]'); await o.click('text=Wyloguj'); ok('wylogowanie', await do_(async () => await tekst('#konto') === 'Zaloguj się')); } }
  ok('bez błędów w oknie', !bledy.length, bledy.join(' | ').slice(0, 300)); await app.evaluate(({ app }) => app.quit()).catch(() => {}); s?.close();
  if (process.env.GITHUB_ACTIONS) console.log(`::notice title=Test aplikacji::${wynik.map(([n, x, d]) => (x ? 'OK ' : 'ZLE ') + n + (d ? ` (${d})` : '')).join('; ').replace(/\n/g, ' ')}`);
  setTimeout(() => process.exit(), 1500);
})().catch(e => { console.log(process.env.GITHUB_ACTIONS ? '::error title=Test aplikacji::' + String(e.stack).slice(0, 900).replace(/\n/g, ' | ') + ' PRZED: ' + JSON.stringify(wynik).slice(0, 1500) : e); process.exit(1); });
